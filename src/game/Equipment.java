package game;

/* 장비 한 개. 등급은 A(가장 좋음) > B > C > D > E다.
   shortcut: 부위와 올려 주는 스탯은 아직 정해지지 않아 등급만 있다. 정해지면 부위와 효과를 여기에 더하고 착용을 만든다. */
public final class Equipment
{
    public enum Grade
    {
        A, B, C, D, E;

        public String label()
        {
            return name() + "등급";
        }
    }

    private final Grade grade;

    public Equipment(Grade grade)
    {
        this.grade = grade;
    }

    public Grade getGrade()
    {
        return grade;
    }

    public String getName()
    {
        return grade.label() + " 장비";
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
