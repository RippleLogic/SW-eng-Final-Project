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
        for (Monster m : s.getMonsters())
        {
            m.takeDamage(100000);
        }
        s.skipTurn();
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
        boolean sawEliteNode = false, sawWide = false;
        boolean[][] countsSeen = new boolean[3][4];
        for (int seed = 0; seed < 500; seed++)
        {
            StageMap map = StageMap.generate(new Random(seed));
            List<List<StageMap.Node>> levels = map.getLevels();
            shape &= levels.size() == StageMap.LAST_LEVEL + 1;      // 15개 층 + 정비 줄
            int segmentElites = 0;
            for (int l = 0; l < levels.size(); l++)
            {
                List<StageMap.Node> row = levels.get(l);
                // 줄 번호: 0~13 = 1~14층, 14 = 정비(14.5), 15 = 15층 보스. 보스는 4, 9, 15번 줄.
                boolean boss = l == 4 || l == 9 || l == 15;
                boolean rest = l == 14;
                if (boss || rest)
                {
                    StageMap.Kind kind = boss ? StageMap.Kind.BOSS : StageMap.Kind.REST;
                    rows &= row.size() == 1 && row.get(0).getKind() == kind && row.get(0).getColumn() == StageMap.COLUMNS / 2;
                    rows &= !rest || row.get(0).getLabel().equals("14.5");
                }
                else
                {
                    rows &= row.size() >= 1 && row.size() <= StageMap.COLUMNS
                            && row.stream().allMatch(n -> n.getKind() != StageMap.Kind.BOSS && n.getKind() != StageMap.Kind.REST);
                    rows &= (l != 0 || row.size() >= 2) && ((l != 5 && l != 10) || (row.size() >= 2 && row.size() <= 3));
                }
                sawWide |= row.size() >= 5;
                long rowElites = row.stream().filter(n -> n.getKind() == StageMap.Kind.ELITE).count();
                elites &= rowElites <= 1;
                segmentElites += rowElites;
                sawEliteNode |= rowElites > 0;
                if (boss)
                {
                    int seg = l == 4 ? 0 : l == 9 ? 1 : 2;
                    elites &= segmentElites >= 1 && segmentElites <= StageMap.MAX_ELITES[seg];
                    countsSeen[seg][segmentElites] = true;
                    segmentElites = 0;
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
        }
        check("지도: 15층 + 정비 한 줄이고 마지막 줄에는 가지가 없다", shape);
        check("지도: 5, 10, 15층은 가운데 보스 하나, 14.5는 정비 하나, 1층은 2곳 이상, 보스 다음 층은 2~3곳", rows);
        check("지도: 지도가 넓다 (한 층에 5곳 이상인 층이 나온다)", sawWide);
        check("지도: 모든 스테이지는 위층으로 가지가 1~3개", branches);
        check("지도: 위층의 모든 스테이지에 아래에서 이어지는 가지가 있다", incoming);
        check("지도: 길이 서로 교차하지 않는다", noCross);
        check("지도: 정예는 구간마다 1개(1~4층), 1~2개(6~9층), 1~3개(11~14층), 한 층에 하나까지", elites && sawEliteNode);
        check("지도: 구간별 정예 개수가 실제로 그 범위에서 골고루 나온다", countsSeen[0][1] && !countsSeen[0][2]
                && countsSeen[1][1] && countsSeen[1][2] && countsSeen[2][1] && countsSeen[2][2] && countsSeen[2][3]);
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
        boolean normalOk = true, eliteOk = true, bossOk = true;
        for (int i = 0; i < 100; i++)
        {
            List<Monster> a = StageFactory.create(normalNode, random);
            List<Monster> b = StageFactory.create(eliteNode, random);
            List<Monster> c = StageFactory.create(bossNode, random);
            normalOk &= a.size() == 3 && a.stream().allMatch(m -> m.getGrade() != Monster.Grade.ELITE)
                    && a.stream().map(Monster::getName).distinct().count() == 3;
            eliteOk &= b.size() == 3 && b.get(2).getGrade() == Monster.Grade.ELITE && b.get(0).getGrade() != Monster.Grade.ELITE
                    && b.stream().map(Monster::getName).distinct().count() == 3;
            bossOk &= c.size() == 1 && c.get(0).getGrade() == Monster.Grade.MID_BOSS;
        }
        check("구성: 일반 스테이지는 일반 몬스터만, 이름이 겹치지 않는다", normalOk);
        check("구성: 정예 스테이지는 정예 1마리가 맨 뒤에 선다", eliteOk);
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
                    firstElite = m.size() == 2 && m.get(1).getGrade() == Monster.Grade.ELITE;
                }
            }
        }
        check("구성: 1층 정예는 적 2마리, 정예가 맨 뒤", firstElite);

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
        StageMap.Node restNode = run.getMap().getLevels().get(14).get(0);
        boolean restRefused = false;
        try
        {
            new Run(party(), new Random(5)).enterRest(restNode);
        }
        catch (IllegalStateException e)
        {
            restRefused = true;
        }
        check("진행: 선택지에 없는 정비 스테이지로는 들어갈 수 없다", restRefused);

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

        // 항상 마지막 선택지를 골라 끝까지 간다 (정예가 있으면 정예 쪽으로 가게 된다)
        int battles = 1;
        int rests = 0;
        boolean sawBoss = false;
        boolean levelsUp = true;
        boolean restOk = true;
        boolean fatigueOk = true;
        int finalDamage = -1;
        while (run.getState() == Run.State.MAP)
        {
            List<StageMap.Node> options = run.choices();
            StageMap.Node node = options.get(options.size() - 1);
            if (node.getKind() == StageMap.Kind.REST)
            {
                restOk &= battles == 14 && run.getStageLabel().equals("14.5");
                run.enterRest(node);
                restOk &= run.getState() == Run.State.REST && run.choices().isEmpty();
                run.finishRest();
                restOk &= run.getState() == Run.State.MAP && run.choices().equals(node.getNext());
                rests++;
                continue;
            }
            levelsUp &= node.getLevel() == battles + 1;
            sawBoss |= node.getKind() == StageMap.Kind.BOSS;
            int expectedFatigue = node.getLevel() == StageMap.LAST_LEVEL ? 15 : node.getLevel() - 1;   // 지나온 스테이지 수 (14.5 정비 포함)
            BattleSession fought = run.startStage(node, msg -> { });
            fatigueOk &= fought.getFatigue() == expectedFatigue && run.getFatigue() == expectedFatigue;
            if (node.getLevel() == StageMap.LAST_LEVEL)
            {
                finalDamage = run.getParty().get(0).damageOf(100);
            }
            win(fought);
            run.finishStage();
            battles++;
        }
        check("진행: 14층 뒤에 정비를 반드시 거치고, 비전투라 전투 횟수에 들어가지 않는다", rests == 1 && restOk);
        check("진행: 15번 싸워 15층 보스까지 이기면 클리어", run.getState() == Run.State.CLEARED
                && battles == StageMap.LAST_LEVEL && levelsUp && sawBoss);
        check("진행: 클리어 뒤에는 선택지가 없다", run.choices().isEmpty());
        check("피로도: 지나온 스테이지마다 1스택 (1층 0스택, 15층 보스전 15스택)", fatigueOk);
        check("피로도: 15층 보스전에서 아군 피해 -30%", finalDamage == 70);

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
