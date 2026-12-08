package game;

/* 성 속성 지능 직업(수호자). 치유와 지원을 맡는다. */
public class Priest extends PartyMember
{
    private int passiveCooldown = 0;

    public Priest(String name)
    {
        super(name, 50, 10, 300, 20, 100, 5);
        setFamily(Equipment.Family.INTELLIGENCE);
        setPassive("정화");

        addSkill(new Skill("치유의 기도", 30, 3, Skill.Target.ALL_ALLIES)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                for (PartyMember ally : battle.getAllies())
                {
                    if (!ally.isDead())
                    {
                        // 아군 각각 최대 체력의 20% + 수호자 지능의 30%
                        ally.heal(user.healOf(ally.getMaxHealth() / 5 + user.getIntelligence() * 3 / 10));
                    }
                }
            }
        });

        addSkill(new Skill("마나의 기도", 60, 3, Skill.Target.ALL_ALLIES)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                for (PartyMember ally : battle.getAllies())
                {
                    if (!ally.isDead())
                    {
                        // 최대 마나의 30% + 수호자 지능의 20%
                        ally.setMana(ally.getMana() + ally.getMaxMana() * 3 / 10 + user.getIntelligence() * 2 / 10);
                    }
                }
            }
        });

        addSkill(new Skill("축복의 기도", 80, 4, Skill.Target.ALL_ALLIES)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                for (PartyMember ally : battle.getAllies())
                {
                    if (!ally.isDead())
                    {
                        ally.receiveEffect(new StatusEffect(StatusEffect.Type.DAMAGE_UP, 0.4, 2));
                    }
                }
            }
        });
    }

    /* 패시브: 아군이 피해를 받은 직후의 디버프를 해제한다 (3턴에 1번) */
    @Override
    protected boolean blocksDebuff(PartyMember victim)
    {
        if (passiveCooldown > 0)
        {
            return false;
        }
        passiveCooldown = 3;
        if (battle != null)
        {
            battle.passiveTriggered(this, "피해 직후의 디버프 해제", victim.getName(), 0);
        }
        return true;
    }

    @Override
    public void endBattle()
    {
        passiveCooldown = 0;
        super.endBattle();
    }

    @Override
    public void endTurn()
    {
        if (passiveCooldown > 0)
        {
            passiveCooldown--;
        }
        super.endTurn();
    }
}
