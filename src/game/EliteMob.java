package game;

import java.util.ArrayList;
import java.util.List;

/* 정예 몬스터. 종류(Kind)마다 스탯과 행동 패턴이 다르다.
   새 정예를 만들려면 Kind에 한 줄 추가하고 intentType / performAction의 switch에 행동을 쓴다. */
public class EliteMob extends Monster
{
    public enum Kind
    {
        LEECH_HOST("거머리 숙주", true, 90, 10, 8),            // 거머리 수만큼 연속 공격, 맞을수록 거머리가 떨어진다
        BANNER_BEARER("가죽 깃발 기수", false, 70, 5, 6),      // 살아 있는 동안 적 전체 피해 증가, 3턴마다 방어도 부여
        HEADSMAN("목 베는 처형관", true, 100, 10, 12),         // 체력 20% 이하인 아군을 3배로 처형
        CHAINED_BERSERKER("사슬에 묶인 광전사", true, 110, 0, 12),  // 잃은 체력이 많을수록 강해진다
        BLOOD_PRIEST("피의 수혈사제", false, 75, 0, 6),        // 자기 피로 아군 회복, 다음 턴 파티 흡혈
        COFFIN_KEEPER("철처녀 관짝지기", true, 110, 15, 9),    // 아군 1명 감금, 피해를 받으면 풀어 준다
        WATCHTOWER("성벽의 감시탑", false, 90, 20, 6);         // 표적 지정 -> 모든 적이 집중 공격

        private final String label;
        private final boolean front;
        private final int health;
        private final int armor;
        private final int attack;

        Kind(String label, boolean front, int health, int armor, int attack)
        {
            this.label = label;
            this.front = front;
            this.health = health;
            this.armor = armor;
            this.attack = attack;
        }

        public String label()
        {
            return label;
        }

        /* 전열이면 true, 후열이면 false */
        public boolean isFront()
        {
            return front;
        }

        /* assets/monsters 안의 이미지 파일 이름. 예: LEECH_HOST -> elite_leech_host.png (일반 몬스터와 이름이 겹치지 않게 elite_를 붙인다) */
        public String imageFile()
        {
            return "elite_" + name().toLowerCase() + ".png";
        }

        /* 화면에서 이미지를 그릴 키 (좌표 단위). 정예는 가장 큰 일반 몬스터(210)보다도 크게 */
        public int figureHeight()
        {
            return this == BANNER_BEARER ? 265 : 245;     // 기수는 깃발까지 포함한 키
        }
    }

    /* 거머리 숙주 */
    private static final int MAX_LEECHES = 3;
    private static final double LEECH_RECALL_HEAL = 0.15;   // 거머리를 다시 불러 모을 때 최대 체력 대비 회복 비율

    private static final int BANNER_ARMOR = 8;
    private static final double EXECUTE_THRESHOLD = 0.2;
    private static final double EXECUTE_MULTIPLIER = 3.0;
    private static final int TRANSFUSION_COST = 15;
    private static final int TRANSFUSION_HEAL = 30;
    private static final int PRISON_TURNS = 2;
    private static final int PRISON_DAMAGE = 6;
    private static final int PRISON_BREAK = 30;     // 가둔 동안 이만큼 맞으면 풀어 준다

    private final Kind kind;
    private Battle battle = null;       // 예고를 정할 때 파티와 아군 몬스터를 본다
    private int step = 0;               // 행동 주기에서 지금 단계
    private PartyMember victim = null;  // 관짝지기: 가둔 아군, 감시탑: 표적
    private int damageWhileHolding = 0;
    private int leeches = MAX_LEECHES;              // 거머리 숙주: 몸에 붙어 있는 거머리 수

    public EliteMob(Kind kind)
    {
        super(kind.label, Grade.ELITE, kind.health, kind.armor, kind.attack);
        this.kind = kind;
    }

    public Kind getKind()
    {
        return kind;
    }

    /* 거머리 숙주에 붙어 있는 거머리 수 (다른 종류는 0) */
    public int getLeeches()
    {
        return kind == Kind.LEECH_HOST ? leeches : 0;
    }

    /* ---- 다음 행동 예고 ---- */

    @Override
    public Intent intentType()
    {
        switch (kind)
        {
            case LEECH_HOST:
                return leeches > 0 ? Intent.ATTACK : Intent.HEAL;
            case BANNER_BEARER:
                return step == 2 ? Intent.BUFF : Intent.ATTACK;
            case HEADSMAN:
                return battle != null && prey(battle.getAllies()) != null ? Intent.HEAVY_ATTACK : Intent.ATTACK;
            case BLOOD_PRIEST:
                return step == 0 && patient() != null ? Intent.HEAL : Intent.ATTACK_ALL;
            case COFFIN_KEEPER:
                return step == 0 && !holding() ? Intent.DEBUFF : Intent.ATTACK;
            case WATCHTOWER:
                return step == 0 ? Intent.DEBUFF : Intent.ATTACK;
            default:    // 광전사
                return Intent.ATTACK;
        }
    }

    @Override
    public String intent()
    {
        Intent type = intentType();
        if (kind == Kind.LEECH_HOST)
        {
            return leeches > 0
                    ? "연속 공격 " + damageOf(getAttack()) + " x" + leeches
                    : "거머리 다시 모으기";
        }
        if (kind == Kind.BANNER_BEARER && type == Intent.BUFF)
        {
            return "아군 방어도 부여";
        }
        if (kind == Kind.HEADSMAN && type == Intent.HEAVY_ATTACK)
        {
            return "처형 " + intentDamage();
        }
        if (kind == Kind.BLOOD_PRIEST)
        {
            return type == Intent.HEAL ? "수혈" : "흡혈 " + intentDamage();
        }
        if (kind == Kind.COFFIN_KEEPER && type == Intent.DEBUFF)
        {
            return "감금 준비";
        }
        if (kind == Kind.WATCHTOWER && type == Intent.DEBUFF)
        {
            return "표적 지정";
        }
        return super.intent();
    }

    /* 거머리 숙주는 거머리 수만큼 연속으로 물기 때문에 예상 피해도 그만큼 곱한다 */
    @Override
    public int intentDamage()
    {
        int one = super.intentDamage();
        return kind == Kind.LEECH_HOST ? one * leeches : one;
    }

    @Override
    public int intentHits()
    {
        return kind == Kind.LEECH_HOST && leeches > 0 ? leeches : 1;
    }

    @Override
    protected double heavyMultiplier()
    {
        return kind == Kind.HEADSMAN ? EXECUTE_MULTIPLIER : super.heavyMultiplier();
    }

    @Override
    public PartyMember intentTarget(List<PartyMember> allies)
    {
        PartyMember target = super.intentTarget(allies);
        // 처형 대상은 맨 앞이 아니라 체력이 낮은 아군이다 (미끼와 표적이 있으면 그쪽이 먼저)
        boolean forced = target != null
                && (target.getEffects().has(StatusEffect.Type.BAIT) || target.getEffects().has(StatusEffect.Type.MARK));
        if (kind == Kind.HEADSMAN && !forced && prey(allies) != null)
        {
            return prey(allies);
        }
        return target;
    }

    /* 광전사는 잃은 체력 비율만큼 피해가 늘어난다 */
    @Override
    public int damageOf(int base)
    {
        int damage = super.damageOf(base);
        if (kind != Kind.CHAINED_BERSERKER)
        {
            return damage;
        }
        return damage + damage * (getMaxHealth() - getHealth()) / getMaxHealth();
    }

    /* ---- 전투 ---- */

    @Override
    public void onBattleStart(Battle battle)
    {
        this.battle = battle;
        raiseBanner();
    }

    @Override
    protected void performAction(Battle battle)
    {
        this.battle = battle;
        switch (kind)
        {
            case LEECH_HOST:
                leechHost(battle);
                break;
            case BANNER_BEARER:
                banner();
                break;
            case HEADSMAN:
                headsman(battle);
                break;
            case BLOOD_PRIEST:
                bloodPriest(battle);
                break;
            case COFFIN_KEEPER:
                coffinKeeper(battle);
                break;
            case WATCHTOWER:
                watchtower(battle);
                break;
            default:    // 광전사
                strike(frontAlly(battle), 1.0);
        }
    }

    /* 거머리는 맞을 때마다 한 마리씩 떨어진다. 방어도가 다 막아 줘도 맞은 것으로 센다.
       관짝지기는 가둔 동안 일정 피해를 받으면 풀어 준다. */
    @Override
    protected void onHit(int amount)
    {
        if (kind == Kind.LEECH_HOST && leeches > 0)
        {
            leeches--;
        }
        if (kind == Kind.COFFIN_KEEPER && holding())
        {
            damageWhileHolding += amount;
            if (damageWhileHolding >= PRISON_BREAK)
            {
                release();
            }
        }
    }

    @Override
    protected void onDeath()
    {
        release();
    }

    /* ---- 종류별 행동 ---- */

    /* 소환된 몬스터까지, 모든 아군 몬스터에게 깃발의 효과를 건다 */
    private void raiseBanner()
    {
        if (kind != Kind.BANNER_BEARER)
        {
            return;
        }
        for (Combatant c : battle.getEnemies())
        {
            if (c instanceof Monster)
            {
                ((Monster) c).setBanner(this);
            }
        }
    }

    /* 두 번 공격하고 세 번째에 아군 몬스터 전체에게 방어도를 준다 */
    private void banner()
    {
        raiseBanner();
        if (step == 2)
        {
            for (Combatant c : battle.getEnemies())
            {
                if (c instanceof Monster && !c.isDead())
                {
                    ((Monster) c).gainArmor(BANNER_ARMOR);
                }
            }
        }
        else
        {
            strike(frontAlly(battle), 1.0);
        }
        step = (step + 1) % 3;
    }

    private void headsman(Battle battle)
    {
        PartyMember low = prey(battle.getAllies());
        if (low != null)
        {
            strike(low, EXECUTE_MULTIPLIER);
        }
        else
        {
            strike(frontAlly(battle), 1.0);
        }
    }

    /* 체력이 20% 이하인 아군 중 가장 낮은 아군. 없으면 null */
    private static PartyMember prey(List<PartyMember> allies)
    {
        PartyMember low = null;
        for (PartyMember p : allies)
        {
            if (!p.isDead() && !p.getEffects().has(StatusEffect.Type.UNTARGETABLE)
                    && p.getHealthPoint() <= p.getMaxHealth() * EXECUTE_THRESHOLD
                    && (low == null || p.getHealthPoint() < low.getHealthPoint()))
            {
                low = p;
            }
        }
        return low;
    }

    /* 수혈: 체력을 깎아(1 밑으로는 내려가지 않는다) 가장 다친 몬스터를 회복한다. 다음 턴은 흡혈.
       다친 몬스터가 없으면 바로 흡혈한다. */
    private void bloodPriest(Battle battle)
    {
        Monster patient = step == 0 ? patient() : null;
        if (patient != null)
        {
            setHealthPoint(Math.max(1, getHealth() - TRANSFUSION_COST));
            patient.heal(TRANSFUSION_HEAL);
            step = 1;
        }
        else
        {
            heal(strikeAll(battle, 1.0));
            step = 0;
        }
    }

    /* 자신을 뺀 살아 있는 몬스터 중 잃은 체력이 가장 많은 몬스터. 다친 몬스터가 없으면 null */
    private Monster patient()
    {
        if (battle == null)
        {
            return null;
        }
        Monster worst = null;
        int most = 0;
        for (Combatant c : battle.getEnemies())
        {
            if (c instanceof Monster && c != this && !c.isDead())
            {
                Monster m = (Monster) c;
                if (m.getMaxHealth() - m.getHealth() > most)
                {
                    worst = m;
                    most = m.getMaxHealth() - m.getHealth();
                }
            }
        }
        return worst;
    }

    /* 한 명을 가두고, 갇힌 아군이 풀려난 뒤에는 한 번 공격하고 나서 다시 가둔다 */
    private void coffinKeeper(Battle battle)
    {
        if (step == 0 && !holding())
        {
            victim = randomAlly(battle);
            if (victim != null)
            {
                victim.receiveEffect(new StatusEffect(StatusEffect.Type.IMPRISON, PRISON_DAMAGE, PRISON_TURNS));
                damageWhileHolding = 0;
                step = 1;
            }
            return;
        }
        strike(frontAlly(battle), 1.0);
        if (!holding())
        {
            step = 0;
        }
    }

    /* 표적 지정 -> 표적 공격 후 표적 해제 -> 일반 공격 */
    private void watchtower(Battle battle)
    {
        if (step == 0)
        {
            victim = randomAlly(battle);
            if (victim != null)
            {
                victim.receiveEffect(new StatusEffect(StatusEffect.Type.MARK, 0, Integer.MAX_VALUE));
            }
        }
        else
        {
            strike(frontAlly(battle), 1.0);     // 표적이 있으면 strike가 표적으로 돌린다
            release();
        }
        step = (step + 1) % 3;
    }

    private boolean holding()
    {
        return victim != null && !victim.isDead() && victim.getEffects().has(StatusEffect.Type.IMPRISON);
    }

    /* 가둔 아군을 풀거나 표적을 거둔다 */
    private void release()
    {
        if (victim == null)
        {
            return;
        }
        if (kind == Kind.COFFIN_KEEPER)
        {
            victim.getEffects().clear(StatusEffect.Type.IMPRISON);
        }
        else if (kind == Kind.WATCHTOWER)
        {
            victim.getEffects().clear(StatusEffect.Type.MARK);
        }
        victim = null;
    }

    private static PartyMember randomAlly(Battle battle)
    {
        List<PartyMember> list = new ArrayList<>();
        for (PartyMember p : battle.getAllies())
        {
            if (!p.isDead() && !p.getEffects().has(StatusEffect.Type.UNTARGETABLE))
            {
                list.add(p);
            }
        }
        return list.isEmpty() ? null : list.get(battle.getRandom().nextInt(list.size()));
    }

    /* 거머리가 있으면 그 수만큼 연속 공격하고, 하나도 없으면 공격 대신 거머리를 다시 불러 모으며 조금 회복한다 */
    private void leechHost(Battle battle)
    {
        if (leeches <= 0)
        {
            leeches = MAX_LEECHES;
            heal((int) (getMaxHealth() * LEECH_RECALL_HEAL));
            return;
        }
        for (int i = leeches; i > 0; i--)
        {
            strike(frontAlly(battle), 1.0);
        }
    }
}
