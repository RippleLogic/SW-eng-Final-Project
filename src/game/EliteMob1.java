package game;

/* 정예 몬스터 1: 소환형. 4턴 주기로 소환 → 회복 → 충전 → 강타를 반복한다. */
public class EliteMob1 extends Monster
{
    private static final int MAX_ENEMIES = 4;       // 소환 후 살아 있는 적 수의 상한
    private static final double HEAL_RATE = 0.2;    // 아군 몬스터 최대 체력 대비 회복 비율
    private static final double SMASH_MULTIPLIER = 2.5;

    private int turn = 0;
    private Battle current = null;                  // 예고에서 소환할 자리가 있는지 확인할 때 사용

    public EliteMob1()
    {
        super("정예몹1", Grade.ELITE, 80, 10, 12);
    }

    /* 충전을 마쳐서 다음 행동이 강타인지 (화면에서 예고를 표시할 때 사용) */
    public boolean isCharging()
    {
        return turn == 3;
    }

    @Override
    public void onBattleStart(Battle battle)
    {
        current = battle;
    }

    @Override
    public Intent intentType()
    {
        switch (turn)
        {
            case 0:
                return isFull(current) ? Intent.ATTACK : Intent.SUMMON;
            case 1:
                return Intent.HEAL;
            case 2:
                return Intent.CHARGE;
            default:
                return Intent.HEAVY_ATTACK;
        }
    }

    @Override
    protected double heavyMultiplier()
    {
        return SMASH_MULTIPLIER;
    }

    @Override
    protected void performAction(Battle battle)
    {
        int phase = turn;
        turn = (turn + 1) % 4;

        switch (phase)
        {
            case 0:
                summon(battle);
                break;
            case 1:
                healAllies(battle);
                break;
            case 2:
                break;  // 충전: 이번 턴은 행동하지 않고 다음 턴 강타를 준비한다
            default:
                strike(frontAlly(battle), SMASH_MULTIPLIER);
                break;
        }
    }

    /* 일반몹1을 소환한다. 자리가 없으면 소환 대신 일반 공격을 한다. */
    private void summon(Battle battle)
    {
        if (isFull(battle))
        {
            strike(frontAlly(battle), 1.0);
            return;
        }
        battle.addEnemy(new NormalMob1());
    }

    /* 자신을 포함한 살아 있는 아군 몬스터의 체력을 회복시킨다 */
    private void healAllies(Battle battle)
    {
        for (Combatant c : battle.getEnemies())
        {
            if (c instanceof Monster && !c.isDead())
            {
                Monster m = (Monster) c;
                m.heal((int) (m.getMaxHealth() * HEAL_RATE));
            }
        }
    }

    /* 살아 있는 적이 상한에 닿아 더 소환할 수 없는가. 전투를 아직 모르면 아니라고 본다. */
    private boolean isFull(Battle battle)
    {
        return battle != null && aliveEnemies(battle) >= MAX_ENEMIES;
    }

    private int aliveEnemies(Battle battle)
    {
        int count = 0;
        for (Combatant c : battle.getEnemies())
        {
            if (!c.isDead())
            {
                count++;
            }
        }
        return count;
    }
}
