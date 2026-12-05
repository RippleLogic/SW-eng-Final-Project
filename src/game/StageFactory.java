package game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/* 지도의 스테이지 하나에 맞는 적 구성을 만든다. 목록 앞쪽이 전열이다.
   일반: 일반 몬스터만. 정예: 정예 1마리가 맨 뒤에 서고 일반 몬스터가 앞을 채운다. 보스: 보스 혼자. */
public final class StageFactory
{
    private static final List<Supplier<Monster>> NORMALS = List.of(NormalMob1::new, NormalMob2::new, NormalMob3::new);
    private static final List<Supplier<Monster>> ELITES = List.of(EliteMob1::new);   // 정예를 늘리려면 여기에 추가

    private StageFactory()
    {
    }

    /* 1층은 적 2마리, 그 뒤는 3마리. */
    public static List<Monster> create(StageMap.Node node, Random random)
    {
        if (node.getKind() == StageMap.Kind.REST)
        {
            throw new IllegalArgumentException("정비 스테이지에는 적이 없다");
        }
        if (node.getKind() == StageMap.Kind.BOSS)
        {
            // shortcut: 보스는 MidBoss1 하나뿐이라 5, 10, 15층이 같은 보스다, 보스를 더 만들면 층에 따라 고른다
            return new ArrayList<>(List.of(new MidBoss1()));
        }

        int size = node.getLevel() == 1 ? 2 : 3;
        boolean strong = node.getKind() == StageMap.Kind.ELITE;

        // 전투 기록은 이름으로 대상을 구분하므로 일반 몬스터는 종류가 겹치지 않게 뽑는다
        List<Supplier<Monster>> normals = new ArrayList<>(NORMALS);
        Collections.shuffle(normals, random);

        List<Monster> monsters = new ArrayList<>();
        for (int i = 0; i < (strong ? size - 1 : size); i++)
        {
            monsters.add(normals.get(i).get());
        }
        if (strong)
        {
            monsters.add(ELITES.get(random.nextInt(ELITES.size())).get());
        }
        return monsters;
    }
}
