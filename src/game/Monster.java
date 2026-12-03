package game;

/* 전투에 나오는 적. 방어도가 먼저 피해를 흡수한다. */
public class Monster implements Combatant
{
    private final String name;
    private final int maxHealth;
    private final int maxArmor;
    private final int attack;
    private int health;
    private int armor;
    private final Effects effects = new Effects();

    public Monster(String name, int health, int armor, int attack)
    {
        this.name = name;
        this.health = health;
        this.maxHealth = health;
        this.armor = armor;
        this.maxArmor = armor;
        this.attack = attack;
    }

    @Override
    public String getName()
    {
        return name;
    }

    @Override
    public boolean isDead()
    {
        return health <= 0;
    }

    @Override
    public int takeDamage(int amount)
    {
        int absorbed = Math.min(armor, amount);
        armor -= absorbed;
        int overflow = amount - absorbed;
        health = Math.max(0, health - overflow);
        return overflow;
    }

    @Override
    public Effects getEffects()
    {
        return effects;
    }

    public boolean isStunned()
    {
        return effects.has(StatusEffect.Type.STUN);
    }

    /* 행동을 마칠 때 호출 */
    public void endTurn()
    {
        effects.tick();
    }

    public int getHealth()
    {
        return health;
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
