package game;

/* 속성 인간 민첩 직업(덫사냥꾼). 패시브와 스킬은 아직 비어 있다. 나중에 PDF의 추적자를 참고해 채운다. */
public class TrapHunter extends PartyMember
{
    public TrapHunter(String name)
    {
        super(name, 70, 30, 100, 40, 20, 50);
    }

    /* 민첩 수치가 그대로 합동공격 확률이다 */
    @Override
    public double getCombinedChance()
    {
        return Math.min(1.0, getAgility() / 100.0);
    }
}
