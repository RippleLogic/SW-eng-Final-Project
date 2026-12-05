package game;

import java.util.ArrayList;
import java.util.List;

/* 속성 암 힘 직업(압력솥 탱커). 지속 피해 장판으로 버티는 탱커.
   패시브: 이 파티원이 행동을 마칠 때마다 장판 범위 안의 적(앞에서부터 fieldRange명)에게 마법 피해를 주고,
   준 피해의 20%만큼 회복한다. 적이 많이 걸릴수록 피해 합계가 커져 회복도 늘어난다. 회복한 양은 absorbed에 쌓인다.
   스킬 이름, 쿨타임, 피해량 수치는 정해지지 않아 임시로 둔 값이다. */
public class PressureTank extends PartyMember
{
    private static final int MAX_RANGE = 3;

    private int fieldRange = 1;   // 장판이 닿는 적의 수
    private int absorbed = 0;     // 장판으로 흡수해서 아직 쓰지 않은 체력

    public PressureTank(String name)
    {
        super(name, 100, 50, 150, 10, 30, 0);

        addSkill(new Skill("마나 환원", 0, 2, Skill.Target.SELF)
        {
            @Override
            public String unusableReason(PartyMember user)
            {
                String why = super.unusableReason(user);
                return why != null ? why : (absorbed > 0 ? null : "흡수한 체력이 없습니다 (장판으로 피해를 줘야 쌓입니다)");
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                user.setMana(user.getMana() + absorbed);   // 흡수한 체력만큼 마나 회복
                absorbed = 0;
            }
        });

        addSkill(new Skill("지능 압축", 0, 3, Skill.Target.SELF)
        {
            @Override
            public String unusableReason(PartyMember user)
            {
                String why = super.unusableReason(user);
                return why != null ? why : (absorbed > 0 ? null : "흡수한 체력이 없습니다 (장판으로 피해를 줘야 쌓입니다)");
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                // 흡수한 체력만큼 지능이 오른다 (3턴). 지능 효과는 비율이라 원래 지능으로 나눈다.
                user.receiveEffect(new StatusEffect(StatusEffect.Type.INTELLIGENCE_UP,
                        (double) absorbed / user.getBaseIntelligence(), 3));
                absorbed = 0;
            }
        });

        addSkill(new Skill("장판 확장", 100, 3, Skill.Target.SELF)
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

    public int getAbsorbed()
    {
        return absorbed;
    }

    /* 패시브: 장판. 피해는 지능의 절반인 마법 피해다. 탱커가 기절해도 발동한다. */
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
        int each = damageOf(getIntelligence() / 2);
        for (Combatant e : hit)
        {
            e.takeMagicDamage(each);
        }
        int total = each * hit.size();
        int healed = total * 20 / 100;
        if (total > 0)
        {
            heal(healed);
            absorbed += healed;
            battle.passiveTriggered(this, "장판 지속 피해(" + hit.size() + "명)로 체력 흡수", null, total);
        }
    }

    @Override
    public void endBattle()
    {
        fieldRange = 1;
        absorbed = 0;
        super.endBattle();
    }
}
