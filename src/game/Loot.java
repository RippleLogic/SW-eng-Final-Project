package game;

import java.util.List;
import java.util.Random;

/* 전투에서 이긴 뒤 얻는 보상: 골드와 장비. 모든 수치(골드 범위, 확률)는 임시 값이다.
   골드: 이긴 전투마다 무작위 개수. 장비: 일반 전투는 확률로 C등급까지, 정예 전투는 B등급까지 반드시 하나,
   보스 전투는 A등급까지 반드시 하나. 등급이 높을수록 확률이 낮다. */
public final class Loot
{
    static final double NORMAL_DROP_CHANCE = 0.35;
    // A, B, C, D, E 순서의 가중치
    static final int[] GRADE_WEIGHTS = { 5, 15, 25, 25, 30 };

    public final int gold;
    public final Equipment equipment;     // 떨어지지 않았으면 null

    private Loot(int gold, Equipment equipment)
    {
        this.gold = gold;
        this.equipment = equipment;
    }

    /* 종류별 골드 범위 [최소, 최대] */
    static int[] goldRange(StageMap.Kind kind)
    {
        switch (kind)
        {
            case BOSS:  return new int[] { 100, 150 };
            case ELITE: return new int[] { 50, 90 };
            default:    return new int[] { 20, 40 };
        }
    }

    /* 종류별로 떨어질 수 있는 가장 좋은 등급 */
    static Equipment.Grade bestGrade(StageMap.Kind kind)
    {
        switch (kind)
        {
            case BOSS:  return Equipment.Grade.A;
            case ELITE: return Equipment.Grade.B;
            default:    return Equipment.Grade.C;
        }
    }

    public static Loot roll(StageMap.Kind kind, Random random)
    {
        return roll(kind, random, List.of());
    }

    /* families: 지금 파티의 주 스탯들. 무기와 방어구는 이 계열 중에서 나온다. */
    public static Loot roll(StageMap.Kind kind, Random random, List<Equipment.Family> families)
    {
        int[] range = goldRange(kind);
        int gold = range[0] + random.nextInt(range[1] - range[0] + 1);
        boolean guaranteed = kind == StageMap.Kind.ELITE || kind == StageMap.Kind.BOSS;
        if (!guaranteed && random.nextDouble() >= NORMAL_DROP_CHANCE)
        {
            return new Loot(gold, null);
        }
        return new Loot(gold, Equipment.random(random, rollGrade(bestGrade(kind), random), families));
    }

    /* best보다 나쁜 등급 중에서 가중치대로 고른다 */
    static Equipment.Grade rollGrade(Equipment.Grade best, Random random)
    {
        Equipment.Grade[] grades = Equipment.Grade.values();
        int total = 0;
        for (int i = best.ordinal(); i < grades.length; i++)
        {
            total += GRADE_WEIGHTS[i];
        }
        int pick = random.nextInt(total);
        for (int i = best.ordinal(); i < grades.length; i++)
        {
            pick -= GRADE_WEIGHTS[i];
            if (pick < 0)
            {
                return grades[i];
            }
        }
        return grades[grades.length - 1];
    }
}
