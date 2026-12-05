package game;

/* 중간 보스 1 (5스테이지). 아직 기믹이 없는 뼈대다. 지금은 매 턴 전열을 공격하기만 한다.
   기믹을 정하면 performAction과 intentType을 바꾸고, 전투 시작 패시브가 필요하면 onBattleStart를 오버라이딩한다.
   체력, 방어도, 공격력은 임시값이다. */
public class MidBoss1 extends Monster
{
    public MidBoss1()
    {
        super("중간보스1", Grade.MID_BOSS, 200, 20, 15);
    }

    @Override
    public Intent intentType()
    {
        return Intent.ATTACK;
    }

    @Override
    protected void performAction(Battle battle)
    {
        strike(frontAlly(battle), 1.0);
    }
}
