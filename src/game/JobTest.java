package game;

import java.util.ArrayList;
import java.util.List;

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

        public Effects getEffects()
        {
            return effects;
        }
    }

    static int failures = 0;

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
        priest.takeDamage(100); // 사제 방어도 10 흡수, 90이 팔라딘에게 이전
        check("팔라딘 패시브: 사제 체력 유지", priest.getHealthPoint() == 50);
        check("팔라딘 패시브: 팔라딘 방어도가 90 흡수", paladin.getArmor() == 0 && paladin.getHealthPoint() == 10);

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
        priest.getSkills().get(0).use(priest, battle, knight);
        check("치유: 최대 체력 25%(12) + 사제 지능 40%(40) 회복, 최대 체력까지", knight.getHealthPoint() == 50);

        knight.setMana(0);
        priest.getSkills().get(1).use(priest, battle, null);
        check("마나의 기도: 본인 제외 아군 마나 최대 마나 30%(45) + 사제 지능 30%(30)",
                knight.getMana() == 75 && priest.getMana() == 300 - 30 - 60);

        priest.getSkills().get(2).use(priest, battle, null);
        check("축복의 함성: 아군 피해량 +30%", knight.damageOf(100) == 130);
        knight.endTurn();
        check("축복의 함성: 다음 행동 뒤 해제", knight.damageOf(100) == 100);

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
        knight.getSkills().get(1).use(knight, battle, e1); // 피해 70: 적1 방어도 10 -> 체력 60 감소, 방어도를 넘었으므로 적2도 70
        check("관통 찌르기: 방어도를 넘으면 다음 적도 똑같은 피해(70)", e1.hp == 40 && e2.hp == 30);

        reset();
        battle.start();
        e1.armor = 100;
        knight.getSkills().get(1).use(knight, battle, e1); // 피해 70이 방어도 100에 모두 흡수됨
        check("관통 찌르기: 방어도를 못 넘으면 다음 적은 피해 없음", e1.hp == 100 && e1.armor == 30 && e2.hp == 100);

        reset();
        battle.start();
        knight.getSkills().get(1).use(knight, battle, e2); // 뒤의 적을 고르면 그 적만 맞는다 (그 뒤에는 적이 없다)
        check("관통 찌르기: 고른 적이 맞고 앞의 적은 피해 없음", e1.hp == 100 && e2.hp < 100);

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
        paladin.takeDamage(70);
        check("기사 패시브: 임시 방어도가 먼저 흡수하고 그다음 방어도", paladin.getTempArmor() == 0 && paladin.getArmor() == 30); // 방어도 90-50=40 중 10 소모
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
        check("전투 종료: 체력, 방어도, 마나는 그대로",
                paladin.getHealthPoint() == 10 && paladin.getArmor() == 90 && paladin.getMana() == 80);

        reset();
        battle.start();
        knight.takeDamage(1);
        knight.receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1)); // 사제 패시브 발동
        priest.endBattle();
        battle.start();
        knight.takeDamage(1);
        knight.receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        check("전투 종료: 사제 패시브 쿨타임도 초기화", !knight.isStunned());

        System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
        if (failures > 0)
        {
            System.exit(1);
        }
    }
}
