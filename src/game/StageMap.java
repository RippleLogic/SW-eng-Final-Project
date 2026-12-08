package game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/* 한 판의 스테이지 지도. 1층에서 LAST_LEVEL층까지 위로 올라간다. 만드는 방식은 Slay the Spire와 같다.
   - 가로 COLUMNS칸짜리 격자에서 여러 개의 길을 아래에서 위로 올린다. 길은 한 층 올라갈 때마다
     왼쪽 위, 바로 위, 오른쪽 위 중 하나로만 가므로 스테이지에서 위층으로 가는 가지는 최대 3개이고, 길은 서로 교차하지 않는다.
     길이 지나간 칸만 스테이지가 되고, 길이 겹치는 곳에서는 갈림길이 모였다 갈라진다.
   - 보스(5, 10, 15층) 전까지의 4층(1~4, 6~9, 11~14)이 한 구간이다. 구간 끝은 모두 보스로 모인다.
     첫 구간은 출발점이 서로 다른 길 6개가 시작하고, 보스 다음 층은 보스에서 2~3개로 갈라진다.
   - 이벤트 칸(상점 또는 여관, 전투 없음)은 따로 줄을 만들지 않고 일반 스테이지 자리에 놓는다. 보스 바로 아래 층(4, 9, 14층)에서
     구간마다 1~MAX_EVENTS개를 이벤트로 바꾸고, 놓을 수 있는 칸이 없으면 그 아래 층에서 찾는다(1층은 제외).
     이벤트 칸도 한 층이라 어느 길로 가든 보스까지 지나는 칸은 14칸이다. 이벤트 칸을 모두 피해 1층에서 보스까지 가는 길이
     반드시 하나는 남게 한다. 그래서 전투만 하며 갈지, 이벤트 칸에 들를지 고를 수 있다.
   - 정예 스테이지는 구간마다 MIN_ELITES[구간]개 이상 MAX_ELITES[구간]개 이하이고(1~4층 1~2, 6~9층 2~3, 11~14층 3~4),
     올라갈수록 많아진다. 한 층에 하나까지다. 위에서 내려오는 갈림길마다 정예가 아닌 쪽이 하나는 남게 놓는다.
   지도는 한 번 만들면 바뀌지 않는다. 화면은 getLevels(), Node.getColumn(), Node.getNext()로 그리면 된다. */
public final class StageMap
{
    public enum Kind
    {
        NORMAL,
        ELITE,
        BOSS,
        EVENT       // 전투 없는 이벤트 스테이지 (상점 또는 여관). 일반 스테이지 자리에 놓인다.
    }

    public static final class Node
    {
        private final int level;
        private final int column;
        private int index;
        private Kind kind;
        private final List<Node> next = new ArrayList<>();

        private Node(int level, int column, Kind kind)
        {
            this.level = level;
            this.column = column;
            this.kind = kind;
        }

        /* 층 번호 (1부터) */
        public int getLevel()
        {
            return level;
        }

        /* 격자의 가로 칸 (0 ~ COLUMNS-1, 왼쪽부터). 화면에서 가로 위치로 쓴다. */
        public int getColumn()
        {
            return column;
        }

        /* 같은 층에서 왼쪽부터 몇 번째 스테이지인지 (0부터) */
        public int getIndex()
        {
            return index;
        }

        public Kind getKind()
        {
            return kind;
        }

        /* 화면에 보일 층 이름 (층 번호) */
        public String getLabel()
        {
            return String.valueOf(level);
        }

        /* 이 스테이지를 깬 뒤 고를 수 있는 위층 스테이지. 마지막 층이면 비어 있다. */
        public List<Node> getNext()
        {
            return Collections.unmodifiableList(next);
        }
    }

    public static final int LAST_LEVEL = 15;
    public static final int COLUMNS = 7;
    static final int[] MIN_ELITES = { 1, 2, 3 };      // 보스 구간별 정예 스테이지 수의 최소
    static final int[] MAX_ELITES = { 2, 3, 4 };      // 보스 구간별 정예 스테이지 수의 최대 (한 층에 하나라서 구간은 4층이 최대)
    static final int MAX_EVENTS = 2;                  // 구간마다 이벤트 칸 수의 최대 (최소는 1)
    static final int MAX_BRANCHES = 3;                // 위층으로 가는 가지 수의 최대 (격자 규칙과 보스 뒤 갈림길 수가 모두 이 안이다)
    private static final int SEGMENT_ROWS = 4;        // 보스 사이의 층 수
    private static final int PATHS = 6;               // 구간마다 올리는 길의 수
    private static final int CENTER = COLUMNS / 2;    // 보스의 칸

    private final List<List<Node>> levels;

    private StageMap(List<List<Node>> levels)
    {
        this.levels = levels;
    }

    public static boolean isBossLevel(int level)
    {
        return level % 5 == 0;
    }

    /* 구간마다 정예 스테이지가 MIN_ELITES개 이상 놓일 때까지 다시 만든다 (길 모양에 따라 모자랄 때가 있다) */
    public static StageMap generate(Random random)
    {
        StageMap map = build(random);
        for (int attempt = 0; attempt < 60 && !hasMinElites(map); attempt++)
        {
            map = build(random);
        }
        return map;
    }

    private static boolean hasMinElites(StageMap map)
    {
        int[] count = new int[3];
        for (List<Node> row : map.levels)
        {
            for (Node n : row)
            {
                if (n.kind == Kind.ELITE)
                {
                    count[(n.level - 1) / 5]++;
                }
            }
        }
        return count[0] >= MIN_ELITES[0] && count[1] >= MIN_ELITES[1] && count[2] >= MIN_ELITES[2];
    }

    private static StageMap build(Random random)
    {
        List<List<Node>> levels = new ArrayList<>();
        List<List<List<Node>>> segments = new ArrayList<>();
        Node boss = null;
        for (int seg = 0; seg < 3; seg++)
        {
            List<Integer> starts = seg == 0 ? firstStarts(random) : starts(2 + random.nextInt(2), random);
            List<List<Node>> rows = buildSegment(seg * 5 + 1, starts, random);
            if (boss != null)
            {
                boss.next.addAll(rows.get(0));
            }
            levels.addAll(rows);
            segments.add(rows);

            Node end = new Node((seg + 1) * 5, CENTER, Kind.BOSS);
            for (Node n : rows.get(rows.size() - 1))
            {
                n.next.add(end);
            }
            levels.add(new ArrayList<>(List.of(end)));
            boss = end;
        }
        for (int i = 0; i < segments.size(); i++)
        {
            placeElites(levels, segments.get(i), MIN_ELITES[i], MAX_ELITES[i], random);
        }
        for (int i = 0; i < segments.size(); i++)
        {
            placeEvents(levels, segments.get(i), i == 0, random);
        }
        return new StageMap(levels);
    }

    /* 첫 구간: 길 6개의 출발 칸. 처음 두 개는 서로 달라서 출발점이 항상 2곳 이상이다. */
    private static List<Integer> firstStarts(Random random)
    {
        List<Integer> starts = new ArrayList<>();
        starts.add(random.nextInt(COLUMNS));
        int second;
        do
        {
            second = random.nextInt(COLUMNS);
        }
        while (second == starts.get(0));
        starts.add(second);
        while (starts.size() < PATHS)
        {
            starts.add(random.nextInt(COLUMNS));
        }
        return starts;
    }

    /* 보스 다음 구간: 서로 다른 칸 count개에서 출발하고, 남는 길은 그 칸들에서 더 출발한다. */
    private static List<Integer> starts(int count, Random random)
    {
        List<Integer> columns = new ArrayList<>();
        for (int c = 0; c < COLUMNS; c++)
        {
            columns.add(c);
        }
        Collections.shuffle(columns, random);
        List<Integer> starts = new ArrayList<>(columns.subList(0, count));
        while (starts.size() < PATHS)
        {
            starts.add(starts.get(random.nextInt(count)));
        }
        return starts;
    }

    /* 한 구간의 SEGMENT_ROWS개 층을 만든다. 길마다 출발 칸에서 한 층씩 올라가며 지나간 칸을 스테이지로 만든다. */
    private static List<List<Node>> buildSegment(int firstLevel, List<Integer> starts, Random random)
    {
        Node[][] grid = new Node[SEGMENT_ROWS][COLUMNS];
        for (int start : starts)
        {
            int c = start;
            if (grid[0][c] == null)
            {
                grid[0][c] = new Node(firstLevel, c, Kind.NORMAL);
            }
            for (int r = 0; r + 1 < SEGMENT_ROWS; r++)
            {
                List<Integer> options = new ArrayList<>();
                for (int nc = Math.max(0, c - 1); nc <= Math.min(COLUMNS - 1, c + 1); nc++)
                {
                    if (!crosses(grid[r], c, nc))
                    {
                        options.add(nc);
                    }
                }
                int nc = options.get(random.nextInt(options.size()));     // 바로 위(nc == c)는 언제나 교차하지 않는다
                if (grid[r + 1][nc] == null)
                {
                    grid[r + 1][nc] = new Node(firstLevel + r + 1, nc, Kind.NORMAL);
                }
                if (!grid[r][c].next.contains(grid[r + 1][nc]))
                {
                    grid[r][c].next.add(grid[r + 1][nc]);
                }
                c = nc;
            }
        }
        List<List<Node>> rows = new ArrayList<>();
        for (Node[] line : grid)
        {
            List<Node> row = new ArrayList<>();
            for (Node n : line)
            {
                if (n != null)
                {
                    n.index = row.size();
                    n.next.sort(Comparator.comparingInt(x -> x.column));
                    row.add(n);
                }
            }
            rows.add(row);
        }
        return rows;
    }

    /* 이 층의 from칸에서 위층의 to칸으로 가는 선이, 이미 있는 선과 엇갈리는지 */
    private static boolean crosses(Node[] row, int from, int to)
    {
        for (int a = 0; a < COLUMNS; a++)
        {
            if (row[a] == null)
            {
                continue;
            }
            for (Node child : row[a].next)
            {
                if ((a < from && child.column > to) || (a > from && child.column < to))
                {
                    return true;
                }
            }
        }
        return false;
    }

    /* 구간에서 min~max개의 층을 뽑아 층마다 스테이지 하나를 정예로 바꾼다.
       정예가 될 스테이지는 아래에서 이어지는 모든 갈림길에 다른 가지가 있어야 한다. 그래야 일반을 고를 수 있다. */
    private static void placeElites(List<List<Node>> levels, List<List<Node>> segment, int min, int max, Random random)
    {
        int want = min + random.nextInt(max - min + 1);
        // 층을 뽑는 순서에 따라 모자랄 수 있어서, 원하는 수가 될 때까지 다시 뽑는다
        for (int attempt = 0; attempt < 40; attempt++)
        {
            List<Node> placed = tryPlaceElites(levels, segment, want, random);
            if (placed.size() >= want)
            {
                return;
            }
            for (Node n : placed)
            {
                n.kind = Kind.NORMAL;
            }
        }
        tryPlaceElites(levels, segment, want, random);     // 끝내 안 되면 놓을 수 있는 만큼만 놓는다
    }

    private static List<Node> tryPlaceElites(List<List<Node>> levels, List<List<Node>> segment, int want, Random random)
    {
        List<Node> placed = new ArrayList<>();
        List<List<Node>> rows = new ArrayList<>(segment);
        Collections.shuffle(rows, random);
        for (List<Node> row : rows)
        {
            if (placed.size() == want)
            {
                break;
            }
            List<Node> options = new ArrayList<>();
            for (Node n : row)
            {
                if (hasAlternative(levels, row, n))
                {
                    options.add(n);
                }
            }
            if (!options.isEmpty())
            {
                Node pick = options.get(random.nextInt(options.size()));
                pick.kind = Kind.ELITE;
                placed.add(pick);
            }
        }
        return placed;
    }

    /* 구간의 아래쪽(보스 바로 아래 층부터)에서 1~MAX_EVENTS개의 일반 스테이지를 이벤트로 바꾼다.
       바꿨을 때 이벤트 칸을 피해 보스까지 가는 길이 사라지면 바꾸지 않는다. 그래야 전투만 하는 길이 남는다.
       첫 구간의 1층은 건너뛴다 (골드가 없는 첫 층에 상점이 있으면 쓸모가 없다). */
    private static void placeEvents(List<List<Node>> levels, List<List<Node>> segment, boolean firstSegment, Random random)
    {
        int want = 1 + random.nextInt(MAX_EVENTS);
        for (int r = segment.size() - 1; r >= (firstSegment ? 1 : 0) && want > 0; r--)
        {
            List<Node> row = segment.get(r);
            List<Node> options = new ArrayList<>(row);
            Collections.shuffle(options, random);
            for (Node n : options)
            {
                if (want > 0 && n.kind == Kind.NORMAL)
                {
                    n.kind = Kind.EVENT;
                    if (hasBattleRoute(levels))
                    {
                        want--;
                    }
                    else
                    {
                        n.kind = Kind.NORMAL;
                    }
                }
            }
        }
    }

    /* 이벤트 칸을 하나도 지나지 않고 1층에서 보스까지 가는 길이 있는지 */
    static boolean hasBattleRoute(List<List<Node>> levels)
    {
        List<Node> reach = new ArrayList<>();
        for (Node n : levels.get(0))
        {
            if (n.kind != Kind.EVENT)
            {
                reach.add(n);
            }
        }
        for (int l = 1; l < levels.size(); l++)
        {
            List<Node> nextReach = new ArrayList<>();
            for (Node p : reach)
            {
                for (Node c : p.next)
                {
                    if (c.kind != Kind.EVENT && !nextReach.contains(c))
                    {
                        nextReach.add(c);
                    }
                }
            }
            reach = nextReach;
        }
        return !reach.isEmpty();
    }

    private static boolean hasAlternative(List<List<Node>> levels, List<Node> row, Node n)
    {
        int i = levels.indexOf(row);
        if (i == 0)
        {
            return row.size() >= 2;
        }
        for (Node parent : levels.get(i - 1))
        {
            if (parent.next.contains(n) && parent.next.size() < 2)
            {
                return false;
            }
        }
        return true;
    }

    /* 아래층부터 순서대로. getLevels().get(0)이 1층이고, 줄 수는 LAST_LEVEL이다. 이벤트 칸은 일반 줄 안에 섞여 있다. */
    public List<List<Node>> getLevels()
    {
        return Collections.unmodifiableList(levels);
    }

    /* 처음 고를 수 있는 스테이지 (1층 전체) */
    public List<Node> getFirstChoices()
    {
        return Collections.unmodifiableList(levels.get(0));
    }
}
