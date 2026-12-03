package game;

/* 속성 A 힘 직업(팔라딘). 방어도가 높고 아군을 지킨다. */
public class Paladin extends PartyMember
{
    private PartyMember guarded = null;

    public Paladin(String name)
    {
        super(name, 10, 90, 100, 50, 10, 0);

        addSkill(new Skill("방패 강타", 20, 2)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                Combatant front = battle.frontEnemy();
                if (front != null)
                {
                    front.getEffects().add(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
                }
            }
        });

        addSkill(new Skill("지혜의 가호", 30, 3)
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
                        new StatusEffect(StatusEffect.Type.INTELLIGENCE_UP, 0.5, 2));
            }
        });

        addSkill(new Skill("탈진의 일갈", 40, 4)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                for (Combatant e : battle.getEnemies())
                {
                    if (!e.isDead())
                    {
                        e.getEffects().add(new StatusEffect(StatusEffect.Type.ATTACK_DOWN, 0.3, 2));
                    }
                }
            }
        });
    }

    /* 패시브 대상 지정. 전투 시작 전에 호출한다. */
    public void guard(PartyMember ally)
    {
        guarded = ally;
    }

    /* 패시브: 지정한 아군의 체력으로 들어오는 피해를 대신 받는다 */
    @Override
    public void onBattleStart(Battle battle)
    {
        if (guarded != null && guarded != this)
        {
            guarded.setProtector(this);
        }
    }
}
