package game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/* 지도의 스테이지 하나에 맞는 적 구성을 만든다. 목록 앞쪽이 전열이다.
   일반: 일반 몬스터만. 정예: 1~5층 1마리, 6~10층 2마리, 11~15층 3마리이고 남는 자리는 일반 몬스터가 채운다.
   전열 정예는 맨 앞, 후열 정예는 맨 뒤에 선다. 보스: 보스만 나온다 (10층은 2명). */
public final class StageFactory
{
    private static final List<NormalMob.Kind> NORMALS = List.of(NormalMob.Kind.values());   // 일반 몬스터를 늘리려면 NormalMob.Kind에 추가
    private static final List<EliteMob.Kind> ELITES = List.of(EliteMob.Kind.values());   // 정예를 늘리려면 EliteMob.Kind에 추가

    private StageFactory()
    {
    }

    // 난이도 (자동 플레이 250판으로 맞춘 값): 일반 몬스터는 처음부터 체력 1.8배, 피해 1.6배이고, 한 층 오를 때마다 체력 +8%, 피해 +6%씩 더 강해진다.
    // 정예는 일반 배율에 체력 1.4배, 피해 1.25배를 더 곱하고 방어도 25로 시작한다. 보스는 층별 배율을 따로 둔다. 모두 조정하기 쉽도록 한곳에 모았다.
    static final double NORMAL_HP = 1.8;
    static final double NORMAL_DAMAGE = 1.6;
    static final double HP_PER_FLOOR = 0.08;
    static final double DAMAGE_PER_FLOOR = 0.06;
    static final double ELITE_HP = 1.4;         // 정예는 일반 몬스터 배율에 이 배율을 더 곱한다
    static final double ELITE_DAMAGE = 1.25;
    static final int ELITE_ARMOR = 25;          // 정예는 이 방어도를 가지고 전투를 시작한다
    static final int MAX_ELITES_PER_STAGE = 2;     // 한 정예 스테이지에 동시에 나오는 정예의 최대 수
    // 보스별 {체력 배율, 피해 배율}: 5층, 10층(둘이 함께 나온다), 15층
    static final double[] BOSS_5 = { 2.0, 2.25 };
    static final double[] BOSS_10 = { 1.0, 1.5 };
    static final double[] BOSS_15 = { 1.6, 2.025 };

    /* 층과 등급에 맞게 체력과 피해를 키운다 */
    private static List<Monster> scaled(List<Monster> monsters, int level)
    {
        for (Monster m : monsters)
        {
            double floorHp = NORMAL_HP * (1 + HP_PER_FLOOR * (level - 1));
            double floorDamage = NORMAL_DAMAGE * (1 + DAMAGE_PER_FLOOR * (level - 1));
            switch (m.getGrade())
            {
                case ELITE:
                    m.scale(floorHp * ELITE_HP, floorDamage * ELITE_DAMAGE);
                    ((Monster) m).gainArmor(ELITE_ARMOR);
                    break;
                case NORMAL:
                    m.scale(floorHp, floorDamage);
                    break;
                default:
                    double[] boss = level == 5 ? BOSS_5 : level == 10 ? BOSS_10 : BOSS_15;
                    m.scale(boss[0], boss[1]);
                    break;
            }
        }
        return monsters;
    }

    /* 1층은 적 2마리, 그 뒤는 3마리. */
    public static List<Monster> create(StageMap.Node node, Random random)
    {
        if (node.getKind() == StageMap.Kind.EVENT)
        {
            throw new IllegalArgumentException("이벤트 스테이지에는 적이 없다");
        }
        if (node.getKind() == StageMap.Kind.BOSS)
        {
            if (node.getLevel() == 10)
            {
                return scaled(new ArrayList<>(List.of(new ZealotEnforcer(), new Inquisitor())), node.getLevel());   // 앞쪽이 전열
            }
            return scaled(new ArrayList<>(List.of(node.getLevel() == 5 ? new CorpseRam() : new FinalBoss())), node.getLevel());
        }

        int size = node.getLevel() == 1 ? 2 : 3;
        // 정예 스테이지의 정예 수: 1~5층 1마리, 6층부터는 2마리 (남는 자리는 일반 몬스터)
        int eliteCount = node.getKind() == StageMap.Kind.ELITE ? Math.min(MAX_ELITES_PER_STAGE, 1 + (node.getLevel() - 1) / 5) : 0;

        // 전투 기록은 이름으로 대상을 구분하므로 일반 몬스터는 종류가 겹치지 않게 뽑는다
        List<NormalMob.Kind> kinds = new ArrayList<>(NORMALS);
        Collections.shuffle(kinds, random);

        // 뒤섞은 뒤 역할 순서(탱커, 근접, 원거리, 서포터)로 세운다. 탱커가 맨 앞, 서포터가 맨 뒤(후열)가 된다.
        List<NormalMob> normals = new ArrayList<>();
        for (int i = 0; i < size - eliteCount; i++)
        {
            normals.add(new NormalMob(kinds.get(i)));
        }
        normals.sort(Comparator.comparing(NormalMob::getRole));

        List<Monster> monsters = new ArrayList<>(normals);
        // 정예는 층과 상관없이 무작위로, 한 전투 안에서는 겹치지 않게 뽑는다
        List<EliteMob.Kind> elites = new ArrayList<>(ELITES);
        Collections.shuffle(elites, random);
        int front = 0;
        for (EliteMob.Kind kind : elites.subList(0, eliteCount))
        {
            if (kind.isFront())
            {
                monsters.add(front++, new EliteMob(kind));
            }
            else
            {
                monsters.add(new EliteMob(kind));
            }
        }
        return scaled(monsters, node.getLevel());
    }
}
