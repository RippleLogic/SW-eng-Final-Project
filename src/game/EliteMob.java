package game;

/* 정예 몬스터. 종류(Kind)마다 스탯과 행동 패턴이 다르다.
   새 정예를 만들려면 Kind에 한 줄 추가하고 intentType / performAction의 switch에 행동을 쓴다. */
public class EliteMob extends Monster
{
    public enum Kind
    {
        LEECH_HOST("거머리 숙주", 90, 10, 8);   // 거머리 수만큼 연속 공격, 맞을수록 거머리가 떨어진다

        private final String label;
        private final int health;
        private final int armor;
        private final int attack;

        Kind(String label, int health, int armor, int attack)
        {
            this.label = label;
            this.health = health;
            this.armor = armor;
            this.attack = attack;
        }

        public String label()
        {
            return label;
        }

        /* assets/monsters 안의 이미지 파일 이름. 예: LEECH_HOST -> elite_leech_host.png (일반 몬스터와 이름이 겹치지 않게 elite_를 붙인다) */
        public String imageFile()
        {
            return "elite_" + name().toLowerCase() + ".png";
        }

        /* 화면에서 이미지를 그릴 키 (좌표 단위). 정예는 일반 병사보다 크게 */
        public int figureHeight()
        {
            return 210;
        }
    }

    /* 거머리 숙주 */
    private static final int MAX_LEECHES = 3;
    private static final double LEECH_RECALL_HEAL = 0.15;   // 거머리를 다시 불러 모을 때 최대 체력 대비 회복 비율

    private final Kind kind;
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
            default:
                return Intent.UNKNOWN;
        }
    }

    @Override
    public String intent()
    {
        if (kind == Kind.LEECH_HOST)
        {
            return leeches > 0
                    ? "연속 공격 " + damageOf(getAttack()) + " x" + leeches
                    : "거머리 다시 모으기";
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

    /* ---- 전투 ---- */

    @Override
    protected void performAction(Battle battle)
    {
        switch (kind)
        {
            case LEECH_HOST:
                leechHost(battle);
                break;
            default:
                break;
        }
    }

    /* 거머리는 맞을 때마다 한 마리씩 떨어진다. 방어도가 다 막아 줘도 맞은 것으로 센다. */
    @Override
    protected void onHit(int amount)
    {
        if (kind == Kind.LEECH_HOST && leeches > 0)
        {
            leeches--;
        }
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
