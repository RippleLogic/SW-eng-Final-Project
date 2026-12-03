package game;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/* 턴 진행 규칙. UI와 분리되어 있어 로그는 logger로만 내보낸다.
   라운드: 아군이 순서대로 한 번씩 행동 -> 적이 순서대로 행동 -> 다음 라운드 */
public class BattleSession
{
    public enum Phase { PLAYER, ENEMY, OVER }

    private static final int COMBINED_COOLDOWN = 3;

    private final Battle battle;
    private final List<PartyMember> allies;
    private final List<Monster> monsters;
    private final Consumer<String> logger;
    private final Random random = new Random();

    private Phase phase = Phase.PLAYER;
    private int round = 1;
    private int actor = 0;
    private int enemyIndex = 0;
    private boolean roundFresh = true;   // 이번 라운드에 아직 아무도 행동하지 않았는가
    private int combinedCooldown = 0;
    private boolean victory = false;
    private Monster lastEnemy = null;    // 방금 행동한 적 (UI 강조용)

    public BattleSession(List<PartyMember> allies, List<Monster> monsters, Consumer<String> logger)
    {
        this.allies = allies;
        this.monsters = monsters;
        this.logger = logger;
        this.battle = new Battle(allies, new ArrayList<Combatant>(monsters));
        battle.start();
        log("전투 시작!");
        log("--- 라운드 1 ---");
        advanceActor(0);
    }

    /* ---- 상태 조회 ---- */

    public List<PartyMember> getAllies()
    {
        return allies;
    }

    public List<Monster> getMonsters()
    {
        return monsters;
    }

    public Phase getPhase()
    {
        return phase;
    }

    public int getRound()
    {
        return round;
    }

    public boolean isVictory()
    {
        return victory;
    }

    public int getCombinedCooldown()
    {
        return combinedCooldown;
    }

    /* 지금 행동할 아군. 아군 차례가 아니면 null */
    public PartyMember current()
    {
        return phase == Phase.PLAYER ? allies.get(actor) : null;
    }

    public Combatant frontEnemy()
    {
        return battle.frontEnemy();
    }

    public Monster getLastEnemy()
    {
        return lastEnemy;
    }

    public boolean canCombine()
    {
        return phase == Phase.PLAYER && roundFresh && combinedCooldown == 0;
    }

    /* ---- 아군 행동 ---- */

    public void basicAttack()
    {
        PartyMember m = requireActor();
        Combatant target = battle.frontEnemy();
        int damage = m.damageOf(m.getStrength());
        tracked(m.getName() + "의 공격 (" + damage + ")", () -> target.takeDamage(damage));
        finishAction();
    }

    /* allyTarget은 아군을 고르는 스킬에서만 쓴다. 사용하지 못하면 false */
    public boolean useSkill(Skill skill, PartyMember allyTarget)
    {
        PartyMember m = requireActor();
        if (!skill.canUse(m))
        {
            return false;
        }
        String header = m.getName() + "이(가) [" + skill.getName() + "] 사용"
                + (allyTarget != null ? " -> " + allyTarget.getName() : "");
        tracked(header, () -> skill.use(m, battle, allyTarget));
        finishAction();
        return true;
    }

    public void skipTurn()
    {
        PartyMember m = requireActor();
        log(m.getName() + "은(는) 턴을 넘겼다.");
        finishAction();
    }

    /* 합동공격: 라운드 시작 시에만 가능. 행동 가능한 아군 전원이 선두 적을 공격하고 이번 라운드를 마친다. */
    public void combinedAttack()
    {
        requireActor();
        if (!canCombine())
        {
            return;
        }
        Map<PartyMember, Integer> dealt = new LinkedHashMap<>();
        tracked("합동공격!", () ->
        {
            for (PartyMember m : allies)
            {
                Combatant target = battle.frontEnemy();
                if (m.isDead() || m.isStunned() || target == null)
                {
                    continue;
                }
                int damage = m.damageOf(m.getStrength());
                target.takeDamage(damage);
                dealt.put(m, damage);
            }
            for (Map.Entry<PartyMember, Integer> e : dealt.entrySet())
            {
                e.getKey().onCombinedAttack(e.getValue());
            }
        });
        combinedCooldown = COMBINED_COOLDOWN;
        roundFresh = false;
        for (int i = actor; i < allies.size(); i++)
        {
            allies.get(i).endTurn();
        }
        if (checkEnd())
        {
            return;
        }
        startEnemyPhase();
    }

    /* ---- 적 행동: 호출할 때마다 적 1마리가 행동한다. 적 차례가 더 남아 있으면 true ---- */

    public boolean enemyStep()
    {
        if (phase != Phase.ENEMY)
        {
            return false;
        }
        skipDeadEnemies();
        if (enemyIndex < monsters.size())
        {
            act(monsters.get(enemyIndex++));
            if (checkEnd())
            {
                return false;
            }
        }
        skipDeadEnemies();
        if (enemyIndex >= monsters.size())
        {
            endRound();
            return false;
        }
        return true;
    }

    /* ---- 내부 ---- */

    private PartyMember requireActor()
    {
        if (phase != Phase.PLAYER)
        {
            throw new IllegalStateException("아군 차례가 아니다");
        }
        return allies.get(actor);
    }

    private void finishAction()
    {
        roundFresh = false;
        allies.get(actor).endTurn();
        if (checkEnd())
        {
            return;
        }
        advanceActor(actor + 1);
    }

    /* from부터 행동 가능한 아군을 찾는다. 기절한 아군은 건너뛰고, 없으면 적 차례로 */
    private void advanceActor(int from)
    {
        actor = from;
        while (actor < allies.size())
        {
            PartyMember m = allies.get(actor);
            if (!m.isDead())
            {
                if (!m.isStunned())
                {
                    return;
                }
                log(m.getName() + "은(는) 기절해서 행동할 수 없다.");
                m.endTurn();
            }
            actor++;
        }
        startEnemyPhase();
    }

    private void startEnemyPhase()
    {
        phase = Phase.ENEMY;
        enemyIndex = 0;
        log("--- 적의 차례 ---");
    }

    private void skipDeadEnemies()
    {
        while (enemyIndex < monsters.size() && monsters.get(enemyIndex).isDead())
        {
            enemyIndex++;
        }
    }

    private void act(Monster m)
    {
        lastEnemy = m;
        if (m.isStunned())
        {
            log(m.getName() + "은(는) 기절해서 행동하지 못한다.");
            m.endTurn();
            return;
        }
        if (m.getEffects().consume(StatusEffect.Type.ATTACK_NULLIFY))
        {
            log(m.getName() + "의 공격은 무효가 되었다.");
            m.endTurn();
            return;
        }
        List<PartyMember> alive = new ArrayList<>();
        for (PartyMember p : allies)
        {
            if (!p.isDead())
            {
                alive.add(p);
            }
        }
        PartyMember target = alive.get(random.nextInt(alive.size()));
        int damage = (int) (m.getAttack() * Math.max(0, 1 - m.getEffects().total(StatusEffect.Type.ATTACK_DOWN)));
        tracked(m.getName() + "의 공격 -> " + target.getName() + " (" + damage + ")",
                () -> target.takeDamage(damage));
        m.endTurn();
    }

    private void endRound()
    {
        round++;
        if (combinedCooldown > 0)
        {
            combinedCooldown--;
        }
        roundFresh = true;
        lastEnemy = null;
        phase = Phase.PLAYER;
        log("--- 라운드 " + round + " ---");
        advanceActor(0);
    }

    private boolean checkEnd()
    {
        boolean enemiesDead = true;
        for (Monster m : monsters)
        {
            enemiesDead &= m.isDead();
        }
        boolean alliesDead = true;
        for (PartyMember p : allies)
        {
            alliesDead &= p.isDead();
        }
        if (enemiesDead || alliesDead)
        {
            phase = Phase.OVER;
            victory = enemiesDead;
            log(victory ? "*** 승리! ***" : "*** 패배... ***");
            return true;
        }
        return false;
    }

    private void log(String message)
    {
        logger.accept(message);
    }

    /* ---- 변화 기록: 행동 전후를 비교해서 체력·방어도·마나·상태 변화를 로그로 남긴다 ---- */

    private Map<Combatant, Object[]> snapshot()
    {
        Map<Combatant, Object[]> map = new LinkedHashMap<>();
        for (PartyMember p : allies)
        {
            map.put(p, new Object[] { p.getHealthPoint(), p.getArmor(), p.getMana(), effectsText(p) });
        }
        for (Monster m : monsters)
        {
            map.put(m, new Object[] { m.getHealth(), m.getArmor(), null, effectsText(m) });
        }
        return map;
    }

    private void tracked(String header, Runnable action)
    {
        Map<Combatant, Object[]> before = snapshot();
        action.run();
        Map<Combatant, Object[]> after = snapshot();
        log(header);
        for (Combatant c : before.keySet())
        {
            Object[] b = before.get(c);
            Object[] a = after.get(c);
            List<String> changes = new ArrayList<>();
            diff(changes, "체력", b[0], a[0]);
            diff(changes, "방어도", b[1], a[1]);
            diff(changes, "마나", b[2], a[2]);
            if (!b[3].equals(a[3]))
            {
                changes.add("상태 " + a[3]);
            }
            if (!changes.isEmpty())
            {
                log("    " + c.getName() + ": " + String.join(", ", changes));
            }
        }
    }

    private static void diff(List<String> out, String label, Object from, Object to)
    {
        if (from != null && !from.equals(to))
        {
            out.add(label + " " + from + "->" + to);
        }
    }

    public static String effectsText(Combatant c)
    {
        List<String> labels = new ArrayList<>();
        for (StatusEffect e : c.getEffects().getAll())
        {
            labels.add(e.label());
        }
        return labels.isEmpty() ? "없음" : String.join(", ", labels);
    }
}
