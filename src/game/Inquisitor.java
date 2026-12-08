package game;

import java.util.ArrayList;
import java.util.List;

/* 10층 보스의 후열: 이단 심문관. 아군 전체 심문(공격) -> 참회의 선고 -> 처형자에게 방어도 부여를 반복한다.
   맹목의 처형자가 먼저 쓰러지면 각성해서 피해가 50% 늘고 매 턴 아군 전체를 공격한다. 수치는 임시값이다. */
public class Inquisitor extends Monster implements BossArt
{
    private static final int GRANT_ARMOR = 20;
    private static final int SENTENCE_DAMAGE = 30;

    private ZealotEnforcer partner = null;
    private int step = 0;           // 0 전체 공격, 1 선고, 2 방어도 부여 (각성하면 쓰지 않는다)

    public Inquisitor()
    {
        super("이단 심문관", Grade.MID_BOSS, 260, 10, 14);
    }

    @Override
    public String imageFile()
    {
        return "boss_inquisitor.png";
    }

    @Override
    public int figureHeight()
    {
        return 285;
    }

    @Override
    public void onBattleStart(Battle battle)
    {
        for (Combatant c : battle.getEnemies())
        {
            if (c instanceof ZealotEnforcer)
            {
                partner = (ZealotEnforcer) c;
            }
        }
    }

    private boolean awakened()
    {
        return partner != null && partner.isDead();
    }

    @Override
    public Intent intentType()
    {
        if (awakened() || step == 0)
        {
            return Intent.ATTACK_ALL;
        }
        return step == 1 ? Intent.DEBUFF : Intent.BUFF;
    }

    @Override
    public String intent()
    {
        if (intentType() == Intent.BUFF)
        {
            return "처형자 방어도 부여";
        }
        return intentType() == Intent.DEBUFF ? "참회의 선고" : super.intent();
    }

    @Override
    public String intentNote()
    {
        return awakened() ? "각성" : null;
    }

    @Override
    public int damageOf(int base)
    {
        int damage = super.damageOf(base);
        return awakened() ? damage * 3 / 2 : damage;
    }

    @Override
    protected void performAction(Battle battle)
    {
        if (intentType() == Intent.ATTACK_ALL)
        {
            strikeAll(battle, 1.0);
        }
        else if (intentType() == Intent.DEBUFF)
        {
            sentence(battle);
        }
        else if (partner != null)
        {
            partner.gainArmor(GRANT_ARMOR);
        }
        step = (step + 1) % 3;
    }

    /* 살아 있는 아군 한 명에게 선고를 내린다. 효과는 그 아군의 다음 차례가 끝나면 사라진다. */
    private void sentence(Battle battle)
    {
        List<PartyMember> list = new ArrayList<>();
        for (PartyMember p : battle.getAllies())
        {
            if (!p.isDead())
            {
                list.add(p);
            }
        }
        if (!list.isEmpty())
        {
            list.get(battle.getRandom().nextInt(list.size()))
                    .receiveEffect(new StatusEffect(StatusEffect.Type.SENTENCE, SENTENCE_DAMAGE, 1));
        }
    }
}
