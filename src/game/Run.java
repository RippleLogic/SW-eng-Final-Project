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
        EVENT,        // 이벤트 스테이지 중 (전투 없음, 상점 또는 여관)
        CLEARED,      // 마지막 보스까지 승리
        GAME_OVER     // 전멸
    }

    static final int INN_HEAL_PERCENT = 25;       // 여관이 회복하는 체력 비율 (최대 체력의 25%)
    static final double REVIVE_RATE = 0.3;     // 쓰러진 파티원이 다음 스테이지에서 되찾는 체력 비율

    private final List<PartyMember> party;
    private final Random random;
    private final StageMap map;
    private final List<StageMap.Node> path = new ArrayList<>();      // 지나온 스테이지 (이벤트 포함)
    private StageMap.Node current = null;      // 지금 싸우고 있거나 마지막으로 깬 스테이지. 시작 전에는 null
    private State state = State.MAP;
    private BattleSession session = null;
    private int gold = 0;
    private final List<Equipment> inventory = new ArrayList<>();
    private List<Equipment> pendingLoot = List.of();   // 정예 보상 후보: 아직 하나를 고르지 않았다
    private Loot lastLoot = null;           // 가장 최근에 이긴 전투의 보상
    private boolean eventUsed = false;      // 지금 이벤트 칸에서 상점이나 여관을 이미 골랐는가
    private int fatigue = 0;                // 피로도 스택. 스테이지(전투와 이벤트 칸 모두 한 층)를 지날 때마다 1 늘고, 여관에서 쉬면 0이 된다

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

    /* ---- 시연용 관리자 모드 (발표 때 보여 줄 장면만 빠르게 보기 위한 것) ---- */

    private boolean demo = false;

    public boolean isDemo()
    {
        return demo;
    }

    public void setDemo(boolean demo)
    {
        this.demo = demo;
    }

    /* 지도에서 level층을 바로 고를 수 있게 건너뛴다 (1 ~ LAST_LEVEL). 지도를 고를 차례에만 된다. */
    public boolean demoJumpTo(int level)
    {
        if (!demo || state != State.MAP || level < 1 || level > StageMap.LAST_LEVEL)
        {
            return false;
        }
        if (level == 1)
        {
            current = null;
            path.clear();
            return true;
        }
        for (StageMap.Node n : map.getLevels().get(level - 2))
        {
            if (!n.getNext().isEmpty())
            {
                current = n;
                path.add(n);
                return true;
            }
        }
        return false;
    }

    /* 파티를 모두 되살리고 체력과 마나를 가득 채운다 */
    public void demoRestore()
    {
        for (PartyMember m : party)
        {
            m.heal(m.getMaxHealth());
            m.endBattle();
            m.setMana(m.getMaxMana());
        }
    }

    /* 골드와 장비를 넉넉히 준다 */
    public void demoLoot()
    {
        gold += 500;
        for (int i = 0; i < 3; i++)
        {
            inventory.add(Equipment.random(random, Equipment.Grade.A, partyFamilies()));
        }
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

    /* 고른 스테이지의 전투를 만든다. 이벤트 스테이지는 enterEvent()로 들어간다. */
    public BattleSession startStage(StageMap.Node node, Consumer<String> logger)
    {
        if (!choices().contains(node) || node.getKind() == StageMap.Kind.EVENT)
        {
            throw new IllegalStateException("전투를 시작할 수 없는 스테이지다: " + state);
        }
        settleLoot();
        current = node;
        path.add(node);
        state = State.BATTLE;
        session = new BattleSession(party, StageFactory.create(node, random), logger, random, fatigue);   // 전투가 시작될 때의 피로도
        return session;
    }

    /* 고른 이벤트 스테이지로 들어간다. 안에서 stayAtInn()이나 openShop() 중 하나를 고르고, 끝나면 finishEvent()로 지도에 돌아간다. */
    public void enterEvent(StageMap.Node node)
    {
        if (!choices().contains(node) || node.getKind() != StageMap.Kind.EVENT)
        {
            throw new IllegalStateException("이벤트 스테이지를 시작할 수 없다: " + state);
        }
        settleLoot();
        current = node;
        path.add(node);
        state = State.EVENT;
        eventUsed = false;
        fatigue++;                // 이벤트 칸도 한 층이라 피로도가 쌓인다 (여관에서 쉬면 모두 사라진다)
    }

    /* 여관: 쓰러지지 않은 파티원 모두의 체력을 최대 체력의 25%만큼 회복하고 피로도 스택을 모두 없앤다.
       이벤트에서는 상점과 여관 중 하나만 고를 수 있다. 없앤 피로도 스택 수를 돌려준다. */
    public int stayAtInn()
    {
        useEvent();
        for (PartyMember m : party)
        {
            if (!m.isDead())
            {
                m.heal(m.getMaxHealth() * INN_HEAL_PERCENT / 100);
            }
        }
        int cleared = fatigue;
        fatigue = 0;
        return cleared;
    }

    /* 상점: 이번 이벤트의 상점을 연다 */
    public Shop openShop()
    {
        useEvent();
        return new Shop(this, random);
    }

    private void useEvent()
    {
        if (state != State.EVENT)
        {
            throw new IllegalStateException("이벤트 중이 아니다: " + state);
        }
        if (eventUsed)
        {
            throw new IllegalStateException("이미 상점이나 여관을 골랐다");
        }
        eventUsed = true;
    }

    public void finishEvent()
    {
        if (state != State.EVENT || !eventUsed)
        {
            throw new IllegalStateException("끝낼 수 없는 이벤트다: " + state);
        }
        state = State.MAP;
    }

    /* ---- 골드와 장비 ---- */

    public int getGold()
    {
        return gold;
    }

    void addGold(int amount)
    {
        gold += amount;
    }

    /* 골드를 쓴다. 모자라면 쓰지 않고 false */
    boolean spendGold(int amount)
    {
        if (amount > gold)
        {
            return false;
        }
        gold -= amount;
        return true;
    }

    void addEquipment(Equipment equipment)
    {
        inventory.add(equipment);
    }

    /* 지금 파티의 주 스탯 계열들 (장비 드랍과 상점이 이 계열의 무기와 방어구를 우선한다) */
    List<Equipment.Family> partyFamilies()
    {
        List<Equipment.Family> families = new ArrayList<>();
        for (PartyMember m : party)
        {
            if (m.getFamily() != null && !families.contains(m.getFamily()))
            {
                families.add(m.getFamily());
            }
        }
        return families;
    }

    /* 가방의 장비를 파티원에게 낀다. 원래 끼고 있던 장비는 가방으로 돌아간다. 전투 중에는 못 한다. */
    public void equip(PartyMember member, Equipment item)
    {
        requireOutsideBattle();
        if (!inventory.contains(item))
        {
            throw new IllegalArgumentException("가방에 없는 장비다: " + item.getName());
        }
        Equipment old = member.equip(item);
        inventory.remove(item);
        if (old != null)
        {
            inventory.add(old);
        }
    }

    /* 파티원이 낀 장비를 벗어서 가방에 넣는다. 전투 중에는 못 한다. */
    public void unequip(PartyMember member, Equipment.Slot slot)
    {
        requireOutsideBattle();
        Equipment old = member.unequip(slot);
        if (old != null)
        {
            inventory.add(old);
        }
    }

    private void requireOutsideBattle()
    {
        if (state == State.BATTLE)
        {
            throw new IllegalStateException("전투 중에는 장비를 바꿀 수 없다");
        }
    }

    /* 가지고 있는 장비 (읽기 전용) */
    public List<Equipment> getInventory()
    {
        return Collections.unmodifiableList(inventory);
    }

    /* 정예 전투를 이긴 뒤 고를 수 있는 장비 후보 (고르기 전까지만 있고, 없으면 빈 목록) */
    public List<Equipment> getPendingLoot()
    {
        return pendingLoot;
    }

    /* 정예 보상 후보 중 하나를 가방에 넣는다. 나머지는 사라진다. */
    public void pickLoot(Equipment item)
    {
        if (!pendingLoot.contains(item))
        {
            throw new IllegalArgumentException("고를 수 있는 보상이 아니다: " + item.getName());
        }
        inventory.add(item);
        pendingLoot = List.of();
    }

    /* 고르지 않고 다음 스테이지로 가면 첫 번째 후보를 받는다 (장비를 잃지 않게) */
    private void settleLoot()
    {
        if (!pendingLoot.isEmpty())
        {
            pickLoot(pendingLoot.get(0));
        }
    }

    /* 가장 최근에 이긴 전투의 보상. 아직 이긴 전투가 없거나 마지막 전투를 졌으면 null */
    public Loot getLastLoot()
    {
        return lastLoot;
    }

    /* 끝난 전투의 결과를 반영한다. 승리하면 쓰러진 파티원을 되살리고 지도로 돌아간다. */
    public State finishStage()
    {
        if (state != State.BATTLE || session.getPhase() != BattleSession.Phase.OVER)
        {
            throw new IllegalStateException("끝난 전투가 없다: " + state);
        }
        lastLoot = null;
        if (!session.isVictory())
        {
            state = State.GAME_OVER;
            return state;
        }
        fatigue++;                                            // 전투를 하나 깼으니 다음 스테이지부터 피로도 +1
        if (current.getLevel() == StageMap.LAST_LEVEL)
        {
            state = State.CLEARED;                            // 마지막 보스를 이기면 게임이 끝나므로 보상은 없다
        }
        else
        {
            lastLoot = Loot.roll(current.getKind(), random, partyFamilies());      // 이긴 전투마다 골드와 장비
            gold += lastLoot.gold;
            if (lastLoot.equipment != null)
            {
                inventory.add(lastLoot.equipment);
            }
            pendingLoot = lastLoot.choices;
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

    /* 피로도 스택. 스테이지(전투와 이벤트 칸 모두 한 층)를 지날 때마다 1 늘고, 스택당 아군이 주는 피해가 2% 줄어든다.
       여관에서 쉬면 모두 사라진다. 전투 중에는 그 전투가 시작될 때의 값이고, 지도에서는 다음 전투에 적용될 값이다.
       어느 길로 가든 보스까지 지나는 칸은 같은 수라서, 여관을 한 번도 쓰지 않으면 15층 보스전은 1~14층을 지난 14스택(피해 -28%)이다. */
    public int getFatigue()
    {
        return fatigue;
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
