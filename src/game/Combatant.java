package game;

/* 전투에 참여하는 모든 대상(아군 직업, 몬스터)이 구현하는 공통 규약 */
public interface Combatant
{
    String getName();

    boolean isDead();

    /* 방어도가 먼저 피해를 흡수하고 남은 피해가 체력에 들어간다.
       반환값은 방어도를 넘어 체력으로 들어간 피해량 */
    int takeDamage(int amount);

    Effects getEffects();
}
