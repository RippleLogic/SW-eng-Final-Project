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
                int overflow = front.takeDamage(user.damageOf(user.getStrength() + user.getAgility()));
                Combatant next = battle.enemyAfter(front);
                if (overflow > 0 && next != null)
                {
                    next.takeDamage(overflow);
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

    /* 패시브: 합동공격 성공 시 준 피해량만큼 아군 방어도를 회복시킨다.
       최대 방어도를 넘친 양은 절반이 다음 아군에게 이어진다. */
    @Override
    public void onCombinedAttack(int damage)
    {
        if (battle != null)
        {
            battle.passiveTriggered(this, "합동공격 피해량만큼 아군 방어도 회복", null, damage);
        }
        int carry = 0;
        for (PartyMember ally : battle.getAllies())
        {
            if (ally.isDead())
            {
                continue;
            }
            int give = damage + carry;
            int gain = ally.recoverArmor(give);
            carry = (give - gain) / 2;
        }
    }
}
