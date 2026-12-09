package game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/* 턴 진행 규칙. UI와 분리되어 있고, 일어난 일은 BattleEvent로 기록한다.
   화면은 getEvents()로 읽거나 addListener로 받는다. logger에는 같은 내용이 글자로 나간다.
   라운드마다 선공 진영을 무작위로 정하고, 3대3이면 A1-B1-B2-A2-A3-B3 순서로 행동한다.
   아군 차례에는 UI가 basicAttack, useSkill, skipTurn 중 하나를 부르고,
   적 차례에는 UI가 enemyStep을 부른다. */
public class BattleSession
{
    public enum Phase { PLAYER, ENEMY, OVER }

    private final Battle battle;
    private final List<PartyMember> allies;
    private final Consumer<String> logger;
    private final Random random;
    private final List<BattleEvent> events = new ArrayList<>();
    private final List<Consumer<BattleEvent>> listeners = new ArrayList<>();

    private Phase phase = Phase.PLAYER;
    private int round = 1;
    private List<Combatant> order = new ArrayList<>(); // 이번 라운드의 행동 순서
    private int pos = 0;                               // order에서 지금 행동할 차례
    private boolean combinedThisRound = false;   // 이번 라운드(아군 한 사이클)에 합동공격이 이미 일어났는가
    private boolean victory = false;
    private Monster lastEnemy = null;    // 방금 행동한 적 (UI 강조용)

    public BattleSession(List<PartyMember> allies, List<Monster> monsters, Consumer<String> logger)
    {
        this(allies, monsters, logger, new Random());
    }

    public BattleSession(List<PartyMember> allies, List<Monster> monsters, Consumer<String> logger, Random random)
    {
        this(allies, monsters, logger, random, 0);
    }

    /* fatigue: 이번 전투의 피로도 스택 (스택당 아군이 주는 피해 -2%) */
    public BattleSession(List<PartyMember> allies, List<Monster> monsters, Consumer<String> logger, Random random, int fatigue)
    {
        this.allies = allies;
        this.logger = logger;
        this.random = random;
        // 소환으로 적이 늘어나므로 수정 가능한 리스트로 둔다
        this.battle = new Battle(allies, new ArrayList<Combatant>(monsters));
        battle.setRandom(random);
        battle.setFatigue(fatigue);
        battle.setPassiveListener((owner, detail, target, value) ->
                emit(BattleEvent.Type.PASSIVE_TRIGGERED, owner.getName(), target, detail, value, 0, 0));
        battle.start();
        for (Monster m : monsters)
        {
            m.onBattleStart(battle);
        }
        emit(BattleEvent.Type.BATTLE_START, null, null, null, 0, 0, 0);
        startRound();
    }

    /* ---- 이벤트 ---- */

    /* 지금까지 일어난 일 전체. 읽기 전용. 화면은 마지막으로 읽은 번호부터 이어서 읽으면 된다. */
    public List<BattleEvent> getEvents()
    {
        return Collections.unmodifiableList(events);
    }

    /* 새 이벤트가 생길 때마다 받는다. 등록 전에 생긴 이벤트는 getEvents()로 읽는다. */
    public void addListener(Consumer<BattleEvent> listener)
    {
        listeners.add(listener);
    }

    /* ---- 상태 조회 ---- */

    public List<PartyMember> getAllies()
    {
        return allies;
    }

    /* 쓰러진 적과 소환된 적을 포함한 전체 몬스터. 목록 앞쪽이 전열이다. */
    public List<Monster> getMonsters()
    {
        List<Monster> list = new ArrayList<>();
        for (Combatant c : battle.getEnemies())
        {
            if (c instanceof Monster)
            {
                list.add((Monster) c);
            }
        }
        return list;
    }

    public int getFatigue()
    {
        return battle.getFatigue();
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

    /* 지금 행동할 아군. 아군 차례가 아니면 null */
    public PartyMember current()
    {
        return phase == Phase.PLAYER ? (PartyMember) order.get(pos) : null;
    }

    public Combatant frontEnemy()
    {
        return battle.frontEnemy();
    }

    public Monster getLastEnemy()
    {
        return lastEnemy;
    }

    /* ---- 아군 행동 ---- */

    /* 맨 앞의 적을 기본 공격한다 */
    public void basicAttack()
    {
        basicAttack(battle.frontEnemy());
    }

    /* 고른 적을 기본 공격한다. 살아 있는 적이 아니면 IllegalArgumentException */
    public void basicAttack(Combatant target)
    {
        PartyMember m = requireActor();
        if (target == null || target.isDead() || !battle.getEnemies().contains(target))
        {
            throw new IllegalArgumentException("고를 수 없는 대상이다: 기본 공격");
        }
        int damage = m.damageOn(target, m.getStrength());
        tracked(event(BattleEvent.Type.BASIC_ATTACK, m.getName(), target.getName(), null, damage, 0, 0), () ->
        {
            target.takeDamage(damage);
            m.onDamageDealt(target);
        });
        punishSentence(m);
        finishAction(() -> tryCombinedAttack(m, target, damage));
    }

    /* 합동공격: 아군이 기본 공격을 끝내면, 민첩 아군이 자신의 확률(getCombinedChance)로 같은 적을 함께 공격한다.
       아군 한 사이클(한 라운드)에 한 번만 일어나고, 민첩 아군 자신의 공격에는 판정하지 않는다.
       발동해도 아군의 행동 순서는 그대로 이어진다. */
    private void tryCombinedAttack(PartyMember attacker, Combatant attacked, int attackerDamage)
    {
        Combatant target = attacked.isDead() ? battle.frontEnemy() : attacked;
        if (combinedThisRound || target == null)
        {
            return;
        }
        for (PartyMember partner : allies)
        {
            double chance = partner.getCombinedChance();
            if (partner == attacker || partner.isDead() || partner.isStunned()
                    || chance <= 0 || random.nextDouble() >= chance)
            {
                continue;
            }
            combinedThisRound = true;
            int damage = partner.damageOf(partner.getStrength());
            tracked(event(BattleEvent.Type.COMBINED_ATTACK, partner.getName(), target.getName(), null, damage, 0, 0), () ->
            {
                target.takeDamage(damage);
                partner.onDamageDealt(target);
                attacker.onCombinedAttack(attackerDamage);
                partner.onCombinedAttack(damage);
            });
            return;
        }
    }

    /* target은 적이나 아군 한 명을 고르는 스킬(Skill.Target.ENEMY, ALLY)에서만 쓰고, 그 밖에는 null이다.
       고를 수 없는 대상(죽은 대상, 다른 편)이면 IllegalArgumentException. 사용하지 못하면 false. */
    public boolean useSkill(Skill skill, Combatant target)
    {
        PartyMember m = requireActor();
        if (skill.targetPlan(m) != null)
        {
            throw new IllegalArgumentException("대상을 여러 번 골라야 한다: " + skill.getName());
        }
        if (skill.needsTarget())
        {
            boolean anyone = skill.getTarget() == Skill.Target.ANY;
            List<? extends Combatant> side = skill.targetsAlly() ? battle.getAllies() : battle.getEnemies();
            boolean onSide = anyone ? battle.getAllies().contains(target) || battle.getEnemies().contains(target) : side.contains(target);
            if (target == null || target.isDead() || !onSide || (skill.getTarget() == Skill.Target.OTHER_ALLY && target == m))
            {
                throw new IllegalArgumentException("고를 수 없는 대상이다: " + skill.getName());
            }
        }
        else
        {
            target = null;
        }
        if (!skill.canUse(m))
        {
            return false;
        }
        Combatant chosen = target;
        tracked(event(BattleEvent.Type.SKILL_USED, m.getName(), chosen != null ? chosen.getName() : null,
                skill.getName(), 0, 0, 0), () -> skill.use(m, battle, chosen));
        punishSentence(m);
        finishAction(null);
        return true;
    }

    /* 대상을 여러 번 고르는 스킬(다락방 의사의 폭포수)을 쓴다. targets는 skill.targetPlan과 같은 길이와 종류여야 한다.
       고를 수 없는 대상이면 IllegalArgumentException. 사용하지 못하면 false. */
    public boolean useSkillMulti(Skill skill, List<Combatant> targets)
    {
        PartyMember m = requireActor();
        List<Skill.Target> plan = skill.targetPlan(m);
        if (plan == null || targets == null || targets.size() != plan.size())
        {
            throw new IllegalArgumentException("대상 수가 맞지 않다: " + skill.getName());
        }
        for (int i = 0; i < plan.size(); i++)
        {
            List<? extends Combatant> side = plan.get(i) == Skill.Target.ALLY ? battle.getAllies() : battle.getEnemies();
            if (targets.get(i) == null || targets.get(i).isDead() || !side.contains(targets.get(i)))
            {
                throw new IllegalArgumentException("고를 수 없는 대상이다: " + skill.getName());
            }
        }
        if (!skill.canUse(m))
        {
            return false;
        }
        List<Combatant> chosen = new ArrayList<>(targets);
        tracked(event(BattleEvent.Type.SKILL_USED, m.getName(), null, skill.getName(), 0, 0, 0),
                () -> skill.useMulti(m, battle, chosen));
        punishSentence(m);
        finishAction(null);
        return true;
    }

    /* 다락방 의사의 기본 공격: 가장 먼저 만든 물약을 한 개 던진다. 해로운 물약은 적에게, 이로운 물약은 아군에게 던진다. */
    public void throwPotion(Combatant target)
    {
        PartyMember m = requireActor();
        PotionMage.Potion potion = m instanceof PotionMage ? ((PotionMage) m).nextPotion() : null;
        if (potion == null)
        {
            throw new IllegalStateException("던질 물약이 없다");
        }
        List<? extends Combatant> side = potion.isHarmful() ? battle.getEnemies() : battle.getAllies();
        if (target == null || target.isDead() || !side.contains(target))
        {
            throw new IllegalArgumentException("고를 수 없는 대상이다: 물약 " + potion.label());
        }
        tracked(event(BattleEvent.Type.SKILL_USED, m.getName(), target.getName(), "물약 던지기(" + potion.label() + ")", 0, 0, 0),
                () -> ((PotionMage) m).throwNext(target));
        punishSentence(m);
        finishAction(null);
    }

    /* 선고를 받은 아군이 공격이나 스킬을 쓰면 그 대가를 치른다. 그 행동으로 전투를 이겼으면 넘어간다. */
    private void punishSentence(PartyMember m)
    {
        int damage = (int) m.getEffects().total(StatusEffect.Type.SENTENCE);
        if (damage > 0 && !m.isDead() && battle.frontEnemy() != null)
        {
            diffAround(() -> m.takeMagicDamage(damage));
        }
    }

    public void skipTurn()
    {
        PartyMember m = requireActor();
        emit(BattleEvent.Type.WAIT, m.getName(), null, null, 0, 0, 0);
        finishAction(null);
    }

    /* ---- 적 행동: 호출할 때마다 적 1마리가 행동한다. 다음 차례도 적이면 true ---- */

    public boolean enemyStep()
    {
        if (phase != Phase.ENEMY)
        {
            return false;
        }
        act((Monster) order.get(pos));
        pos++;
        if (checkEnd())
        {
            return false;
        }
        advance();
        return phase == Phase.ENEMY;
    }

    /* ---- 행동 순서 ---- */

    /* 행동 순서를 만든다. first 진영이 1명, 다른 진영이 2명, first가 2명... 순으로 번갈아 하고,
       한쪽이 모두 행동했으면 남은 쪽이 이어서 한다. 3대3에서 first가 A면 A1-B1-B2-A2-A3-B3 */
    static List<Combatant> actionOrder(List<? extends Combatant> first, List<? extends Combatant> second)
    {
        List<List<? extends Combatant>> sides = List.of(first, second);
        int[] next = {0, 0};
        int side = 0;
        int take = 1;
        List<Combatant> result = new ArrayList<>();
        while (next[0] < first.size() || next[1] < second.size())
        {
            List<? extends Combatant> mine = sides.get(side);
            boolean otherDone = next[1 - side] >= sides.get(1 - side).size();
            int stop = otherDone ? mine.size() : Math.min(mine.size(), next[side] + take);
            while (next[side] < stop)
            {
                result.add(mine.get(next[side]++));
            }
            side = 1 - side;
            take = 2;
        }
        return result;
    }

    /* ---- 내부 ---- */

    private PartyMember requireActor()
    {
        if (phase != Phase.PLAYER)
        {
            throw new IllegalStateException("아군 차례가 아니다");
        }
        return (PartyMember) order.get(pos);
    }

    /* 새 라운드를 시작한다. 라운드 시작 시점의 적만 이번 라운드에 행동한다 (소환된 적은 다음 라운드부터). */
    private void startRound()
    {
        boolean allyFirst = random.nextBoolean();
        List<Combatant> enemies = new ArrayList<>(battle.getEnemies());
        order = new ArrayList<>(allyFirst ? actionOrder(allies, enemies) : actionOrder(enemies, allies));
        pos = 0;
        combinedThisRound = false;
        lastEnemy = null;
        emit(BattleEvent.Type.ROUND_START, null, null, allyFirst ? "ALLY" : "ENEMY", 0, 0, 0);
        for (Monster m : getMonsters())
        {
            if (!m.isDead())
            {
                emit(BattleEvent.Type.ENEMY_INTENT, m.getName(), null, m.isStunned() ? "기절" : m.intent(), 0, 0, 0);
            }
        }
        advance();
    }

    /* pos부터 행동할 수 있는 다음 대상을 찾는다. 죽은 대상과 기절한 아군은 건너뛴다.
       모두 끝났으면 다음 라운드를 시작한다. */
    private void advance()
    {
        while (pos < order.size())
        {
            Combatant c = order.get(pos);
            if (c.isDead())
            {
                pos++;
            }
            else if (c instanceof PartyMember)
            {
                PartyMember m = (PartyMember) c;
                if (!m.isStunned())
                {
                    phase = Phase.PLAYER;
                    diffAround(m::onTurnStart);
                    return;
                }
                emit(BattleEvent.Type.TURN_SKIPPED, m.getName(), null, m.getEffects().has(StatusEffect.Type.IMPRISON) ? "IMPRISON"
                        : m.getEffects().has(StatusEffect.Type.STUN) ? "STUN" : "FEAR", 0, 0, 0);
                diffAround(() -> poison(m));
                m.endTurn();
                diffAround(() ->            // 기절해도 마나는 차고 턴 종료 패시브(압력솥 장판)는 발동한다
                {
                    m.regenMana();
                    m.onTurnEnd();
                });
                pos++;
                if (checkEnd())
                {
                    return;
                }
            }
            else
            {
                phase = Phase.ENEMY;
                return;
            }
        }
        endRound();
    }

    private void endRound()
    {
        round++;
        startRound();
    }

    /* 행동을 마친다. bonus는 행동자의 턴 종료 처리 직후에 할 일(합동공격 등), 없으면 null.
       합동공격이 주는 임시 방어도가 행동자의 턴 종료에 바로 사라지지 않도록 그 뒤에 실행한다. */
    private void finishAction(Runnable bonus)
    {
        PartyMember actor = (PartyMember) order.get(pos);
        diffAround(() -> poison(actor));
        actor.endTurn();
        diffAround(() ->
        {
            actor.regenMana();
            actor.onTurnEnd();
        });
        if (bonus != null)
        {
            bonus.run();
        }
        pos++;
        if (checkEnd())
        {
            return;
        }
        advance();
    }

    private void act(Monster m)
    {
        lastEnemy = m;
        boolean trapped = !m.isStunned() && m.getEffects().has(StatusEffect.Type.TRAP) && m.intentType().isAttack();
        BattleEvent header = m.isStunned() || trapped
                ? event(BattleEvent.Type.TURN_SKIPPED, m.getName(), null,
                        m.isStunned() ? (m.getEffects().has(StatusEffect.Type.STUN) ? "STUN" : "FEAR") : "TRAP", 0, 0, 0)
                : event(BattleEvent.Type.MONSTER_ACT, m.getName(), null, m.intent(), 0, 0, 0);
        tracked(header, () -> m.act(battle));
        diffAround(() -> poison(m));
        m.endTurn();
    }

    /* 중독: 행동을 마칠 때마다 쌓인 스택만큼의 마법 피해를 받는다. 스택과 피해는 endTurn에서 하나씩 줄어든다. */
    private void poison(Combatant c)
    {
        int damage = (int) (c.getEffects().total(StatusEffect.Type.POISON) + c.getEffects().total(StatusEffect.Type.IMPRISON) + 1e-9);
        if (damage > 0 && !c.isDead())
        {
            c.takeMagicDamage(damage);
        }
    }

    /* 시연용: 적을 모두 쓰러뜨리고 전투를 승리로 끝낸다 */
    public void demoWin()
    {
        if (phase == Phase.OVER)
        {
            return;
        }
        for (int i = 0; i < 5; i++)
        {
            for (Monster m : new java.util.ArrayList<>(getMonsters()))
            {
                if (!m.isDead())
                {
                    m.takeDamage(Integer.MAX_VALUE / 4);
                }
            }
        }
        checkEnd();
    }

    private boolean checkEnd()
    {
        boolean enemiesDead = true;
        for (Monster m : getMonsters())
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
            for (PartyMember p : allies)
            {
                if (p.getTempArmor() > 0)
                {
                    emit(BattleEvent.Type.TEMP_ARMOR_CHANGED, null, p.getName(), null, 0, p.getTempArmor(), 0);
                }
                if (!effectsText(p).equals("없음"))
                {
                    emit(BattleEvent.Type.EFFECTS_CHANGED, null, p.getName(), "없음", 0, 0, 0);
                }
                int armorBefore = p.getArmor();
                int manaBefore = p.getMana();
                p.endBattle();
                change(BattleEvent.Type.ARMOR_CHANGED, p.getName(), armorBefore, p.getArmor());
                change(BattleEvent.Type.MANA_CHANGED, p.getName(), manaBefore, p.getMana());
            }
            emit(BattleEvent.Type.BATTLE_END, null, null, victory ? "VICTORY" : "DEFEAT", 0, 0, 0);
            return true;
        }
        return false;
    }

    private BattleEvent event(BattleEvent.Type type, String actor, String target, String detail,
                              int value, int from, int to)
    {
        return new BattleEvent(type, round, actor, target, detail, value, from, to);
    }

    private void emit(BattleEvent.Type type, String actor, String target, String detail, int value, int from, int to)
    {
        emit(event(type, actor, target, detail, value, from, to));
    }

    /* 기록에 남기고, 듣는 쪽에 알리고, 같은 내용을 글자로도 내보낸다 */
    private void emit(BattleEvent e)
    {
        e.seq = events.size();
        events.add(e);
        logger.accept(e.describe());
        for (Consumer<BattleEvent> l : new ArrayList<>(listeners))
        {
            l.accept(e);
        }
    }

    /* ---- 변화 기록: 행동 전후를 비교해서 체력·방어도·마나·상태·사망·등장을 이벤트로 남긴다 ---- */

    private Map<Combatant, Object[]> snapshot()
    {
        Map<Combatant, Object[]> map = new LinkedHashMap<>();
        for (PartyMember p : allies)
        {
            map.put(p, new Object[] { p.getHealthPoint(), p.getArmor(), p.getMana(), effectsText(p), p.isDead(), p.getTempArmor() });
        }
        for (Monster m : getMonsters())
        {
            map.put(m, new Object[] { m.getHealth(), m.getArmor(), null, effectsText(m), m.isDead(), null });
        }
        return map;
    }

    /* header 이벤트를 먼저 남기고, action이 일으킨 패시브 발동과 변화를 이어서 남긴다 */
    private void tracked(BattleEvent header, Runnable action)
    {
        Map<Combatant, Object[]> before = snapshot();
        emit(header);          // 행동 이벤트가 먼저, 행동 중 발동한 패시브와 변화가 그 뒤에 이어진다
        diffAround(before, action);
    }

    /* 헤더 없이 action이 일으킨 변화만 기록한다 (턴 종료 패시브 등) */
    private void diffAround(Runnable action)
    {
        diffAround(snapshot(), action);
    }

    private void diffAround(Map<Combatant, Object[]> before, Runnable action)
    {
        action.run();
        Map<Combatant, Object[]> after = snapshot();
        for (Combatant c : after.keySet())
        {
            Object[] b = before.get(c);
            Object[] a = after.get(c);
            String name = c.getName();
            if (b == null)
            {
                emit(BattleEvent.Type.UNIT_APPEARED, null, name, null, 0, 0, 0);
                continue;
            }
            change(BattleEvent.Type.HEALTH_CHANGED, name, b[0], a[0]);
            change(BattleEvent.Type.ARMOR_CHANGED, name, b[1], a[1]);
            change(BattleEvent.Type.MANA_CHANGED, name, b[2], a[2]);
            change(BattleEvent.Type.TEMP_ARMOR_CHANGED, name, b[5], a[5]);
            if (!b[3].equals(a[3]))
            {
                emit(BattleEvent.Type.EFFECTS_CHANGED, null, name, (String) a[3], 0, 0, 0);
            }
            if (!(Boolean) b[4] && (Boolean) a[4])
            {
                emit(BattleEvent.Type.UNIT_DIED, null, name, null, 0, 0, 0);
                if (c instanceof Monster)
                {
                    for (PartyMember p : allies)
                    {
                        if (!p.isDead())
                        {
                            p.onEnemyDied((Monster) c);     // 수확 같은 패시브
                        }
                    }
                }
            }
        }
    }

    private void change(BattleEvent.Type type, String name, Object from, Object to)
    {
        if (from != null && !from.equals(to))
        {
            emit(type, null, name, null, 0, (Integer) from, (Integer) to);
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
