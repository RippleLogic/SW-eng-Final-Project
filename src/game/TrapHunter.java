package game;

import java.util.ArrayList;
import java.util.List;

/* 인간 속성 민첩 직업(추격자). 중독과 덫으로 적을 약하게 만들고, 약해진 적을 더 세게 때린다.
   패시브(약점 포착): 디버프에 걸린 적을 기본 공격이나 스킬로 공격하면 피해가 15% 늘어난다.
   스킬의 수치는 워드 정보를 따랐다. 민첩 수치가 그대로 합동공격 확률이다. */
public class TrapHunter extends PartyMember
{
    static final int POISON_PERCENT = 50;     // 독화살 한 발(중독 1스택)의 피해 = 지능의 이 비율(%)

    public TrapHunter(String name)
    {
        super(name, 70, 30, 100, 40, 20, 50);
        setFamily(Equipment.Family.AGILITY);
        setPassive("약점 포착");

        // 화살 3발을 무작위 적에게 쏜다. 한 발마다 중독 1스택 (스택 하나는 행동을 마칠 때마다 지능의 50% 마법 피해)
        addSkill(new Skill("독화살 연사", 30, 2, Skill.Target.ALL_ENEMIES)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                for (int i = 0; i < 3; i++)
                {
                    List<Combatant> living = new ArrayList<>();
                    for (Combatant e : battle.getEnemies())
                    {
                        if (!e.isDead())
                        {
                            living.add(e);
                        }
                    }
                    if (living.isEmpty())
                    {
                        return;
                    }
                    Combatant hit = living.get(battle.getRandom().nextInt(living.size()));
                    hit.getEffects().addPoison(user.damageOf(user.getIntelligence() * POISON_PERCENT / 100), 1);
                }
            }
        });

        // 적 1명에게 표식을 남긴다. 그 적이 다음 차례에 공격하려 하면 행동이 취소되고, 힘만큼 물리 피해를 입고 기절한다.
        addSkill(new Skill("추격의 덫", 40, 3, Skill.Target.ENEMY)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                target.getEffects().add(new StatusEffect(StatusEffect.Type.TRAP, user.damageOn(target, user.getStrength()), 1));
            }
        });

        // 적의 공격력을 2턴 동안 40% 낮추고, 쓴 다음 1턴 동안 적의 공격 대상으로 지정되지 않는다
        addSkill(new Skill("전술적 후퇴", 30, 3, Skill.Target.ENEMY)
        {
            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                target.getEffects().add(new StatusEffect(StatusEffect.Type.ATTACK_DOWN, 0.4, 2));
                // 2: 쓴 차례의 끝에 하나 줄어서, 다음에 내가 행동을 마칠 때까지(= 그 사이의 적 행동 동안) 유지된다
                user.getEffects().add(new StatusEffect(StatusEffect.Type.UNTARGETABLE, 0, 2));
            }
        });
    }

    /* 패시브: 디버프에 걸린 적에게 주는 피해 +15% */
    @Override
    public int damageOn(Combatant target, int base)
    {
        int damage = super.damageOn(target, base);
        return target.getEffects().hasDebuff() ? damage * 115 / 100 : damage;
    }

    /* 민첩 수치가 그대로 합동공격 확률이다 */
    @Override
    public double getCombinedChance()
    {
        return Math.min(1.0, getAgility() / 100.0);
    }
}
