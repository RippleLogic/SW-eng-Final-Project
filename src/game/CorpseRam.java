package game;

/* 5층 보스: 시체 공성추. 3턴 주기로 움직인다.
   1) 방어도를 보강하며 전열 공격  2) 떨어지는 시체(아군 전체)와 돌진 준비  3) 파성 돌진(아군 전체)
   체력이 절반 아래로 내려가면 봉인이 폭주해 모든 피해가 30% 늘어난다.
   돌진 전까지 저지 목표만큼 피해를 주면(방어도에 막힌 피해 포함) 궤도를 벗어나 한 번 행동하지 못하고 처음부터 다시 시작한다.
   기절은 돌진을 취소하지 않고 한 턴 미루기만 한다. 수치는 임시값이다. */
public class CorpseRam extends Monster implements BossArt
{
    private static final int REINFORCE_ARMOR = 15;
    private static final int BREAK_GOAL = 70;
    private static final double CHARGE_MULTIPLIER = 1.75;     // 공격력 20 -> 돌진 35
    private static final double DEBRIS_MULTIPLIER = 0.4;      // 공격력 20 -> 떨어지는 시체 8

    private int step = 0;           // 0 보강, 1 준비, 2 돌진
    private int breakLeft = 0;      // 돌진을 끊는 데 남은 피해량

    public CorpseRam()
    {
        super("시체 공성추", Grade.MID_BOSS, 400, 20, 20);
    }

    @Override
    public String imageFile()
    {
        return "boss_corpse_ram.png";
    }

    @Override
    public int figureHeight()
    {
        return 280;
    }

    @Override
    public Intent intentType()
    {
        return step == 0 ? Intent.ATTACK : Intent.ATTACK_ALL;
    }

    @Override
    public String intent()
    {
        if (step == 0)
        {
            return "철갑 보강 + 공격 " + intentDamage();
        }
        return step == 1 ? "돌진 준비 + 전체 " + intentDamage() : "파성 돌진 " + intentDamage() + " (" + intentNote() + ")";
    }

    @Override
    public String intentNote()
    {
        String note = step == 1 ? "돌진 준비" : step == 2 ? "저지 " + (BREAK_GOAL - breakLeft) + "/" + BREAK_GOAL : null;
        if (!enraged())
        {
            return note;
        }
        return note == null ? "봉인 폭주" : note + " · 봉인 폭주";
    }

    private boolean enraged()
    {
        return getHealth() < getMaxHealth() / 2;
    }

    @Override
    public int damageOf(int base)
    {
        int damage = super.damageOf(base);
        return enraged() ? damage * 13 / 10 : damage;
    }

    @Override
    public int intentDamage()
    {
        return damageOf((int) (getAttack() * multiplier()));
    }

    private double multiplier()
    {
        return step == 0 ? 1.0 : step == 1 ? DEBRIS_MULTIPLIER : CHARGE_MULTIPLIER;
    }

    @Override
    protected void performAction(Battle battle)
    {
        if (step == 0)
        {
            gainArmor(REINFORCE_ARMOR);
            strike(frontAlly(battle), 1.0);
        }
        else
        {
            strikeAll(battle, multiplier());
            if (step == 1)
            {
                breakLeft = BREAK_GOAL;
            }
        }
        step = (step + 1) % 3;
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
            getEffects().add(new StatusEffect(StatusEffect.Type.STUN, 0, 1));     // 궤도 이탈
        }
    }
}
