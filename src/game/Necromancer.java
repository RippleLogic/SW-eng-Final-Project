package game;

/* 속성 암 지능 직업(네크로). 영혼 조각과 해골 병사를 쓴다.
   스킬 2개만 채웠다. 패시브(적 사망 시 기본 스탯을 아군에게 부여)와 액티브 3(해골 병사 소환)은
   아군 소환과 적 사망 감지가 필요하고 내용이 정해지지 않아 비워 뒀다.
   스킬 이름, 쿨타임, 수치는 임시로 둔 값이다. */
public class Necromancer extends PartyMember
{
    public Necromancer(String name)
    {
        super(name, 70, 0, 300, 10, 150, 10);

        // 액티브 1: 본인의 마나를 써서 아군의 체력을 회복한다 (마나 1당 체력 1)
        addSkill(new Skill("생명력 전이", 50, 1, Skill.Target.ALLY)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                ((PartyMember) target).heal(user.healOf(getManaCost()));
            }
        });

        // 액티브 2: 본인의 현재 마나 30%를 쏟아서 같은 양의 피해를 준다
        addSkill(new Skill("마력 방출", 0, 2, Skill.Target.ENEMY)
        {
            @Override
            public String unusableReason(PartyMember user)
            {
                String why = super.unusableReason(user);
                return why != null ? why : (user.getMana() > 0 ? null : "마나가 없습니다");
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                int spent = user.getMana() * 30 / 100;
                user.setMana(user.getMana() - spent);
                target.takeMagicDamage(user.damageOf(spent));
            }
        });
    }
}
