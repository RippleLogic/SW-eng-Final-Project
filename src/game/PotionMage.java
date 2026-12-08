package game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/* 인간 속성 지능 직업(다락방 의사). 물약을 만들어 보관하고, 던져서 쓴다.
   패시브(실험용 물약): 자기 차례가 올 때마다 무작위 효과의 물약을 하나 만들어 보관한다. 최대 5개까지 들고 있을 수 있다.
   기본 공격: 먼저 만든 물약을 한 개 던진다 (BattleSession.throwPotion). 물약이 없으면 보통 기본 공격이다.
   물약은 전투가 끝나도 그대로 들고 있는다.
   물약 효과의 비율(공격력 증가와 감소 30%)과 중독의 지속 턴은 정해지지 않아 임시로 둔 값이다. */
public class PotionMage extends PartyMember
{
    static final int MAX_POTIONS = 5;
    static final int POISON_PERCENT = 15;     // 중독 물약 한 스택의 피해 = 지능의 이 비율(%) (폭포수는 1.5배)
    static final double ATTACK_RATE = 0.4;   // 공격력 강화와 감소 물약의 비율 (자동 플레이로 맞춘 임시 값)

    /* 물약 종류. 이로운 물약은 아군에게, 해로운 물약은 적에게 던진다. */
    public enum Potion
    {
        HEAL("회복", false),
        CLEANSE("디버프 제거", false),
        ATTACK_UP("공격력 강화", false),
        DAMAGE("마법 피해", true),
        STUN("기절", true),
        ATTACK_DOWN("공격력 감소", true),
        POISON("중독", true);

        private final String label;
        private final boolean harmful;

        Potion(String label, boolean harmful)
        {
            this.label = label;
            this.harmful = harmful;
        }

        public String label()
        {
            return label;
        }

        public boolean isHarmful()
        {
            return harmful;
        }
    }

    private final List<Potion> potions = new ArrayList<>();   // 먼저 만든 물약이 앞

    public PotionMage(String name)
    {
        super(name, 50, 40, 150, 0, 150, 30);
        setFamily(Equipment.Family.INTELLIGENCE);
        setPassive("실험용 물약");

        addSkill(new Skill("맛있는 물", 50, 4, Skill.Target.SELF)
        {
            @Override
            public String unusableReason(PartyMember user)
            {
                String why = super.unusableReason(user);
                return why != null ? why : fullReason();
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                brew(battle.getRandom(), false);   // 이로운 물약
            }
        });

        addSkill(new Skill("맛없는 물", 50, 4, Skill.Target.SELF)
        {
            @Override
            public String unusableReason(PartyMember user)
            {
                String why = super.unusableReason(user);
                return why != null ? why : fullReason();
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
                brew(battle.getRandom(), true);    // 해로운 물약
            }
        });

        // 보관 중인 물약을 모두, 물약마다 대상을 골라 던진다. 회복량과 피해량은 1.5배, 효과의 턴 수는 2배
        addSkill(new Skill("폭포수", 70, 3, Skill.Target.ALL_ENEMIES)
        {
            @Override
            public String unusableReason(PartyMember user)
            {
                String why = super.unusableReason(user);
                return why != null ? why : (potions.isEmpty() ? "보관 중인 물약이 없습니다" : null);
            }

            @Override
            public List<Target> targetPlan(PartyMember user)
            {
                List<Target> plan = new ArrayList<>();
                for (Potion p : potions)
                {
                    plan.add(p.isHarmful() ? Target.ENEMY : Target.ALLY);
                }
                return plan;
            }

            @Override
            public String planLabel(PartyMember user, int index)
            {
                return potions.get(index).label() + " 물약";
            }

            @Override
            public String planDetail(PartyMember user, int index)
            {
                return describe(potions.get(index), true);
            }

            @Override
            protected void apply(PartyMember user, Battle battle, Combatant target)
            {
            }

            @Override
            protected void applyMulti(PartyMember user, Battle battle, List<Combatant> targets)
            {
                List<Potion> thrown = new ArrayList<>(potions);
                potions.clear();
                for (int i = 0; i < thrown.size(); i++)
                {
                    effect(thrown.get(i), targets.get(i), true);
                }
            }
        });
    }

    private String fullReason()
    {
        return potions.size() < MAX_POTIONS ? null : "물약이 가득 찼습니다 (" + MAX_POTIONS + "/" + MAX_POTIONS + ")";
    }

    /* 보관 중인 물약 (먼저 만든 순서, 읽기 전용) */
    public List<Potion> getPotions()
    {
        return java.util.Collections.unmodifiableList(potions);
    }

    /* 기본 공격으로 던질 물약. 없으면 null */
    public Potion nextPotion()
    {
        return potions.isEmpty() ? null : potions.get(0);
    }

    /* 물약을 만들어 보관한다. 가득 찼으면 만들지 않고 false. harmful: true면 해로운 물약, false면 이로운 물약, null이면 아무거나 */
    boolean brew(Random random, Boolean harmful)
    {
        if (potions.size() >= MAX_POTIONS)
        {
            return false;
        }
        List<Potion> pool = new ArrayList<>();
        for (Potion p : Potion.values())
        {
            if (harmful == null || p.isHarmful() == harmful)
            {
                pool.add(p);
            }
        }
        potions.add(pool.get(random.nextInt(pool.size())));
        return true;
    }

    /* 해로운지 이로운지 정하지 않고 무작위로 만든다 (패시브) */
    private boolean brew(Random random)
    {
        return brew(random, null);
    }

    /* 먼저 만든 물약 한 개를 target에게 던진다 */
    void throwNext(Combatant target)
    {
        effect(potions.remove(0), target, false);
    }

    /* 물약 효과. 회복량과 피해량은 지능의 50%다. boosted(폭포수)면 회복량과 피해량이 1.5배, 효과가 이어지는 턴이 2배(기본 1턴)다. */
    private void effect(Potion potion, Combatant target, boolean boosted)
    {
        int amount = (int) (getIntelligence() * 0.5 * (boosted ? 1.5 : 1.0));
        int turns = boosted ? 2 : 1;
        switch (potion)
        {
            case HEAL:
                if (!target.isDead())
                {
                    ((PartyMember) target).heal(healOf(amount));
                }
                break;
            case CLEANSE:
                target.getEffects().clearDebuffs();
                break;
            case ATTACK_UP:
                target.getEffects().add(new StatusEffect(StatusEffect.Type.DAMAGE_UP, ATTACK_RATE, turns));
                break;
            case DAMAGE:
                target.takeMagicDamage(damageOf(amount));
                break;
            case STUN:
                target.getEffects().add(new StatusEffect(StatusEffect.Type.STUN, 0, turns));
                break;
            case ATTACK_DOWN:
                target.getEffects().add(new StatusEffect(StatusEffect.Type.ATTACK_DOWN, ATTACK_RATE, turns));
                break;
            default:
                // 중독 스택 하나는 지능의 15% (폭포수는 1.5배), 폭포수면 스택 2개
                target.getEffects().addPoison(damageOf(poisonPerStack(boosted)), turns);
                break;
        }
    }

    private int poisonPerStack(boolean boosted)
    {
        return getIntelligence() * POISON_PERCENT * (boosted ? 3 : 2) / 200;
    }

    /* 물약 한 개가 지금 능력치로 내는 정확한 효과. 던질 대상을 조준할 때 보여 준다. boosted면 폭포수 기준 */
    public String describe(Potion potion, boolean boosted)
    {
        int amount = (int) (getIntelligence() * 0.5 * (boosted ? 1.5 : 1.0));
        int turns = boosted ? 2 : 1;
        long pct = Math.round(ATTACK_RATE * 100);
        switch (potion)
        {
            case HEAL:      return "체력 " + healOf(amount) + " 회복";
            case CLEANSE:   return "걸려 있는 해로운 효과(디버프)를 모두 없앤다";
            case ATTACK_UP: return "주는 피해 +" + pct + "% (" + turns + "턴)";
            case DAMAGE:    return "마법 피해 " + damageOf(amount) + " (방어도 경감 무시)";
            case STUN:      return "기절 " + turns + "턴";
            case ATTACK_DOWN: return "주는 피해 -" + pct + "% (" + turns + "턴)";
            default:        return "중독 " + turns + "스택 쌓기 (스택당 " + damageOf(poisonPerStack(boosted))
                                + " 마법 피해, 행동을 마칠 때마다 스택 수만큼 받고 스택 1 감소)";
        }
    }

    /* 패시브: 차례가 올 때마다 무작위 물약을 하나 만들어 보관한다 */
    @Override
    public void onTurnStart()
    {
        if (battle != null && brew(battle.getRandom()))
        {
            Potion made = potions.get(potions.size() - 1);
            battle.passiveTriggered(this, "물약 제조: " + made.label() + " (" + potions.size() + "/" + MAX_POTIONS + ")", null, potions.size());
        }
    }

    @Override
    public String getExtraStat()
    {
        return "물약 " + potions.size() + "/" + MAX_POTIONS;
    }
}
