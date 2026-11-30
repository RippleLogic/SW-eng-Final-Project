package game;

import java.util.List;

/* 스킬이 아군과 적에 접근하기 위한 최소한의 전투 정보.
   리스트의 앞쪽이 전열이다. (턴 진행은 포함하지 않음) */
public class Battle
{
    private final List<PartyMember> allies;
    private final List<Combatant> enemies;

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

    public List<PartyMember> getAllies()
    {
        return allies;
    }

    public List<Combatant> getEnemies()
    {
        return enemies;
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
