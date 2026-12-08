package game;

import java.util.List;

/* 암 속성 지능 직업(순환의 군주). 쓰러지는 적의 영혼을 모아 지능을 키우고, 파도로 적을 베며 아군을 살린다.
   패시브(수확): 적이 쓰러질 때마다 영혼 1개를 얻는다. 영혼은 한없이 쌓이고, 15개 모일 때마다 지능이 20 오른다.
   영혼은 전투가 끝나도 남는다(정해지지 않아 임시: 15개를 모으려면 여러 전투가 필요해서). */
public class Necromancer extends PartyMember
{
    static final int SOULS_PER_BONUS = 15;
    static final int INTELLIGENCE_PER_BONUS = 20;

    private int souls = 0;

    public Necromancer(String name)
    {
        super(name, 70, 0, 300, 10, 70, 10);
        setFamily(Equipment.Family.INTELLIGENCE);
        setPassive("수확");

        // 아군이든 적이든 한 명에게 지능의 50% 마법 피해를 주고, 피해량의 40%만큼 마나를 회복한다
        addSkill(new Skill("생명력 전환", 0, 2, Skill.Target.ANY)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                int damage = user.damageOf(user.getIntelligence() / 2);
                target.takeMagicDamage(damage);
                user.setMana(user.getMana() + damage * 40 / 100);
            }
        });

        // 내가 서 있는 자리에서 앞으로 파도가 퍼져 내 앞의 아군(나 포함)과 모든 적에게 닿는다.
        // 아군은 지금 가진 마나가 체력보다 많으면 (현재 마나 / 최대 마나) 비율만큼의 체력까지 회복하고, 적은 내 지능의 60% 마법 피해를 받는다.
        addSkill(new Skill("순환의 파도", 100, 5, Skill.Target.ALL_ENEMIES)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                List<PartyMember> allies = battle.getAllies();
                for (int i = 0; i <= allies.indexOf(user); i++)
                {
                    PartyMember ally = allies.get(i);
                    if (!ally.isDead() && ally.getMaxMana() > 0 && ally.getMana() > ally.getHealthPoint())
                    {
                        // 마나가 60% 남았다면 체력도 최대 체력의 60%까지만 채운다
                        int goal = ally.getMaxHealth() * ally.getMana() / ally.getMaxMana();
                        int missing = goal - ally.getHealthPoint();
                        if (missing > 0)
                        {
                            ally.heal(Math.min(missing, user.healOf(missing)));
                        }
                    }
                }
                int damage = user.damageOf(user.getIntelligence() * 60 / 100);
                for (Combatant e : battle.getEnemies())
                {
                    if (!e.isDead())
                    {
                        e.takeMagicDamage(damage);
                    }
                }
            }
        });

        // 적 하나의 공격력을 2턴 동안 60% 낮추고, 지능의 30% 마법 피해를 준다
        addSkill(new Skill("노화", 70, 3, Skill.Target.ENEMY)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                target.getEffects().add(new StatusEffect(StatusEffect.Type.ATTACK_DOWN, 0.6, 2));
                target.takeMagicDamage(user.damageOf(user.getIntelligence() * 30 / 100));
            }
        });
    }

    public int getSouls()
    {
        return souls;
    }

    /* 영혼 15개마다 지능 +20 */
    @Override
    public int getIntelligence()
    {
        return super.getIntelligence() + INTELLIGENCE_PER_BONUS * (souls / SOULS_PER_BONUS);
    }

    @Override
    public void onEnemyDied(Monster enemy)
    {
        souls++;
        if (battle != null)
        {
            battle.passiveTriggered(this, souls % SOULS_PER_BONUS == 0
                    ? "영혼 획득 (" + souls + "개): 지능 +" + INTELLIGENCE_PER_BONUS : "영혼 획득 (" + souls + "개)", enemy.getName(), souls);
        }
    }

    @Override
    public String getExtraStat()
    {
        return "영혼 " + souls;
    }
}
