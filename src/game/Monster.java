package game;

import java.util.List;

/* 몬스터의 공통 부모. 체력은 GameCharacter에서 물려받는다.
   몬스터마다 다른 행동은 performAction을, 화면에 보여 줄 다음 행동 예고는 intentType을 오버라이딩해서 정한다. */
public abstract class Monster extends GameCharacter implements Combatant
{
    public enum Grade
    {
        NORMAL,       // 일반
        ELITE,        // 정예
        MID_BOSS,     // 중간 보스
        FINAL_BOSS    // 최종 보스
    }

    /* 다음 행동의 종류. 전투 화면이 머리 위 그림을 고를 때 쓴다. */
    public enum Intent
    {
        ATTACK,           // 전열 공격
        ATTACK_WEAKEST,   // 체력이 가장 낮은 파티원 공격
        ATTACK_ALL,       // 파티 전체 공격
        HEAVY_ATTACK,     // 전열 강타
        CHARGE,           // 힘 모으기 (다음에 강타)
        SUMMON,           // 소환
        HEAL,             // 몬스터 회복
        AIM,              // 저격 조준 (기절시키면 끊긴다)
        SNIPE,            // 체력이 가장 낮은 파티원에게 강한 일격
        BUFF,             // 아군 몬스터 강화
        DEBUFF,           // 파티 약화
        UNKNOWN;

        public boolean isAttack()
        {
            return this == ATTACK || this == ATTACK_WEAKEST || this == ATTACK_ALL || this == HEAVY_ATTACK || this == SNIPE;
        }
    }

    private final Grade grade;
    private int maxHealth;
    private int maxArmor;
    private int attack;
    private int armor;
    private double damageScale = 1.0;     // 층이 오를수록 강해지는 몬스터의 피해 배율 (scale로 정한다)
    private double healthScale = 1.0;
    private Monster protector = null;   // 나 대신 피해를 받아 주는 아군 몬스터

    private static final double BANNER_DAMAGE_UP = 0.25;
    private Monster banner = null;       // 살아 있는 동안 내 피해를 올려 주는 깃발 기수

    private final Effects effects = new Effects();
    private Battle acting = null;        // 지금 행동 중인 전투 (미끼가 공격을 가로챌 때 쓴다)
    private boolean baitHit = false;     // 이번 행동에서 미끼를 문 아군을 공격했는가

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

    /* 다음 행동의 종류. 예고 문장, 예상 피해, 노리는 대상은 이 값에서 정해진다. */
    public Intent intentType()
    {
        return Intent.UNKNOWN;
    }

    /* 다음 행동 예고 문장. 전투 기록에 남는다. */
    public String intent()
    {
        switch (intentType())
        {
            case ATTACK:
                return "공격 " + intentDamage();
            case ATTACK_WEAKEST:
                return "약한 아군 공격 " + intentDamage();
            case ATTACK_ALL:
                return "전체 공격 " + intentDamage();
            case HEAVY_ATTACK:
                return "강타 " + intentDamage();
            case CHARGE:
                return "힘 모으기";
            case SUMMON:
                return "소환";
            case HEAL:
                return "아군 회복";
            case AIM:
                return "저격 조준";
            case SNIPE:
                return "저격 " + intentDamage();
            case BUFF:
                return "아군 강화";
            case DEBUFF:
                return "파티 약화";
            default:
                return "?";
        }
    }

    /* 다음 행동이 공격이면 예상 피해(방어도 계산 전), 아니면 0 */
    public int intentDamage()
    {
        Intent type = intentType();
        if (!type.isAttack())
        {
            return 0;
        }
        boolean heavy = type == Intent.HEAVY_ATTACK || type == Intent.SNIPE;
        return damageOf(heavy ? (int) (attack * heavyMultiplier()) : attack);
    }

    /* 다음 공격이 몇 번 때리는가. 여러 번이면 intentDamage는 모두 합한 값이다. */
    public int intentHits()
    {
        return 1;
    }

    /* 머리 위 예고에 덧붙일 말. 없으면 null */
    public String intentNote()
    {
        return null;
    }

    /* 강타의 공격력 배율 */
    protected double heavyMultiplier()
    {
        return 2.0;
    }

    /* 다음 공격이 지금 노리는 파티원. 공격이 아니거나 대상이 없으면 null */
    public PartyMember intentTarget(List<PartyMember> allies)
    {
        if (intentType().isAttack() && intentType() != Intent.ATTACK_ALL && forcedTarget(allies) != null)
        {
            return forcedTarget(allies);
        }
        switch (intentType())
        {
            case ATTACK:
            case HEAVY_ATTACK:
                return front(allies);
            case ATTACK_WEAKEST:
            case SNIPE:
                return weakest(allies);
            default:
                return null;
        }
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
        if (effects.has(StatusEffect.Type.TRAP))
        {
            // 덫 표식: 공격하려 하면 행동이 취소되고 피해를 입고 기절한다. 공격이 아니면 표식만 사라진다.
            int trapDamage = (int) effects.total(StatusEffect.Type.TRAP);
            effects.clear(StatusEffect.Type.TRAP);
            if (intentType().isAttack())
            {
                takeDamage(trapDamage);
                effects.add(new StatusEffect(StatusEffect.Type.STUN, 0, 2));   // 이번 행동은 취소됐고, 다음 행동 1번도 못 한다
                return;
            }
        }
        PartyMember bait = baitHolder(battle.getAllies());
        acting = battle;
        baitHit = false;
        try
        {
            performAction(battle);
        }
        finally
        {
            acting = null;
        }
        if (bait != null)
        {
            // 미끼는 이 행동으로 사라진다. 미끼를 문 아군을 공격했다면 이 적은 공포에 빠진다 (이 행동의 턴 종료에 하나 줄어서 3)
            for (PartyMember p : battle.getAllies())
            {
                p.getEffects().clear(StatusEffect.Type.BAIT);
            }
            if (baitHit)
            {
                effects.add(new StatusEffect(StatusEffect.Type.FEAR, 0, 3));
            }
        }
    }

    /* 단일 공격이 반드시 향해야 하는 아군: 미끼를 지닌 아군, 없으면 감시탑의 표적. 둘 다 없으면 null */
    private static PartyMember forcedTarget(List<PartyMember> allies)
    {
        PartyMember bait = baitHolder(allies);
        if (bait != null)
        {
            return bait;
        }
        for (PartyMember p : allies)
        {
            if (targetable(p) && p.getEffects().has(StatusEffect.Type.MARK))
            {
                return p;
            }
        }
        return null;
    }

    /* 미끼를 지닌 살아 있는 아군. 없으면 null */
    private static PartyMember baitHolder(List<PartyMember> allies)
    {
        for (PartyMember p : allies)
        {
            if (targetable(p) && p.getEffects().has(StatusEffect.Type.BAIT))
            {
                return p;
            }
        }
        return null;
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
                        - effects.total(StatusEffect.Type.ATTACK_DOWN)
                        + (banner != null && !banner.isDead() ? BANNER_DAMAGE_UP : 0);
        return (int) (base * Math.max(0, rate) * damageScale + 1e-9);
    }

    /* 난이도 조절: 체력과 피해를 배율만큼 키운다. 전투가 시작되기 전에 한 번 부른다. 보스의 페이즈 전환 체력도 같은 배율을 따른다. */
    public void scale(double health, double damage)
    {
        healthScale = health;
        damageScale = damage;
        maxHealth = (int) Math.round(maxHealth * health);
        setHealthPoint(maxHealth);
    }

    /* 보스의 페이즈 전환 같은 곳에서, 정해진 체력에 이 몬스터의 체력 배율을 곱한다 */
    protected int scaledHealth(int health)
    {
        return (int) Math.round(health * healthScale);
    }

    /* 공격 1회. 공격 무효 효과가 있으면 소모하고 아무 일도 일어나지 않는다. */
    protected void strike(PartyMember target, double multiplier)
    {
        if (target == null || effects.consume(StatusEffect.Type.ATTACK_NULLIFY))
        {
            return;
        }
        int damage = damageOf((int) (attack * multiplier));
        PartyMember bait = acting != null ? baitHolder(acting.getAllies()) : null;
        if (bait != null)
        {
            target = bait;            // 미끼가 있으면 공격이 미끼를 지닌 아군에게 몰리고 피해는 40%만 받는다
            damage = damage * 40 / 100;
            baitHit = true;
        }
        else if (acting != null && forcedTarget(acting.getAllies()) != null)
        {
            target = forcedTarget(acting.getAllies());   // 감시탑의 표적에게 집중한다
        }
        target.takeDamage(damage);
    }

    /* 살아 있는 파티원 모두를 한 번씩 공격하고, 실제로 깎은 방어도와 체력의 합을 돌려준다.
       전체 공격이라 미끼, 표적, 지정 불가의 영향을 받지 않는다. */
    protected int strikeAll(Battle battle, double multiplier)
    {
        if (effects.consume(StatusEffect.Type.ATTACK_NULLIFY))
        {
            return 0;
        }
        int dealt = 0;
        for (PartyMember p : battle.getAllies())
        {
            if (!p.isDead())
            {
                int before = p.getHealthPoint() + p.getArmor() + p.getTempArmor();
                p.takeDamage(damageOf((int) (attack * multiplier)));
                dealt += before - Math.max(0, p.getHealthPoint()) - p.getArmor() - p.getTempArmor();
            }
        }
        return dealt;
    }

    /* 가장 앞에 있는 살아 있는 파티원. 없으면 null */
    protected PartyMember frontAlly(Battle battle)
    {
        return front(battle.getAllies());
    }

    /* 체력이 가장 낮은 살아 있는 파티원. 없으면 null */
    protected PartyMember weakestAlly(Battle battle)
    {
        return weakest(battle.getAllies());
    }

    private static PartyMember front(List<PartyMember> allies)
    {
        for (PartyMember m : allies)
        {
            if (targetable(m))
            {
                return m;
            }
        }
        return null;
    }

    /* 살아 있고 지정 불가가 아니어야 적의 공격 대상이 된다 */
    private static boolean targetable(PartyMember m)
    {
        return !m.isDead() && !m.getEffects().has(StatusEffect.Type.UNTARGETABLE);
    }

    private static PartyMember weakest(List<PartyMember> allies)
    {
        PartyMember weakest = null;
        for (PartyMember m : allies)
        {
            if (targetable(m) && (weakest == null || m.getHealthPoint() < weakest.getHealthPoint()))
            {
                weakest = m;
            }
        }
        return weakest;
    }

    /* ---- 피해 ---- */

    /* 방어도가 남아 있으면 물리 피해가 25% 줄고(버림), 방어도가 먼저 피해를 흡수하고 남은 피해가 체력에 들어간다.
       나를 지켜 주는 몬스터가 살아 있으면 피해는 그쪽이 대신 받는다. */
    @Override
    public int takeDamage(int amount)
    {
        if (hasGuardian())
        {
            return protector.takeDamage(amount);
        }
        return receive(armor > 0 ? amount * 3 / 4 : amount);
    }

    /* 마법 피해는 25% 경감을 받지 않는다 */
    @Override
    public int takeMagicDamage(int amount)
    {
        if (hasGuardian())
        {
            return protector.takeMagicDamage(amount);
        }
        return receive(amount);
    }

    private boolean hasGuardian()
    {
        return protector != null && !protector.isDead();
    }

    private int receive(int amount)
    {
        if (amount > 0)
        {
            onHit(amount);
        }
        int absorbed = Math.min(armor, amount);
        armor -= absorbed;
        int overflow = amount - absorbed;
        if (overflow > 0 && !isDead())
        {
            setHealthPoint(Math.max(0, getHealthPoint() - overflow));
            if (isDead())
            {
                onDeath();
            }
        }
        return overflow;
    }

    /* 직접 피격당했을 때 호출 (대신 맞아 주는 경우는 호출되지 않는다). 피격에 반응하는 몬스터가 오버라이딩한다. */
    protected void onHit(int amount)
    {
    }

    /* 새 체력으로 다시 일어선다 (보스의 페이즈 전환). 방어도는 사라진다. */
    protected void revive(int health)
    {
        maxHealth = health;
        armor = 0;
        setHealthPoint(health);
    }

    /* 피해를 받아 쓰러진 순간 한 번 호출. 걸어 둔 효과를 거두는 몬스터가 오버라이딩한다. */
    protected void onDeath()
    {
    }

    void setBanner(Monster bearer)
    {
        this.banner = bearer;
    }

    /* guardian이 이 몬스터 대신 피해를 받는다 */
    void setProtector(Monster guardian)
    {
        this.protector = guardian == this ? null : guardian;
    }

    /* 방어도를 늘린다 (최대치를 넘어도 된다) */
    public void gainArmor(int amount)
    {
        armor += amount;
        maxArmor = Math.max(maxArmor, armor);
    }

    /* 공격력을 영구히 늘린다 */
    protected void raiseAttack(int amount)
    {
        attack += amount;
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
        return effects.has(StatusEffect.Type.STUN) || effects.has(StatusEffect.Type.FEAR);   // 공포는 기절과 같은 효과다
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
