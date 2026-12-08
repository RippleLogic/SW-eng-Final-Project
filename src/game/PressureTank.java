package game;

import java.util.ArrayList;
import java.util.List;

/* 암 속성 힘 직업(심연체). 공허 장판으로 버티는 탱커.
   패시브(공허 장판): 이 파티원이 행동을 마칠 때마다(기절해도) 장판 범위 안의 적(앞에서부터 fieldRange명)에게 마법 피해를 주고,
   준 피해의 20%만큼 회복한다. 적이 많이 걸릴수록 피해 합계가 커져 회복도 늘어난다.
   그 회복량은 이 직업 전용 자원 "정신력"으로도 쌓이고, 스킬이 소모한다. 정신력은 마나와 따로 계산하고 능력치 밑에 숫자로 보인다.
   스킬의 수치(쿨타임, 피해량)는 정해지지 않아 임시로 둔 값이다. */
public class PressureTank extends PartyMember
{
    private static final int MAX_RANGE = 3;
    static final double FIELD_RATE = 1.0;      // 장판 피해 = 지능 x 이 값 (자동 플레이로 맞춘 임시 값)

    private int fieldRange = 1;   // 장판이 닿는 적의 수
    private int spirit = 0;       // 정신력: 장판으로 회복한 양이 쌓이는 전용 자원

    public PressureTank(String name)
    {
        super(name, 100, 50, 150, 10, 30, 0);
        setFamily(Equipment.Family.STRENGTH);
        setPassive("공허 장판");

        // 정신력의 30%를 소모해 같은 양의 마나를 회복한다
        addSkill(new Skill("정신력 흡수", 0, 2, Skill.Target.SELF)
        {
            @Override
            public String unusableReason(PartyMember user)
            {
                String why = super.unusableReason(user);
                return why != null ? why : (spirit * 30 / 100 > 0 ? null : "정신력이 부족합니다 (현재 " + spirit + ")");
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                int spent = spirit * 30 / 100;
                spirit -= spent;
                user.setMana(user.getMana() + spent);
            }
        });

        // 정신력의 40%를 소모해 같은 양만큼 지능을 3턴 동안 올린다
        addSkill(new Skill("정신력 압축", 0, 3, Skill.Target.SELF)
        {
            @Override
            public String unusableReason(PartyMember user)
            {
                String why = super.unusableReason(user);
                return why != null ? why : (spirit * 40 / 100 > 0 ? null : "정신력이 부족합니다 (현재 " + spirit + ")");
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                // 지능 효과는 비율이라 원래 지능으로 나눈다
                int spent = spirit * 40 / 100;
                spirit -= spent;
                user.receiveEffect(new StatusEffect(StatusEffect.Type.INTELLIGENCE_UP,
                        (double) spent / user.getBaseIntelligence(), 3));
            }
        });

        addSkill(new Skill("공허 물결", 100, 3, Skill.Target.SELF)
        {
            @Override
            public String unusableReason(PartyMember user)
            {
                String why = super.unusableReason(user);
                return why != null ? why : (fieldRange < MAX_RANGE ? null : "장판이 이미 최대 범위입니다");
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                fieldRange++;
            }
        });
    }

    public int getFieldRange()
    {
        return fieldRange;
    }

    public int getSpirit()
    {
        return spirit;
    }

    @Override
    public String getExtraStat()
    {
        return "정신력 " + spirit;
    }

    /* 패시브: 공허 장판. 피해는 지능만큼의 마법 피해다. 탱커가 기절해도 발동한다. */
    @Override
    public void onTurnEnd()
    {
        if (battle == null || isDead())
        {
            return;
        }
        List<Combatant> hit = new ArrayList<>();
        for (Combatant e : battle.getEnemies())
        {
            if (!e.isDead() && hit.size() < fieldRange)
            {
                hit.add(e);
            }
        }
        int each = damageOf((int) (getIntelligence() * FIELD_RATE));
        for (Combatant e : hit)
        {
            e.takeMagicDamage(each);
        }
        int total = each * hit.size();
        int healed = total * 20 / 100;
        if (total > 0)
        {
            heal(healed);
            spirit += healed;
            battle.passiveTriggered(this, "공허 장판 지속 피해(" + hit.size() + "명)로 체력 회복, 정신력 획득", null, total);
        }
    }

    @Override
    public void endBattle()
    {
        fieldRange = 1;
        spirit = 0;
        super.endBattle();
    }
}
