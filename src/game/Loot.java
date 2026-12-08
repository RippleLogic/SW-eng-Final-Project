package game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/* 전투에서 이긴 뒤 얻는 보상: 골드와 장비. 모든 수치(골드 범위, 확률)는 임시 값이다.
   골드: 이긴 전투마다 무작위 개수. 장비: 일반 전투는 확률로 C등급까지 나오고, 정예와 보스 전투는
   A 또는 B등급 장비 3개를 보여 주고 하나를 고르게 한다(각각 A가 될 확률 40%).
   그 밖에는 등급이 높을수록 확률이 낮다. 마지막 보스(15층)를 이기면 보상이 없다(Run에서 굴리지 않는다). */
public final class Loot
{
    static final double NORMAL_DROP_CHANCE = 0.35;
    static final double ELITE_A_CHANCE = 0.40;     // 정예와 보스 보상 후보가 A등급일 확률 (아니면 B)
    static final int ELITE_CHOICES = 3;
    // A, B, C, D, E 순서의 가중치
    static final int[] GRADE_WEIGHTS = { 5, 15, 25, 25, 30 };

    public final int gold;
    public final Equipment equipment;     // 떨어지지 않았거나 정예 보상이면 null
    public final List<Equipment> choices; // 정예 보상: 이 중 하나를 고른다. 아니면 빈 목록

    private Loot(int gold, Equipment equipment, List<Equipment> choices)
    {
        this.gold = gold;
        this.equipment = equipment;
        this.choices = choices;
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
            case ELITE: return Equipment.Grade.A;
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
        if (kind == StageMap.Kind.ELITE || kind == StageMap.Kind.BOSS)
        {
            return new Loot(gold, null, eliteChoices(random, families));
        }
        if (random.nextDouble() >= NORMAL_DROP_CHANCE)
        {
            return new Loot(gold, null, List.of());
        }
        return new Loot(gold, Equipment.random(random, rollGrade(bestGrade(kind), random), families), List.of());
    }

    /* 정예와 보스 보상 후보 3개. 서로 같은 장비는 겹치지 않게 뽑는다. */
    private static List<Equipment> eliteChoices(Random random, List<Equipment.Family> families)
    {
        List<Equipment> list = new ArrayList<>();
        for (int tries = 0; list.size() < ELITE_CHOICES && tries < 200; tries++)
        {
            Equipment.Grade grade = random.nextDouble() < ELITE_A_CHANCE ? Equipment.Grade.A : Equipment.Grade.B;
            Equipment item = Equipment.random(random, grade, families);
            boolean same = false;
            for (Equipment other : list)
            {
                same |= other.getName().equals(item.getName()) && other.getGrade() == item.getGrade();
            }
            if (!same)
            {
                list.add(item);
            }
        }
        return list;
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
