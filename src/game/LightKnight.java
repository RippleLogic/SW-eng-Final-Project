package game;

/* 성 속성 민첩 직업(발키리). 합동공격과 방어도 공유를 맡는다. */
public class LightKnight extends PartyMember
{
    static final int SPEAR_PERCENT = 80;      // 성스러운 창 피해 = (힘 + 민첩)의 이 비율(%)
    static final int PIERCE_PERCENT = 60;     // 뒤의 적이 입는 피해 = 원래 피해의 이 비율(%)

    public LightKnight(String name)
    {
        super(name, 50, 20, 150, 40, 70, 50);
        setFamily(Equipment.Family.AGILITY);
        setPassive("사기 충전");

        addSkill(new Skill("실명 일격", 30, 3, Skill.Target.ENEMY)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                target.getEffects().add(new StatusEffect(StatusEffect.Type.ATTACK_NULLIFY, 0, 2));
            }
        });

        addSkill(new Skill("성스러운 창", 40, 2, Skill.Target.ENEMY)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                int damage = user.damageOf((user.getStrength() + user.getAgility()) * SPEAR_PERCENT / 100);
                int overflow = target.takeDamage(damage);
                Combatant next = battle.enemyAfter(target);
                if (overflow > 0 && next != null)
                {
                    next.takeDamage(damage * PIERCE_PERCENT / 100); // 고른 적의 방어도를 넘으면 그 뒤의 적도 원래 피해의 60%를 입는다
                }
            }
        });

        addSkill(new Skill("전술 지휘", 50, 3, Skill.Target.ALLY)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                ((PartyMember) target).receiveEffect(
                        new StatusEffect(StatusEffect.Type.SKILL_BOOST, 0.3, 2));
            }
        });
    }

    /* 민첩 수치가 그대로 합동공격 확률이다 (민첩 50이면 50%) */
    @Override
    public double getCombinedChance()
    {
        return Math.min(1.0, getAgility() / 100.0);
    }

    /* 패시브: 합동공격 성공 시 준 피해량만큼의 방어도를 전체 아군에게 1턴 동안 부여한다 */
    @Override
    public void onCombinedAttack(int damage)
    {
        battle.passiveTriggered(this, "합동공격 피해량만큼 전체 아군에게 1턴 방어도 부여", null, damage);
        for (PartyMember ally : battle.getAllies())
        {
            if (!ally.isDead())
            {
                ally.grantTempArmor(damage, 1);
            }
        }
    }
}
