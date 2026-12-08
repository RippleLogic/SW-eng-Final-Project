package game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/* 속성 A 직업 3개 동작 확인. 실행: java game.JobTest (실패가 있으면 종료 코드 1) */
public class JobTest
{
    /* 테스트용 적 */
    static class Dummy implements Combatant
    {
        private final String name;
        int hp;
        int armor;
        private final Effects effects = new Effects();

        Dummy(String name, int hp, int armor)
        {
            this.name = name;
            this.hp = hp;
            this.armor = armor;
        }

        public String getName()
        {
            return name;
        }

        public boolean isDead()
        {
            return hp <= 0;
        }

        public int takeDamage(int amount)
        {
            int absorbed = Math.min(armor, amount);
            armor -= absorbed;
            int overflow = amount - absorbed;
            hp -= overflow;
            return overflow;
        }

        public int takeMagicDamage(int amount)
        {
            return takeDamage(amount);
        }

        public Effects getEffects()
        {
            return effects;
        }
    }

    static int failures = 0;

    /* nextInt(bound)가 정해 준 값(bound로 나눈 나머지)을 차례로 돌려주는 난수. 다 쓰면 0 */
    static Random picks(int... values)
    {
        return new Random()
        {
            private int next = 0;

            @Override
            public int nextInt(int bound)
            {
                return next < values.length ? values[next++] % bound : 0;
            }
        };
    }

    static Paladin paladin;
    static Priest priest;
    static LightKnight knight;
    static Dummy e1;
    static Dummy e2;
    static Battle battle;

    static void check(String name, boolean ok)
    {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok)
        {
            failures++;
        }
    }

    /* 새 전투를 구성한다. 파티: 팔라딘, 사제, 기사 / 적: e1(방어도 10), e2 */
    static void reset()
    {
        paladin = new Paladin("팔라딘");
        priest = new Priest("사제");
        knight = new LightKnight("기사");
        e1 = new Dummy("적1", 100, 10);
        e2 = new Dummy("적2", 100, 0);
        List<PartyMember> allies = new ArrayList<>(List.of(paladin, priest, knight));
        List<Combatant> enemies = new ArrayList<>(List.of(e1, e2));
        battle = new Battle(allies, enemies);
    }

    /* 쓰러진 적 (영혼 획득 확인용) */
    static Monster a_deadMob()
    {
        Monster m = new BattleSessionTest.Mob1();
        m.takeDamage(1000);
        return m;
    }

    static boolean near(double a, double b)
    {
        return Math.abs(a - b) < 1e-9;
    }

    public static void main(String[] args)
    {
        // --- 팔라딘 ---
        reset();
        paladin.guard(priest);
        battle.start();
        priest.takeDamage(100); // 방어도가 있어 75로 줄고, 사제 방어도 10이 흡수, 남은 65가 팔라딘에게 이전 (다시 줄이지 않는다)
        check("팔라딘 패시브: 사제 체력 유지", priest.getHealthPoint() == 50);
        check("팔라딘 패시브: 팔라딘 방어도가 65 흡수", paladin.getArmor() == 25 && paladin.getHealthPoint() == 10);

        reset();
        battle.start();
        Skill stun = paladin.getSkills().get(0);
        check("방패 강타: 선두 적 기절", stun.use(paladin, battle, e1) && e1.getEffects().has(StatusEffect.Type.STUN));
        check("방패 강타: 고른 적만 기절 (맨 앞이 아니어도 된다)", !e2.getEffects().has(StatusEffect.Type.STUN));
        check("방패 강타: 마나 20 소모", paladin.getMana() == 80);
        check("방패 강타: 사용 직후 재사용 불가", !stun.canUse(paladin));
        paladin.endTurn();
        paladin.endTurn();
        check("방패 강타: 쿨타임 2턴 동안 사용 불가", !stun.canUse(paladin));
        paladin.endTurn();
        check("방패 강타: 그 다음 턴 사용 가능", stun.canUse(paladin));

        reset();
        battle.start();
        paladin.getSkills().get(1).use(paladin, battle, priest);
        check("지혜의 가호: 지능 100 -> 150", priest.getIntelligence() == 150);
        priest.endTurn();
        priest.endTurn();
        check("지혜의 가호: 2턴 뒤 해제", priest.getIntelligence() == 100);

        reset();
        battle.start();
        paladin.getSkills().get(2).use(paladin, battle, null);
        check("탈진의 일갈: 적 전체 공격 감소 30%",
                near(e1.getEffects().total(StatusEffect.Type.ATTACK_DOWN), 0.3)
                && near(e2.getEffects().total(StatusEffect.Type.ATTACK_DOWN), 0.3));

        // --- 사제 ---
        reset();
        battle.start();
        knight.setHealthPoint(5);
        paladin.setHealthPoint(1);
        priest.getSkills().get(0).use(priest, battle, null);
        check("치유의 기도: 아군 각각 최대 체력 20%(10) + 수호자 지능 30%(30) 회복 (5 -> 45)", knight.getHealthPoint() == 45);
        check("치유의 기도: 아군 모두에게 적용, 최대 체력까지 (1 -> 10)", paladin.getHealthPoint() == 10);
        check("치유의 기도: 쿨타임 3턴", priest.getSkills().get(0).getCooldownLeft() == 4);
        knight.setHealthPoint(0);
        priest.endBattle();
        priest.getSkills().get(0).use(priest, battle, null);
        check("치유의 기도: 쓰러진 아군은 되살리지 않는다", knight.getHealthPoint() == 0);
        knight.setHealthPoint(50);
        priest.endBattle();
        priest.setMana(300);
        priest.getSkills().get(0).use(priest, battle, null);

        knight.setMana(0);
        priest.setMana(100);
        priest.getSkills().get(1).use(priest, battle, null);
        check("마나의 기도: 아군 마나 최대 마나 30%(45) + 수호자 지능 20%(20)", knight.getMana() == 65);
        check("마나의 기도: 수호자 본인도 포함 (100 - 60 + 90 + 20 = 150)", priest.getMana() == 150);

        priest.getSkills().get(2).use(priest, battle, null);
        check("축복의 기도: 아군 피해량 +40%", knight.damageOf(100) == 140);
        knight.endTurn();
        check("축복의 기도: 행동 한 번 뒤에도 유지 (2턴)", knight.damageOf(100) == 140);
        knight.endTurn();
        check("축복의 기도: 두 번째 행동 뒤 해제", knight.damageOf(100) == 100);

        reset();
        battle.start();
        knight.takeDamage(1);
        knight.receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        check("사제 패시브: 피해 직후 디버프 해제", !knight.isStunned());
        knight.takeDamage(1);
        knight.receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        check("사제 패시브: 3턴에 1번만 발동", knight.isStunned());

        reset();
        battle.start();
        knight.receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        check("사제 패시브: 피해 없이 걸린 디버프는 해제하지 않음", knight.isStunned());

        // --- 경장갑 기사 ---
        reset();
        battle.start();
        knight.getSkills().get(0).use(knight, battle, e1);
        check("실명 일격: 고른 적 다음 공격 1회 무효",
                e1.getEffects().consume(StatusEffect.Type.ATTACK_NULLIFY)
                && !e1.getEffects().consume(StatusEffect.Type.ATTACK_NULLIFY));

        reset();
        battle.start();
        knight.getSkills().get(1).use(knight, battle, e1); // 피해 72(힘 40 + 민첩 50의 80%): 적1 방어도 10 -> 체력 62 감소, 방어도를 넘었으므로 적2는 72의 60%(43)
        check("성스러운 창: 피해는 (힘+민첩)의 80%(72), 방어도를 넘으면 다음 적은 원래 피해의 60%(43)", e1.hp == 38 && e2.hp == 57);

        reset();
        battle.start();
        e1.armor = 100;
        knight.getSkills().get(1).use(knight, battle, e1); // 피해 72가 방어도 100에 모두 흡수됨
        check("성스러운 창: 방어도를 못 넘으면 다음 적은 피해 없음", e1.hp == 100 && e1.armor == 28 && e2.hp == 100);

        reset();
        battle.start();
        knight.getSkills().get(1).use(knight, battle, e2); // 뒤의 적을 고르면 그 적만 맞는다 (그 뒤에는 적이 없다)
        check("성스러운 창: 고른 적이 맞고 앞의 적은 피해 없음", e1.hp == 100 && e2.hp < 100);

        reset();
        battle.start();
        knight.getSkills().get(2).use(knight, battle, knight);
        check("전술 지휘: 스킬 피해·회복량 +30%", knight.damageOf(100) == 130 && knight.healOf(100) == 130);

        reset();
        battle.start();
        paladin.takeDamage(50);
        priest.takeDamage(10);
        knight.takeDamage(20);
        knight.onCombinedAttack(60);
        check("기사 패시브: 전체 아군에게 준 피해량(60)만큼 임시 방어도",
                paladin.getTempArmor() == 60 && priest.getTempArmor() == 60 && knight.getTempArmor() == 60);
        paladin.takeMagicDamage(70);
        check("기사 패시브: 임시 방어도가 먼저 흡수하고 그다음 방어도", paladin.getTempArmor() == 0 && paladin.getArmor() == 43); // 물리 50은 37로 줄어 방어도 90-37=53, 그중 10 소모
        priest.endTurn();
        check("기사 패시브: 1턴 뒤 임시 방어도 사라짐", priest.getTempArmor() == 0 && knight.getTempArmor() == 60);

        // --- 전투 종료 정리: 쿨타임 초기화, 임시 방어도 제거, 체력·방어도·마나 유지 ---
        reset();
        battle.start();
        Skill used = paladin.getSkills().get(0);
        used.use(paladin, battle, e1);
        paladin.grantTempArmor(30, 1);
        paladin.endBattle();
        check("전투 종료: 스킬 쿨타임 초기화", used.canUse(paladin));
        check("전투 종료: 임시 방어도 제거", paladin.getTempArmor() == 0);
        paladin.receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 3));
        paladin.receiveEffect(new StatusEffect(StatusEffect.Type.DAMAGE_UP, 0.3, 3));
        paladin.endBattle();
        check("전투 종료: 상태 효과 제거", !paladin.isStunned() && paladin.damageOf(100) == 100);
        check("전투 종료: 체력은 그대로, 마나는 가득", paladin.getHealthPoint() == 10 && paladin.getMana() == paladin.getMaxMana());
        paladin.takeMagicDamage(40);
        priest.setMana(0);
        paladin.endBattle();
        priest.endBattle();
        check("전투 종료: 줄어든 방어도가 가득 찬다", paladin.getArmor() == paladin.getMaxArmor() && paladin.getHealthPoint() == 10);
        check("전투 종료: 바닥난 마나가 가득 찬다", priest.getMana() == priest.getMaxMana());

        reset();
        battle.start();
        knight.takeDamage(1);
        knight.receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1)); // 사제 패시브 발동
        priest.endBattle();
        battle.start();
        knight.takeDamage(1);
        knight.receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        check("전투 종료: 사제 패시브 쿨타임도 초기화", !knight.isStunned());

        // --- 새 직업 6종: 능력치(체력, 방어도, 마나, 힘, 지능, 민첩)만 정해져 있고 스킬은 비어 있다 ---
        PartyMember[] fresh = { new Berserker("a"), new PotionMage("b"), new TrapHunter("c"),
                                new PressureTank("d"), new Necromancer("e"), new Executioner("f") };
        int[][] stats = { { 200, 0, 0, 10, 0, 5 }, { 50, 40, 150, 0, 150, 30 }, { 70, 30, 100, 40, 20, 50 },
                          { 100, 50, 150, 10, 30, 0 }, { 70, 0, 300, 10, 70, 10 }, { 50, 30, 70, 30, 60, 60 } };
        int[] skillCount = { 3, 3, 3, 3, 3, 3 };
        for (int i = 0; i < fresh.length; i++)
        {
            PartyMember m = fresh[i];
            int[] st = stats[i];
            check("새 직업 " + m.getClass().getSimpleName() + ": 능력치",
                    m.getHealthPoint() == st[0] && m.getArmor() == st[1] && m.getMana() == st[2]
                    && m.getStrength() == st[3] && m.getIntelligence() == st[4] && m.getAgility() == st[5]);
            check("새 직업 " + m.getClass().getSimpleName() + ": 스킬 " + skillCount[i] + "개", m.getSkills().size() == skillCount[i]);
        }
        check("추격자 합동공격 확률 50%", near(fresh[2].getCombinedChance(), 0.5));
        check("공허 아귀 합동공격 확률 60%", near(fresh[5].getCombinedChance(), 0.6));
        check("민첩 아닌 직업은 합동공격 확률 0", fresh[0].getCombinedChance() == 0);

        // --- 피로도: 스택당 아군이 주는 피해 -2% ---
        Paladin tired = new Paladin("지친 성기사");
        Battle fatigueBattle = new Battle(new ArrayList<>(List.of(tired)), new ArrayList<>(List.of(new Dummy("적", 100, 0))));
        fatigueBattle.start();
        check("피로도: 0스택이면 피해 그대로", tired.damageOf(100) == 100);
        fatigueBattle.setFatigue(5);
        check("피로도: 5스택이면 피해 -10%", tired.damageOf(100) == 90);
        fatigueBattle.setFatigue(15);
        check("피로도: 15스택이면 피해 -30%", tired.damageOf(100) == 70);
        tired.getEffects().add(new StatusEffect(StatusEffect.Type.DAMAGE_UP, 0.3, 1));
        check("피로도: 다른 피해 증가와 곱해진다 (130 x 0.7 = 91)", tired.damageOf(100) == 91);
        fatigueBattle.setFatigue(100);
        check("피로도: 피해가 0 밑으로 내려가지 않고 회복량은 줄지 않는다", tired.damageOf(100) == 0 && tired.healOf(100) == 100);

        // --- 방어도: 물리 피해 25% 경감, 마법 피해는 경감 없음 ---
        PartyMember armored = new Paladin("a1");
        armored.takeDamage(40);
        check("방어도: 물리 피해 40은 30으로 줄어 방어도가 흡수", armored.getArmor() == 60 && armored.getHealthPoint() == 10);
        armored.takeMagicDamage(40);
        check("방어도: 마법 피해 40은 줄지 않고 방어도가 흡수", armored.getArmor() == 20);
        PartyMember thin = new LightKnight("a2");   // 방어도 20, 체력 50
        thin.takeDamage(40);
        check("방어도: 줄어든 피해 30 중 20은 방어도가, 10은 체력이 받는다", thin.getArmor() == 0 && thin.getHealthPoint() == 40);
        thin.takeDamage(8);
        check("방어도가 없으면 물리 피해도 줄지 않는다", thin.getHealthPoint() == 32);
        PartyMember thin2 = new LightKnight("a3");
        thin2.takeMagicDamage(40);
        check("방어도: 마법 피해는 방어도가 먼저 흡수하되 줄지 않는다 (체력 50 -> 30)", thin2.getHealthPoint() == 30);
        Monster armoredMob = new BattleSessionTest.Mob3();   // 체력 40, 방어도 15
        armoredMob.takeDamage(20);
        check("방어도: 적도 물리 피해 25% 경감 (20 -> 15, 방어도만 소모)", armoredMob.getArmor() == 0 && armoredMob.getHealth() == 40);
        Monster armoredMob2 = new BattleSessionTest.Mob3();
        armoredMob2.takeMagicDamage(20);
        check("방어도: 적에게 마법 피해는 줄지 않는다 (방어도 15 소모, 체력 5 감소)", armoredMob2.getArmor() == 0 && armoredMob2.getHealth() == 35);
        Monster bareMob = new BattleSessionTest.Mob1();
        bareMob.takeDamage(10);
        check("방어도가 없는 적은 물리 피해를 줄이지 않는다", bareMob.getHealth() == 20);

        // --- 스킬을 쓰지 못하는 이유 ---
        Paladin reasonPal = new Paladin("a4");
        Skill reasonSkill = reasonPal.getSkills().get(0);
        check("사용 이유: 쓸 수 있으면 null", reasonSkill.unusableReason(reasonPal) == null);
        reasonPal.setMana(5);
        check("사용 이유: 마나 부족", reasonSkill.unusableReason(reasonPal).contains("마나가 부족"));
        reasonPal.setMana(100);
        reasonSkill.use(reasonPal, new Battle(new ArrayList<>(List.of(reasonPal)), new ArrayList<>()), new Dummy("t", 10, 0));
        check("사용 이유: 쿨타임", reasonSkill.unusableReason(reasonPal).contains("쿨타임"));
        Berserker lowBz = new Berserker("a5");
        lowBz.setHealthPoint(20);
        check("사용 이유: 광전사 체력 부족", lowBz.getSkills().get(0).unusableReason(lowBz).contains("체력이 부족"));
        PressureTank emptyTk = new PressureTank("a6");
        check("사용 이유: 심연체 정신력 부족", emptyTk.getSkills().get(0).unusableReason(emptyTk).contains("정신력이 부족"));
        check("사용 이유: canUse와 일치", !emptyTk.getSkills().get(0).canUse(emptyTk) && emptyTk.getSkills().get(2).canUse(emptyTk));

        // --- 광전사 ---
        Berserker bz = new Berserker("광전사");
        PressureTank tk = new PressureTank("탱커");
        Necromancer nc = new Necromancer("네크로");
        Dummy a = new Dummy("a", 1000, 0);
        Dummy b = new Dummy("b", 1000, 0);
        Battle nb = new Battle(new ArrayList<>(List.of(bz, tk, nc)), new ArrayList<>(List.of(a, b)));
        nb.start();
        check("광전사 패시브: 체력이 가득이면 힘 10", bz.getStrength() == 10);
        bz.setHealthPoint(100);
        check("광전사 패시브: 잃은 체력 100의 80%(80)만큼 힘 증가", bz.getStrength() == 90);
        bz.setHealthPoint(200);
        Skill fury = bz.getSkills().get(0);
        check("광폭 일격: 사용", fury.use(bz, nb, a));
        check("광폭 일격: 체력 15%(30) 소모", bz.getHealthPoint() == 170);
        check("광폭 일격: 소모 뒤의 힘 10+24=34의 1.5배(51) 피해", a.hp == 949);
        bz.endBattle();
        bz.setHealthPoint(30);
        check("광폭 일격: 체력 30(소모량과 같음)이면 사용 불가", !fury.canUse(bz));
        bz.setHealthPoint(31);
        check("광폭 일격: 체력 31이면 사용 가능", fury.canUse(bz));
        bz.setHealthPoint(200);
        Skill wall = bz.getSkills().get(1);
        wall.use(bz, nb, null);
        check("피의 방벽: 체력 30%(60) 소모, 소모량의 2배(120) 임시 방어도", bz.getHealthPoint() == 140 && bz.getTempArmor() == 120);
        bz.endTurn();
        check("피의 방벽: 내 행동이 한 번 끝나도 유지", bz.getTempArmor() == 120);
        bz.endTurn();
        check("피의 방벽: 두 번째 행동이 끝나면 사라진다", bz.getTempArmor() == 0);
        bz.endBattle();
        bz.setHealthPoint(100);
        Skill feast = bz.getSkills().get(2);
        a.hp = 1000;
        feast.use(bz, nb, a);
        // 체력 100 -> 56(22% 소모), 힘 10+115(잃은 144의 80%)=125, 피해 125의 1.5배인 187, 전부 체력에 들어가 그 40%(74)를 회복한다
        check("포식의 일격: 피해 187, 적 기절", a.hp == 813 && a.getEffects().has(StatusEffect.Type.STUN));
        check("포식의 일격: 준 피해 187의 40%(74) 회복 (56 -> 130)", bz.getHealthPoint() == 130);
        bz.endBattle();
        bz.setHealthPoint(200);
        a.armor = 100000;
        bz.getSkills().get(2).use(bz, nb, a);
        check("포식의 일격: 방어도가 다 막으면 회복 없음 (200 - 44 = 156)", bz.getHealthPoint() == 156);
        a.armor = 0;
        a.hp = 1000;

        // --- 압력솥 탱커 ---
        tk.setHealthPoint(50);
        tk.onTurnEnd();
        check("압력솥 패시브: 앞의 적 1명에게 지능만큼(30) 마법 피해", a.hp == 970 && b.hp == 1000);
        check("압력솥 패시브: 준 피해의 20%(6) 회복하고 정신력에 쌓인다", tk.getHealthPoint() == 56 && tk.getSpirit() == 6);
        Skill expand = tk.getSkills().get(2);
        check("공허 물결: 마나 100 소모, 범위 2", expand.use(tk, nb, null) && tk.getFieldRange() == 2 && tk.getMana() == 50);
        tk.onTurnEnd();
        check("압력솥 패시브: 범위 2면 적 2명에게 피해", a.hp == 940 && b.hp == 970);
        check("압력솥 패시브: 두 명 합계 60의 20%(12) 회복", tk.getHealthPoint() == 68 && tk.getSpirit() == 18);
        a.hp = 0;
        tk.onTurnEnd();
        check("압력솥 패시브: 쓰러진 적은 세지 않는다", b.hp == 940);
        a.hp = 1000;
        Skill refund = tk.getSkills().get(0);
        tk.setMana(100);
        check("심연체: 정신력이 능력치 밑에 숫자로 보인다", "정신력 24".equals(tk.getExtraStat()));
        refund.use(tk, nb, null);
        check("정신력 흡수: 정신력 24의 30%(7)를 소모해 마나 7 회복", tk.getMana() == 107 && tk.getSpirit() == 17);
        check("정신력 흡수: 쿨타임 중에는 사용 불가", !tk.getSkills().get(0).canUse(tk));
        tk.onTurnEnd();
        Skill boost = tk.getSkills().get(1);
        check("정신력 압축: 정신력 29의 40%(11)를 소모해 지능 +11", boost.use(tk, nb, null) && tk.getIntelligence() == 41 && tk.getSpirit() == 18);
        tk.endBattle();
        check("심연체: 전투가 끝나면 범위와 정신력 초기화", tk.getFieldRange() == 1 && tk.getSpirit() == 0);
        check("정신력이 없으면 정신력 스킬 사용 불가", !tk.getSkills().get(0).canUse(tk) && !tk.getSkills().get(1).canUse(tk));
        tk.setMana(150);
        expand.use(tk, nb, null);
        for (int i = 0; i < 4; i++)
        {
            tk.endTurn();
        }
        tk.setMana(150);
        expand.use(tk, nb, null);
        check("공허 물결: 두 번 쓰면 범위 3", tk.getFieldRange() == 3);
        for (int i = 0; i < 4; i++)
        {
            tk.endTurn();
        }
        tk.setMana(150);
        check("공허 물결: 범위 3이면 더 못 늘린다", !expand.canUse(tk));

        // --- 순환의 군주 ---
        a.hp = 1000;
        nc.setMana(100);
        nc.getSkills().get(0).use(nc, nb, a);
        check("생명력 전환: 마나 소모 없이 지능 70의 50%(35) 마법 피해, 피해의 40%(14) 마나 회복", a.hp == 965 && nc.getMana() == 114);
        check("생명력 전환: 쿨타임 2턴", nc.getSkills().get(0).getCooldownLeft() == 3);
        nc.endBattle();
        tk.setHealthPoint(60);
        nc.getSkills().get(0).use(nc, nb, tk);
        check("생명력 전환: 아군에게도 쓸 수 있고 같은 피해 (방어도가 먼저 흡수)", tk.getHealthPoint() == 60 && tk.getArmor() == 15);
        nc.endBattle();
        for (int i = 0; i < 14; i++)
        {
            nc.onEnemyDied(a_deadMob());
        }
        check("수확: 영혼 14개까지는 지능이 그대로", nc.getSouls() == 14 && nc.getIntelligence() == 70 && "영혼 14".equals(nc.getExtraStat()));
        nc.onEnemyDied(a_deadMob());
        check("수확: 영혼이 15개 모이면 지능 +20", nc.getSouls() == 15 && nc.getIntelligence() == 90);
        for (int i = 0; i < 15; i++)
        {
            nc.onEnemyDied(a_deadMob());
        }
        check("수확: 15개마다 +20씩 쌓인다 (영혼 30개 = +40)", nc.getIntelligence() == 110);
        nc.endBattle();
        check("수확: 영혼은 전투가 끝나도 남는다", nc.getSouls() == 30 && nc.getIntelligence() == 110);
        a.hp = 1000;
        nc.getSkills().get(0).use(nc, nb, a);
        check("수확: 늘어난 지능이 스킬에 반영된다 (110의 50% = 55)", a.hp == 945);

        // 순환의 파도: 내 앞의 아군(나 포함)과 모든 적에게 닿는다
        Paladin wavePal = new Paladin("앞 아군");
        Necromancer waveNc = new Necromancer("군주");
        Priest wavePriest = new Priest("뒤 아군");
        Dummy w1 = new Dummy("적1", 500, 0);
        Dummy w2 = new Dummy("적2", 500, 0);
        Battle wb = new Battle(new ArrayList<>(List.of(wavePal, waveNc, wavePriest)), new ArrayList<>(List.of(w1, w2)));
        wb.start();
        wavePal.setHealthPoint(5);        // 마나 100/100 > 체력 5: 최대 체력의 100%(10)까지 회복
        waveNc.setHealthPoint(30);        // 마나 200/300(스킬 비용을 낸 뒤) > 체력 30: 최대 체력 70의 2/3인 46까지 회복
        wavePriest.setHealthPoint(5);     // 뒤에 있는 아군에게는 닿지 않는다
        check("순환의 파도: 마나 100, 쿨타임 5", waveNc.getSkills().get(1).use(waveNc, wb, null) && waveNc.getMana() == 200);
        check("순환의 파도: 앞의 아군과 본인은 마나가 체력보다 많으면 마나 비율만큼의 체력까지 회복 (성기사 100% = 10, 군주 2/3 = 46)",
                wavePal.getHealthPoint() == 10 && waveNc.getHealthPoint() == 46);
        check("순환의 파도: 뒤에 있는 아군에게는 닿지 않는다", wavePriest.getHealthPoint() == 5);
        check("순환의 파도: 모든 적에게 지능 70의 60%(42) 마법 피해", w1.hp == 458 && w2.hp == 458);
        wavePal.setHealthPoint(4);
        wavePal.setMana(4);               // 마나 4 = 체력 4: 마나가 더 많지 않으니 회복하지 않는다
        waveNc.endBattle();
        waveNc.getSkills().get(1).use(waveNc, wb, null);
        check("순환의 파도: 마나가 체력보다 많지 않으면(같아도) 회복하지 않는다", wavePal.getHealthPoint() == 4);
        wavePal.setMana(3);
        waveNc.endBattle();
        waveNc.getSkills().get(1).use(waveNc, wb, null);
        check("순환의 파도: 마나가 체력보다 적으면 회복하지 않는다", wavePal.getHealthPoint() == 4);
        wavePal.setHealthPoint(2);
        wavePal.setMana(60);              // 마나 60/100 > 체력 2: 최대 체력 10의 60%인 6까지만 회복
        waveNc.endBattle();
        waveNc.getSkills().get(1).use(waveNc, wb, null);
        check("순환의 파도: 마나가 60%면 체력도 최대 체력의 60%까지만 회복한다", wavePal.getHealthPoint() == 6);
        waveNc.endBattle();
        waveNc.getSkills().get(2).use(waveNc, wb, w1);
        check("노화: 마나 70, 지능의 30%(21) 마법 피해와 공격력 -60% 2턴",
                w1.hp == 458 - 42 - 42 - 42 - 21 && near(w1.getEffects().total(StatusEffect.Type.ATTACK_DOWN), 0.6)
                && w1.getEffects().getAll().get(0).getTurnsLeft() == 2);

        // --- 다락방 의사 ---
        PotionMage dr = new PotionMage("의사");
        Berserker friend = new Berserker("친구");
        Dummy d1 = new Dummy("적1", 300, 0);
        Dummy d2 = new Dummy("적2", 300, 0);
        Battle db = new Battle(new ArrayList<>(List.of(dr, friend)), new ArrayList<>(List.of(d1, d2)));
        db.setRandom(picks(0));
        db.start();
        check("실험용 물약: 차례가 오면 물약 1개를 만들어 보관", dr.getPotions().isEmpty() && "물약 0/5".equals(dr.getExtraStat()));
        dr.onTurnStart();
        check("실험용 물약: 무작위 물약 제조(여기서는 첫 번째 종류 = 회복)", dr.getPotions().equals(List.of(PotionMage.Potion.HEAL))
                && "물약 1/5".equals(dr.getExtraStat()));
        Skill bad = dr.getSkills().get(1);
        check("맛없는 물: 해로운 물약 제조, 마나 50", bad.use(dr, db, null) && dr.getPotions().get(1) == PotionMage.Potion.DAMAGE && dr.getMana() == 100);
        check("맛없는 물: 쿨타임 4턴", bad.getCooldownLeft() == 5);
        Skill good = dr.getSkills().get(0);
        check("맛있는 물: 이로운 물약 제조", good.use(dr, db, null) && dr.getPotions().get(2) == PotionMage.Potion.HEAL && dr.getMana() == 50);
        friend.setHealthPoint(50);
        dr.throwNext(friend);
        check("물약 던지기: 먼저 만든 물약(회복) = 지능 150의 50%(75) 회복", friend.getHealthPoint() == 125
                && dr.getPotions().size() == 2 && dr.nextPotion() == PotionMage.Potion.DAMAGE);
        dr.throwNext(d1);
        check("물약 던지기: 마법 피해 75", d1.hp == 225 && dr.getPotions().size() == 1);

        PotionMage dr2 = new PotionMage("의사2");
        Berserker friend2 = new Berserker("친구2");
        Dummy e1b = new Dummy("적1", 300, 0);
        Dummy e2b = new Dummy("적2", 300, 0);
        Battle db2 = new Battle(new ArrayList<>(List.of(dr2, friend2)), new ArrayList<>(List.of(e1b, e2b)));
        db2.setRandom(picks(4, 0, 6, 3));   // 기절, 회복, 중독, 마법 피해
        db2.start();
        Skill waterfall = dr2.getSkills().get(2);
        check("폭포수: 물약이 없으면 사용 불가", waterfall.unusableReason(dr2).contains("물약이 없"));
        for (int i = 0; i < 4; i++)
        {
            dr2.onTurnStart();
        }
        friend2.setHealthPoint(50);
        List<Skill.Target> plan = waterfall.targetPlan(dr2);
        check("폭포수: 조준 안내에 정확한 효과가 나온다 (회복 112, 중독 2스택 33)", waterfall.planDetail(dr2, 1).equals("체력 112 회복")
                && waterfall.planDetail(dr2, 2).contains("중독 2스택") && waterfall.planDetail(dr2, 2).contains("스택당 33"));
        check("폭포수: 물약마다 대상 종류(해로운 건 적, 이로운 건 아군)와 설명",
                plan.equals(List.of(Skill.Target.ENEMY, Skill.Target.ALLY, Skill.Target.ENEMY, Skill.Target.ENEMY))
                && "회복 물약".equals(waterfall.planLabel(dr2, 1)));
        check("폭포수: 모든 물약을 고른 대상에게 던진다, 마나 70",
                waterfall.useMulti(dr2, db2, new ArrayList<>(List.of(e1b, friend2, e2b, e1b))) && dr2.getMana() == 80 && dr2.getPotions().isEmpty());
        check("폭포수: 기절은 턴 수 2배(1 -> 2)", e1b.getEffects().has(StatusEffect.Type.STUN)
                && e1b.getEffects().getAll().get(0).getTurnsLeft() == 2);
        check("폭포수: 회복량 1.5배 (75 -> 112)", friend2.getHealthPoint() == 162);
        check("폭포수: 중독은 스택 하나가 지능 150의 15%의 1.5배(33), 스택 2배(2) = 합계 66",
                near(e2b.getEffects().total(StatusEffect.Type.POISON), 66) && e2b.getEffects().getAll().get(0).getTurnsLeft() == 2);
        check("폭포수: 마법 피해 1.5배 (112)", e1b.hp == 188);

        PotionMage dr3 = new PotionMage("의사3");
        Berserker friend3 = new Berserker("친구3");
        Dummy e1c = new Dummy("적1", 300, 0);
        Battle db3 = new Battle(new ArrayList<>(List.of(dr3, friend3)), new ArrayList<>(List.of(e1c)));
        db3.setRandom(picks(2, 1, 5));      // 공격력 강화, 디버프 제거, 공격력 감소
        db3.start();
        for (int i = 0; i < 3; i++)
        {
            dr3.onTurnStart();
        }
        friend3.getEffects().add(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        dr3.throwNext(friend3);
        check("공격력 강화 물약: 대상의 피해 +40%, 1턴", friend3.damageOf(100) == 140 && friend3.getEffects().getAll().size() == 2);
        dr3.throwNext(friend3);
        check("디버프 제거 물약: 기절은 없애고 이로운 효과는 남긴다", !friend3.isStunned() && friend3.damageOf(100) == 140);
        dr3.throwNext(e1c);
        check("공격력 감소 물약: 적의 공격력 -40%, 1턴", near(e1c.getEffects().total(StatusEffect.Type.ATTACK_DOWN), 0.4));
        dr3.endBattle();
        for (int i = 0; i < 6; i++)
        {
            dr3.onTurnStart();
        }
        check("물약은 최대 5개까지 보관, 전투가 끝나도 그대로", dr3.getPotions().size() == 5);
        dr3.endBattle();
        check("물약: 전투가 끝나도 들고 있는다", dr3.getPotions().size() == 5);
        check("맛있는 물, 맛없는 물: 5개면 만들 수 없다 (이유 안내)",
                dr3.getSkills().get(0).unusableReason(dr3).contains("가득") && dr3.getSkills().get(1).unusableReason(dr3).contains("가득"));

        // --- 추격자 ---
        TrapHunter th = new TrapHunter("추격자");
        Berserker thFriend = new Berserker("친구4");
        Dummy t1 = new Dummy("적1", 300, 0);
        Dummy t2 = new Dummy("적2", 300, 0);
        Dummy t3 = new Dummy("적3", 300, 0);
        Battle tb = new Battle(new ArrayList<>(List.of(th, thFriend)), new ArrayList<>(List.of(t1, t2, t3)));
        tb.setRandom(picks(0, 1, 0));
        tb.start();
        check("독화살 연사: 마나 30, 쿨타임 2", th.getSkills().get(0).use(th, tb, null) && th.getMana() == 70);
        check("독화살 연사: 무작위 적에게 3발, 한 발에 중독 1스택(지능 20의 50% = 10), 한 적의 중독은 하나로 합쳐진다",
                near(t1.getEffects().total(StatusEffect.Type.POISON), 20) && t1.getEffects().getAll().size() == 1
                && t1.getEffects().getAll().get(0).getTurnsLeft() == 2 && near(t2.getEffects().total(StatusEffect.Type.POISON), 10)
                && t3.getEffects().getAll().isEmpty() && t2.getEffects().getAll().get(0).getTurnsLeft() == 1);
        check("약점 포착: 디버프 없는 적은 피해 그대로(40)", th.damageOn(t3, th.getStrength()) == 40);
        check("약점 포착: 디버프(중독)에 걸린 적은 피해 +15% (46)", th.damageOn(t2, th.getStrength()) == 46);
        t3.getEffects().add(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        check("약점 포착: 기절도 디버프다", th.damageOn(t3, th.getStrength()) == 46);
        Dummy t4 = new Dummy("적4", 300, 0);
        Skill trap = th.getSkills().get(1);
        check("추격의 덫: 마나 40, 대상에게 표식(피해 = 힘 40)",
                trap.use(th, tb, t4) && th.getMana() == 30 && near(t4.getEffects().total(StatusEffect.Type.TRAP), 40));
        check("전술적 후퇴: 마나 30, 공격력 -40%를 2턴",
                th.getSkills().get(2).use(th, tb, t4) && th.getMana() == 0
                && near(t4.getEffects().total(StatusEffect.Type.ATTACK_DOWN), 0.4));
        check("전술적 후퇴: 쓴 사람은 지정 불가가 된다", th.getEffects().has(StatusEffect.Type.UNTARGETABLE));
        BattleSessionTest.Mob1 picker = new BattleSessionTest.Mob1();
        List<PartyMember> pair = new ArrayList<>(List.of(th, thFriend));
        check("지정 불가: 맨 앞이어도 적의 공격 대상으로 고르지 않는다", picker.intentTarget(pair) == thFriend);
        thFriend.getEffects().add(new StatusEffect(StatusEffect.Type.UNTARGETABLE, 0, 1));
        check("지정 불가: 고를 수 있는 아군이 없으면 대상이 없다", picker.intentTarget(pair) == null);
        thFriend.getEffects().clear(StatusEffect.Type.UNTARGETABLE);
        th.endTurn();
        check("지정 불가: 쓴 차례가 끝나도 유지", th.getEffects().has(StatusEffect.Type.UNTARGETABLE));
        th.endTurn();
        check("지정 불가: 다음에 행동을 마치면 사라진다", !th.getEffects().has(StatusEffect.Type.UNTARGETABLE)
                && picker.intentTarget(pair) == th);

        // --- 공허 아귀 ---
        Executioner ex = new Executioner("공허 아귀");
        Battle eb = new Battle(new ArrayList<>(List.of(ex)), new ArrayList<>(List.of(new Dummy("적", 100, 0))));
        eb.start();
        BattleSessionTest.Mob3 armoredFoe = new BattleSessionTest.Mob3();      // 체력 40, 방어도 15 (합계 55)
        check("공포 감지: 처음 힘은 30", ex.getStrength() == 30);
        armoredFoe.takeDamage(30);                                          // 25% 줄어 22: 방어도 15가 막고 체력 7이 줄어 남은 33
        ex.onDamageDealt(armoredFoe);
        int remain = armoredFoe.getHealth() + armoredFoe.getArmor();
        check("공포 감지: 남은 체력+방어도(" + remain + ")가 합계 55의 30%(16.5)를 넘으면 힘이 오르지 않는다", remain > 16 && ex.getStrength() == 30);
        armoredFoe.takeDamage(1000);
        ex.onDamageDealt(armoredFoe);
        check("공포 감지: 30% 이하로 떨어지면 힘 +30", ex.getStrength() == 60);
        ex.onDamageDealt(armoredFoe);
        check("공포 감지: 같은 적으로는 한 번만", ex.getStrength() == 60);
        BattleSessionTest.Mob2 second = new BattleSessionTest.Mob2();      // 체력 20, 방어도 0
        second.takeDamage(14);                                              // 남은 6 = 30%
        ex.onDamageDealt(second);
        check("공포 감지: 정확히 30%도 해당, 적마다 쌓인다 (+30 더)", ex.getStrength() == 90);
        ex.endBattle();
        check("공포 감지: 전투가 끝나면 사라진다", ex.getStrength() == 30);

        // 심연 속 미끼, 커져나가는 공포, 공허 포식
        Executioner ex2 = new Executioner("공허 아귀");
        Berserker baitFriend = new Berserker("아군1");
        Paladin baitFriend2 = new Paladin("아군2");
        Dummy f1 = new Dummy("적1", 500, 0);
        Dummy f2 = new Dummy("적2", 500, 0);
        Dummy f3 = new Dummy("적3", 500, 0);
        Battle fb = new Battle(new ArrayList<>(List.of(ex2, baitFriend, baitFriend2)), new ArrayList<>(List.of(f1, f2, f3)));
        fb.start();
        Skill bait = ex2.getSkills().get(0);
        check("심연 속 미끼: 마나 25, 고른 아군에게 미끼", bait.use(ex2, fb, baitFriend) && ex2.getMana() == 45
                && baitFriend.getEffects().has(StatusEffect.Type.BAIT));
        ex2.endBattle();
        bait.use(ex2, fb, baitFriend2);
        check("심연 속 미끼: 미끼는 한 번에 하나만 (아군1의 미끼가 아군2로 옮겨진다)",
                !baitFriend.getEffects().has(StatusEffect.Type.BAIT) && baitFriend2.getEffects().has(StatusEffect.Type.BAIT));
        check("심연 속 미끼: 미끼는 해로운 효과가 아니다 (디버프 제거 물약 등이 지우지 않는다)", !baitFriend2.getEffects().hasDebuff());
        Battle alone = new Battle(new ArrayList<>(List.of(new Executioner("혼자"))), new ArrayList<>(List.of(f1)));
        alone.start();
        Executioner lonely = (Executioner) alone.getAllies().get(0);
        check("심연 속 미끼: 미끼를 줄 아군이 없으면 사용 불가", lonely.getSkills().get(0).unusableReason(lonely).contains("아군이 없"));

        ex2.endBattle();
        f2.getEffects().add(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        Skill spread = ex2.getSkills().get(1);
        check("커져나가는 공포: 마나 30, 디버프에 걸린 적 양옆의 적에게 공포 1턴", spread.use(ex2, fb, null) && ex2.getMana() == 40
                && f1.getEffects().has(StatusEffect.Type.FEAR) && f3.getEffects().has(StatusEffect.Type.FEAR)
                && f1.getEffects().getAll().get(0).getTurnsLeft() == 1);
        check("커져나가는 공포: 디버프에 걸린 적 자신은 공포가 늘지 않는다", f2.getEffects().getAll().size() == 1);
        BattleSessionTest.Mob1 scared = new BattleSessionTest.Mob1();
        scared.getEffects().add(new StatusEffect(StatusEffect.Type.FEAR, 0, 1));
        check("공포: 기절과 같은 효과이고 해로운 효과다", scared.isStunned() && scared.getEffects().hasDebuff());
        Paladin scaredPal = new Paladin("겁먹은 성기사");
        scaredPal.getEffects().add(new StatusEffect(StatusEffect.Type.FEAR, 0, 1));
        check("공포: 아군도 행동하지 못한다", scaredPal.isStunned());
        f1.getEffects().clear();
        f3.getEffects().clear();
        f2.getEffects().clear();
        f1.getEffects().add(new StatusEffect(StatusEffect.Type.POISON, 5, 2));
        f3.hp = 0;
        ex2.endBattle();
        spread.use(ex2, fb, null);
        check("커져나가는 공포: 한 번 퍼진 공포는 다시 퍼지지 않고, 쓰러진 적은 건너뛴다",
                f2.getEffects().has(StatusEffect.Type.FEAR) && f3.getEffects().getAll().isEmpty() && !f1.getEffects().has(StatusEffect.Type.FEAR));
        f3.hp = 500;

        Dummy fv = new Dummy("표적", 1000, 0);
        Skill devour = ex2.getSkills().get(2);
        ex2.endBattle();
        check("공허 포식: 디버프가 없으면 지능 60만큼 마법 피해, 마나 20", devour.use(ex2, fb, fv) && fv.hp == 940 && ex2.getMana() == 50);
        ex2.endBattle();
        fv.getEffects().add(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        fv.getEffects().add(new StatusEffect(StatusEffect.Type.ATTACK_DOWN, 0.3, 1));
        devour.use(ex2, fb, fv);
        check("공허 포식: 디버프 2개면 40%씩 곱해서 60 x 1.4 x 1.4 = 117", fv.hp == 940 - 117);

        System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
        if (failures > 0)
        {
            System.exit(1);
        }
    }
}
