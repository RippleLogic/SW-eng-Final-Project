package game;

/* 일반 몬스터 1: 균형형. 매 턴 전열을 공격한다. */
public class NormalMob1 extends Monster
{
    public NormalMob1()
    {
        super("일반몹1", Grade.NORMAL, 30, 0, 10);
    }

    @Override
    public String intent()
    {
        return "공격 " + damageOf(getAttack());
    }

    @Override
    protected void performAction(Battle battle)
    {
        strike(frontAlly(battle), 1.0);
    }
}
