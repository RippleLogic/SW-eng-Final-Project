package game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/* 전투 진행 규칙 확인 (화면 없이). 실행: java game.BattleSessionTest (실패가 있으면 종료 코드 1) */
public class BattleSessionTest
{
    static int failures = 0;

    static void check(String name, boolean ok)
    {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok)
        {
            failures++;
        }
    }

    static List<PartyMember> party()
    {
        return new ArrayList<>(List.of(new Paladin("팔라딘"), new Priest("사제"), new LightKnight("기사")));
    }

    /* 선공 진영(true면 아군 선공)과 합동공격 판정값(roll이 확률보다 작으면 발동)을 정해 주는 난수 */
    static Random rolled(boolean allyFirst, double roll)
    {
        return new Random()
        {
            @Override
            public boolean nextBoolean()
            {
                return allyFirst;
            }

            @Override
            public double nextDouble()
            {
                return roll;
            }
        };
    }

    /* 합동공격이 일어나지 않는 난수 */
    static Random fixed(boolean allyFirst)
    {
        return rolled(allyFirst, 0.99);
    }

    static BattleSession sessionRoll(List<PartyMember> p, List<Monster> m, double roll)
    {
        return new BattleSession(p, m, msg -> { }, rolled(true, roll));
    }

    static boolean near2(double a, double b)
    {
        return Math.abs(a - b) < 1e-9;
    }

    static long combinedCount(BattleSession s)
    {
        return s.getEvents().stream().filter(x -> x.getType() == BattleEvent.Type.COMBINED_ATTACK).count();
    }

    static void toPlayer(BattleSession s)
    {
        while (s.getPhase() == BattleSession.Phase.ENEMY)
        {
            s.enemyStep();
        }
    }

    static BattleSession session(List<Monster> monsters, boolean allyFirst)
    {
        return new BattleSession(party(), monsters, msg -> { }, fixed(allyFirst));
    }

    static List<PartyMember> p5b()
    {
        List<PartyMember> p = party();
        p.get(0).receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        return p;
    }

    static List<Monster> mobs(Monster... m)
    {
        return new ArrayList<>(List.of(m));
    }

    static String names(List<Combatant> list)
    {
        StringBuilder sb = new StringBuilder();
        for (Combatant c : list)
        {
            sb.append(c.getName()).append(' ');
        }
        return sb.toString().trim();
    }

    /* 끝날 때까지 아군은 기본 공격만 한다. 반환: 진행한 행동 수 (상한 도달 시 -1) */
    static int playToEnd(BattleSession s)
    {
        for (int i = 0; i < 5000; i++)
        {
            if (s.getPhase() == BattleSession.Phase.OVER)
            {
                return i;
            }
            if (s.getPhase() == BattleSession.Phase.PLAYER)
            {
                s.basicAttack();
            }
            else
            {
                s.enemyStep();
            }
        }
        return -1;
    }


    /* ---- 옛 일반·정예 몬스터를 그대로 옮긴 테스트 전용 몬스터 (전투 규칙을 정확한 수치로 확인하려고 쓴다) ---- */

    static class Mob1 extends Monster
    {
        public Mob1()
        {
            super("일반몹1", Grade.NORMAL, 30, 0, 10);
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

    /* 체력이 많은 일반 몬스터 (덫 표식의 피해를 버티게 한다) */
    static class SturdyMob extends Monster
    {
        public SturdyMob()
        {
            super("튼튼한 적", Grade.NORMAL, 200, 0, 10);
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

    static class Mob2 extends Monster
    {
        public Mob2()
        {
            super("일반몹2", Grade.NORMAL, 20, 0, 7);
        }

        @Override
        public Intent intentType()
        {
            return Intent.ATTACK_WEAKEST;
        }

        @Override
        protected void performAction(Battle battle)
        {
            strike(weakestAlly(battle), 1.0);
        }
    }

    static class Mob3 extends Monster
    {
        private boolean charging = false;

        public Mob3()
        {
            super("일반몹3", Grade.NORMAL, 40, 15, 8);
        }

        @Override
        public Intent intentType()
        {
            return charging ? Intent.HEAVY_ATTACK : Intent.CHARGE;
        }

        @Override
        protected void performAction(Battle battle)
        {
            if (!charging)
            {
                charging = true;
                return;
            }
            charging = false;
            strike(frontAlly(battle), heavyMultiplier());
        }
    }

    static class Elite1 extends Monster
    {
        private static final int MAX_ENEMIES = 4;       // 소환 후 살아 있는 적 수의 상한
        private static final double HEAL_RATE = 0.2;    // 아군 몬스터 최대 체력 대비 회복 비율
        private static final double SMASH_MULTIPLIER = 2.5;

        private int turn = 0;
        private Battle current = null;                  // 예고에서 소환할 자리가 있는지 확인할 때 사용

        public Elite1()
        {
            super("정예몹1", Grade.ELITE, 80, 10, 12);
        }

        /* 충전을 마쳐서 다음 행동이 강타인지 (화면에서 예고를 표시할 때 사용) */
        public boolean isCharging()
        {
            return turn == 3;
        }

        @Override
        public void onBattleStart(Battle battle)
        {
            current = battle;
        }

        @Override
        public Intent intentType()
        {
            switch (turn)
            {
                case 0:
                    return isFull(current) ? Intent.ATTACK : Intent.SUMMON;
                case 1:
                    return Intent.HEAL;
                case 2:
                    return Intent.CHARGE;
                default:
                    return Intent.HEAVY_ATTACK;
            }
        }

        @Override
        protected double heavyMultiplier()
        {
            return SMASH_MULTIPLIER;
        }

        @Override
        protected void performAction(Battle battle)
        {
            int phase = turn;
            turn = (turn + 1) % 4;

            switch (phase)
            {
                case 0:
                    summon(battle);
                    break;
                case 1:
                    healAllies(battle);
                    break;
                case 2:
                    break;  // 충전: 이번 턴은 행동하지 않고 다음 턴 강타를 준비한다
                default:
                    strike(frontAlly(battle), SMASH_MULTIPLIER);
                    break;
            }
        }

        /* 일반몹1을 소환한다. 자리가 없으면 소환 대신 일반 공격을 한다. */
        private void summon(Battle battle)
        {
            if (isFull(battle))
            {
                strike(frontAlly(battle), 1.0);
                return;
            }
            battle.addEnemy(new Mob1());
        }

        /* 자신을 포함한 살아 있는 아군 몬스터의 체력을 회복시킨다 */
        private void healAllies(Battle battle)
        {
            for (Combatant c : battle.getEnemies())
            {
                if (c instanceof Monster && !c.isDead())
                {
                    Monster m = (Monster) c;
                    m.heal((int) (m.getMaxHealth() * HEAL_RATE));
                }
            }
        }

        /* 살아 있는 적이 상한에 닿아 더 소환할 수 없는가. 전투를 아직 모르면 아니라고 본다. */
        private boolean isFull(Battle battle)
        {
            return battle != null && aliveEnemies(battle) >= MAX_ENEMIES;
        }

        private int aliveEnemies(Battle battle)
        {
            int count = 0;
            for (Combatant c : battle.getEnemies())
            {
                if (!c.isDead())
                {
                    count++;
                }
            }
            return count;
        }
    }

    public static void main(String[] args)
    {
        // --- 행동 순서 ---
        List<PartyMember> a = party();
        List<Monster> e = mobs(new Mob1(), new Mob2(), new Mob3());
        check("순서: 아군 선공 A1-B1-B2-A2-A3-B3",
                names(BattleSession.actionOrder(a, e)).equals("팔라딘 일반몹1 일반몹2 사제 기사 일반몹3"));
        check("순서: 적 선공 B1-A1-A2-B2-B3-A3",
                names(BattleSession.actionOrder(e, a)).equals("일반몹1 팔라딘 사제 일반몹2 일반몹3 기사"));
        check("순서: 3대1이어도 모두 한 번씩",
                BattleSession.actionOrder(a, e.subList(0, 1)).size() == 4);
        check("순서: 3대4(소환 후)도 모두 한 번씩", BattleSession.actionOrder(a, mobs(new Mob1(),
                new Mob1(), new Mob1(), new Mob1())).size() == 7);

        // --- 선공이 라운드마다 무작위 ---
        boolean sawPlayerFirst = false;
        boolean sawEnemyFirst = false;
        Random shared = new Random(42); // 작은 시드는 첫 난수가 비슷해서 하나를 계속 쓴다
        for (int i = 0; i < 20; i++)
        {
            BattleSession s = new BattleSession(party(), mobs(new Mob1(), new Mob2(), new Mob3()),
                    msg -> { }, shared);
            if (s.getPhase() == BattleSession.Phase.PLAYER)
            {
                sawPlayerFirst = true;
            }
            else
            {
                sawEnemyFirst = true;
            }
        }
        check("선공: 아군 선공이 나온다", sawPlayerFirst);
        check("선공: 적 선공이 나온다", sawEnemyFirst);

        // --- 아군 선공이면 A1 행동 뒤 적 2마리가 연속으로 행동한다 ---
        BattleSession s1 = session(mobs(new Mob1(), new Mob2(), new Mob3()), true);
        s1.skipTurn();
        check("진행: A1 다음은 적 차례", s1.getPhase() == BattleSession.Phase.ENEMY);
        check("진행: 적 첫 행동 뒤에도 적 차례가 이어진다(B1-B2)", s1.enemyStep());
        check("진행: 적 두 번째 행동 뒤에는 아군 차례(A2)",
                !s1.enemyStep() && s1.getPhase() == BattleSession.Phase.PLAYER);
        check("진행: 지금 차례는 사제", s1.current().getName().equals("사제"));

        // --- 몬스터 행동: 일반몹1은 전열(팔라딘)을 공격 ---
        Monster m1 = new Mob1();
        BattleSession s2 = session(mobs(m1), false);
        PartyMember front = s2.getAllies().get(0);
        int armorBefore = front.getArmor();
        s2.enemyStep();
        check("몬스터: 일반몹1은 전열의 방어도를 깎는다 (공격 10이 방어도로 25% 줄어 7)", front.getArmor() == armorBefore - 7);
        check("몬스터: 다음 행동 예고가 나온다", m1.intent().equals("공격 10"));

        // --- 소환 ---
        Monster elite = new Elite1();
        BattleSession s3 = session(mobs(elite), true);
        playToEnd(s3);
        check("소환: 정예 전투에서 몬스터가 늘어난다", s3.getMonsters().size() > 1);

        // --- 합동공격: 아군이 기본 공격을 하면 민첩 아군(기사, 민첩 50)이 50% 확률로 함께 공격한다 ---
        BattleSession s4 = sessionRoll(party(), mobs(new Elite1(), new Mob3()), 0.0);
        s4.basicAttack(); // 팔라딘(50)이 정예(방어도 10, 체력 80)를 공격 -> 25% 줄어 37, 방어도 10 소모 후 체력 53, 합동공격으로 발키리(40)가 이어서 -> 체력 13
        BattleEvent comb = s4.getEvents().stream()
                .filter(x -> x.getType() == BattleEvent.Type.COMBINED_ATTACK).findFirst().orElse(null);
        check("합동공격: 확률에 걸리면 기사가 같은 적을 함께 공격한다",
                comb != null && comb.getActor().equals("기사") && comb.getTarget().equals("정예몹1") && comb.getValue() == 40);
        check("합동공격: 두 공격의 피해가 모두 들어간다 (체력 80 -> 53 -> 13)", s4.getMonsters().get(0).getHealth() == 13);
        toPlayer(s4);
        check("합동공격: 발동해도 아군의 다음 차례(사제)로 이어진다",
                s4.getPhase() == BattleSession.Phase.PLAYER && s4.current().getName().equals("사제"));
        s4.basicAttack();
        check("합동공격: 한 사이클에 한 번만 (사제의 공격에는 판정하지 않는다)", combinedCount(s4) == 1);
        toPlayer(s4);
        check("합동공격: 기사 차례에는 판정하지 않는다", s4.current().getName().equals("기사"));
        s4.basicAttack();
        check("합동공격: 기사의 공격에도 발동하지 않는다", combinedCount(s4) == 1);
        toPlayer(s4);
        check("합동공격: 다음 사이클이 시작되었다", s4.getRound() == 2 && s4.current().getName().equals("팔라딘"));
        s4.basicAttack();
        check("합동공격: 다음 사이클에는 다시 발동할 수 있다", combinedCount(s4) == 2);

        BattleSession s4b = sessionRoll(party(), mobs(new Elite1()), 0.49);
        s4b.basicAttack();
        BattleSession s4c = sessionRoll(party(), mobs(new Elite1()), 0.5);
        s4c.basicAttack();
        check("합동공격: 확률은 민첩 수치 그대로 (판정값 0.49는 발동, 0.5는 발동 안 함)",
                combinedCount(s4b) == 1 && combinedCount(s4c) == 0);

        List<PartyMember> stunnedKnight = party();
        stunnedKnight.get(2).receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        BattleSession s4d = sessionRoll(stunnedKnight, mobs(new Elite1()), 0.0);
        s4d.basicAttack();
        check("합동공격: 기절한 기사는 함께하지 못한다", combinedCount(s4d) == 0);

        BattleSession s4e = sessionRoll(party(), mobs(new Elite1()), 0.0);
        s4e.useSkill(s4e.current().getSkills().get(0), s4e.frontEnemy()); // 팔라딘 방패 강타
        check("합동공격: 기본 공격이 아니면 판정하지 않는다", combinedCount(s4e) == 0);

        List<PartyMember> knightFirst = new ArrayList<>(List.of(new LightKnight("기사"), new Paladin("팔라딘"), new Priest("사제")));
        BattleSession s4f = sessionRoll(knightFirst, mobs(new Elite1()), 0.0);
        s4f.basicAttack();
        check("합동공격: 민첩 직업의 첫 차례에도 자기 공격에는 판정하지 않는다", combinedCount(s4f) == 0);

        // --- 기절한 아군은 건너뛴다 ---
        List<PartyMember> p5 = party();
        p5.get(0).receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        BattleSession s5 = new BattleSession(p5, mobs(new Mob1()), msg -> { }, fixed(true));
        check("기절: 기절한 팔라딘의 차례는 건너뛰고 바로 적 차례", s5.getPhase() == BattleSession.Phase.ENEMY);
        s5.enemyStep();
        check("기절: 그 다음은 사제", s5.current() != null && s5.current().getName().equals("사제"));

        // --- 끝까지 진행 ---
        BattleSession s6 = session(mobs(new Mob2(), new Mob1()), true);
        check("끝까지: 약한 적 2마리는 기본 공격만으로 승리", playToEnd(s6) >= 0 && s6.isVictory());

        List<PartyMember> weak = party();
        for (PartyMember p : weak)
        {
            p.takeDamage(10_000);
        }
        BattleSession s7 = new BattleSession(weak, mobs(new Elite1()), msg -> { }, fixed(false));
        s7.enemyStep();
        check("끝까지: 아군이 모두 쓰러지면 패배", s7.getPhase() == BattleSession.Phase.OVER && !s7.isVictory());

        // --- 이벤트 로그 ---
        List<String> lines = new ArrayList<>();
        List<BattleEvent> heard = new ArrayList<>();
        BattleSession s8 = new BattleSession(party(), mobs(new Mob2()), lines::add, fixed(true));
        s8.addListener(heard::add);
        List<BattleEvent> ev = s8.getEvents();
        check("이벤트: 첫 이벤트는 전투 시작, 다음은 라운드 시작",
                ev.get(0).getType() == BattleEvent.Type.BATTLE_START
                && ev.get(1).getType() == BattleEvent.Type.ROUND_START
                && "ALLY".equals(ev.get(1).getDetail()) && ev.get(1).getRound() == 1);
        check("이벤트: 라운드 시작 뒤에 적의 다음 행동이 나온다",
                ev.get(2).getType() == BattleEvent.Type.ENEMY_INTENT && ev.get(2).getActor().equals("일반몹2"));
        int before = ev.size();
        s8.basicAttack(); // 팔라딘(힘 50)이 일반몹2(체력 20)를 공격 -> 쓰러짐 -> 승리
        BattleEvent attack = ev.get(before);
        check("이벤트: 기본 공격 이벤트(행동자, 대상, 피해량)",
                attack.getType() == BattleEvent.Type.BASIC_ATTACK && attack.getActor().equals("팔라딘")
                && attack.getTarget().equals("일반몹2") && attack.getValue() == 50);
        check("이벤트: 기본 공격 다음에 체력 변화(20->0)가 이어진다",
                ev.get(before + 1).getType() == BattleEvent.Type.HEALTH_CHANGED
                && ev.get(before + 1).getFrom() == 20 && ev.get(before + 1).getTo() == 0);
        check("이벤트: 쓰러짐과 전투 끝(VICTORY)",
                ev.get(before + 2).getType() == BattleEvent.Type.UNIT_DIED
                && ev.get(before + 3).getType() == BattleEvent.Type.BATTLE_END
                && "VICTORY".equals(ev.get(before + 3).getDetail()));
        boolean seqOk = true;
        for (int i = 0; i < ev.size(); i++)
        {
            seqOk &= ev.get(i).getSeq() == i;
        }
        check("이벤트: 번호는 0부터 차례로 붙는다", seqOk);
        check("이벤트: 등록한 듣는 쪽은 그 뒤의 이벤트를 모두 받는다", heard.size() == ev.size() - before);
        check("이벤트: 글자 로그도 이벤트와 같은 수만큼 나간다", lines.size() == ev.size());

        BattleSession s9 = session(mobs(new Elite1()), true);
        playToEnd(s9);
        boolean appeared = false;
        int ends = 0;
        for (BattleEvent x : s9.getEvents())
        {
            appeared |= x.getType() == BattleEvent.Type.UNIT_APPEARED;
            if (x.getType() == BattleEvent.Type.BATTLE_END)
            {
                ends++;
            }
        }
        check("이벤트: 소환하면 UNIT_APPEARED가 남는다", appeared);
        check("이벤트: 전투 끝은 정확히 한 번", ends == 1);

        BattleSession s10 = new BattleSession(p5b(), mobs(new Mob1()), msg -> { }, fixed(true));
        boolean skipped = false;
        for (BattleEvent x : s10.getEvents())
        {
            skipped |= x.getType() == BattleEvent.Type.TURN_SKIPPED && x.getActor().equals("팔라딘");
        }
        check("이벤트: 기절한 아군의 차례는 TURN_SKIPPED", skipped);

        // --- 직업 스킬이 전투 진행 안에서 이벤트로 남는다 ---
        BattleSession s11 = session(mobs(new Mob1(), new Mob2()), true);
        s11.useSkill(s11.current().getSkills().get(0), s11.frontEnemy()); // 팔라딘 방패 강타
        boolean skillEvent = false;
        boolean stunEffect = false;
        boolean manaDrop = false;
        for (BattleEvent x : s11.getEvents())
        {
            skillEvent |= x.getType() == BattleEvent.Type.SKILL_USED && "심판".equals(x.getDetail());
            stunEffect |= x.getType() == BattleEvent.Type.EFFECTS_CHANGED && x.getTarget().equals("일반몹1")
                    && x.getDetail().startsWith("기절");
            manaDrop |= x.getType() == BattleEvent.Type.MANA_CHANGED && x.getFrom() == 100 && x.getTo() == 80;
        }
        check("스킬 이벤트: 심판 사용, 선두 적 기절, 마나 100->80", skillEvent && stunEffect && manaDrop);
        s11.enemyStep(); // 기절한 일반몹1의 차례
        check("스킬 이벤트: 기절한 적은 차례를 건너뛴다(TURN_SKIPPED)",
                s11.getEvents().stream().anyMatch(x -> x.getType() == BattleEvent.Type.TURN_SKIPPED
                        && x.getActor().equals("일반몹1")));

        // --- 패시브 발동이 이벤트로 남는다 ---
        // 기사 패시브: 합동공격 직후
        BattleSession s12 = sessionRoll(party(), mobs(new Elite1(), new Mob3()), 0.0);
        s12.basicAttack(); // 팔라딘의 공격에 합동공격이 발동
        List<BattleEvent> e12 = s12.getEvents();
        int combinedAt = -1;
        int passiveAt = -1;
        for (int i = 0; i < e12.size(); i++)
        {
            if (e12.get(i).getType() == BattleEvent.Type.COMBINED_ATTACK)
            {
                combinedAt = i;
            }
            if (e12.get(i).getType() == BattleEvent.Type.PASSIVE_TRIGGERED && e12.get(i).getActor().equals("기사"))
            {
                passiveAt = i;
            }
        }
        check("패시브 이벤트: 기사 패시브는 합동공격 이벤트 뒤에 나온다", combinedAt >= 0 && passiveAt > combinedAt);
        PartyMember pal12 = s12.getAllies().get(0);
        check("임시 방어도: 합동공격 뒤 전체 아군에게 기사가 준 피해량(40)이 부여된다",
                pal12.getTempArmor() == 40 && s12.getAllies().get(1).getTempArmor() == 40
                && s12.getAllies().get(2).getTempArmor() == 40);
        check("임시 방어도: 변화 이벤트(0->40)가 남는다",
                e12.stream().anyMatch(x -> x.getType() == BattleEvent.Type.TEMP_ARMOR_CHANGED
                        && x.getTarget().equals("팔라딘") && x.getFrom() == 0 && x.getTo() == 40));

        // 팔라딘 패시브, 사제 패시브: 전투 객체에서 직접
        Paladin pal = new Paladin("팔라딘");
        Priest pri = new Priest("사제");
        LightKnight kn = new LightKnight("기사");
        pal.guard(pri);
        Battle direct = new Battle(new ArrayList<>(List.of(pal, pri, kn)), new ArrayList<Combatant>(List.of(new Mob1())));
        List<String> passives = new ArrayList<>();
        direct.setPassiveListener((owner, detail, target, value) ->
                passives.add(owner.getName() + "/" + target + "/" + value));
        direct.start();
        pri.takeDamage(100); // 사제 방어도 10, 남은 90은 팔라딘이 대신 받음
        check("패시브 이벤트: 팔라딘이 사제의 체력 피해 65를 대신 받음", passives.contains("팔라딘/사제/65"));
        kn.takeDamage(1);
        kn.receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        check("패시브 이벤트: 사제가 기사의 디버프를 해제", passives.contains("사제/기사/0") && !kn.isStunned());

        // --- 전투가 끝나면 임시 방어도가 사라진다 ---
        BattleSession s13 = sessionRoll(party(), mobs(new Mob3()), 0.0);
        s13.basicAttack(); // 팔라딘(50)이 일반몹3(방어도 15, 체력 40)을 체력 5까지 깎고, 합동공격의 기사(20)가 처치
        check("전투 종료: 합동공격으로 승리", s13.getPhase() == BattleSession.Phase.OVER && s13.isVictory());
        check("전투 종료: 임시 방어도가 남지 않는다",
                s13.getAllies().stream().allMatch(p -> p.getTempArmor() == 0));
        List<BattleEvent> e13 = s13.getEvents();
        int gain = -1;
        int lose = -1;
        int endAt = -1;
        for (int i = 0; i < e13.size(); i++)
        {
            BattleEvent x = e13.get(i);
            if (x.getType() == BattleEvent.Type.TEMP_ARMOR_CHANGED && x.getTarget().equals("팔라딘"))
            {
                if (x.getTo() > x.getFrom())
                {
                    gain = i;
                }
                else
                {
                    lose = i;
                }
            }
            if (x.getType() == BattleEvent.Type.BATTLE_END)
            {
                endAt = i;
            }
        }
        check("전투 종료: 임시 방어도 20->0 이벤트가 전투 끝 이벤트보다 앞에 나온다",
                gain >= 0 && lose > gain && lose < endAt);

        // --- 전투가 끝나면 상태 효과도 사라진다 ---
        List<PartyMember> p14 = party();
        p14.get(2).receiveEffect(new StatusEffect(StatusEffect.Type.DAMAGE_UP, 0.3, 5));
        BattleSession s14 = sessionRoll(p14, mobs(new Mob3()), 0.0);
        s14.basicAttack(); // 기사의 피해가 30% 늘어 있어도(26) 합동공격으로 일반몹3을 처치한다
        check("전투 종료: 상태 효과가 남지 않는다", s14.isVictory() && !p14.get(2).getEffects().has(StatusEffect.Type.DAMAGE_UP));
        List<BattleEvent> e14 = s14.getEvents();
        int cleared = -1;
        int end14 = -1;
        for (int i = 0; i < e14.size(); i++)
        {
            BattleEvent x = e14.get(i);
            if (x.getType() == BattleEvent.Type.EFFECTS_CHANGED && x.getTarget().equals("기사") && "없음".equals(x.getDetail()))
            {
                cleared = i;
            }
            if (x.getType() == BattleEvent.Type.BATTLE_END)
            {
                end14 = i;
            }
        }
        check("전투 종료: 상태 효과 제거 이벤트가 전투 끝 이벤트보다 앞에 나온다", cleared >= 0 && cleared < end14);

        // --- 스킬의 대상은 플레이어가 고른 대로 적용된다 ---
        BattleSession s15 = session(mobs(new Mob1(), new Mob2()), true);
        Combatant back15 = s15.getMonsters().get(1);
        s15.useSkill(s15.current().getSkills().get(0), back15);      // 팔라딘 방패 강타를 뒤의 적에게
        check("스킬 대상: 고른 뒤의 적만 기절하고 맨 앞의 적은 그대로",
                back15.getEffects().has(StatusEffect.Type.STUN) && !s15.frontEnemy().getEffects().has(StatusEffect.Type.STUN));
        BattleSession s16 = session(mobs(new Mob1(), new Mob2()), true);
        boolean wrongSide = false;
        try
        {
            s16.useSkill(s16.current().getSkills().get(0), s16.getAllies().get(1));   // 적 대상 스킬에 아군을 고름
        }
        catch (IllegalArgumentException ex)
        {
            wrongSide = true;
        }
        boolean noTarget = false;
        try
        {
            s16.useSkill(s16.current().getSkills().get(0), null);
        }
        catch (IllegalArgumentException ex)
        {
            noTarget = true;
        }
        check("스킬 대상: 다른 편이나 대상 없음은 거부하고 마나는 쓰지 않는다",
                wrongSide && noTarget && s16.current().getMana() == s16.current().getMaxMana());

        // --- 마나는 행동을 마칠 때마다 2씩 회복한다 ---
        List<PartyMember> manaParty = party();
        manaParty.get(0).setMana(50);
        BattleSession s21 = new BattleSession(manaParty, mobs(new Elite1()), msg -> { }, fixed(true));
        s21.basicAttack();
        check("마나 회복: 기본 공격을 마치면 마나 +5 (50 -> 55)", manaParty.get(0).getMana() == 55);
        toPlayer(s21);
        manaParty.get(1).setMana(0);
        s21.useSkill(manaParty.get(1).getSkills().get(0), manaParty.get(0));   // 마나 소모 30 (사제는 0이라 못 씀)
        check("마나 회복: 마나가 모자라 못 쓴 스킬은 행동으로 치지 않는다", manaParty.get(1).getMana() == 0 && s21.current() == manaParty.get(1));
        s21.basicAttack();
        check("마나 회복: 마나가 0이어도 행동을 마치면 +5", manaParty.get(1).getMana() == 5);
        List<PartyMember> stunnedMana = party();
        stunnedMana.get(0).setMana(50);
        stunnedMana.get(0).receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        new BattleSession(stunnedMana, mobs(new Elite1()), msg -> { }, fixed(true));
        check("마나 회복: 기절해서 건너뛴 턴에도 +5", stunnedMana.get(0).getMana() == 55);
        List<PartyMember> fullMana = party();
        BattleSession s22 = new BattleSession(fullMana, mobs(new Elite1()), msg -> { }, fixed(true));
        s22.basicAttack();
        check("마나 회복: 최대 마나를 넘지 않는다", fullMana.get(0).getMana() == fullMana.get(0).getMaxMana());

        // --- 전투가 끝나면 방어도와 마나가 가득 찬다 ---
        List<PartyMember> refill = party();
        refill.get(0).takeMagicDamage(40);     // 방어도 90 -> 50
        refill.get(1).setMana(10);
        BattleSession s23 = new BattleSession(refill, mobs(new Mob2()), msg -> { }, fixed(true));
        s23.basicAttack();    // 팔라딘 50이 체력 20의 일반몹2를 쓰러뜨린다
        boolean armorEvent = s23.getEvents().stream().anyMatch(ev2 -> ev2.getType() == BattleEvent.Type.ARMOR_CHANGED
                && ev2.getTarget().equals("팔라딘") && ev2.getFrom() == 50 && ev2.getTo() == 90);
        check("전투 종료: 방어도 가득 (50 -> 90)과 마나 가득, 기록도 남는다",
                s23.getPhase() == BattleSession.Phase.OVER && refill.get(0).getArmor() == 90
                && refill.get(1).getMana() == refill.get(1).getMaxMana() && armorEvent);

        // --- 턴 종료 패시브: 압력솥 탱커의 장판이 전투 기록에 남는다 ---
        List<PartyMember> tankParty = new ArrayList<>(List.of(new PressureTank("탱커"), new Paladin("팔라딘"), new Priest("사제")));
        BattleSession s17 = new BattleSession(tankParty, mobs(new SturdyMob()), msg -> { }, fixed(true));
        s17.basicAttack();
        BattleEvent fieldEvent = null;
        boolean fieldDamageLogged = false;
        for (BattleEvent fe : s17.getEvents())
        {
            if (fe.getType() == BattleEvent.Type.PASSIVE_TRIGGERED && fe.getActor().equals("탱커"))
            {
                fieldEvent = fe;
            }
            if (fe.getType() == BattleEvent.Type.HEALTH_CHANGED && fe.getTarget().equals("튼튼한 적"))
            {
                fieldDamageLogged = true;
            }
        }
        check("턴 종료 패시브: 탱커의 행동이 끝나면 장판 발동이 기록된다", fieldEvent != null && fieldEvent.getValue() == 30);
        check("턴 종료 패시브: 장판 피해(기본 공격 10 + 장판 30)로 체력 변화가 기록된다",
                fieldDamageLogged && s17.getMonsters().get(0).getHealth() == 160);

        // --- 기절한 압력솥 탱커의 장판도 발동한다 ---
        List<PartyMember> stunTank = new ArrayList<>(List.of(new PressureTank("탱커"), new Paladin("팔라딘"), new Priest("사제")));
        stunTank.get(0).receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        BattleSession s19 = new BattleSession(stunTank, mobs(new SturdyMob()), msg -> { }, fixed(true));
        check("기절한 탱커: 행동은 건너뛰지만 장판이 적에게 30 피해",
                s19.getMonsters().get(0).getHealth() == 170 && s19.getPhase() == BattleSession.Phase.ENEMY);
        Monster nearDead = new Mob1();
        nearDead.takeDamage(20);   // 체력 10
        List<PartyMember> stunTank2 = new ArrayList<>(List.of(new PressureTank("탱커"), new Paladin("팔라딘"), new Priest("사제")));
        stunTank2.get(0).receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        BattleSession s20 = new BattleSession(stunTank2, mobs(nearDead), msg -> { }, fixed(true));
        check("기절한 탱커: 장판으로 마지막 적이 쓰러지면 전투가 끝난다",
                s20.getPhase() == BattleSession.Phase.OVER && s20.isVictory());

        // --- 중독: 중독된 쪽이 행동을 마칠 때마다 피해 ---
        List<PartyMember> poisonParty = new ArrayList<>(List.of(new TrapHunter("추격자"), new Paladin("성기사"), new Priest("수호자")));
        BattleSession s24 = new BattleSession(poisonParty, mobs(new Elite1()), msg -> { }, fixed(true));
        s24.useSkill(s24.current().getSkills().get(0), null);    // 독화살 연사: 적이 하나라 3발 모두 같은 적, 중독 3스택 (스택당 10)
        Monster poisoned = s24.getMonsters().get(0);
        check("중독: 독화살 3발이 한 적에게 하나로 합쳐져 쌓인다 (3스택, 합계 30)", near2(poisoned.getEffects().total(StatusEffect.Type.POISON), 30)
                && poisoned.getEffects().getAll().size() == 1 && poisoned.getEffects().getAll().get(0).getTurnsLeft() == 3);
        poisoned.takeMagicDamage(10);     // 방어도를 먼저 없애 둔다
        s24.enemyStep();
        check("중독: 적이 행동을 마치면 합계 30의 마법 피해 (체력 80 -> 50)", poisoned.getHealth() == 50);
        check("중독: 피해를 준 뒤 스택이 1 줄고 피해도 비례해서 준다 (2스택, 합계 20)",
                poisoned.getEffects().getAll().get(0).getTurnsLeft() == 2 && near2(poisoned.getEffects().total(StatusEffect.Type.POISON), 20));
        check("중독: 체력 변화가 전투 기록에 남는다", s24.getEvents().stream().anyMatch(x -> x.getType() == BattleEvent.Type.HEALTH_CHANGED
                && x.getTarget().equals("정예몹1") && x.getFrom() == 80 && x.getTo() == 50));

        // --- 추격의 덫 ---
        List<PartyMember> trapParty = new ArrayList<>(List.of(new TrapHunter("추격자"), new Paladin("성기사"), new Priest("수호자")));
        Monster sturdy = new SturdyMob();
        BattleSession s25 = new BattleSession(trapParty, mobs(sturdy), msg -> { }, fixed(true));
        s25.useSkill(s25.current().getSkills().get(1), sturdy);
        int armorBefore25 = s25.getAllies().get(1).getArmor();
        s25.enemyStep();
        check("추격의 덫: 공격하려던 적의 행동이 취소된다 (아군 피해 없음)", s25.getAllies().get(1).getArmor() == armorBefore25
                && s25.getAllies().get(0).getHealthPoint() == 70);
        check("추격의 덫: 적이 힘 40만큼 물리 피해를 입고 기절한다", sturdy.getHealth() == 160 && sturdy.getEffects().has(StatusEffect.Type.STUN));
        check("추격의 덫: 표식은 사라진다", !sturdy.getEffects().has(StatusEffect.Type.TRAP));
        check("추격의 덫: 기록에 '덫에 걸려 취소'가 남는다", s25.getEvents().stream().anyMatch(x -> x.getType() == BattleEvent.Type.TURN_SKIPPED
                && "TRAP".equals(x.getDetail())));

        List<PartyMember> trapParty2 = new ArrayList<>(List.of(new TrapHunter("추격자"), new Paladin("성기사"), new Priest("수호자")));
        Monster charger = new Mob3();      // 첫 행동은 힘 모으기(공격이 아니다)
        BattleSession s26 = new BattleSession(trapParty2, mobs(charger), msg -> { }, fixed(true));
        s26.useSkill(s26.current().getSkills().get(1), charger);
        s26.enemyStep();
        check("추격의 덫: 공격하지 않으면 피해도 기절도 없이 표식만 사라진다",
                !charger.getEffects().has(StatusEffect.Type.TRAP) && !charger.getEffects().has(StatusEffect.Type.STUN)
                && charger.getHealth() == 40);

        // --- 다락방 의사: 차례 시작 패시브, 물약 던지기 기본 공격, 폭포수 ---
        List<PartyMember> docParty = new ArrayList<>(List.of(new PotionMage("다락방 의사"), new Paladin("성기사"), new Priest("수호자")));
        PotionMage docs = (PotionMage) docParty.get(0);
        Random damagePotion = new Random()
        {
            @Override
            public boolean nextBoolean()
            {
                return true;
            }

            @Override
            public double nextDouble()
            {
                return 0.99;
            }

            @Override
            public int nextInt(int bound)
            {
                return 3 % bound;      // 모든 물약이 마법 피해 물약(해로운 물약 중에서는 첫 번째)
            }
        };
        BattleSession s27 = new BattleSession(docParty, mobs(new Elite1()), msg -> { }, damagePotion);
        check("실험용 물약: 전투 첫 차례가 시작될 때 물약이 만들어진다 (기록도 남는다)", docs.getPotions().size() == 1
                && s27.getEvents().stream().anyMatch(x -> x.getType() == BattleEvent.Type.PASSIVE_TRIGGERED && x.getActor().equals("다락방 의사")));
        boolean wrongPotionSide = false;
        try
        {
            s27.throwPotion(s27.getAllies().get(1));
        }
        catch (IllegalArgumentException ex2)
        {
            wrongPotionSide = true;
        }
        check("물약 던지기: 해로운 물약을 아군에게 던질 수는 없다", wrongPotionSide && docs.getPotions().size() == 1);
        s27.throwPotion(s27.frontEnemy());
        check("물약 던지기: 지능 150의 50%(75) 마법 피해 (방어도 10 흡수, 체력 80 -> 15)",
                s27.getMonsters().get(0).getHealth() == 15 && docs.getPotions().isEmpty());
        check("물약 던지기: 기록에 남고 차례가 넘어간다", s27.getEvents().stream().anyMatch(x -> x.getType() == BattleEvent.Type.SKILL_USED
                && x.getDetail().startsWith("물약 던지기")) && s27.getPhase() == BattleSession.Phase.ENEMY);
        toPlayer(s27);
        s27.skipTurn();     // 성기사
        toPlayer(s27);
        s27.skipTurn();     // 수호자
        toPlayer(s27);
        check("실험용 물약: 다음 라운드 차례가 오면 또 하나 만든다", s27.current() == docs && docs.getPotions().size() == 1);
        boolean multiSingle = false;
        try
        {
            s27.useSkill(docs.getSkills().get(2), s27.frontEnemy());
        }
        catch (IllegalArgumentException ex3)
        {
            multiSingle = true;
        }
        check("폭포수: 한 명만 고르는 방식으로는 쓸 수 없다", multiSingle);
        check("폭포수: 물약마다 대상을 골라 한 번에 던진다 (마나 70)",
                s27.useSkillMulti(docs.getSkills().get(2), new ArrayList<>(List.of(s27.frontEnemy()))) && docs.getPotions().isEmpty()
                && docs.getMana() < docs.getMaxMana());

        // --- 공허 아귀: 공격으로 적을 30% 이하로 만들면 힘 증가 ---
        List<PartyMember> exParty = new ArrayList<>(List.of(new Executioner("공허 아귀"), new Paladin("성기사"), new Priest("수호자")));
        BattleSession s28 = new BattleSession(exParty, mobs(new Mob2(), new Mob1()), msg -> { }, fixed(true));   // 다른 적이 남아 전투가 이어진다
        s28.basicAttack();      // 힘 30이 체력 20의 적을 쓰러뜨린다 (남은 체력 0 <= 30%)
        check("공포 감지: 기본 공격으로 적이 30% 이하가 되면 힘 +30과 기록", exParty.get(0).getStrength() == 60
                && s28.getEvents().stream().anyMatch(x -> x.getType() == BattleEvent.Type.PASSIVE_TRIGGERED
                && x.getActor().equals("공허 아귀") && x.getValue() == 30));

        // --- 수확: 누가 쓰러뜨렸든 적이 쓰러지면 영혼을 얻는다 ---
        List<PartyMember> soulParty = new ArrayList<>(List.of(new Paladin("성기사"), new Necromancer("순환의 군주"), new Priest("수호자")));
        Necromancer lord = (Necromancer) soulParty.get(1);
        BattleSession s29 = new BattleSession(soulParty, mobs(new Mob2(), new Mob1()), msg -> { }, fixed(true));
        s29.basicAttack();      // 성기사가 체력 20의 일반몹2를 쓰러뜨린다
        check("수확: 아군이 적을 쓰러뜨리면 영혼 1개 (기록도 남는다)", lord.getSouls() == 1
                && s29.getEvents().stream().anyMatch(x -> x.getType() == BattleEvent.Type.PASSIVE_TRIGGERED
                && x.getActor().equals("순환의 군주") && x.getDetail().startsWith("영혼 획득")));

        // --- 미끼: 다음에 행동하는 적의 공격이 미끼를 지닌 아군에게 몰린다 ---
        List<PartyMember> baitParty = new ArrayList<>(List.of(new Executioner("공허 아귀"), new Paladin("성기사"), new Priest("수호자")));
        Monster bigMob = new SturdyMob();
        BattleSession s30 = new BattleSession(baitParty, mobs(bigMob), msg -> { }, fixed(true));
        boolean selfBait = false;
        try
        {
            s30.useSkill(s30.current().getSkills().get(0), s30.current());
        }
        catch (IllegalArgumentException ex4)
        {
            selfBait = true;
        }
        check("미끼: 본인에게는 던질 수 없다", selfBait && s30.current() == baitParty.get(0));
        s30.useSkill(s30.current().getSkills().get(0), baitParty.get(2));
        check("미끼: 적의 공격 예고가 미끼를 지닌 아군을 가리킨다", bigMob.intentTarget(baitParty) == baitParty.get(2));
        int priestArmor = baitParty.get(2).getArmor();
        int execHealth = baitParty.get(0).getHealthPoint();
        s30.enemyStep();
        check("미끼: 앞의 아군 대신 미끼를 지닌 아군이 맞고, 피해는 40%(10 -> 4, 방어도로 3)",
                baitParty.get(2).getArmor() == priestArmor - 3 && baitParty.get(0).getHealthPoint() == execHealth);
        check("미끼: 맞은 적은 2턴 공포, 미끼는 사라진다", bigMob.getEffects().has(StatusEffect.Type.FEAR)
                && bigMob.getEffects().getAll().get(0).getTurnsLeft() == 2 && !baitParty.get(2).getEffects().has(StatusEffect.Type.BAIT));

        // --- 전술적 후퇴: 쓴 다음에는 적이 공격 대상으로 고르지 않는다 ---
        List<PartyMember> retreatParty = new ArrayList<>(List.of(new TrapHunter("추격자"), new Paladin("성기사"), new Priest("수호자")));
        Monster retreatMob = new SturdyMob();
        BattleSession s32 = new BattleSession(retreatParty, mobs(retreatMob), msg -> { }, fixed(true));
        s32.useSkill(s32.current().getSkills().get(2), retreatMob);
        int hunterHealth = retreatParty.get(0).getHealthPoint();
        int hunterArmor = retreatParty.get(0).getArmor();
        int palArmor = retreatParty.get(1).getArmor();
        s32.enemyStep();
        check("전술적 후퇴: 맨 앞이어도 적이 추격자를 공격하지 않고 다음 아군을 공격한다 (공격력 -40%: 10 -> 6, 방어도로 4)",
                retreatParty.get(0).getHealthPoint() == hunterHealth && retreatParty.get(0).getArmor() == hunterArmor
                && retreatParty.get(1).getArmor() == palArmor - 4);

        // 공포에 질린 적은 기절처럼 다음 행동을 하지 못한다
        int priestArmorAfter = baitParty.get(2).getArmor();
        check("공포: 기절과 같은 효과 (isStunned)", bigMob.isStunned());
        s30.skipTurn();     // 성기사
        s30.skipTurn();     // 수호자
        s30.skipTurn();     // 공허 아귀 (다음 라운드)
        s30.enemyStep();
        check("공포: 공포에 질린 적은 다음 행동을 하지 못한다 (기록 FEAR, 아군 피해 없음)",
                s30.getEvents().stream().anyMatch(x -> x.getType() == BattleEvent.Type.TURN_SKIPPED && "FEAR".equals(x.getDetail()))
                && baitParty.get(2).getArmor() == priestArmorAfter && baitParty.get(1).getHealthPoint() == 10);

        // --- 생명력 전환: 아군이든 적이든 고를 수 있다 ---
        List<PartyMember> anyParty = new ArrayList<>(List.of(new Necromancer("순환의 군주"), new Paladin("성기사"), new Priest("수호자")));
        Monster anyMob = new SturdyMob();
        BattleSession s31 = new BattleSession(anyParty, mobs(anyMob), msg -> { }, fixed(true));
        check("생명력 전환: 적을 고를 수 있다", s31.useSkill(s31.current().getSkills().get(0), anyMob) && anyMob.getHealth() == 165);

        // --- 자신 대상 스킬: 광전사의 피의 방벽 ---
        BattleSession s18 = new BattleSession(new ArrayList<>(List.of(new Berserker("광전사"), new Paladin("팔라딘"), new Priest("사제"))),
                mobs(new Mob1()), msg -> { }, fixed(true));
        Skill wall = s18.current().getSkills().get(1);
        check("자신 대상 스킬: 대상을 고르지 않는다", !wall.needsTarget() && s18.useSkill(wall, null));
        check("자신 대상 스킬: 방어도가 생긴다", s18.getAllies().get(0).getTempArmor() == 120);

        System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
        if (failures > 0)
        {
            System.exit(1);
        }
    }
}
