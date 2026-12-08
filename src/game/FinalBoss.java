package game;

import java.util.ArrayList;
import java.util.List;

/* 15층 최종 보스: 피의 군주. 수치는 임시값이다.
   1페이즈: 피의 검 -> 피의 의식(아군 전체, 저지 목표 활성화) -> 선혈 폭발(저지 가능)
   체력이 0이 되면 디버프를 모두 지우고 2페이즈로 부활한다. 다음 차례에는 공격하지 않고 전열 정예 하나를 불러낸다.
   2페이즈(피해 +20%): 흡혈 참격 -> 군주의 선고(저지 목표 활성화) -> 선혈 폭발
   불러낸 정예를 SACRIFICE_TURNS번의 차례 안에 쓰러뜨리지 못하면 군주가 삼켜 남은 체력만큼 회복한다(피의 제물).
   기절은 폭발을 취소하지 않고 미루기만 한다. */
public class FinalBoss extends Monster implements BossArt
{
    static final String SECOND_IMAGE = "boss_blood_lord_2.png";
    private static final EliteMob.Kind[] SERVANTS =
            { EliteMob.Kind.LEECH_HOST, EliteMob.Kind.CHAINED_BERSERKER, EliteMob.Kind.HEADSMAN };
    private static final int SECOND_HEALTH = 400;
    private static final int SWORD = 30;
    private static final int RITUAL = 10;
    private static final int BURST = 35;
    private static final int DRAIN = 40;
    private static final int SENTENCE = 35;
    private static final int BREAK_GOAL = 80;
    private static final int SACRIFICE_TURNS = 3;

    private Battle battle = null;
    private boolean second = false;     // 2페이즈인가
    private boolean summoning = false;  // 부활한 직후, 정예를 불러낼 차례인가
    private int step = 0;               // 2 = 선혈 폭발
    private int breakLeft = 0;
    private Monster servant = null;
    private int sacrificeIn = 0;

    public FinalBoss()
    {
        super("피의 군주", Grade.FINAL_BOSS, 450, 30, SWORD);
    }

    @Override
    public String imageFile()
    {
        return second ? SECOND_IMAGE : "boss_blood_lord.png";
    }

    @Override
    public int figureHeight()
    {
        return second ? 300 : 280;
    }

    public boolean isSecondPhase()
    {
        return second;
    }

    @Override
    public void onBattleStart(Battle battle)
    {
        this.battle = battle;
    }

    /* ---- 다음 행동 예고 ---- */

    @Override
    public Intent intentType()
    {
        if (summoning)
        {
            return Intent.SUMMON;
        }
        if (step == 2)
        {
            return Intent.ATTACK_ALL;
        }
        if (!second)
        {
            return step == 0 ? Intent.ATTACK : Intent.ATTACK_ALL;
        }
        return step == 0 ? Intent.HEAVY_ATTACK : Intent.DEBUFF;
    }

    @Override
    public String intent()
    {
        if (summoning)
        {
            return "정예 소환";
        }
        if (step == 2)
        {
            return "선혈 폭발 " + intentDamage() + " (" + intentNote() + ")";
        }
        if (!second)
        {
            return step == 0 ? "피의 검 " + intentDamage() : "피의 의식 " + intentDamage();
        }
        return step == 0 ? "흡혈 참격 " + intentDamage() : "군주의 선고";
    }

    @Override
    public int intentDamage()
    {
        return intentType().isAttack() ? damageOf(base()) : 0;
    }

    /* 이번 공격의 기본 피해 */
    private int base()
    {
        if (step == 2)
        {
            return BURST;
        }
        return second ? DRAIN : step == 0 ? SWORD : RITUAL;
    }

    @Override
    public String intentNote()
    {
        List<String> notes = new ArrayList<>();
        if (step == 2)
        {
            notes.add("저지 " + (BREAK_GOAL - breakLeft) + "/" + BREAK_GOAL);
        }
        if (servant != null && !servant.isDead())
        {
            notes.add("제물까지 " + sacrificeIn + "턴");
        }
        return notes.isEmpty() ? null : String.join(" · ", notes);
    }

    @Override
    public int damageOf(int base)
    {
        int damage = super.damageOf(base);
        return second ? damage * 6 / 5 : damage;
    }

    /* ---- 전투 ---- */

    @Override
    protected void performAction(Battle battle)
    {
        this.battle = battle;
        if (summoning)
        {
            summon();
            summoning = false;
            return;
        }
        if (servant != null && !servant.isDead() && --sacrificeIn <= 0)
        {
            heal(servant.getHealth());          // 피의 제물
            servant.setHealthPoint(0);
        }
        if (step == 2)
        {
            strikeAll(battle, multiplier(BURST));
        }
        else if (!second)
        {
            if (step == 0)
            {
                strike(frontAlly(battle), multiplier(SWORD));
            }
            else
            {
                strikeAll(battle, multiplier(RITUAL));
                breakLeft = BREAK_GOAL;
            }
        }
        else if (step == 0)
        {
            drain(battle);
        }
        else
        {
            sentence(battle);
            breakLeft = BREAK_GOAL;
        }
        step = (step + 1) % 3;
    }

    private double multiplier(int damage)
    {
        return (double) damage / getAttack();
    }

    private void drain(Battle battle)
    {
        int before = partyTotal(battle);
        strike(frontAlly(battle), multiplier(DRAIN));
        heal(Math.max(0, before - partyTotal(battle)));
    }

    private static int partyTotal(Battle battle)
    {
        int total = 0;
        for (PartyMember p : battle.getAllies())
        {
            total += Math.max(0, p.getHealthPoint()) + p.getArmor() + p.getTempArmor();
        }
        return total;
    }

    private void sentence(Battle battle)
    {
        List<PartyMember> list = new ArrayList<>();
        for (PartyMember p : battle.getAllies())
        {
            if (!p.isDead())
            {
                list.add(p);
            }
        }
        if (!list.isEmpty())
        {
            list.get(battle.getRandom().nextInt(list.size()))
                    .receiveEffect(new StatusEffect(StatusEffect.Type.SENTENCE, damageOf(SENTENCE), 1));
        }
    }

    /* 전열 정예 하나를 맨 앞에 세운다. 다음 라운드부터 행동한다. */
    private void summon()
    {
        servant = new EliteMob(SERVANTS[battle.getRandom().nextInt(SERVANTS.length)]);
        battle.getEnemies().add(0, servant);
        servant.onBattleStart(battle);
        sacrificeIn = SACRIFICE_TURNS;
    }

    @Override
    protected void onHit(int amount)
    {
        if (step != 2)
        {
            return;
        }
        breakLeft -= amount;
        if (breakLeft <= 0)
        {
            step = 0;
            getEffects().add(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        }
    }

    @Override
    protected void onDeath()
    {
        if (!second)
        {
            second = true;
            summoning = true;
            step = 0;
            getEffects().clear();
            revive(scaledHealth(SECOND_HEALTH));
        }
        else if (servant != null)
        {
            servant.setHealthPoint(0);      // 군주가 쓰러지면 부하도 함께 쓰러진다
        }
    }
}
