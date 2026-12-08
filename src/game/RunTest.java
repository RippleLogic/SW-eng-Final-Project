package game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/* 지도, 스테이지 구성, 진행 확인. 실행: java game.RunTest */
public class RunTest
{
    private static int failed = 0;

    private static void check(String name, boolean ok)
    {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok)
        {
            failed++;
        }
    }

    private static List<PartyMember> party()
    {
        return new ArrayList<>(List.of(new Paladin("팔라딘"), new Priest("사제"), new LightKnight("기사")));
    }

    /* 적을 모두 쓰러뜨리고 아군 차례의 행동 한 번으로 전투를 끝낸다 */
    private static void win(BattleSession s)
    {
        while (s.getPhase() == BattleSession.Phase.ENEMY)
        {
            s.enemyStep();
        }
        for (int pass = 0; pass < 3; pass++)      // 수호하는 몬스터가 있으면 먼저 쓰러뜨려야 지켜지던 몬스터도 쓰러진다
        {
            for (Monster m : s.getMonsters())
            {
                m.takeDamage(100000);
            }
        }
        s.skipTurn();
    }

    // playThrough의 결과 (한 번에 하나씩 쓴다)
    private static int pBattles, pEvents, pFinalDamage;
    private static boolean pFatigueOk, pLevelsUp, pSawBoss, pGoldOk;

    /* 15층까지 끝까지 간다. 이벤트 칸이 선택지에 있으면 visitEvents에 따라 들어가거나(useInn이면 여관, 아니면 상점) 피한다.
       피로도는 지나온 스테이지(전투와 이벤트 모두)마다 1씩 쌓이고 여관에서 0이 되어야 한다. */
    private static Run playThrough(long seed, boolean visitEvents, boolean useInn)
    {
        Run run = new Run(party(), new Random(seed));
        pBattles = 0;
        pEvents = 0;
        pFinalDamage = -1;
        pFatigueOk = true;
        pLevelsUp = true;
        pSawBoss = false;
        pGoldOk = true;
        int expected = 0;
        while (run.getState() == Run.State.MAP)
        {
            StageMap.Node node = null;
            for (StageMap.Node n : run.choices())
            {
                // 이벤트를 피할 때는 이벤트 없이 보스까지 갈 수 있는 칸을, 이벤트를 찾을 때는 이벤트 칸(없으면 이벤트로 이어지는 칸)을 고른다
                boolean wanted = visitEvents ? reachesEvent(n) : avoidsEvents(n);
                if (wanted && (node == null || node.getKind() != StageMap.Kind.EVENT))
                {
                    node = n;
                }
            }
            if (node == null)
            {
                node = run.choices().get(0);
            }
            if (node.getKind() == StageMap.Kind.EVENT)
            {
                run.enterEvent(node);
                expected++;
                pFatigueOk &= run.getFatigue() == expected;      // 이벤트 칸도 한 층이라 피로도가 쌓인다
                if (useInn)
                {
                    pFatigueOk &= run.stayAtInn() == expected;
                    expected = 0;
                }
                else
                {
                    run.openShop();
                }
                pFatigueOk &= run.getFatigue() == expected;
                run.finishEvent();
                pEvents++;
                continue;
            }
            pLevelsUp &= node.getLevel() == pBattles + pEvents + 1;
            pSawBoss |= node.getKind() == StageMap.Kind.BOSS;
            BattleSession fought = run.startStage(node, msg -> { });
            pFatigueOk &= fought.getFatigue() == expected && run.getFatigue() == expected;
            if (node.getLevel() == StageMap.LAST_LEVEL)
            {
                pFinalDamage = run.getParty().get(0).damageOf(100);
            }
            int goldBefore = run.getGold();
            win(fought);
            run.finishStage();
            pGoldOk &= node.getLevel() == StageMap.LAST_LEVEL ? run.getGold() == goldBefore : run.getGold() > goldBefore;   // 마지막 보스는 보상이 없다
            pBattles++;
            expected++;
        }
        return run;
    }

    /* n에서 시작해 이벤트 칸을 만날 수 있는지 */
    private static boolean reachesEvent(StageMap.Node n)
    {
        if (n.getKind() == StageMap.Kind.EVENT)
        {
            return true;
        }
        for (StageMap.Node c : n.getNext())
        {
            if (reachesEvent(c))
            {
                return true;
            }
        }
        return false;
    }

    /* n에서 시작해 이벤트 칸을 하나도 지나지 않고 보스(15층)까지 갈 수 있는지 */
    private static boolean avoidsEvents(StageMap.Node n)
    {
        if (n.getKind() == StageMap.Kind.EVENT)
        {
            return false;
        }
        if (n.getNext().isEmpty())
        {
            return true;
        }
        for (StageMap.Node c : n.getNext())
        {
            if (avoidsEvents(c))
            {
                return true;
            }
        }
        return false;
    }

    /* 처음으로 이벤트 칸이 선택지에 나올 때까지 이벤트를 건너뛰고 싸운다. 그 순간의 Run을 돌려준다. */
    private static Run reachEvent(long seed)
    {
        Run run = new Run(party(), new Random(seed));
        while (true)
        {
            StageMap.Node last = null;
            for (StageMap.Node n : run.choices())
            {
                if (n.getKind() == StageMap.Kind.EVENT)
                {
                    return run;
                }
                if (last == null || reachesEvent(n))
                {
                    last = n;       // 이벤트 칸으로 이어지는 칸을 고른다
                }
            }
            BattleSession fought = run.startStage(last, msg -> { });
            win(fought);
            run.finishStage();
        }
    }

    /* 아군은 아무것도 하지 않고 전멸할 때까지 진행한다 */
    private static void lose(BattleSession s)
    {
        for (PartyMember p : s.getAllies())
        {
            p.takeDamage(p.getArmor() + p.getHealthPoint() - 1);
        }
        for (int i = 0; i < 1000 && s.getPhase() != BattleSession.Phase.OVER; i++)
        {
            if (s.getPhase() == BattleSession.Phase.PLAYER)
            {
                s.skipTurn();
            }
            else
            {
                s.enemyStep();
            }
        }
    }

    public static void main(String[] args)
    {
        // --- 지도 규칙 (여러 씨앗으로 반복) ---
        boolean shape = true, rows = true, branches = true, incoming = true, choice = true, elites = true, noCross = true;
        boolean events = true, battleRoute = true;
        boolean sawEliteNode = false, sawWide = false, sawEvent = false, sawTwoEvents = false;
        boolean[][] countsSeen = new boolean[3][6];
        for (int seed = 0; seed < 500; seed++)
        {
            StageMap map = StageMap.generate(new Random(seed));
            List<List<StageMap.Node>> levels = map.getLevels();
            shape &= levels.size() == StageMap.LAST_LEVEL;          // 이벤트 칸은 따로 줄을 만들지 않는다
            int segmentElites = 0;
            int segmentEvents = 0;
            for (int l = 0; l < levels.size(); l++)
            {
                List<StageMap.Node> row = levels.get(l);
                // 줄 번호: 0~3 = 1~4층, 4 = 5층 보스, 5~8 = 6~9층, 9 = 10층 보스, 10~13 = 11~14층, 14 = 15층 보스
                boolean boss = l == 4 || l == 9 || l == 14;
                if (boss)
                {
                    rows &= row.size() == 1 && row.get(0).getKind() == StageMap.Kind.BOSS && row.get(0).getColumn() == StageMap.COLUMNS / 2;
                }
                else
                {
                    rows &= row.size() >= 1 && row.size() <= StageMap.COLUMNS
                            && row.stream().allMatch(n -> n.getKind() != StageMap.Kind.BOSS);
                    rows &= (l != 0 || row.size() >= 2) && ((l != 5 && l != 10) || (row.size() >= 2 && row.size() <= 3));
                }
                for (StageMap.Node n : row)
                {
                    rows &= n.getLabel().equals(String.valueOf(n.getLevel())) && n.getLevel() == l + 1;
                }
                sawWide |= row.size() >= 5;
                long rowElites = row.stream().filter(n -> n.getKind() == StageMap.Kind.ELITE).count();
                long rowEvents = row.stream().filter(n -> n.getKind() == StageMap.Kind.EVENT).count();
                elites &= rowElites <= 1;
                segmentElites += rowElites;
                segmentEvents += rowEvents;
                sawEliteNode |= rowElites > 0;
                sawEvent |= rowEvents > 0;
                events &= !(l == 0 && rowEvents > 0);                  // 1층에는 이벤트가 없다
                if (boss)
                {
                    int seg = l == 4 ? 0 : l == 9 ? 1 : 2;
                    elites &= segmentElites >= StageMap.MIN_ELITES[seg] && segmentElites <= StageMap.MAX_ELITES[seg];
                    events &= segmentEvents >= 1 && segmentEvents <= StageMap.MAX_EVENTS;
                    sawTwoEvents |= segmentEvents == 2;
                    countsSeen[seg][segmentElites] = true;
                    segmentElites = 0;
                    segmentEvents = 0;
                }
                for (StageMap.Node n : row)
                {
                    int count = n.getNext().size();
                    if (l == levels.size() - 1)
                    {
                        branches &= count == 0;
                        continue;
                    }
                    List<StageMap.Node> above = levels.get(l + 1);
                    branches &= count >= 1 && count <= StageMap.MAX_BRANCHES && above.containsAll(n.getNext());
                    choice &= count < 2 || n.getNext().stream().anyMatch(x -> x.getKind() != StageMap.Kind.ELITE);
                    choice &= count != 1 || n.getNext().get(0).getKind() != StageMap.Kind.ELITE;
                }
                if (l > 0)
                {
                    List<StageMap.Node> below = levels.get(l - 1);
                    for (StageMap.Node n : row)
                    {
                        incoming &= below.stream().anyMatch(x -> x.getNext().contains(n));
                    }
                    // 두 선이 엇갈리지 않는다: 왼쪽에서 출발한 선이 오른쪽에서 출발한 선보다 오른쪽에 닿으면 안 된다
                    for (StageMap.Node p : below)
                    {
                        for (StageMap.Node q : below)
                        {
                            for (StageMap.Node pc : p.getNext())
                            {
                                for (StageMap.Node qc : q.getNext())
                                {
                                    noCross &= !(p.getColumn() < q.getColumn() && pc.getColumn() > qc.getColumn());
                                }
                            }
                        }
                    }
                }
            }
            choice &= map.getFirstChoices().stream().anyMatch(x -> x.getKind() != StageMap.Kind.ELITE);
            battleRoute &= StageMap.hasBattleRoute(levels);
        }
        check("지도: 이벤트 칸은 따로 줄을 만들지 않아 15줄이고 마지막 줄에는 가지가 없다", shape);
        check("지도: 5, 10, 15층은 가운데 보스 하나, 1층은 2곳 이상, 보스 다음 층은 2~3곳", rows);
        check("지도: 이벤트 칸이 구간마다 1~2개 있고 1층에는 없다", events && sawEvent && sawTwoEvents);
        check("지도: 이벤트 칸이 있어도 이벤트를 피해 전투만으로 보스까지 가는 길이 있다", battleRoute);
        check("지도: 지도가 넓다 (한 층에 5곳 이상인 층이 나온다)", sawWide);
        check("지도: 모든 스테이지는 위층으로 가지가 1~3개", branches);
        check("지도: 위층의 모든 스테이지에 아래에서 이어지는 가지가 있다", incoming);
        check("지도: 길이 서로 교차하지 않는다", noCross);
        check("지도: 정예는 구간마다 1개(1~4층), 1~2개(6~9층), 1~3개(11~14층), 한 층에 하나까지", elites && sawEliteNode);
        check("지도: 구간별 정예 스테이지 수가 올라갈수록 많아지고(1~4층 1~2, 6~9층 2~3, 11~14층 3~4) 그 범위에서 골고루 나온다", countsSeen[0][1] && countsSeen[0][2] && !countsSeen[0][3]
                && countsSeen[1][2] && countsSeen[1][3] && !countsSeen[1][1] && countsSeen[2][3] && countsSeen[2][4] && !countsSeen[2][2]);
        check("지도: 어느 갈림길에서도 일반 스테이지를 고를 수 있다", choice);

        // --- 적 구성 ---
        StageMap sample = StageMap.generate(new Random(7));
        StageMap.Node normalNode = null;
        StageMap.Node eliteNode = null;
        StageMap.Node bossNode = sample.getLevels().get(4).get(0);
        for (List<StageMap.Node> row : sample.getLevels())
        {
            for (StageMap.Node n : row)
            {
                if (n.getKind() == StageMap.Kind.NORMAL && n.getLevel() > 1 && normalNode == null)
                {
                    normalNode = n;
                }
                if (n.getKind() == StageMap.Kind.ELITE && n.getLevel() > 1 && eliteNode == null)
                {
                    eliteNode = n;
                }
            }
        }
        Random random = new Random(1);
        boolean normalOk = true, eliteOk = true, bossOk = true, eliteStrong = true;
        for (int i = 0; i < 100; i++)
        {
            List<Monster> a = StageFactory.create(normalNode, random);
            List<Monster> b = StageFactory.create(eliteNode, random);
            List<Monster> c = StageFactory.create(bossNode, random);
            normalOk &= a.size() == 3 && a.stream().allMatch(m -> m.getGrade() != Monster.Grade.ELITE)
                    && a.stream().map(Monster::getName).distinct().count() == 3;
            eliteOk &= b.size() == 3
                    && b.stream().filter(m -> m.getGrade() == Monster.Grade.ELITE).count() == Math.min(2, 1 + (eliteNode.getLevel() - 1) / 5)
                    && b.stream().map(Monster::getName).distinct().count() == 3;
            bossOk &= c.size() == 1 && c.get(0).getGrade() == Monster.Grade.MID_BOSS;
            for (Monster m : b)
            {
                if (m.getGrade() == Monster.Grade.ELITE)      // 정예: 일반 배율 x 1.25 피해, 방어도 25로 시작
                {
                    int expected = (int) (100 * StageFactory.NORMAL_DAMAGE * (1 + StageFactory.DAMAGE_PER_FLOOR * (eliteNode.getLevel() - 1)) * StageFactory.ELITE_DAMAGE + 1e-9);
                    eliteStrong &= m.getArmor() >= StageFactory.ELITE_ARMOR && m.damageOf(100) == expected;
                }
            }
        }
        check("구성: 일반 스테이지는 일반 몬스터만, 이름이 겹치지 않는다", normalOk);
        check("구성: 정예 스테이지의 정예 수는 1~5층 1마리, 6층부터 2마리", eliteOk);
        check("난이도: 정예는 일반 배율에 피해 1.25배를 더 곱하고 방어도 25로 시작한다", eliteStrong);
        check("구성: 보스 스테이지는 중간 보스 혼자", bossOk);
        check("구성: 1층은 적 2마리", StageFactory.create(sample.getFirstChoices().get(0), random).size() == 2);
        boolean firstElite = false;
        for (int seed = 0; seed < 500 && !firstElite; seed++)
        {
            for (StageMap.Node n : StageMap.generate(new Random(seed)).getFirstChoices())
            {
                if (n.getKind() == StageMap.Kind.ELITE)
                {
                    List<Monster> m = StageFactory.create(n, random);
                    firstElite = m.size() == 2 && m.stream().filter(x -> x.getGrade() == Monster.Grade.ELITE).count() == 1;
                }
            }
        }
        check("구성: 1층 정예는 적 2마리 중 정예 1마리", firstElite);

        // --- 난이도: 층이 오를수록 일반과 정예가 강해지고, 보스는 층별로 따로 강하다 ---
        StageMap.Node lowNormal = null;
        StageMap.Node highNormal = null;
        for (List<StageMap.Node> row : sample.getLevels())
        {
            for (StageMap.Node n : row)
            {
                if (n.getKind() == StageMap.Kind.NORMAL)
                {
                    lowNormal = lowNormal == null ? n : lowNormal;
                    highNormal = n;
                }
            }
        }
        boolean hpOk = true, damageOk = true;
        for (StageMap.Node n : new StageMap.Node[] { lowNormal, highNormal })
        {
            double hpFactor = StageFactory.NORMAL_HP * (1 + StageFactory.HP_PER_FLOOR * (n.getLevel() - 1));
            double damageFactor = StageFactory.NORMAL_DAMAGE * (1 + StageFactory.DAMAGE_PER_FLOOR * (n.getLevel() - 1));
            for (Monster m : StageFactory.create(n, new Random(4)))
            {
                NormalMob plain = null;
                for (NormalMob.Kind k : NormalMob.Kind.values())
                {
                    if (new NormalMob(k).getName().equals(m.getName()))
                    {
                        plain = new NormalMob(k);
                    }
                }
                hpOk &= m.getMaxHealth() == Math.round(plain.getMaxHealth() * hpFactor) && m.getHealth() == m.getMaxHealth();
                damageOk &= m.damageOf(100) == (int) (100 * damageFactor + 1e-9);
            }
        }
        check("난이도: 일반 몬스터의 체력은 처음 1.8배에서 한 층마다 8%씩 늘어난다", hpOk && highNormal.getLevel() > lowNormal.getLevel());
        check("난이도: 일반 몬스터의 피해는 처음 1.6배에서 한 층마다 6%씩 늘어난다", damageOk);
        Monster ram = StageFactory.create(sample.getLevels().get(4).get(0), new Random(1)).get(0);
        List<Monster> pair = StageFactory.create(sample.getLevels().get(9).get(0), new Random(1));
        Monster lord = StageFactory.create(sample.getLevels().get(14).get(0), new Random(1)).get(0);
        check("난이도: 5층 보스는 체력 2.0배(400 -> 800), 피해 2.25배", ram.getMaxHealth() == 800 && ram.damageOf(100) == 225);
        check("난이도: 10층 보스는 둘 다 체력 1.0배, 피해 1.5배", pair.size() == 2 && pair.get(0).getMaxHealth() == 380 && pair.get(1).getMaxHealth() == 260
                && pair.get(0).damageOf(100) == 150);
        check("난이도: 15층 보스는 체력 1.6배(450 -> 720), 피해 2.025배", lord.getMaxHealth() == 720 && lord.damageOf(100) == 202);
        lord.takeDamage(100000);
        check("난이도: 15층 보스가 다시 일어서는 2페이즈 체력도 같은 배율 (400 -> 640)", lord.getHealth() == 640 && lord.getMaxHealth() == 640);

        // --- 진행: 지도 선택 -> 전투 -> 지도 ---
        Run run = new Run(party(), new Random(2));
        check("진행: 1층 선택지에서 시작", run.getStageLabel().equals("1") && run.getState() == Run.State.MAP
                && run.choices().equals(run.getMap().getFirstChoices()) && run.getCurrent() == null);

        boolean refused = false;
        try
        {
            run.startStage(run.getMap().getLevels().get(1).get(0), msg -> { });
        }
        catch (IllegalStateException e)
        {
            refused = true;
        }
        check("진행: 선택지에 없는 스테이지는 시작할 수 없다", refused);
        StageMap.Node eventNode = null;
        for (List<StageMap.Node> row : run.getMap().getLevels())
        {
            for (StageMap.Node n : row)
            {
                if (n.getKind() == StageMap.Kind.EVENT && eventNode == null)
                {
                    eventNode = n;
                }
            }
        }
        boolean eventRefused = false;
        try
        {
            new Run(party(), new Random(5)).enterEvent(eventNode);
        }
        catch (IllegalStateException e)
        {
            eventRefused = true;
        }
        check("진행: 선택지에 없는 이벤트 스테이지로는 들어갈 수 없다", eventRefused);

        StageMap.Node pick = run.choices().get(0);
        BattleSession firstBattle = run.startStage(pick, msg -> { });
        check("진행: 전투 중에는 선택지가 없다", run.getState() == Run.State.BATTLE && run.choices().isEmpty()
                && run.getStageLabel().equals("1") && run.getCurrent() == pick);
        PartyMember priest = run.getParty().get(1);
        PartyMember knight = run.getParty().get(2);
        priest.setMana(100);
        knight.takeDamage(100000);
        int priestHealth = priest.getHealthPoint();
        int priestArmor = priest.getArmor();
        win(firstBattle);
        check("진행: 승리하면 지도로 돌아와 위층 선택지가 나온다", run.finishStage() == Run.State.MAP
                && run.getStageLabel().equals("2") && run.choices().equals(pick.getNext()));
        check("이어짐: 체력은 유지, 방어도와 마나는 가득", priest.getHealthPoint() == priestHealth
                && priest.getArmor() == priest.getMaxArmor() && priest.getMana() == priest.getMaxMana());
        check("부활: 쓰러진 아군은 최대 체력의 30%로 되살아난다",
                knight.getHealthPoint() == (int) (knight.getMaxHealth() * Run.REVIVE_RATE));

        // 이벤트 칸이 있으면 들어가서(여관 / 상점) 끝까지 간다 / 이벤트 칸을 피해 끝까지 간다
        Run throughInns = playThrough(11, true, true);
        check("진행: 이벤트 칸으로 길을 짜면 그만큼 전투가 줄고, 15칸을 지나 15층 보스까지 이기면 클리어 (전투 + 이벤트 = 15)",
                throughInns.getState() == Run.State.CLEARED && pEvents >= 1 && pBattles + pEvents == StageMap.LAST_LEVEL
                && pLevelsUp && pSawBoss && throughInns.getPath().size() == StageMap.LAST_LEVEL);
        check("피로도: 이벤트 칸도 한 층으로 쌓이고, 여관에서 쉬면 모두 사라진다", pFatigueOk);
        Run throughShops = playThrough(11, true, false);
        check("피로도: 상점은 피로도를 없애지 않는다 (이벤트를 거쳐도 15층 보스전은 14스택, 피해 -28%)",
                throughShops.getState() == Run.State.CLEARED && pEvents >= 1 && pFatigueOk && pFinalDamage == 72
                && pBattles + pEvents == StageMap.LAST_LEVEL);
        Run skipEvents = playThrough(11, false, false);
        check("진행: 이벤트 칸을 피하면 15번 모두 전투하고 클리어", skipEvents.getState() == Run.State.CLEARED
                && pBattles == StageMap.LAST_LEVEL && pEvents == 0 && skipEvents.getPath().size() == StageMap.LAST_LEVEL);
        check("피로도: 이벤트를 피해도 15층 보스전은 14스택 (피해 -28%)", pFatigueOk && pFinalDamage == 72);
        check("진행: 클리어 뒤에는 선택지가 없다", skipEvents.choices().isEmpty());
        check("보상: 마지막 보스를 이기면 전투 보상이 없다 (보상 없음, 보상 후보 없음)", skipEvents.getLastLoot() == null && skipEvents.getPendingLoot().isEmpty());
        check("보상: 이긴 전투마다 골드가 늘어난다 (마지막 보스는 제외)", pGoldOk);
        boolean routesDiffer = false;
        for (long seed = 0; seed < 30; seed++)
        {
            playThrough(seed, true, false);
            int withEvents = pBattles;
            playThrough(seed, false, false);
            routesDiffer |= withEvents < pBattles;
        }
        check("진행: 이벤트 칸을 고르면 전투 수가 달라지는 다양한 길이 있다", routesDiffer);

        // --- 보상: 골드와 장비 ---
        Random lootRandom = new Random(42);
        boolean goldRange = true, normalGrades = true, eliteGrades = true, bossGrades = true, eliteAlways = true, bossAlways = true;
        int normalDrops = 0, eliteA = 0, eliteItems = 0, bossA = 0, bossItems = 0;
        for (int i = 0; i < 5000; i++)
        {
            Loot n = Loot.roll(StageMap.Kind.NORMAL, lootRandom);
            Loot e = Loot.roll(StageMap.Kind.ELITE, lootRandom);
            Loot b2 = Loot.roll(StageMap.Kind.BOSS, lootRandom);
            goldRange &= n.gold >= 20 && n.gold <= 40 && e.gold >= 50 && e.gold <= 90 && b2.gold >= 100 && b2.gold <= 150;
            if (n.equipment != null)
            {
                normalDrops++;
                normalGrades &= n.equipment.getGrade().ordinal() >= Equipment.Grade.C.ordinal();      // C, D, E만
            }
            eliteAlways &= e.equipment == null && e.choices.size() == 3;
            bossAlways &= b2.equipment == null && b2.choices.size() == 3;
            for (Equipment c : e.choices)
            {
                eliteGrades &= c.getGrade() == Equipment.Grade.A || c.getGrade() == Equipment.Grade.B;
                eliteA += c.getGrade() == Equipment.Grade.A ? 1 : 0;
                eliteItems++;
            }
            for (Equipment c : b2.choices)
            {
                bossGrades &= c.getGrade() == Equipment.Grade.A || c.getGrade() == Equipment.Grade.B;
                bossA += c.getGrade() == Equipment.Grade.A ? 1 : 0;
                bossItems++;
            }
        }
        check("보상: 골드는 전투 종류별 범위 안의 무작위 값이다 (일반 20~40, 정예 50~90, 보스 100~150)", goldRange);
        check("보상: 일반 전투는 확률로 장비가 나오고(약 35%) C등급까지만 나온다", normalGrades && normalDrops > 1500 && normalDrops < 2000);
        check("보상: 정예 전투는 A 또는 B등급 장비 3개 중 하나를 고르고, 각각 A일 확률은 약 40%", eliteAlways && eliteGrades
                && eliteA > eliteItems * 35 / 100 && eliteA < eliteItems * 45 / 100);
        check("보상: 보스 전투도 A 또는 B등급 장비 3개 중 하나를 고르고, 각각 A일 확률은 약 40%", bossAlways && bossGrades
                && bossA > bossItems * 35 / 100 && bossA < bossItems * 45 / 100);
        // 정예 보상 고르기: 정예 칸을 찾아 이긴다
        Run elite = null;
        for (int seed = 1; seed < 60 && elite == null; seed++)
        {
            Run r = new Run(party(), new Random(seed));
            while (r.getState() == Run.State.MAP && elite == null)
            {
                StageMap.Node next = r.choices().stream().filter(n -> n.getKind() == StageMap.Kind.ELITE).findFirst()
                        .orElse(r.choices().stream().filter(n -> n.getKind() == StageMap.Kind.NORMAL).findFirst().orElse(null));
                if (next == null)
                {
                    break;
                }
                BattleSession fight = r.startStage(next, msg -> { });
                win(fight);
                r.finishStage();
                if (next.getKind() == StageMap.Kind.ELITE)
                {
                    elite = r;
                }
            }
        }
        check("정예 보상: 정예를 이기면 후보 3개가 나오고 아직 가방에 없다", elite != null && elite.getPendingLoot().size() == 3
                && elite.getLastLoot().equipment == null);
        int bagBefore = elite.getInventory().size();
        Equipment second = elite.getPendingLoot().get(1);
        elite.pickLoot(second);
        check("정예 보상: 고른 장비만 가방에 들어가고 후보는 사라진다", elite.getInventory().size() == bagBefore + 1
                && elite.getInventory().contains(second) && elite.getPendingLoot().isEmpty());
        boolean wrongPick = false;
        try
        {
            elite.pickLoot(second);
        }
        catch (IllegalArgumentException ex)
        {
            wrongPick = true;
        }
        check("정예 보상: 후보가 아닌 장비는 고를 수 없다", wrongPick);

        Run earned = new Run(party(), new Random(9));
        BattleSession firstFight = earned.startStage(earned.choices().get(0), msg -> { });
        win(firstFight);
        earned.finishStage();
        Loot first = earned.getLastLoot();
        check("보상: 전투가 끝나면 골드가 쌓이고 장비는 가방에 들어간다", first != null && earned.getGold() == first.gold
                && earned.getInventory().size() == (first.equipment != null ? 1 : 0));
        Run lost = new Run(party(), new Random(3));
        BattleSession lostFight = lost.startStage(lost.choices().get(0), msg -> { });
        lose(lostFight);
        lost.finishStage();
        check("보상: 지면 보상이 없다", lost.getLastLoot() == null && lost.getGold() == 0 && lost.getInventory().isEmpty());

        // --- 이벤트: 여관 ---
        Run inn = reachEvent(21);
        StageMap.Node innNode = inn.choices().stream().filter(n -> n.getKind() == StageMap.Kind.EVENT).findFirst().get();
        int beforeEvent = inn.getFatigue();
        inn.enterEvent(innNode);
        check("피로도: 이벤트 칸에 들어가면 한 층으로 쌓인다", inn.getFatigue() == beforeEvent + 1);
        check("이벤트: 들어가면 이벤트 상태이고 선택지가 없다", inn.getState() == Run.State.EVENT && inn.choices().isEmpty()
                && inn.getStageLabel().equals(String.valueOf(innNode.getLevel())));
        boolean notYet = false;
        try
        {
            inn.finishEvent();
        }
        catch (IllegalStateException e)
        {
            notYet = true;
        }
        check("이벤트: 상점이나 여관을 고르기 전에는 끝낼 수 없다", notYet);
        PartyMember innPaladin = inn.getParty().get(0);     // 최대 체력 10
        PartyMember innPriest = inn.getParty().get(1);      // 최대 체력 50
        PartyMember innKnight = inn.getParty().get(2);      // 쓰러뜨려 둔다
        innPaladin.setHealthPoint(3);
        innPriest.setHealthPoint(10);
        innKnight.setHealthPoint(0);
        int clearedStacks = inn.stayAtInn();
        check("여관: 피로도 스택을 모두 없앤다", clearedStacks == beforeEvent + 1 && inn.getFatigue() == 0);
        check("여관: 쓰러지지 않은 팀원은 최대 체력의 25%씩 회복 (성기사 3 + 2, 사제 10 + 12)",
                innPaladin.getHealthPoint() == 5 && innPriest.getHealthPoint() == 22);
        check("여관: 쓰러진 팀원은 되살리지 않는다", innKnight.isDead());
        boolean twice = false;
        try
        {
            inn.openShop();
        }
        catch (IllegalStateException e)
        {
            twice = true;
        }
        check("이벤트: 여관을 골랐으면 상점은 열 수 없다 (하나만 고른다)", twice);
        inn.finishEvent();
        check("이벤트: 끝내면 지도로 돌아와 위층으로 이어진다", inn.getState() == Run.State.MAP && inn.choices().equals(innNode.getNext()));

        // --- 이벤트: 상점 ---
        Run poor = new Run(party(), new Random(7));
        Shop shop = new Shop(poor, new Random(3));
        boolean stockOk = shop.getStock().size() == 9;
        for (int i = 0; i < 9; i++)
        {
            stockOk &= shop.getStock().get(i).getGrade() == (i < 3 ? Equipment.Grade.B : i < 6 ? Equipment.Grade.C : Equipment.Grade.D);
        }
        check("상점: B, C, D 등급 장비가 3개씩 모두 9개", stockOk);
        check("상점: 골드가 없으면 살 수도 새로 고칠 수도 없다", !shop.buy(0) && !shop.reroll() && poor.getInventory().isEmpty() && shop.getRerollsLeft() == 2);
        poor.addGold(1000);
        check("상점: 사면 골드가 줄고 가방에 들어간다 (D등급 50)", shop.buy(8) && poor.getGold() == 950
                && poor.getInventory().size() == 1 && poor.getInventory().get(0).getGrade() == Equipment.Grade.D && shop.isSold(8));
        check("상점: 같은 장비를 두 번 살 수 없다", !shop.buy(8) && poor.getGold() == 950);
        check("상점: B등급 200, C등급 100", shop.buy(0) && poor.getGold() == 750 && shop.buy(3) && poor.getGold() == 650);
        check("상점: 새로 고치면 골드 30이 들고 진열이 새로 채워진다", shop.reroll() && poor.getGold() == 620 && shop.getRerollsLeft() == 1
                && !shop.isSold(8) && !shop.isSold(0));
        check("상점: 새로 고침은 두 번까지", shop.reroll() && poor.getGold() == 590 && !shop.reroll() && poor.getGold() == 590
                && shop.getRerollsLeft() == 0);
        Run broke = new Run(party(), new Random(7));
        broke.addGold(40);
        Shop cheap = new Shop(broke, new Random(3));
        check("상점: 골드가 모자라면 사지 못한다 (40골드로 D 50을 못 산다)", !cheap.buy(8) && broke.getGold() == 40 && broke.getInventory().isEmpty());

        Run losing = new Run(party(), new Random(3));
        BattleSession s = losing.startStage(losing.choices().get(0), msg -> { });
        lose(s);
        check("패배: 전멸하면 게임 오버", s.getPhase() == BattleSession.Phase.OVER
                && losing.finishStage() == Run.State.GAME_OVER && losing.choices().isEmpty());

        System.out.println(failed == 0 ? "ALL PASSED" : failed + " FAILED");
        if (failed > 0)
        {
            System.exit(1);
        }
    }
}
