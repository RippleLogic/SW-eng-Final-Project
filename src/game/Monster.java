package game;

/* 몬스터의 공통 부모. 체력은 GameCharacter에서 물려받는다.
   몬스터마다 다른 행동은 performAction을, 화면에 보여 줄 다음 행동 예고는 intent를 오버라이딩해서 정한다. */
public abstract class Monster extends GameCharacter implements Combatant
{
    public enum Grade
    {
        NORMAL,       // 일반
        ELITE,        // 정예
        MID_BOSS,     // 중간 보스
        FINAL_BOSS    // 최종 보스
    }

    private final Grade grade;
    private final int maxHealth;
    private final int maxArmor;
    private final int attack;
    private int armor;

    private final Effects effects = new Effects();

    protected Monster(String name, Grade grade, int health, int armor, int attack)
    {
        super(name);
        setHealthPoint(health);
        this.grade = grade;
        this.maxHealth = health;
        this.armor = armor;
        this.maxArmor = armor;
        this.attack = attack;
    }

    /* ---- 몬스터마다 오버라이딩하는 행동 ---- */

    /* 기절하지 않았을 때 이번 턴에 할 행동 */
    protected abstract void performAction(Battle battle);

    /* 다음 행동 예고. 전투 화면에 보여 준다. 짧게 쓴다. */
    public String intent()
    {
        return "?";
    }

    /* 전투 시작 시 발동하는 패시브 (보스 기믹 등) */
    public void onBattleStart(Battle battle)
    {
    }

    /* ---- 턴 진행: 전투 진행 코드가 이 몬스터의 차례에 호출한다 ---- */

    public final void act(Battle battle)
    {
        if (isDead() || isStunned())
        {
            return;
        }
        performAction(battle);
    }

    /* 행동을 마칠 때 호출 */
    public void endTurn()
    {
        effects.tick();
    }

    /* ---- 공격 ---- */

    /* 이 몬스터가 주는 피해. 피해 증가·감소를 반영 */
    public int damageOf(int base)
    {
        double rate = 1 + effects.total(StatusEffect.Type.DAMAGE_UP)
                        - effects.total(StatusEffect.Type.ATTACK_DOWN);
        return (int) (base * Math.max(0, rate));
    }

    /* 공격 1회. 공격 무효 효과가 있으면 소모하고 아무 일도 일어나지 않는다. */
    protected void strike(PartyMember target, double multiplier)
    {
        if (target == null || effects.consume(StatusEffect.Type.ATTACK_NULLIFY))
        {
            return;
        }
        target.takeDamage(damageOf((int) (attack * multiplier)));
    }

    /* 가장 앞에 있는 살아 있는 파티원. 없으면 null */
    protected PartyMember frontAlly(Battle battle)
    {
        for (PartyMember m : battle.getAllies())
        {
            if (!m.isDead())
            {
                return m;
            }
        }
        return null;
    }

    /* 체력이 가장 낮은 살아 있는 파티원. 없으면 null */
    protected PartyMember weakestAlly(Battle battle)
    {
        PartyMember weakest = null;
        for (PartyMember m : battle.getAllies())
        {
            if (!m.isDead() && (weakest == null || m.getHealthPoint() < weakest.getHealthPoint()))
            {
                weakest = m;
            }
        }
        return weakest;
    }

    /* ---- 피해 ---- */

    /* 방어도가 먼저 피해를 흡수하고 남은 피해가 체력에 들어간다 */
    @Override
    public int takeDamage(int amount)
    {
        int absorbed = Math.min(armor, amount);
        armor -= absorbed;
        int overflow = amount - absorbed;
        if (overflow > 0)
        {
            setHealthPoint(Math.max(0, getHealthPoint() - overflow));
        }
        return overflow;
    }

    /* 최대 체력까지만 회복한다 */
    public void heal(int amount)
    {
        setHealthPoint(Math.min(maxHealth, getHealthPoint() + amount));
    }

    /* ---- 상태 효과 ---- */

    @Override
    public Effects getEffects()
    {
        return effects;
    }

    public boolean isStunned()
    {
        return effects.has(StatusEffect.Type.STUN);
    }

    /* ---- getters ---- */

    public Grade getGrade()
    {
        return grade;
    }

    public int getHealth()
    {
        return getHealthPoint();
    }

    public int getMaxHealth()
    {
        return maxHealth;
    }

    public int getArmor()
    {
        return armor;
    }

    public int getMaxArmor()
    {
        return maxArmor;
    }

    public int getAttack()
    {
        return attack;
    }
}
