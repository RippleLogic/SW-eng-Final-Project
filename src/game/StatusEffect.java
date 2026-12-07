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
        POISON,           // 중독: value = 대상이 행동을 마칠 때마다 받는 마법 피해량 (비율이 아니다)
        TRAP,             // 덫 표식: 이 적이 공격하려 하면 행동이 취소되고 value만큼 물리 피해를 받고 기절한다
        BAIT,             // 미끼: 다음에 행동하는 적의 공격이 이 아군에게 몰리고, 맞으면 피해가 40%로 줄고 그 적은 공포에 빠진다
        FEAR,             // 공포: 해로운 효과(디버프). 기절과 같은 효과(다음 행동을 못 한다)이고 이름만 다르다
        UNTARGETABLE,     // 지정 불가: 적이 공격 대상으로 고르지 않는다
        IMPRISON,         // 감금: 행동 불가. value = 대상의 차례마다 받는 마법 피해량
        MARK,             // 표적: 적의 단일 공격이 모두 이 아군에게 향한다. 감시탑이 직접 거둔다
        SENTENCE          // 선고: 다음 차례에 공격이나 스킬을 쓰면 value만큼 마법 피해. 턴을 넘기면 무사하다
    }

    private final Type type;
    private final double value;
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
            case POISON:          text = "중독 " + (int) value; break;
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

    public boolean isDebuff()
    {
        return type == Type.STUN || type == Type.ATTACK_DOWN || type == Type.ATTACK_NULLIFY
                || type == Type.POISON || type == Type.TRAP || type == Type.FEAR
                || type == Type.IMPRISON || type == Type.MARK || type == Type.SENTENCE;
    }

    void tick()
    {
        turnsLeft--;
    }

    boolean isExpired()
    {
        return turnsLeft <= 0;
    }
}
