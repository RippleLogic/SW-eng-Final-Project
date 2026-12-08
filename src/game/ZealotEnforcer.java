package game;

/* 10층 보스의 전열: 맹목의 처형자. 전열 공격 두 번 뒤에 강타한다.
   이단 심문관이 먼저 쓰러지면 각성해서 피해가 50% 늘어난다. 수치는 임시값이다. */
public class ZealotEnforcer extends Monster implements BossArt
{
    private Inquisitor partner = null;
    private int step = 0;

    public ZealotEnforcer()
    {
        super("맹목의 처형자", Grade.MID_BOSS, 380, 30, 24);
    }

    @Override
    public String imageFile()
    {
        return "boss_zealot.png";
    }

    @Override
    public int figureHeight()
    {
        return 265;
    }

    @Override
    public void onBattleStart(Battle battle)
    {
        for (Combatant c : battle.getEnemies())
        {
            if (c instanceof Inquisitor)
            {
                partner = (Inquisitor) c;
            }
        }
    }

    private boolean awakened()
    {
        return partner != null && partner.isDead();
    }

    @Override
    public Intent intentType()
    {
        return step == 2 ? Intent.HEAVY_ATTACK : Intent.ATTACK;
    }

    @Override
    public String intentNote()
    {
        return awakened() ? "각성" : null;
    }

    @Override
    public int damageOf(int base)
    {
        int damage = super.damageOf(base);
        return awakened() ? damage * 3 / 2 : damage;
    }

    @Override
    protected void performAction(Battle battle)
    {
        strike(frontAlly(battle), step == 2 ? heavyMultiplier() : 1.0);
        step = (step + 1) % 3;
    }
}
