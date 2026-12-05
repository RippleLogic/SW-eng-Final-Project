package game;

import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/* 게임 한 판의 진행. 파티와 현재 스테이지를 유지하고, 전투는 스테이지마다 새로 만든다.
   화면은 startStage()로 전투를 받고, 그 전투가 끝나면 finishStage()를 부른다.
   체력, 방어도, 마나는 다음 스테이지로 이어진다. */
public class Run
{
    public enum State
    {
        READY,        // 다음 스테이지를 시작할 수 있다
        BATTLE,       // 전투 중
        CLEARED,      // 마지막 스테이지까지 승리
        GAME_OVER     // 전멸
    }

    public static final int LAST_STAGE = 5;
    static final double REVIVE_RATE = 0.3;     // 쓰러진 파티원이 다음 스테이지에서 되찾는 체력 비율

    private final List<PartyMember> party;
    private final Random random;
    private int stage = 1;
    private State state = State.READY;
    private BattleSession session = null;

    public Run(List<PartyMember> party)
    {
        this(party, new Random());
    }

    public Run(List<PartyMember> party, Random random)
    {
        this.party = party;
        this.random = random;
    }

    /* 현재 스테이지의 전투를 만든다 */
    public BattleSession startStage(Consumer<String> logger)
    {
        if (state != State.READY)
        {
            throw new IllegalStateException("스테이지를 시작할 수 없다: " + state);
        }
        state = State.BATTLE;
        session = new BattleSession(party, StageFactory.create(stage, random), logger, random);
        return session;
    }

    /* 끝난 전투의 결과를 반영한다. 승리하면 쓰러진 파티원을 되살리고 다음 스테이지로 넘어간다. */
    public State finishStage()
    {
        if (state != State.BATTLE || session.getPhase() != BattleSession.Phase.OVER)
        {
            throw new IllegalStateException("끝난 전투가 없다: " + state);
        }
        if (!session.isVictory())
        {
            state = State.GAME_OVER;
        }
        else if (stage == LAST_STAGE)
        {
            state = State.CLEARED;
        }
        else
        {
            reviveFallen();
            stage++;
            state = State.READY;
        }
        return state;
    }

    private void reviveFallen()
    {
        for (PartyMember m : party)
        {
            if (m.isDead())
            {
                m.heal(Math.max(1, (int) (m.getMaxHealth() * REVIVE_RATE)));
            }
        }
    }

    /* 지금 진행 중이거나 다음에 시작할 스테이지 번호 */
    public int getStage()
    {
        return stage;
    }

    public State getState()
    {
        return state;
    }

    public List<PartyMember> getParty()
    {
        return party;
    }
}
