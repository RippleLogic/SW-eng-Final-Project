package game;

import java.util.ArrayList;
import java.util.List;

/* 파티원(직업)의 공통 부모. 체력·힘은 GameCharacter에서 물려받는다. */
public abstract class PartyMember extends GameCharacter implements Combatant
{
    private final int baseMaxHealth;
    private final int baseMaxArmor;
    private final int baseMaxMana;
    private final int baseIntelligence;
    private final int baseAgility;

    // 장비
    private final Equipment[] worn = new Equipment[Equipment.Slot.values().length];
    private Equipment.Family family = null;        // 주 스탯 계열. 같은 계열의 무기와 방어구를 낀다
    private int bonusHealth, bonusArmor, bonusMana, bonusStrength, bonusIntelligence, bonusAgility;
    private boolean cooldownCut = false;

    private int armor;
    private int tempArmor = 0;       // 기간이 있는 임시 방어도. 방어도보다 먼저 피해를 흡수한다.
    private int tempArmorTurns = 0;  // 임시 방어도가 남은 턴 (내 행동이 끝날 때마다 1 줄어든다)
    private int mana;
    private boolean hitSinceLastEffect = false;
    private PartyMember protector = null;
    private String passiveName = null;

    private final Effects effects = new Effects();
    private final List<Skill> skills = new ArrayList<>();
    protected Battle battle = null;

    protected PartyMember(String name, int health, int armor, int mana,
                          int strength, int intelligence, int agility)
    {
        super(name);
        setHealthPoint(health);
        setStrength(strength);
        this.baseMaxHealth = health;
        this.armor = armor;
        this.baseMaxArmor = armor;
        this.mana = mana;
        this.baseMaxMana = mana;
        this.baseIntelligence = intelligence;
        this.baseAgility = agility;
    }

    /* 패시브 이름. 정해지지 않았으면 null (파티 선택 화면이 보여 준다) */
    public String getPassiveName()
    {
        return passiveName;
    }

    protected void setPassive(String name)
    {
        this.passiveName = name;
    }

    /* 직업 전용 자원을 "정신력 12"처럼 글자로 돌려준다. 없으면 null. 전투 화면이 능력치 밑에 보여 준다. */
    public String getExtraStat()
    {
        return null;
    }

    /* ---- 직업이 필요할 때 오버라이딩하는 패시브 훅 ---- */

    /* 전투 시작 시 발동하는 패시브 */
    public void onBattleStart(Battle battle)
    {
    }

    static final int MANA_PER_TURN = 5;   // 행동을 마칠 때마다 회복하는 마나

    /* 이 파티원의 차례가 시작될 때(기절해서 건너뛰는 차례는 제외) 발동하는 패시브. 변화는 전투 기록에 남는다. */
    public void onTurnStart()
    {
    }

    /* 적 한 명이 쓰러졌을 때(누가 쓰러뜨렸든) 살아 있는 모든 파티원에게 호출된다. 변화는 전투 기록에 남는다. */
    public void onEnemyDied(Monster enemy)
    {
    }

    /* 이 파티원의 공격(기본 공격, 합동공격)이 target에게 피해를 준 직후 */
    public void onDamageDealt(Combatant target)
    {
    }

    /* target에게 주는 피해. 기본은 damageOf(base)이고, 상대에 따라 달라지는 패시브가 재정의한다. */
    public int damageOn(Combatant target, int base)
    {
        return damageOf(base);
    }

    /* 이 파티원이 행동을 마친 직후(턴 종료 처리 뒤) 발동하는 패시브. 일으킨 변화는 전투 기록에 남는다. */
    public void onTurnEnd()
    {
    }

    /* 합동공격에 함께하는 확률 (0~1). 민첩 직업만 0보다 크다. 다른 아군이 기본 공격을 했을 때 이 확률로 판정한다. */
    public double getCombinedChance()
    {
        return 0;
    }

    /* 합동공격이 성공했을 때 호출된다. damage는 이 파티원이 준 피해량 */
    public void onCombinedAttack(int damage)
    {
    }

    /* 아군 victim에게 오는 디버프를 막을지 결정한다 */
    protected boolean blocksDebuff(PartyMember victim)
    {
        return false;
    }

    /* ---- 피해 / 회복 ---- */

    @Override
    public int takeDamage(int amount)
    {
        return receive(amount, tempArmor > 0 || armor > 0);   // 방어도가 있는 동안 물리 피해 25% 경감
    }

    @Override
    public int takeMagicDamage(int amount)
    {
        return receive(amount, false);
    }

    /* reduce가 true면 피해를 25% 줄인 뒤 받는다 (버림). 보호자에게 넘기는 피해는 이미 줄었으니 다시 줄이지 않는다. */
    private int receive(int amount, boolean reduce)
    {
        int hit = amount;
        if (reduce)
        {
            amount = amount * 3 / 4;
        }
        int tempAbsorbed = Math.min(tempArmor, amount);
        tempArmor -= tempAbsorbed;
        amount -= tempAbsorbed;
        int absorbed = Math.min(armor, amount);
        armor -= absorbed;
        int overflow = amount - absorbed;
        if (overflow > 0)
        {
            if (protector != null && !protector.isDead())
            {
                if (battle != null)
                {
                    battle.passiveTriggered(protector, "체력 피해를 대신 받음", getName(), overflow);
                }
                protector.receive(overflow, false);
            }
            else
            {
                setHealthPoint(Math.max(0, getHealthPoint() - overflow));
            }
        }
        if (hit > 0)
        {
            hitSinceLastEffect = true;
        }
        return overflow;
    }

    public void heal(int amount)
    {
        setHealthPoint(Math.min(getMaxHealth(), getHealthPoint() + amount));
    }

    /* 임시 방어도를 부여한다. 이미 있으면 더해지고, 남은 턴은 새로 정해진다.
       turns는 이 파티원이 행동을 마치는 횟수다. 최대 방어도 제한은 받지 않는다. */
    public void grantTempArmor(int amount, int turns)
    {
        tempArmor += amount;
        tempArmorTurns = turns;
    }

    /* 이 파티원이 주는 피해. 피해 증가·감소, 스킬 강화, 피로도를 반영 */
    public int damageOf(int base)
    {
        double rate = 1 + effects.total(StatusEffect.Type.DAMAGE_UP)
                        - effects.total(StatusEffect.Type.ATTACK_DOWN)
                        + effects.total(StatusEffect.Type.SKILL_BOOST);
        double fatigue = battle != null ? battle.fatigueMultiplier() : 1.0;   // 피로도: 스택당 피해 -2%
        return (int) (base * Math.max(0, rate) * fatigue + 1e-9);   // 1e-9: 0.72 * 100 = 71.99999... 같은 소수 오차로 1 모자라지 않게
    }

    /* 이 파티원이 주는 회복량. 스킬 강화만 반영 */
    public int healOf(int base)
    {
        return (int) (base * (1 + effects.total(StatusEffect.Type.SKILL_BOOST)));
    }

    /* ---- 상태 효과 ---- */

    /* 효과를 받는다. 피해 직후의 디버프는 파티 패시브가 막을 수 있다. */
    public void receiveEffect(StatusEffect effect)
    {
        boolean justHit = hitSinceLastEffect;
        hitSinceLastEffect = false;
        if (effect.isDebuff() && justHit && battle != null)
        {
            for (PartyMember m : battle.getAllies())
            {
                if (!m.isDead() && m.blocksDebuff(this))
                {
                    return;
                }
            }
        }
        effects.add(effect);
    }

    @Override
    public Effects getEffects()
    {
        return effects;
    }

    public boolean isStunned()
    {
        return effects.has(StatusEffect.Type.STUN) || effects.has(StatusEffect.Type.FEAR)   // 공포는 기절과 같은 효과다
                || effects.has(StatusEffect.Type.IMPRISON);
    }

    /* ---- 턴 진행: 전투 진행 코드가 이 파티원의 행동이 끝날 때 호출한다 ---- */

    public void endTurn()
    {
        for (Skill s : skills)
        {
            s.tickCooldown();
        }
        effects.tick();
        if (tempArmorTurns > 0 && --tempArmorTurns == 0)
        {
            tempArmor = 0;
        }
    }

    /* 행동을 마칠 때 마나를 조금 회복한다 (전투 진행 코드가 endTurn과 함께 부른다) */
    public void regenMana()
    {
        setMana(mana + MANA_PER_TURN);
    }

    /* 전투가 끝날 때 한 번 호출한다. 그 전투에서만 쓰는 상태를 정리한다.
       스킬 쿨타임은 처음으로, 상태 효과와 임시 방어도는 없애고, 방어도와 마나는 가득 채운다. 체력은 다음 스테이지로 이어진다.
       여러 번 불러도 결과가 같다. 이벤트 스테이지 등에서 정리가 필요하면 스테이지 코드가 다시 불러도 된다.
       직업에 전투마다 초기화할 값이 더 있으면 오버라이딩해서 super.endBattle()과 함께 처리한다. */
    public void endBattle()
    {
        for (Skill s : skills)
        {
            s.resetCooldown();
        }
        effects.clear();
        hitSinceLastEffect = false;
        tempArmor = 0;
        tempArmorTurns = 0;
        protector = null;
        armor = getMaxArmor();
        mana = getMaxMana();
    }

    /* ---- 스킬 / 전투 ---- */

    protected void addSkill(Skill skill)
    {
        skills.add(skill);
    }

    public List<Skill> getSkills()
    {
        return skills;
    }

    void joinBattle(Battle battle)
    {
        this.battle = battle;
    }

    void setProtector(PartyMember protector)
    {
        this.protector = protector;
    }

    /* ---- getters ---- */

    /* 능력치는 직업의 기본값에 장비가 올려 준 값을 더한 것이다 */
    public int getMaxHealth()
    {
        return baseMaxHealth + bonusHealth;
    }

    public int getArmor()
    {
        return armor;
    }

    public int getTempArmor()
    {
        return tempArmor;
    }

    public int getMaxArmor()
    {
        return baseMaxArmor + bonusArmor;
    }

    public int getMana()
    {
        return mana;
    }

    public void setMana(int mana)
    {
        this.mana = Math.max(0, Math.min(getMaxMana(), mana));
    }

    public int getMaxMana()
    {
        return baseMaxMana + bonusMana;
    }

    @Override
    public int getStrength()
    {
        return super.getStrength() + bonusStrength;
    }

    /* 지능 증가 효과를 반영하지 않은 원래 지능 */
    public int getBaseIntelligence()
    {
        return baseIntelligence + bonusIntelligence;
    }

    /* 지능 증가 효과를 반영한 값 */
    public int getIntelligence()
    {
        return (int) (getBaseIntelligence() * (1 + effects.total(StatusEffect.Type.INTELLIGENCE_UP)));
    }

    public int getAgility()
    {
        return baseAgility + bonusAgility;
    }

    /* ---- 장비 ---- */

    /* 주 스탯 계열. 직업 클래스가 생성자에서 정한다. */
    protected void setFamily(Equipment.Family family)
    {
        this.family = family;
    }

    public Equipment.Family getFamily()
    {
        return family;
    }

    /* 그 부위에 끼고 있는 장비. 없으면 null */
    public Equipment getEquipped(Equipment.Slot slot)
    {
        return worn[slot.ordinal()];
    }

    /* 낄 수 있는 장비인가: 장신구는 누구나, 무기와 방어구는 주 스탯 계열이 같아야 한다 */
    public boolean canEquip(Equipment item)
    {
        return item.getSlot() == Equipment.Slot.ACCESSORY || item.getFamily() == family;
    }

    /* 장비를 낀다. 그 부위에 끼고 있던 장비가 있으면 벗겨서 돌려준다(없으면 null). 낄 수 없는 장비면 IllegalArgumentException.
       최대 체력, 방어도, 마나가 늘면 현재 값도 같은 만큼 늘고, 줄면 새 최대치를 넘지 않게 줄어든다. */
    public Equipment equip(Equipment item)
    {
        if (!canEquip(item))
        {
            throw new IllegalArgumentException("낄 수 없는 장비다: " + item.getName());
        }
        Equipment[] old = new Equipment[1];
        changeEquipment(() ->
        {
            old[0] = worn[item.getSlot().ordinal()];
            worn[item.getSlot().ordinal()] = item;
        });
        return old[0];
    }

    /* 그 부위의 장비를 벗겨서 돌려준다. 없으면 null */
    public Equipment unequip(Equipment.Slot slot)
    {
        Equipment[] old = new Equipment[1];
        changeEquipment(() ->
        {
            old[0] = worn[slot.ordinal()];
            worn[slot.ordinal()] = null;
        });
        return old[0];
    }

    private void changeEquipment(Runnable change)
    {
        int health = getMaxHealth();
        int armorMax = getMaxArmor();
        int manaMax = getMaxMana();
        change.run();
        bonusHealth = 0;
        bonusArmor = 0;
        bonusMana = 0;
        bonusStrength = 0;
        bonusIntelligence = 0;
        bonusAgility = 0;
        cooldownCut = false;
        for (Equipment e : worn)
        {
            if (e != null)
            {
                bonusHealth += e.getHealth();
                bonusArmor += e.getArmor();
                bonusMana += e.getMana();
                bonusStrength += e.getStrength();
                bonusIntelligence += e.getIntelligence();
                bonusAgility += e.getAgility();
                cooldownCut |= e.cutsCooldown();
            }
        }
        if (!isDead())
        {
            setHealthPoint(Math.min(getMaxHealth(), getHealthPoint() + Math.max(0, getMaxHealth() - health)));
        }
        armor = Math.min(getMaxArmor(), armor + Math.max(0, getMaxArmor() - armorMax));
        setMana(mana + Math.max(0, getMaxMana() - manaMax));
    }

    /* 장비 덕분에 스킬 쿨타임이 줄어드는 턴 수 (A등급 장신구를 끼면 1) */
    public int getCooldownCut()
    {
        return cooldownCut ? 1 : 0;
    }
}
