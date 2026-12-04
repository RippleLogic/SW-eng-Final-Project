package game;

/* 일반 몬스터 2: 암살형. 체력이 가장 낮은 파티원을 노리지만 약하고 얇다. */
public class NormalMob2 extends Monster
{
    public NormalMob2()
    {
        super("일반몹2", Grade.NORMAL, 20, 0, 7);
    }

    @Override
    public String intent()
    {
        return "약한 아군 공격 " + damageOf(getAttack());
    }

    @Override
    protected void performAction(Battle battle)
    {
        strike(weakestAlly(battle), 1.0);
    }
}
