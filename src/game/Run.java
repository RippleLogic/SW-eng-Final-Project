package game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/* 게임 한 판의 진행. 파티와 지도를 유지하고, 전투는 스테이지마다 새로 만든다.
   흐름: 지도에서 스테이지 고르기(choices) -> startStage(고른 스테이지)로 전투 -> 끝나면 finishStage() -> 다시 지도.
   체력, 방어도, 마나는 다음 스테이지로 이어진다. */
public class Run
{
    public enum State
    {
        MAP,          // 지도에서 다음 스테이지를 고를 차례
        BATTLE,       // 전투 중
        REST,         // 정비 스테이지 중 (전투 없음)
        CLEARED,      // 마지막 보스까지 승리
        GAME_OVER     // 전멸
    }

    static final double REVIVE_RATE = 0.3;     // 쓰러진 파티원이 다음 스테이지에서 되찾는 체력 비율

    private final List<PartyMember> party;
    private final Random random;
    private final StageMap map;
    private final List<StageMap.Node> path = new ArrayList<>();      // 지나온 스테이지 (정비 포함)
    private StageMap.Node current = null;      // 지금 싸우고 있거나 마지막으로 깬 스테이지. 시작 전에는 null
    private State state = State.MAP;
    private BattleSession session = null;

    public Run(List<PartyMember> party)
    {
        this(party, new Random());
    }

    public Run(List<PartyMember> party, Random random)
    {
        this.party = party;
        this.random = random;
        this.map = StageMap.generate(random);
    }

    /* 지도에서 지금 고를 수 있는 스테이지. 지도를 고를 차례가 아니면 비어 있다. */
    public List<StageMap.Node> choices()
    {
        if (state != State.MAP)
        {
            return List.of();
        }
        return current == null ? map.getFirstChoices() : current.getNext();
    }

    /* 고른 스테이지의 전투를 만든다. 정비 스테이지는 enterRest()로 들어간다. */
    public BattleSession startStage(StageMap.Node node, Consumer<String> logger)
    {
        if (!choices().contains(node) || node.getKind() == StageMap.Kind.REST)
        {
            throw new IllegalStateException("전투를 시작할 수 없는 스테이지다: " + state);
        }
        int fatigue = getFatigue();      // 지나온 스테이지 수. 이 전투에서만 쓴다
        current = node;
        path.add(node);
        state = State.BATTLE;
        session = new BattleSession(party, StageFactory.create(node, random), logger, random, fatigue);
        return session;
    }

    /* 고른 정비 스테이지로 들어간다. 정비 내용은 아직 없고, 끝나면 finishRest()로 지도에 돌아간다. */
    public void enterRest(StageMap.Node node)
    {
        if (!choices().contains(node) || node.getKind() != StageMap.Kind.REST)
        {
            throw new IllegalStateException("정비 스테이지를 시작할 수 없다: " + state);
        }
        current = node;
        path.add(node);
        state = State.REST;
    }

    public void finishRest()
    {
        if (state != State.REST)
        {
            throw new IllegalStateException("정비 중이 아니다: " + state);
        }
        state = State.MAP;
    }

    /* 끝난 전투의 결과를 반영한다. 승리하면 쓰러진 파티원을 되살리고 지도로 돌아간다. */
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
        else if (current.getLevel() == StageMap.LAST_LEVEL)
        {
            state = State.CLEARED;
        }
        else
        {
            reviveFallen();
            state = State.MAP;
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

    /* 피로도: 지나온 스테이지 하나(정비 포함)마다 1스택. 아군이 주는 피해가 스택당 2% 줄어든다.
       전투 중에는 그 전투의 피로도, 지도를 고를 차례에는 다음 전투의 피로도다.
       15층 보스전은 1~14층과 14.5층 정비를 지나 15스택(피해 -30%)이다. */
    public int getFatigue()
    {
        return state == State.BATTLE ? path.size() - 1 : path.size();
    }

    /* 지금 진행 중인 층 이름, 지도를 고를 차례면 다음에 고를 층 이름 (예: "3", "14.5") */
    public String getStageLabel()
    {
        if (state == State.MAP)
        {
            return choices().get(0).getLabel();
        }
        return current.getLabel();
    }

    /* 지금 싸우고 있거나 마지막으로 깬 스테이지. 시작 전에는 null */
    public StageMap.Node getCurrent()
    {
        return current;
    }

    /* 지금까지 지나온 스테이지. 지도에 길을 표시할 때 쓴다. */
    public List<StageMap.Node> getPath()
    {
        return Collections.unmodifiableList(path);
    }

    public StageMap getMap()
    {
        return map;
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
