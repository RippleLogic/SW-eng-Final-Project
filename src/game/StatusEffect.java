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
        SKILL_BOOST       // 스킬 피해량·회복량 증가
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

    public boolean isDebuff()
    {
        return type == Type.STUN || type == Type.ATTACK_DOWN || type == Type.ATTACK_NULLIFY;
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
