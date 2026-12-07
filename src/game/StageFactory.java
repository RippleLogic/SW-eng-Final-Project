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
                return new ArrayList<>(List.of(new ZealotEnforcer(), new Inquisitor()));   // 앞쪽이 전열
            }
            return new ArrayList<>(List.of(node.getLevel() == 5 ? new CorpseRam() : new FinalBoss()));
        }

        int size = node.getLevel() == 1 ? 2 : 3;
        int eliteCount = node.getKind() == StageMap.Kind.ELITE ? 1 + (node.getLevel() - 1) / 5 : 0;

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
        return monsters;
    }
}
