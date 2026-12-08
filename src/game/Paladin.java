package game;

/* 성 속성 힘 직업(성기사). 방어도가 높고 아군을 지킨다. */
public class Paladin extends PartyMember
{
    private PartyMember guarded = null;

    public Paladin(String name)
    {
        super(name, 10, 90, 100, 50, 10, 0);
        setFamily(Equipment.Family.STRENGTH);
        setPassive("빛의 가호");

        addSkill(new Skill("심판", 20, 2, Skill.Target.ENEMY)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                target.getEffects().add(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
            }
        });

        addSkill(new Skill("지혜의 가호", 30, 3, Skill.Target.ALLY)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                ((PartyMember) target).receiveEffect(
                        new StatusEffect(StatusEffect.Type.INTELLIGENCE_UP, 0.5, 2));
            }
        });

        addSkill(new Skill("신념의 파도", 40, 4, Skill.Target.ALL_ENEMIES)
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
