package game;

/* 액티브 스킬. 동작은 apply를 오버라이딩해서 정한다. */
public abstract class Skill
{
    private final String name;
    private final int manaCost;
    private final int cooldown;
    private int cooldownLeft = 0;

    protected Skill(String name, int manaCost, int cooldown)
    {
        this.name = name;
        this.manaCost = manaCost;
        this.cooldown = cooldown;
    }

    public String getName()
    {
        return name;
    }

    public int getManaCost()
    {
        return manaCost;
    }

    public int getCooldownLeft()
    {
        return cooldownLeft;
    }

    /* 아군 한 명을 골라야 하는 스킬이면 true (UI가 대상 선택창을 띄운다) */
    public boolean targetsAlly()
    {
        return false;
    }

    public boolean canUse(PartyMember user)
    {
        return cooldownLeft == 0 && user.getMana() >= manaCost;
    }

    /* 마나를 소모하고 쿨타임을 건 뒤 효과를 적용한다. 사용하지 못하면 false */
    public final boolean use(PartyMember user, Battle battle, Combatant target)
    {
        if (!canUse(user))
        {
            return false;
        }
        user.setMana(user.getMana() - manaCost);
        // 사용한 턴의 endTurn에서도 1 줄어드므로 +1해야 다음 cooldown턴 동안 막힌다
        cooldownLeft = cooldown + 1;
        apply(user, battle, target);
        return true;
    }

    /* target은 대상을 고르는 스킬에서만 쓴다 (아군 대상 스킬은 PartyMember) */
    protected abstract void apply(PartyMember user, Battle battle, Combatant target);

    /* 전투가 끝나면 쿨타임을 처음 상태로 돌린다 */
    void resetCooldown()
    {
        cooldownLeft = 0;
    }

    void tickCooldown()
    {
        if (cooldownLeft > 0)
        {
            cooldownLeft--;
        }
    }
}
