package game;

/* 속성 암 민첩 직업(처형인). 패시브와 스킬은 아직 비어 있다. 채울 내용은 정해지면 알려 준다. */
public class Executioner extends PartyMember
{
    public Executioner(String name)
    {
        super(name, 50, 30, 70, 30, 60, 60);
    }

    /* 민첩 수치가 그대로 합동공격 확률이다 */
    @Override
    public double getCombinedChance()
    {
        return Math.min(1.0, getAgility() / 100.0);
    }
}
