package game;

/* 액티브 스킬. 동작은 apply를 오버라이딩해서 정한다. */
public abstract class Skill
{
    /* 스킬이 누구를 향하는지. 화면은 이것으로 대상 선택 방식을 정한다. */
    public enum Target
    {
        ENEMY,          // 적 한 명을 직접 고른다 (기본 공격도 이것)
        ALL_ENEMIES,    // 적 전체
        ALLY,           // 아군 한 명을 직접 고른다 (자신 포함)
        SELF,           // 사용자 자신. 대상을 고르지 않는다.
        OTHER_ALLY,     // 사용자를 뺀 아군 한 명을 직접 고른다
        ANY,            // 아군이든 적이든 한 명을 직접 고른다 (사용자 포함)
        ALL_ALLIES      // 아군 전체
    }

    private final String name;
    private final int manaCost;
    private final int cooldown;
    private final Target target;
    private int cooldownLeft = 0;

    protected Skill(String name, int manaCost, int cooldown, Target target)
    {
        this.name = name;
        this.target = target;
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

    public Target getTarget()
    {
        return target;
    }

    /* 아군 한 명을 골라야 하는 스킬이면 true */
    public boolean targetsAlly()
    {
        return target == Target.ALLY || target == Target.OTHER_ALLY;
    }

    /* 적이든 아군이든 한 명을 직접 골라야 하는 스킬이면 true */
    public boolean needsTarget()
    {
        return target == Target.ENEMY || target == Target.ALLY || target == Target.OTHER_ALLY || target == Target.ANY;
    }

    /* 대상을 여러 번 골라야 하는 스킬이면 고를 대상 종류를 차례로 돌려준다 (종류는 ENEMY 또는 ALLY). 아니면 null.
       이런 스킬은 BattleSession.useSkillMulti(skill, 대상 목록)으로 쓰고, applyMulti를 재정의한다. */
    public java.util.List<Target> targetPlan(PartyMember user)
    {
        return null;
    }

    /* 화면에 보여 줄 i번째 대상의 설명 (예: 어떤 물약인지). 없으면 null */
    public String planLabel(PartyMember user, int index)
    {
        return null;
    }

    /* i번째 대상에게 일어날 정확한 효과 (예: "중독 2스택 쌓기 ..."). 조준하는 동안 보여 준다. 없으면 null */
    public String planDetail(PartyMember user, int index)
    {
        return null;
    }

    public final boolean canUse(PartyMember user)
    {
        return unusableReason(user) == null;
    }

    /* 지금 사용하지 못하는 이유. 사용할 수 있으면 null.
       직업이 마나와 쿨타임 말고 다른 조건을 두려면 오버라이딩하고, 먼저 super를 불러 그 결과가 null일 때만 자기 조건을 본다. */
    public String unusableReason(PartyMember user)
    {
        if (cooldownLeft > 0)
        {
            return "쿨타임 중입니다 (" + cooldownLeft + "턴)";
        }
        if (user.getMana() < manaCost)
        {
            return "마나가 부족합니다 (필요 " + manaCost + ", 현재 " + user.getMana() + ")";
        }
        return null;
    }

    /* 마나를 소모하고 쿨타임을 건 뒤 효과를 적용한다. 사용하지 못하면 false */
    public final boolean use(PartyMember user, Battle battle, Combatant target)
    {
        if (!canUse(user))
        {
            return false;
        }
        pay(user);
        apply(user, battle, target);
        return true;
    }

    /* targetPlan이 있는 스킬을 쓴다. targets는 plan과 같은 길이다. */
    public final boolean useMulti(PartyMember user, Battle battle, java.util.List<Combatant> targets)
    {
        if (!canUse(user))
        {
            return false;
        }
        pay(user);
        applyMulti(user, battle, targets);
        return true;
    }

    private void pay(PartyMember user)
    {
        user.setMana(user.getMana() - manaCost);
        // 사용한 턴의 endTurn에서도 1 줄어드므로 +1해야 다음 cooldown턴 동안 막힌다
        cooldownLeft = Math.max(0, cooldown - user.getCooldownCut()) + 1;      // A등급 장신구: 쿨타임 -1
    }

    /* target은 대상을 고르는 스킬(ENEMY, ALLY)에서만 쓴다. 그 밖의 스킬에서는 null이다. */
    protected abstract void apply(PartyMember user, Battle battle, Combatant target);

    /* 대상을 여러 번 고르는 스킬의 효과. 그런 스킬은 apply를 비워 둔다. */
    protected void applyMulti(PartyMember user, Battle battle, java.util.List<Combatant> targets)
    {
    }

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
