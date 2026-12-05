package game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/* 스테이지 번호에 맞는 적 구성을 만든다. 목록 앞쪽이 전열이다.
   1~4는 일반 스테이지, 5는 보스 스테이지다. */
public final class StageFactory
{
    static final double ELITE_CHANCE = 0.4;     // 일반 스테이지에서 정예가 등장할 확률 (최대 1마리)
    static final int BOSS_STAGE = 5;

    private StageFactory()
    {
    }

    /* 일반 스테이지는 1스테이지가 적 2마리, 그 뒤는 3마리. 정예가 나오면 일반 몬스터 1마리 대신 맨 뒤에 선다.
       보스 스테이지는 보스 혼자 나온다. */
    public static List<Monster> create(int stage, Random random)
    {
        if (stage < 1 || stage > Run.LAST_STAGE)
        {
            throw new IllegalArgumentException("없는 스테이지: " + stage);
        }
        if (stage == BOSS_STAGE)
        {
            return new ArrayList<>(List.of(new MidBoss1()));
        }
        int size = stage == 1 ? 2 : 3;
        boolean elite = random.nextDouble() < ELITE_CHANCE;

        // 전투 기록은 이름으로 대상을 구분하므로 일반 몬스터는 종류가 겹치지 않게 뽑는다
        List<Supplier<Monster>> normals = new ArrayList<>(List.of(NormalMob1::new, NormalMob2::new, NormalMob3::new));
        Collections.shuffle(normals, random);

        List<Monster> monsters = new ArrayList<>();
        for (int i = 0; i < (elite ? size - 1 : size); i++)
        {
            monsters.add(normals.get(i).get());
        }
        if (elite)
        {
            monsters.add(new EliteMob1());
        }
        return monsters;
    }
}
