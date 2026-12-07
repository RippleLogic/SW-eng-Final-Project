package game;

import java.util.List;
import java.util.Random;

/* 스킬이 아군과 적에 접근하기 위한 최소한의 전투 정보.
   리스트의 앞쪽이 전열이다. (턴 진행은 포함하지 않음) */
public class Battle
{
    private final List<PartyMember> allies;
    private final List<Combatant> enemies;
    private PassiveListener passiveListener = null;
    private Random random = new Random();
    private int fatigue = 0;

    /* 피로도 1스택마다 아군이 주는 피해가 줄어드는 비율 */
    public static final double FATIGUE_REDUCTION = 0.02;

    /* 패시브가 발동했음을 전투 기록(BattleSession)에 알리는 창구 */
    public interface PassiveListener
    {
        void triggered(PartyMember owner, String detail, String target, int value);
    }

    public Battle(List<PartyMember> allies, List<Combatant> enemies)
    {
        this.allies = allies;
        this.enemies = enemies;
    }

    /* 전투 시작: 아군에게 전투를 알리고 전투 시작 패시브를 발동한다 */
    public void start()
    {
        for (PartyMember m : allies)
        {
            m.joinBattle(this);
        }
        for (PartyMember m : allies)
        {
            m.onBattleStart(this);
        }
    }

    /* 스킬과 패시브가 쓰는 난수. 전투 진행(BattleSession)이 자기 난수로 바꿔 넣는다. */
    public Random getRandom()
    {
        return random;
    }

    public void setRandom(Random random)
    {
        this.random = random;
    }

    /* 피로도: 지나온 스테이지 수만큼 쌓이는 스택. 전투가 시작될 때 정해진다. */
    public int getFatigue()
    {
        return fatigue;
    }

    public void setFatigue(int fatigue)
    {
        this.fatigue = Math.max(0, fatigue);
    }

    /* 아군이 주는 피해에 곱하는 값. 피로도 1스택에 2%씩 줄고 0 밑으로는 내려가지 않는다. */
    public double fatigueMultiplier()
    {
        long percent = Math.max(0, 100 - Math.round(FATIGUE_REDUCTION * 100) * fatigue);
        return percent / 100.0;
    }

    public void setPassiveListener(PassiveListener listener)
    {
        this.passiveListener = listener;
    }

    /* 패시브 발동을 알린다. 듣는 쪽이 없으면(단위 확인 등) 아무 일도 하지 않는다.
       owner = 패시브를 가진 파티원, target = 영향을 받은 쪽 이름(없으면 null), value = 관련 수치(없으면 0) */
    public void passiveTriggered(PartyMember owner, String detail, String target, int value)
    {
        if (passiveListener != null)
        {
            passiveListener.triggered(owner, detail, target, value);
        }
    }

    public List<PartyMember> getAllies()
    {
        return allies;
    }

    public List<Combatant> getEnemies()
    {
        return enemies;
    }

    /* 전투 중 적을 뒤쪽에 추가한다 (소환). 전투 코드는 적 목록을 순회하는 동안
       목록이 늘어날 수 있으니 인덱스로 돌거나 복사본을 써야 한다. enemies는 수정 가능한 리스트여야 한다. */
    public void addEnemy(Combatant enemy)
    {
        enemies.add(enemy);
    }

    /* 가장 앞에 있는 살아 있는 적. 없으면 null */
    public Combatant frontEnemy()
    {
        for (Combatant e : enemies)
        {
            if (!e.isDead())
            {
                return e;
            }
        }
        return null;
    }

    /* current 바로 뒤의 살아 있는 적. 없으면 null */
    public Combatant enemyAfter(Combatant current)
    {
        boolean found = false;
        for (Combatant e : enemies)
        {
            if (found && !e.isDead())
            {
                return e;
            }
            if (e == current)
            {
                found = true;
            }
        }
        return null;
    }
}
