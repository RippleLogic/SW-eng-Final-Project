package game;

/* 속성 A 민첩 직업(경장갑 기사). 합동공격과 방어도 공유를 맡는다. */
public class LightKnight extends PartyMember
{
    public LightKnight(String name)
    {
        super(name, 50, 20, 150, 20, 70, 50);

        addSkill(new Skill("실명 일격", 30, 3)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                Combatant front = battle.frontEnemy();
                if (front != null)
                {
                    front.getEffects().add(new StatusEffect(StatusEffect.Type.ATTACK_NULLIFY, 0, 2));
                }
            }
        });

        addSkill(new Skill("관통 찌르기", 40, 2)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                Combatant front = battle.frontEnemy();
                if (front == null)
                {
                    return;
                }
                int damage = user.damageOf(user.getStrength() + user.getAgility());
                int overflow = front.takeDamage(damage);
                Combatant next = battle.enemyAfter(front);
                if (overflow > 0 && next != null)
                {
                    next.takeDamage(damage); // 방어도를 넘으면 뒤의 적도 똑같은 피해를 입는다
                }
            }
        });

        addSkill(new Skill("전술 지휘", 50, 3)
        {
            @Override
            public boolean targetsAlly()
            {
                return true;
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                ((PartyMember) target).receiveEffect(
                        new StatusEffect(StatusEffect.Type.SKILL_BOOST, 0.3, 2));
            }
        });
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
