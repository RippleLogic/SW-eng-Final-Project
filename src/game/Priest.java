package game;

/* 속성 A 지능 직업(사제). 치유와 지원을 맡는다. */
public class Priest extends PartyMember
{
    private int passiveCooldown = 0;

    public Priest(String name)
    {
        super(name, 50, 10, 300, 20, 100, 5);

        addSkill(new Skill("치유", 30, 1)
        {
            @Override
            public boolean targetsAlly()
            {
                return true;
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                PartyMember ally = (PartyMember) target;
                // 최대 체력의 25% + 지능의 40%
                ally.heal(user.healOf(ally.getMaxHealth() / 4 + user.getIntelligence() * 4 / 10));
            }
        });

        addSkill(new Skill("마나의 기도", 60, 3)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                for (PartyMember ally : battle.getAllies())
                {
                    if (ally != user && !ally.isDead())
                    {
                        // 최대 마나의 30% + 사제 지능의 30%
                        ally.setMana(ally.getMana() + ally.getMaxMana() * 3 / 10 + user.getIntelligence() * 3 / 10);
                    }
                }
            }
        });

        addSkill(new Skill("축복의 함성", 80, 4)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                for (PartyMember ally : battle.getAllies())
                {
                    if (!ally.isDead())
                    {
                        ally.receiveEffect(new StatusEffect(StatusEffect.Type.DAMAGE_UP, 0.3, 1));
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
