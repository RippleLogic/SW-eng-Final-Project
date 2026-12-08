package game;

/* 턴 수가 정해진 상태 효과. value는 비율(0.3 = 30%) */
public class StatusEffect
{
    public enum Type
    {
        STUN,             // 행동 불가
        ATTACK_DOWN,      // 주는 피해 감소
        ATTACK_NULLIFY,   // 다음 공격 1회 무효 (consume으로 소모)
        INTELLIGENCE_UP,  // 지능 증가
        DAMAGE_UP,        // 주는 피해 증가
        SKILL_BOOST,      // 스킬 피해량·회복량 증가
        POISON,           // 중독: 한 대상에게 하나로 합쳐 쌓인다. value = 행동을 마칠 때마다 받는 마법 피해 합계, turnsLeft = 스택 수. 한 번 피해를 줄 때마다 스택 1과 그 몫의 피해가 줄어든다
        TRAP,             // 덫 표식: 이 적이 공격하려 하면 행동이 취소되고 value만큼 물리 피해를 받고 기절한다
        BAIT,             // 미끼: 다음에 행동하는 적의 공격이 이 아군에게 몰리고, 맞으면 피해가 40%로 줄고 그 적은 공포에 빠진다
        FEAR,             // 공포: 해로운 효과(디버프). 기절과 같은 효과(다음 행동을 못 한다)이고 이름만 다르다
        UNTARGETABLE,     // 지정 불가: 적이 공격 대상으로 고르지 않는다
        IMPRISON,         // 감금: 행동 불가. value = 대상의 차례마다 받는 마법 피해량
        MARK,             // 표적: 적의 단일 공격이 모두 이 아군에게 향한다. 감시탑이 직접 거둔다
        SENTENCE          // 선고: 다음 차례에 공격이나 스킬을 쓰면 value만큼 마법 피해. 턴을 넘기면 무사하다
    }

    private final Type type;
    private double value;
    private int turnsLeft;

    public StatusEffect(Type type, double value, int turns)
    {
        this.type = type;
        this.value = value;
        this.turnsLeft = turns;
    }

    public Type getType()
    {
        return type;
    }

    public double getValue()
    {
        return value;
    }

    public int getTurnsLeft()
    {
        return turnsLeft;
    }

    /* UI 표시용 이름. 예: "기절(1턴)", "지능 +50%(2턴)" */
    public String label()
    {
        long pct = Math.round(value * 100);
        String text;
        switch (type)
        {
            case STUN:            text = "기절"; break;
            case ATTACK_DOWN:     text = "공격 -" + pct + "%"; break;
            case ATTACK_NULLIFY:  text = "공격 무효"; break;
            case POISON:          return "중독 " + turnsLeft + "스택";
            case TRAP:            text = "덫 표식"; break;
            case BAIT:            text = "미끼"; break;
            case FEAR:            text = "공포"; break;
            case UNTARGETABLE:    text = "지정 불가"; break;
            case IMPRISON:        text = "감금"; break;
            case MARK:            return "표적";
            case SENTENCE:        text = "선고"; break;
            case INTELLIGENCE_UP: text = "지능 +" + pct + "%"; break;
            case DAMAGE_UP:       text = "피해 +" + pct + "%"; break;
            default:              text = "스킬 강화 +" + pct + "%"; break;
        }
        return text + "(" + turnsLeft + "턴)";
    }

    /* 마우스를 올렸을 때 보여 주는 효과 설명 */
    public String description()
    {
        long pct = Math.round(value * 100);
        switch (type)
        {
            case STUN:            return "다음 행동을 하지 못한다";
            case FEAR:            return "겁에 질려 다음 행동을 하지 못한다";
            case ATTACK_DOWN:     return "주는 피해가 " + pct + "% 줄어든다";
            case ATTACK_NULLIFY:  return "다음 공격 1회가 무효가 된다";
            case INTELLIGENCE_UP: return "지능이 " + pct + "% 늘어난다";
            case DAMAGE_UP:       return "주는 피해가 " + pct + "% 늘어난다";
            case SKILL_BOOST:     return "스킬 피해와 회복량이 " + pct + "% 늘어난다";
            case POISON:          return "행동을 마칠 때마다 " + (int) (value + 1e-9) + " 피해(마법)를 받고 스택이 1 줄어든다";
            case TRAP:            return "공격하려 하면 취소되고 " + (int) value + " 피해를 받고 기절한다";
            case BAIT:            return "다음 적의 공격이 몰리고, 피해는 40%만 받는다";
            case UNTARGETABLE:    return "적이 공격 대상으로 고르지 않는다";
            case IMPRISON:        return "갇혀서 행동하지 못하고 차례마다 " + (int) value + " 피해";
            case MARK:            return "적의 단일 공격이 모두 이 아군에게 향한다";
            default:              return "다음 차례에 공격이나 스킬을 쓰면 " + (int) value + " 피해. 턴을 넘기면 무사";
        }
    }

    public boolean isDebuff()
    {
        return type == Type.STUN || type == Type.ATTACK_DOWN || type == Type.ATTACK_NULLIFY
                || type == Type.POISON || type == Type.TRAP || type == Type.FEAR
                || type == Type.IMPRISON || type == Type.MARK || type == Type.SENTENCE;
    }

    void tick()
    {
        if (type == Type.POISON && turnsLeft > 0)
        {
            value = value * (turnsLeft - 1) / turnsLeft;      // 스택이 하나 줄면 피해도 그 몫만큼 준다
        }
        turnsLeft--;
    }

    /* 중독에 스택을 더한다 (피해는 합 연산) */
    void addStacks(double damage, int stacks)
    {
        value += damage;
        turnsLeft += stacks;
    }

    boolean isExpired()
    {
        return turnsLeft <= 0;
    }
}
