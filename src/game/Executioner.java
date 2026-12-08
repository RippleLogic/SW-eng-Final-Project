package game;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/* 암 속성 민첩 직업(공허 아귀). 적을 겁먹게 만들고, 약해진 적을 마법으로 베어 낸다.
   패시브(공포 감지): 피해를 준 적의 남은 체력이 방어도를 포함한 전체의 30% 이하로 떨어지면 힘이 30 오른다.
   적 한 명당 한 번, 그 전투가 끝날 때까지 쌓인다(지속 시간은 정해지지 않아 임시). 민첩 수치가 그대로 합동공격 확률이다.
   "공포" 상태는 기절과 같은 효과다(isStunned가 둘 다 true). 화면 효과만 달라야 해서 기록에는 "FEAR"로 남는다. */
public class Executioner extends PartyMember
{
    static final int STRENGTH_BONUS = 30;

    private final Set<Monster> triggered = new HashSet<>();   // 이미 힘이 오른 적

    public Executioner(String name)
    {
        super(name, 50, 30, 70, 30, 60, 60);
        setFamily(Equipment.Family.AGILITY);
        setPassive("공포 감지");

        // 본인을 뺀 아군에게 미끼를 던져 둔다. 다음에 행동하는 적의 공격이 그 아군에게 몰리고 피해는 40%만 받는다. 그 적은 2턴 공포.
        addSkill(new Skill("심연 속 미끼", 25, 2, Skill.Target.OTHER_ALLY)
        {
            @Override
            public String unusableReason(PartyMember user)
            {
                String why = super.unusableReason(user);
                if (why != null || battle == null)
                {
                    return why;
                }
                for (PartyMember p : battle.getAllies())
                {
                    if (p != user && !p.isDead())
                    {
                        return null;
                    }
                }
                return "미끼를 줄 아군이 없습니다";
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                for (PartyMember p : battle.getAllies())
                {
                    p.getEffects().clear(StatusEffect.Type.BAIT);   // 미끼는 한 번에 하나
                }
                target.getEffects().add(new StatusEffect(StatusEffect.Type.BAIT, 0, 2));
            }
        });

        // 디버프에 걸린 적 바로 옆의 다른 적에게 공포를 1턴 준다 (이번에 퍼뜨린 공포는 다시 퍼지지 않는다)
        addSkill(new Skill("커져나가는 공포", 30, 4, Skill.Target.ALL_ENEMIES)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                List<Combatant> enemies = battle.getEnemies();
                List<Combatant> spread = new ArrayList<>();
                for (int i = 0; i < enemies.size(); i++)
                {
                    if (!enemies.get(i).isDead() && enemies.get(i).getEffects().hasDebuff())
                    {
                        for (int near : new int[] { i - 1, i + 1 })
                        {
                            if (near >= 0 && near < enemies.size() && !enemies.get(near).isDead() && !spread.contains(enemies.get(near)))
                            {
                                spread.add(enemies.get(near));
                            }
                        }
                    }
                }
                for (Combatant e : spread)
                {
                    e.getEffects().add(new StatusEffect(StatusEffect.Type.FEAR, 0, 1));
                }
            }
        });

        // 지능만큼 마법 피해. 대상의 디버프 1개마다 피해가 40%씩 곱해서 늘어난다
        addSkill(new Skill("공허 포식", 20, 2, Skill.Target.ENEMY)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                double scale = Math.pow(1.4, target.getEffects().debuffCount());
                target.takeMagicDamage((int) (user.damageOf(user.getIntelligence()) * scale));
            }
        });
    }

    @Override
    public int getStrength()
    {
        return super.getStrength() + STRENGTH_BONUS * triggered.size();
    }

    @Override
    public void onDamageDealt(Combatant target)
    {
        if (!(target instanceof Monster) || triggered.contains(target))
        {
            return;
        }
        Monster m = (Monster) target;
        // (남은 체력 + 방어도)가 (최대 체력 + 최대 방어도)의 30% 이하
        if ((m.getHealth() + m.getArmor()) * 100 <= (m.getMaxHealth() + m.getMaxArmor()) * 30)
        {
            triggered.add(m);
            if (battle != null)
            {
                battle.passiveTriggered(this, "적의 남은 체력이 30% 이하: 힘 +" + STRENGTH_BONUS, m.getName(), STRENGTH_BONUS);
            }
        }
    }

    @Override
    public void endBattle()
    {
        triggered.clear();
        super.endBattle();
    }

    /* 민첩 수치가 그대로 합동공격 확률이다 */
    @Override
    public double getCombinedChance()
    {
        return Math.min(1.0, getAgility() / 100.0);
    }
}
