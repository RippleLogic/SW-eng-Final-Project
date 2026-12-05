package game;

/* 전투에 참여하는 모든 대상(아군 직업, 몬스터)이 구현하는 공통 규약 */
public interface Combatant
{
    String getName();

    boolean isDead();

    /* 물리 피해. 방어도가 남아 있으면 피해가 25% 줄고, 방어도가 먼저 흡수한 뒤 남은 피해가 체력에 들어간다.
       반환값은 방어도를 넘어 체력으로 들어간 피해량 */
    int takeDamage(int amount);

    /* 마법 피해. 방어도의 25% 경감을 받지 않는다. 방어도가 먼저 흡수하는 것은 물리 피해와 같다. */
    int takeMagicDamage(int amount);

    Effects getEffects();
}
