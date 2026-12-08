package game;

import java.util.ArrayList;
import java.util.List;

/* 한 캐릭터가 가진 상태 효과 목록. 아군(PartyMember)과 적이 같이 쓴다. */
public class Effects
{
    private final List<StatusEffect> list = new ArrayList<>();

    public void add(StatusEffect effect)
    {
        list.add(effect);
    }

    /* 중독을 stacks개 쌓는다. 한 대상의 중독은 하나로 합쳐지고, 스택 하나당 피해는 perStack이다. */
    public void addPoison(double perStack, int stacks)
    {
        for (StatusEffect e : list)
        {
            if (e.getType() == StatusEffect.Type.POISON)
            {
                e.addStacks(perStack * stacks, stacks);
                return;
            }
        }
        list.add(new StatusEffect(StatusEffect.Type.POISON, perStack * stacks, stacks));
    }

    /* 현재 걸려 있는 효과 목록 (UI 표시용, 읽기 전용) */
    public List<StatusEffect> getAll()
    {
        return java.util.Collections.unmodifiableList(list);
    }

    /* 같은 종류 효과의 비율 합 */
    public double total(StatusEffect.Type type)
    {
        double sum = 0;
        for (StatusEffect e : list)
        {
            if (e.getType() == type)
            {
                sum += e.getValue();
            }
        }
        return sum;
    }

    public boolean has(StatusEffect.Type type)
    {
        for (StatusEffect e : list)
        {
            if (e.getType() == type)
            {
                return true;
            }
        }
        return false;
    }

    /* 효과 1개를 소모한다. 있었으면 true */
    public boolean consume(StatusEffect.Type type)
    {
        for (StatusEffect e : list)
        {
            if (e.getType() == type)
            {
                list.remove(e);
                return true;
            }
        }
        return false;
    }

    /* 해로운 효과(디버프)만 모두 없앤다 */
    public void clearDebuffs()
    {
        list.removeIf(StatusEffect::isDebuff);
    }

    /* 걸려 있는 해로운 효과의 개수 */
    public int debuffCount()
    {
        int n = 0;
        for (StatusEffect e : list)
        {
            if (e.isDebuff())
            {
                n++;
            }
        }
        return n;
    }

    /* 해로운 효과가 하나라도 걸려 있으면 true */
    public boolean hasDebuff()
    {
        for (StatusEffect e : list)
        {
            if (e.isDebuff())
            {
                return true;
            }
        }
        return false;
    }

    /* 한 종류의 효과를 모두 없앤다 */
    public void clear(StatusEffect.Type type)
    {
        list.removeIf(e -> e.getType() == type);
    }

    /* 걸려 있는 효과를 모두 없앤다 */
    public void clear()
    {
        list.clear();
    }

    /* 행동을 마칠 때마다 호출. 턴이 끝난 효과는 제거 */
    public void tick()
    {
        for (StatusEffect e : list)
        {
            e.tick();
        }
        list.removeIf(StatusEffect::isExpired);
    }
}
