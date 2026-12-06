package game;

import java.util.HashSet;
import java.util.Set;

/* 암 속성 민첩 직업(공허 아귀). 패시브만 정해졌고 스킬은 아직 없다.
   패시브(공포 감지): 피해를 준 적의 남은 체력이 방어도를 포함한 전체의 30% 이하로 떨어지면 힘이 20 오른다.
   적 한 명당 한 번, 그 전투가 끝날 때까지 쌓인다(지속 시간은 정해지지 않아 임시). 민첩 수치가 그대로 합동공격 확률이다. */
public class Executioner extends PartyMember
{
    static final int STRENGTH_BONUS = 20;

    private final Set<Monster> triggered = new HashSet<>();   // 이미 힘이 오른 적

    public Executioner(String name)
    {
        super(name, 50, 30, 70, 30, 60, 60);
        setPassive("공포 감지");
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
