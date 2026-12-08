package game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/* 이벤트 칸의 상점. B, C, D 등급 장비를 3개씩 모두 9개 팔고, 골드로 두 번까지 새로 고칠 수 있다.
   가격(Equipment.getPrice)과 갱신 비용은 임시 값이다. */
public final class Shop
{
    public static final int PER_GRADE = 3;
    public static final int REROLLS = 2;
    public static final int REROLL_COST = 30;
    static final Equipment.Grade[] SOLD_GRADES = { Equipment.Grade.B, Equipment.Grade.C, Equipment.Grade.D };

    private final Run run;
    private final Random random;
    private final List<Equipment> stock = new ArrayList<>();
    private final List<Boolean> sold = new ArrayList<>();
    private int rerollsLeft = REROLLS;

    Shop(Run run, Random random)
    {
        this.run = run;
        this.random = random;
        restock();
    }

    private void restock()
    {
        stock.clear();
        sold.clear();
        for (Equipment.Grade g : SOLD_GRADES)
        {
            for (int i = 0; i < PER_GRADE; i++)
            {
                stock.add(Equipment.random(random, g, run.partyFamilies()));
                sold.add(false);
            }
        }
    }

    /* 진열된 장비 9개. B 3개, C 3개, D 3개 순서 */
    public List<Equipment> getStock()
    {
        return Collections.unmodifiableList(stock);
    }

    public boolean isSold(int index)
    {
        return sold.get(index);
    }

    public int getRerollsLeft()
    {
        return rerollsLeft;
    }

    /* 장비를 산다. 이미 팔렸거나 골드가 모자라면 false */
    public boolean buy(int index)
    {
        if (sold.get(index) || !run.spendGold(stock.get(index).getPrice()))
        {
            return false;
        }
        sold.set(index, true);
        run.addEquipment(stock.get(index));
        return true;
    }

    /* 골드를 내고 진열을 새로 바꾼다 (팔린 자리도 새 장비로 채운다). 남은 횟수가 없거나 골드가 모자라면 false */
    public boolean reroll()
    {
        if (rerollsLeft == 0 || !run.spendGold(REROLL_COST))
        {
            return false;
        }
        rerollsLeft--;
        restock();
        return true;
    }
}
