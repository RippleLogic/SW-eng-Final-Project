package game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/* 장비 한 개. 직업마다 무기, 방어구, 장신구를 하나씩 낄 수 있고, 장비는 착용한 직업의 능력치만 바꾼다.
   - 등급은 A(가장 좋음) > B > C > D > E다.
   - 무기와 방어구는 계열(힘, 지능, 민첩)이 있어서 주 스탯이 같은 직업만 낄 수 있다. 장신구는 모든 직업이 낀다.
   - 무기: 계열의 스탯(칼, 창은 힘 / 지팡이는 지능 / 단검, 활은 민첩)이 오르고, 등급이 높으면 체력, 방어도, 마나도 오른다.
   - 방어구: 체력 또는 방어도와 계열의 스탯이 오른다. (판금 갑옷, 사슬 갑옷 / 로브 / 가죽 갑옷)
   - 장신구: 마나가 오르고, A등급이면 낀 직업의 스킬 쿨타임이 1턴 줄어든다.
   모든 수치는 임시 값이다. (처음 값의 1.5배로 올렸다: 여관의 피로도 초기화에 밀리지 않게) */
public final class Equipment
{
    public enum Grade
    {
        A, B, C, D, E;

        public String label()
        {
            return name() + "등급";
        }

        /* E = 0 ... A = 4. 수치표를 찾을 때 쓴다 */
        int tier()
        {
            return values().length - 1 - ordinal();
        }
    }

    public enum Slot
    {
        WEAPON("무기"), ARMOR("방어구"), ACCESSORY("장신구");

        private final String label;

        Slot(String label)
        {
            this.label = label;
        }

        public String label()
        {
            return label;
        }
    }

    /* 주 스탯 계열. 직업의 주 스탯이 힘이면 STRENGTH다. */
    public enum Family
    {
        STRENGTH("힘"), INTELLIGENCE("지능"), AGILITY("민첩");

        private final String label;

        Family(String label)
        {
            this.label = label;
        }

        public String label()
        {
            return label;
        }
    }

    // ---- 이름 ----
    private static final String[] ADJECTIVES = { "낡은", "평범한", "튼튼한", "정교한", "전설의" };     // E ... A
    private static final String[][] WEAPONS = {
        { "장검", "창", "전투 도끼", "철퇴" },
        { "지팡이", "마법 완드", "고서", "수정 구슬" },
        { "단검", "장궁", "쇠뇌", "쌍검" } };
    // 방어구: 이름과, 방어도를 주는 방어구(true)인지 체력을 주는 방어구(false)인지
    private static final String[][] ARMOR_NAMES = {
        { "판금 갑옷", "사슬 갑옷", "강철 흉갑" },
        { "견습 로브", "마법사 로브", "학자의 로브" },
        { "가죽 갑옷", "경갑", "사냥꾼 외투" } };
    private static final boolean[][] ARMOR_GIVES_ARMOR = {
        { true, false, true },
        { false, true, false },
        { false, true, false } };
    private static final String[] ACCESSORIES = { "반지", "목걸이", "부적", "팔찌", "귀걸이" };

    // ---- 수치 (E ... A) ----
    private static final int[] WEAPON_MAIN = { 4, 9, 15, 22, 33 };          // 무기가 올리는 계열 스탯
    private static final int[] ARMOR_AMOUNT = { 8, 15, 22, 38, 60 };        // 방어도를 주는 방어구의 방어도
    private static final int[] HEALTH_AMOUNT = { 4, 9, 15, 22, 38 };        // 체력을 주는 방어구의 체력
    private static final int[] ARMOR_STAT = { 3, 6, 9, 14, 20 };             // 방어구가 올리는 계열 스탯
    private static final int[] ACCESSORY_MANA = { 15, 30, 45, 68, 90 };     // 장신구의 마나

    private final Grade grade;
    private final Slot slot;
    private final Family family;        // 장신구는 null
    private final String name;
    private int health, armor, mana, strength, intelligence, agility;
    private boolean cooldownCut = false;

    private Equipment(Grade grade, Slot slot, Family family, String type)
    {
        this.grade = grade;
        this.slot = slot;
        this.family = family;
        this.name = ADJECTIVES[grade.tier()] + " " + type;
    }

    /* 부위, 계열(장신구는 무엇이든), 등급, 종류 번호로 장비를 만든다. 종류 번호는 그 부위의 이름 목록 안에서 고른다. */
    public static Equipment create(Slot slot, Family family, Grade grade, int variant)
    {
        int t = grade.tier();
        if (slot == Slot.ACCESSORY)
        {
            Equipment e = new Equipment(grade, slot, null, ACCESSORIES[variant % ACCESSORIES.length]);
            e.mana = ACCESSORY_MANA[t];
            e.cooldownCut = grade == Grade.A;
            return e;
        }
        int f = family.ordinal();
        if (slot == Slot.WEAPON)
        {
            Equipment e = new Equipment(grade, slot, family, WEAPONS[f][variant % WEAPONS[f].length]);
            e.addFamilyStat(WEAPON_MAIN[t]);
            // 등급이 높으면 다른 능력치도 오른다
            if (t >= 3)
            {
                boolean top = t == 4;
                switch (family)
                {
                    case STRENGTH:
                        e.health += top ? 15 : 8;
                        e.armor += top ? 8 : 0;
                        break;
                    case INTELLIGENCE:
                        e.mana += top ? 60 : 30;
                        e.health += top ? 8 : 0;
                        break;
                    default:
                        e.health += top ? 15 : 8;
                        e.mana += top ? 30 : 0;
                        break;
                }
            }
            return e;
        }
        int v = variant % ARMOR_NAMES[f].length;
        Equipment e = new Equipment(grade, slot, family, ARMOR_NAMES[f][v]);
        if (ARMOR_GIVES_ARMOR[f][v])
        {
            e.armor = ARMOR_AMOUNT[t];
        }
        else
        {
            e.health = HEALTH_AMOUNT[t];
        }
        e.addFamilyStat(ARMOR_STAT[t]);
        return e;
    }

    private void addFamilyStat(int amount)
    {
        switch (family)
        {
            case STRENGTH:     strength += amount; break;
            case INTELLIGENCE: intelligence += amount; break;
            default:           agility += amount; break;
        }
    }

    /* 등급이 정해졌을 때 무기, 방어구, 장신구 중 하나와 종류를 무작위로 골라 만든다.
       계열은 families(지금 파티의 주 스탯들) 중에서 고른다. 비어 있으면 아무 계열이나 고른다. */
    public static Equipment random(Random random, Grade grade, List<Family> families)
    {
        List<Family> pool = families.isEmpty() ? List.of(Family.values()) : families;
        Slot slot = Slot.values()[random.nextInt(Slot.values().length)];
        Family family = pool.get(random.nextInt(pool.size()));
        return create(slot, family, grade, random.nextInt(8));
    }

    public Grade getGrade()
    {
        return grade;
    }

    public Slot getSlot()
    {
        return slot;
    }

    /* 계열. 장신구는 null (모든 직업이 낀다) */
    public Family getFamily()
    {
        return family;
    }

    public String getName()
    {
        return name;
    }

    public int getHealth()
    {
        return health;
    }

    public int getArmor()
    {
        return armor;
    }

    public int getMana()
    {
        return mana;
    }

    public int getStrength()
    {
        return strength;
    }

    public int getIntelligence()
    {
        return intelligence;
    }

    public int getAgility()
    {
        return agility;
    }

    /* 낀 직업의 모든 스킬 쿨타임이 1턴 줄어드는 장신구인가 (A등급 장신구) */
    public boolean cutsCooldown()
    {
        return cooldownCut;
    }

    /* "힘 +10, 체력 +5"처럼 올려 주는 능력치 */
    public String describe()
    {
        List<String> parts = new ArrayList<>();
        add(parts, "체력", health);
        add(parts, "방어도", armor);
        add(parts, "마나", mana);
        add(parts, "힘", strength);
        add(parts, "지능", intelligence);
        add(parts, "민첩", agility);
        if (cooldownCut)
        {
            parts.add("스킬 쿨타임 -1");
        }
        return String.join(", ", parts);
    }

    private static void add(List<String> parts, String label, int value)
    {
        if (value != 0)
        {
            parts.add(label + " +" + value);
        }
    }

    /* 상점 가격 (임시 값). 상점은 B, C, D 등급만 판다. */
    public int getPrice()
    {
        switch (grade)
        {
            case A:  return 400;
            case B:  return 200;
            case C:  return 100;
            case D:  return 50;
            default: return 25;
        }
    }
}
