package game;

/* 인간 속성 힘 직업(버서커). 체력을 쓰는 근접 딜러.
   패시브: 잃은 체력의 80%만큼 힘이 오른다(상한 없음). 스킬은 마나 대신 최대 체력의 일부를 소모한다.
   스킬 이름, 쿨타임, 피해와 방어도 수치는 정해지지 않아 임시로 둔 값이다. */
public class Berserker extends PartyMember
{
    static final int LOST_HEALTH_TO_STRENGTH = 80;   // 잃은 체력 중 힘이 되는 비율(%)
    static final double SKILL_RATE = 1.5;      // 광폭 일격과 포식의 일격 피해 = 힘 x 이 값 (자동 플레이로 맞춘 임시 값)

    public Berserker(String name)
    {
        super(name, 200, 0, 0, 10, 0, 5);
        setFamily(Equipment.Family.STRENGTH);
        setPassive("고행자");

        addSkill(new Skill("광폭 일격", 0, 1, Skill.Target.ENEMY)
        {
            @Override
            public String unusableReason(PartyMember user)
            {
                String why = super.unusableReason(user);
                return why != null ? why : payReason(user, 15);
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                pay(user, 15);
                target.takeDamage(user.damageOf((int) (user.getStrength() * SKILL_RATE)));
            }
        });

        addSkill(new Skill("피의 방벽", 0, 2, Skill.Target.SELF)
        {
            @Override
            public String unusableReason(PartyMember user)
            {
                String why = super.unusableReason(user);
                return why != null ? why : payReason(user, 30);
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                // 소모한 체력의 2배를 방어도로 얻는다. 내 행동이 2번 끝날 때까지(=적이 한 번 행동하는 동안) 유지된다.
                user.grantTempArmor(pay(user, 30) * 2, 2);
            }
        });

        addSkill(new Skill("포식의 일격", 0, 3, Skill.Target.ENEMY)
        {
            @Override
            public String unusableReason(PartyMember user)
            {
                String why = super.unusableReason(user);
                return why != null ? why : payReason(user, 22);
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                pay(user, 22);
                int damage = user.damageOf((int) (user.getStrength() * SKILL_RATE));
                int dealt = target.takeDamage(damage);
                target.getEffects().add(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
                user.heal(dealt * 40 / 100); // 체력에 실제로 들어간 피해량의 40% 회복 (방어도가 막은 만큼은 회복하지 못한다)
            }
        });
    }

    /* 패시브: 잃은 체력의 80%만큼 힘이 오른다 (기본 공격과 스킬 피해에 모두 반영) */
    @Override
    public int getStrength()
    {
        return super.getStrength() + (getMaxHealth() - getHealthPoint()) * LOST_HEALTH_TO_STRENGTH / 100;
    }

    /* 최대 체력의 percent%. 체력이 그만큼 남아 있어야(죽지 않아야) 쓸 수 있다 */
    private static int cost(PartyMember user, int percent)
    {
        return user.getMaxHealth() * percent / 100;
    }

    private static String payReason(PartyMember user, int percent)
    {
        int need = cost(user, percent);
        return user.getHealthPoint() > need ? null
                : "체력이 부족합니다 (소모 " + need + ", 현재 " + user.getHealthPoint() + ")";
    }

    /* 체력을 소모하고 소모한 양을 돌려준다. 방어도와 임시 방어도는 무시한다. */
    private static int pay(PartyMember user, int percent)
    {
        int amount = cost(user, percent);
        user.setHealthPoint(user.getHealthPoint() - amount);
        return amount;
    }
}
