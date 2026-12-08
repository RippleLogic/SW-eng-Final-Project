package game;

/* 일반 몬스터. 역할군(Role)과 종류(Kind)를 enum으로 정하고, 종류마다 스탯과 행동 패턴만 다르다.
   새 일반 몬스터를 만들려면 Kind에 한 줄 추가하고 intentType / performAction의 switch에 행동을 쓴다. */
public class NormalMob extends Monster
{
    public enum Role
    {
        TANK,       // 탱커
        MELEE,      // 근접 딜러
        RANGED,     // 원거리 딜러
        SUPPORT     // 서포터
    }

    public enum Kind
    {
        GHOST_KNIGHT("못 박힌 망령 기사", Role.TANK, 90, 25, 8),      // 아군 몬스터 대신 피격
        SHIELDMAN("피 묻은 방패병", Role.TANK, 80, 20, 10),            // 한 턴 모은 뒤 2배 강타
        SENTRY("성벽 보초병", Role.MELEE, 60, 0, 12),                 // 매 턴 전열 공격
        EXECUTIONER("고문쇠 집행수", Role.MELEE, 65, 0, 12),          // 공격할 때마다 공격력 증가
        CROSSBOWMAN("눈 없는 석궁병", Role.RANGED, 45, 0, 8),         // 조준 후 저격 (기절로 끊는다)
        CHOIR("광신 성가대원", Role.SUPPORT, 50, 0, 6),               // 공격력 / 방어도 번갈아 부여
        BELL_RINGER("피의 종지기", Role.SUPPORT, 60, 10, 6);           // 예고 후 전체 버프 / 디버프

        private final String label;
        private final Role role;
        private final int health;
        private final int armor;
        private final int attack;

        Kind(String label, Role role, int health, int armor, int attack)
        {
            this.label = label;
            this.role = role;
            this.health = health;
            this.armor = armor;
            this.attack = attack;
        }

        public String label()
        {
            return label;
        }

        /* assets/monsters 안의 이미지 파일 이름. 예: GHOST_KNIGHT -> ghost_knight.png */
        public String imageFile()
        {
            return name().toLowerCase() + ".png";
        }

        /* 화면에서 이미지를 그릴 키 (좌표 단위). 탱커는 크게, 일반 병사는 파티와 비슷하게 */
        public int figureHeight()
        {
            switch (this)
            {
                case GHOST_KNIGHT:
                    return 210;
                case SHIELDMAN:
                    return 175;     // 몸이 넓고 웅크린 자세
                case EXECUTIONER:
                    return 190;     // 망치와 사슬 때문에 가로로 넓다
                case SENTRY:
                    return 175;
                case CROSSBOWMAN:
                    return 170;     // 석궁이 앞으로 길게 뻗어서 가로로 넓다
                case CHOIR:
                    return 185;
                case BELL_RINGER:
                    return 195;     // 머리 위로 올라간 종과 밧줄까지 포함한 키
                default:
                    return 180;
            }
        }

        public Role role()
        {
            return role;
        }
    }

    private static final double SMASH_MULTIPLIER = 2.0;     // 방패병 강타
    private static final double SNIPE_MULTIPLIER = 2.5;     // 석궁병 저격
    private static final int EXECUTIONER_GAIN = 2;          // 집행수가 공격할 때마다 늘어나는 공격력
    private static final double CHOIR_DAMAGE_UP = 0.3;
    private static final int CHOIR_ARMOR = 6;
    private static final double BELL_DAMAGE_UP = 0.4;
    private static final double BELL_ATTACK_DOWN = 0.3;
    private static final int BUFF_TURNS = 2;

    private final Kind kind;
    private Battle field = null;        // 예고를 정할 때 남은 전열을 본다
    private int step = 0;               // 행동 주기에서 지금 단계
    private boolean aiming = false;     // 석궁병: 조준을 마쳤는가
    private boolean debuffNext = false; // 종지기: 이번 주기의 효과가 디버프인가

    public NormalMob(Kind kind)
    {
        super(kind.label, Grade.NORMAL, kind.health, kind.armor, kind.attack);
        this.kind = kind;
    }

    public Kind getKind()
    {
        return kind;
    }

    public Role getRole()
    {
        return kind.role;
    }

    /* ---- 다음 행동 예고 ---- */

    @Override
    public Intent intentType()
    {
        if (fightsAlone())
        {
            return Intent.ATTACK;
        }
        switch (kind)
        {
            case SHIELDMAN:
                return step == 1 ? Intent.HEAVY_ATTACK : Intent.CHARGE;
            case CROSSBOWMAN:
                return aiming ? Intent.SNIPE : Intent.AIM;
            case CHOIR:
                return Intent.BUFF;
            case BELL_RINGER:
                return step == 0 ? Intent.CHARGE : (debuffNext ? Intent.DEBUFF : Intent.BUFF);
            default:    // 망령 기사, 보초병, 집행수
                return Intent.ATTACK;
        }
    }

    @Override
    public String intent()
    {
        Intent type = intentType();
        if (type == Intent.ATTACK)
        {
            return super.intent();
        }
        if (kind == Kind.CHOIR)
        {
            return step == 0 ? "아군 공격력 강화" : "아군 방어도 부여";
        }
        if (kind == Kind.BELL_RINGER)
        {
            return type == Intent.CHARGE ? "종 울리기 준비" : (debuffNext ? "파티 약화" : "아군 전체 강화");
        }
        return super.intent();
    }

    @Override
    protected double heavyMultiplier()
    {
        return kind == Kind.CROSSBOWMAN ? SNIPE_MULTIPLIER : SMASH_MULTIPLIER;
    }

    /* ---- 전투 ---- */

    @Override
    public void onBattleStart(Battle battle)
    {
        field = battle;
        guardAllies(battle);
    }

    /* 서포터인데 앞에서 싸워 줄 전열(탱커, 근접, 전열 정예, 보스)이 하나도 남지 않았는가 */
    private boolean fightsAlone()
    {
        if (kind.role != Role.SUPPORT || field == null)
        {
            return false;
        }
        for (Monster m : livingMonsters(field))
        {
            boolean front = m instanceof NormalMob ? ((NormalMob) m).getRole() == Role.TANK || ((NormalMob) m).getRole() == Role.MELEE
                    : m instanceof EliteMob ? ((EliteMob) m).getKind().isFront() : true;
            if (front)
            {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void performAction(Battle battle)
    {
        field = battle;
        if (fightsAlone())
        {
            strike(frontAlly(battle), 1.0);
            return;
        }
        switch (kind)
        {
            case GHOST_KNIGHT:
                guardAllies(battle);    // 소환된 몬스터도 지킨다
                strike(frontAlly(battle), 1.0);
                break;
            case SHIELDMAN:
                if (step == 1)
                {
                    strike(frontAlly(battle), SMASH_MULTIPLIER);
                }
                step = (step + 1) % 2;
                break;
            case EXECUTIONER:
                strike(frontAlly(battle), 1.0);
                raiseAttack(EXECUTIONER_GAIN);
                break;
            case CROSSBOWMAN:
                if (aiming)
                {
                    aiming = false;
                    strike(weakestAlly(battle), SNIPE_MULTIPLIER);
                }
                else
                {
                    aiming = true;
                }
                break;
            case CHOIR:
                choir(battle);
                break;
            case BELL_RINGER:
                bell(battle);
                break;
            default:    // 성벽 보초병
                strike(frontAlly(battle), 1.0);
        }
    }

    /* 석궁병은 조준하는 중에 기절하면 조준이 끊겨서 처음부터 다시 조준한다 */
    @Override
    public void endTurn()
    {
        if (kind == Kind.CROSSBOWMAN && isStunned())
        {
            aiming = false;
        }
        super.endTurn();
    }

    /* ---- 종류별 행동 ---- */

    /* 자신을 뺀 살아 있는 아군 몬스터가 입을 피해를 대신 받는다 */
    private void guardAllies(Battle battle)
    {
        if (kind != Kind.GHOST_KNIGHT)
        {
            return;
        }
        for (Combatant c : battle.getEnemies())
        {
            if (c instanceof Monster && c != this)
            {
                ((Monster) c).setProtector(this);
            }
        }
    }

    /* 성가대원: 한 번은 아군 전체의 공격력을, 다음에는 방어도를 올린다 */
    private void choir(Battle battle)
    {
        for (Monster m : livingMonsters(battle))
        {
            if (step == 0)
            {
                m.getEffects().add(new StatusEffect(StatusEffect.Type.DAMAGE_UP, CHOIR_DAMAGE_UP, BUFF_TURNS));
            }
            else
            {
                m.gainArmor(CHOIR_ARMOR);
            }
        }
        step = (step + 1) % 2;
    }

    /* 종지기: 한 턴 종을 울릴 준비를 하고, 다음 턴에 아군 전체 강화나 파티 전체 약화 중 하나를 번갈아 건다 */
    private void bell(Battle battle)
    {
        if (step == 0)
        {
            step = 1;
            return;
        }
        step = 0;
        if (debuffNext)
        {
            for (PartyMember p : battle.getAllies())
            {
                if (!p.isDead())
                {
                    p.receiveEffect(new StatusEffect(StatusEffect.Type.ATTACK_DOWN, BELL_ATTACK_DOWN, BUFF_TURNS));
                }
            }
        }
        else
        {
            for (Monster m : livingMonsters(battle))
            {
                m.getEffects().add(new StatusEffect(StatusEffect.Type.DAMAGE_UP, BELL_DAMAGE_UP, BUFF_TURNS));
            }
        }
        debuffNext = !debuffNext;
    }

    private static java.util.List<Monster> livingMonsters(Battle battle)
    {
        java.util.List<Monster> list = new java.util.ArrayList<>();
        for (Combatant c : battle.getEnemies())
        {
            if (c instanceof Monster && !c.isDead())
            {
                list.add((Monster) c);
            }
        }
        return list;
    }
}
