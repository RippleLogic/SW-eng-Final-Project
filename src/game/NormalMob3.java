package game;

/* 일반 몬스터 3: 중장갑 강타형. 한 턴 힘을 모은 뒤 다음 턴에 2배 피해로 전열을 친다. */
public class NormalMob3 extends Monster
{
    private boolean charging = false;

    public NormalMob3()
    {
        super("일반몹3", Grade.NORMAL, 40, 15, 8);
    }

    @Override
    public Intent intentType()
    {
        return charging ? Intent.HEAVY_ATTACK : Intent.CHARGE;
    }

    @Override
    protected void performAction(Battle battle)
    {
        if (!charging)
        {
            charging = true;
            return;
        }
        charging = false;
        strike(frontAlly(battle), heavyMultiplier());
    }
}
