package game;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/* 장비 확인: 수치표, 착용 제한, 능력치 반영, 쿨타임 감소, 가방과 상점. 실행: java game.EquipmentTest */
public class EquipmentTest
{
    private static int failed = 0;

    private static void check(String name, boolean ok)
    {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok)
        {
            failed++;
        }
    }

    private static Equipment make(Equipment.Slot slot, Equipment.Family family, Equipment.Grade grade, int variant)
    {
        return Equipment.create(slot, family, grade, variant);
    }

    private static List<PartyMember> party()
    {
        return new ArrayList<>(List.of(new Paladin("성기사"), new Priest("수호자"), new LightKnight("발키리")));
    }

    public static void main(String[] args)
    {
        Equipment.Grade[] grades = { Equipment.Grade.E, Equipment.Grade.D, Equipment.Grade.C, Equipment.Grade.B, Equipment.Grade.A };

        // --- 수치표 ---
        int[] main = { 4, 9, 15, 22, 33 };
        boolean weaponStat = true;
        for (int i = 0; i < 5; i++)
        {
            weaponStat &= make(Equipment.Slot.WEAPON, Equipment.Family.STRENGTH, grades[i], 0).getStrength() == main[i]
                    && make(Equipment.Slot.WEAPON, Equipment.Family.INTELLIGENCE, grades[i], 0).getIntelligence() == main[i]
                    && make(Equipment.Slot.WEAPON, Equipment.Family.AGILITY, grades[i], 0).getAgility() == main[i];
        }
        check("무기: 계열의 스탯이 등급대로 오른다 (E 4, D 9, C 15, B 22, A 33)", weaponStat);
        Equipment strB = make(Equipment.Slot.WEAPON, Equipment.Family.STRENGTH, Equipment.Grade.B, 0);
        Equipment strA = make(Equipment.Slot.WEAPON, Equipment.Family.STRENGTH, Equipment.Grade.A, 0);
        Equipment strC = make(Equipment.Slot.WEAPON, Equipment.Family.STRENGTH, Equipment.Grade.C, 0);
        check("힘 무기: C 이하는 힘만, B는 체력 +8, A는 체력 +15와 방어도 +8이 더 붙는다",
                strC.getHealth() == 0 && strC.getArmor() == 0 && strB.getHealth() == 8 && strB.getArmor() == 0
                && strA.getHealth() == 15 && strA.getArmor() == 8);
        Equipment intB = make(Equipment.Slot.WEAPON, Equipment.Family.INTELLIGENCE, Equipment.Grade.B, 0);
        Equipment intA = make(Equipment.Slot.WEAPON, Equipment.Family.INTELLIGENCE, Equipment.Grade.A, 0);
        check("지능 무기: B는 마나 +30, A는 마나 +60과 체력 +8이 더 붙는다",
                intB.getMana() == 30 && intB.getHealth() == 0 && intA.getMana() == 60 && intA.getHealth() == 8);
        Equipment agiA = make(Equipment.Slot.WEAPON, Equipment.Family.AGILITY, Equipment.Grade.A, 0);
        check("민첩 무기: A는 체력 +15와 마나 +30이 더 붙는다", agiA.getHealth() == 15 && agiA.getMana() == 30);

        Equipment plate = make(Equipment.Slot.ARMOR, Equipment.Family.STRENGTH, Equipment.Grade.B, 0);       // 판금 갑옷
        Equipment chain = make(Equipment.Slot.ARMOR, Equipment.Family.STRENGTH, Equipment.Grade.B, 1);       // 사슬 갑옷
        check("방어구: 판금 갑옷은 방어도 38과 힘 14, 사슬 갑옷은 체력 22와 힘 14 (B등급)",
                plate.getName().endsWith("판금 갑옷") && plate.getArmor() == 38 && plate.getStrength() == 14 && plate.getHealth() == 0
                && chain.getName().endsWith("사슬 갑옷") && chain.getHealth() == 22 && chain.getStrength() == 14 && chain.getArmor() == 0);
        Equipment robe = make(Equipment.Slot.ARMOR, Equipment.Family.INTELLIGENCE, Equipment.Grade.C, 0);   // 견습 로브
        check("지능 방어구(로브): 체력과 지능이 오른다 (C등급 체력 15, 지능 9)",
                robe.getName().endsWith("로브") && robe.getHealth() == 15 && robe.getIntelligence() == 9 && robe.getStrength() == 0);
        int[] mana = { 15, 30, 45, 68, 90 };
        boolean accessory = true;
        for (int i = 0; i < 5; i++)
        {
            Equipment a = make(Equipment.Slot.ACCESSORY, null, grades[i], 0);
            accessory &= a.getMana() == mana[i] && a.cutsCooldown() == (i == 4) && a.getFamily() == null;
        }
        check("장신구: 마나만 오르고(E 15 ... A 90), A등급만 스킬 쿨타임 -1", accessory);
        check("이름과 설명: 등급 수식어 + 종류, 올려 주는 능력치를 적는다",
                strA.getName().equals("전설의 장검") && strA.describe().equals("체력 +15, 방어도 +8, 힘 +33")
                && make(Equipment.Slot.ACCESSORY, null, Equipment.Grade.A, 0).describe().equals("마나 +90, 스킬 쿨타임 -1"));

        // --- 착용 제한과 능력치 ---
        Paladin paladin = new Paladin("성기사");        // 힘 계열, 체력 10, 방어도 90, 마나 100, 힘 50
        Priest priest = new Priest("수호자");           // 지능 계열, 지능 100
        check("직업의 주 스탯 계열: 성기사 힘, 수호자 지능, 발키리 민첩",
                paladin.getFamily() == Equipment.Family.STRENGTH && priest.getFamily() == Equipment.Family.INTELLIGENCE
                && new LightKnight("발키리").getFamily() == Equipment.Family.AGILITY);
        check("착용 제한: 무기와 방어구는 같은 계열만, 장신구는 누구나",
                paladin.canEquip(strA) && !paladin.canEquip(intA) && priest.canEquip(intA) && !priest.canEquip(strA)
                && paladin.canEquip(make(Equipment.Slot.ACCESSORY, null, Equipment.Grade.E, 0))
                && priest.canEquip(make(Equipment.Slot.ACCESSORY, null, Equipment.Grade.E, 0)));
        boolean refused = false;
        try
        {
            paladin.equip(intA);
        }
        catch (IllegalArgumentException e)
        {
            refused = true;
        }
        check("착용 제한: 낄 수 없는 장비를 끼려 하면 거부한다", refused && paladin.getEquipped(Equipment.Slot.WEAPON) == null);

        paladin.takeMagicDamage(20);        // 방어도 90 -> 70
        check("착용: 처음에는 장비가 없고 능력치는 기본값", paladin.getEquipped(Equipment.Slot.WEAPON) == null
                && paladin.getStrength() == 50 && paladin.getMaxHealth() == 10);
        Equipment old = paladin.equip(strA);
        check("착용: 그 부위가 비어 있었으면 이전 장비는 null", old == null && paladin.getEquipped(Equipment.Slot.WEAPON) == strA);
        check("착용: 힘 +33, 최대 체력 +15, 최대 방어도 +8이 반영된다",
                paladin.getStrength() == 83 && paladin.getMaxHealth() == 25 && paladin.getMaxArmor() == 98);
        check("착용: 늘어난 만큼 현재 체력과 방어도도 늘어난다 (체력 10 -> 25, 방어도 70 -> 78)",
                paladin.getHealthPoint() == 25 && paladin.getArmor() == 78);
        check("착용: 늘어난 힘이 공격 피해에 반영된다", paladin.damageOf(paladin.getStrength()) == 83);
        Equipment other = make(Equipment.Slot.WEAPON, Equipment.Family.STRENGTH, Equipment.Grade.C, 1);
        Equipment replaced = paladin.equip(other);
        check("교체: 같은 부위를 끼면 원래 장비를 돌려주고 능력치가 새 장비 기준이 된다",
                replaced == strA && paladin.getStrength() == 65 && paladin.getMaxHealth() == 10);
        check("교체: 줄어든 최대 체력에 맞춰 현재 체력도 줄어든다 (25 -> 10)", paladin.getHealthPoint() == 10);
        Equipment taken = paladin.unequip(Equipment.Slot.WEAPON);
        check("벗기: 벗은 장비를 돌려주고 능력치가 원래대로", taken == other && paladin.getStrength() == 50
                && paladin.getEquipped(Equipment.Slot.WEAPON) == null && paladin.unequip(Equipment.Slot.WEAPON) == null);

        Equipment staff = make(Equipment.Slot.WEAPON, Equipment.Family.INTELLIGENCE, Equipment.Grade.A, 0);
        priest.equip(staff);
        priest.equip(make(Equipment.Slot.ARMOR, Equipment.Family.INTELLIGENCE, Equipment.Grade.B, 0));       // 견습 로브: 체력 15, 지능 9
        check("지능 계열: 지능과 마나가 오른다 (지능 100 + 33 + 14, 마나 300 + 60)",
                priest.getIntelligence() == 147 && priest.getMaxMana() == 360 && priest.getMaxHealth() == 50 + 8 + 22);
        priest.receiveEffect(new StatusEffect(StatusEffect.Type.INTELLIGENCE_UP, 0.5, 2));
        check("지능 증가 효과는 장비로 오른 지능에도 적용된다 (147 x 1.5)", priest.getIntelligence() == 220);

        LightKnight knight = new LightKnight("발키리");     // 민첩 50
        knight.equip(make(Equipment.Slot.WEAPON, Equipment.Family.AGILITY, Equipment.Grade.A, 0));
        check("민첩 계열: 민첩이 오르면 합동공격 확률도 오른다 (50 -> 83%)", Math.abs(knight.getCombinedChance() - 0.83) < 1e-9);

        // 죽은 파티원은 체력이 0으로 남는다
        Paladin dead = new Paladin("쓰러진 성기사");
        dead.takeDamage(100000);
        dead.equip(strA);
        check("착용: 쓰러진 파티원은 장비를 껴도 되살아나지 않는다", dead.isDead());

        // --- 장신구: 쿨타임 감소 ---
        Paladin cd = new Paladin("성기사");
        Skill judgement = cd.getSkills().get(0);            // 심판: 쿨타임 2
        Battle battle = new Battle(new ArrayList<>(List.of(cd)), new ArrayList<>(List.of(new JobTest.Dummy("적", 100, 0))));
        battle.start();
        judgement.use(cd, battle, battle.getEnemies().get(0));
        check("쿨타임: 장신구가 없으면 쿨타임 2턴 (사용 직후 3 남음)", judgement.getCooldownLeft() == 3);
        cd.endBattle();
        cd.equip(make(Equipment.Slot.ACCESSORY, null, Equipment.Grade.B, 0));
        judgement.use(cd, battle, battle.getEnemies().get(0));
        check("쿨타임: B등급 장신구는 쿨타임을 줄이지 않는다", judgement.getCooldownLeft() == 3);
        cd.endBattle();
        cd.equip(make(Equipment.Slot.ACCESSORY, null, Equipment.Grade.A, 0));
        check("쿨타임: A등급 장신구를 끼면 쿨타임이 1턴 준다", cd.getCooldownCut() == 1);
        judgement.use(cd, battle, battle.getEnemies().get(0));
        check("쿨타임: 심판 쿨타임 2 -> 1 (사용 직후 2 남음)", judgement.getCooldownLeft() == 2);
        cd.unequip(Equipment.Slot.ACCESSORY);
        check("쿨타임: 장신구를 벗으면 줄어들지 않는다", cd.getCooldownCut() == 0);
        Berserker berserker = new Berserker("버서커");
        berserker.equip(make(Equipment.Slot.ACCESSORY, null, Equipment.Grade.A, 0));
        Skill fury = berserker.getSkills().get(0);           // 광폭 일격: 쿨타임 1 -> 0 (매 턴 쓸 수 있다)
        Battle battle2 = new Battle(new ArrayList<>(List.of(berserker)), new ArrayList<>(List.of(new JobTest.Dummy("적", 1000, 0))));
        battle2.start();
        fury.use(berserker, battle2, battle2.getEnemies().get(0));
        berserker.endTurn();
        check("쿨타임: 쿨타임 1인 스킬은 0이 되어 바로 다음 턴에 또 쓴다 (0 밑으로는 내려가지 않는다)", fury.getCooldownLeft() == 0);

        // --- 전투 후 회복은 장비로 늘어난 최대치까지 ---
        Paladin refill = new Paladin("성기사");
        refill.equip(strA);
        refill.takeMagicDamage(50);
        refill.endBattle();
        check("전투 후: 방어도와 마나가 장비로 늘어난 최대치까지 가득 찬다", refill.getArmor() == 98 && refill.getMana() == refill.getMaxMana());

        // --- 가방과 Run ---
        Run run = new Run(party(), new Random(5));
        PartyMember pal = run.getParty().get(0);
        PartyMember pri = run.getParty().get(1);
        Equipment w1 = make(Equipment.Slot.WEAPON, Equipment.Family.STRENGTH, Equipment.Grade.D, 0);
        Equipment w2 = make(Equipment.Slot.WEAPON, Equipment.Family.STRENGTH, Equipment.Grade.B, 1);
        run.addEquipment(w1);
        run.addEquipment(w2);
        run.equip(pal, w1);
        check("가방: 끼면 가방에서 빠진다", pal.getEquipped(Equipment.Slot.WEAPON) == w1 && !run.getInventory().contains(w1)
                && run.getInventory().contains(w2));
        run.equip(pal, w2);
        check("가방: 같은 부위를 교체하면 원래 장비가 가방으로 돌아온다", pal.getEquipped(Equipment.Slot.WEAPON) == w2
                && run.getInventory().contains(w1) && !run.getInventory().contains(w2));
        run.unequip(pal, Equipment.Slot.WEAPON);
        check("가방: 벗으면 가방으로 돌아온다", pal.getEquipped(Equipment.Slot.WEAPON) == null && run.getInventory().size() == 2);
        boolean notOwned = false;
        try
        {
            run.equip(pal, make(Equipment.Slot.WEAPON, Equipment.Family.STRENGTH, Equipment.Grade.A, 0));
        }
        catch (IllegalArgumentException e)
        {
            notOwned = true;
        }
        check("가방: 가방에 없는 장비는 낄 수 없다", notOwned);
        boolean wrongFamily = false;
        Equipment staff2 = make(Equipment.Slot.WEAPON, Equipment.Family.INTELLIGENCE, Equipment.Grade.E, 0);
        run.addEquipment(staff2);
        try
        {
            run.equip(pal, staff2);
        }
        catch (IllegalArgumentException e)
        {
            wrongFamily = true;
        }
        check("가방: 주 스탯이 다른 직업에게는 낄 수 없고 가방에 그대로 남는다", wrongFamily && run.getInventory().contains(staff2));
        run.startStage(run.choices().get(0), msg -> { });
        boolean inBattle = false;
        try
        {
            run.equip(pri, staff2);
        }
        catch (IllegalStateException e)
        {
            inBattle = true;
        }
        check("가방: 전투 중에는 장비를 바꿀 수 없다", inBattle);

        // --- 무작위로 만들기: 파티의 계열에서만 나온다 ---
        Random random = new Random(3);
        Set<Equipment.Family> seen = new HashSet<>();
        boolean allowed = true, gradeSame = true, accessoryAny = true;
        int accessories = 0;
        for (int i = 0; i < 600; i++)
        {
            Equipment e = Equipment.random(random, Equipment.Grade.C, List.of(Equipment.Family.STRENGTH, Equipment.Family.INTELLIGENCE));
            gradeSame &= e.getGrade() == Equipment.Grade.C;
            if (e.getSlot() == Equipment.Slot.ACCESSORY)
            {
                accessories++;
                accessoryAny &= e.getFamily() == null;
            }
            else
            {
                seen.add(e.getFamily());
                allowed &= e.getFamily() == Equipment.Family.STRENGTH || e.getFamily() == Equipment.Family.INTELLIGENCE;
            }
        }
        check("무작위 장비: 요청한 등급이고, 무기와 방어구는 주어진 계열(힘, 지능)에서만 나온다",
                gradeSame && allowed && seen.size() == 2 && accessoryAny && accessories > 100 && accessories < 300);
        check("파티의 주 스탯 계열: 힘, 지능, 민첩이 모두 있는 파티는 세 가지, 힘 직업만이면 하나",
                run.partyFamilies().size() == 3
                && new Run(new ArrayList<>(List.of(new Paladin("a"), new Berserker("b"), new PressureTank("c"))), new Random(1))
                        .partyFamilies().equals(List.of(Equipment.Family.STRENGTH)));
        Run strengthOnly = new Run(new ArrayList<>(List.of(new Paladin("a"), new Berserker("b"), new PressureTank("c"))), new Random(2));
        strengthOnly.addGold(100000);
        Shop shop = new Shop(strengthOnly, new Random(4));
        boolean shopFamilies = true;
        for (Equipment e : shop.getStock())
        {
            shopFamilies &= e.getSlot() == Equipment.Slot.ACCESSORY || e.getFamily() == Equipment.Family.STRENGTH;
        }
        check("상점: 힘 직업만 있는 파티에게는 힘 계열 무기와 방어구(와 장신구)만 판다", shopFamilies);

        System.out.println(failed == 0 ? "ALL PASSED" : failed + " FAILED");
        if (failed > 0)
        {
            System.exit(1);
        }
    }
}
