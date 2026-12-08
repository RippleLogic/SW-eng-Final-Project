package game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/* 일반 몬스터 8종의 행동 확인 (화면 없이). 실행: java game.NormalMobTest (실패가 있으면 종료 코드 1) */
public class NormalMobTest
{
    static void check(String name, boolean ok)
    {
        BattleSessionTest.check(name, ok);
    }

    static NormalMob mob(NormalMob.Kind kind)
    {
        return new NormalMob(kind);
    }

    /* 몬스터들과 기본 파티로 전투를 만들고 전투 시작 패시브까지 발동한다 */
    static Battle battle(Monster... monsters)
    {
        Battle b = new Battle(BattleSessionTest.party(), new ArrayList<Combatant>(List.of(monsters)));
        b.start();
        for (Monster m : monsters)
        {
            m.onBattleStart(b);
        }
        return b;
    }

    /* 행동 한 번 (전투 진행 코드가 하는 것과 같은 순서) */
    static void turn(Monster m, Battle b)
    {
        m.act(b);
        m.endTurn();
    }

    public static void main(String[] args)
    {
        // --- 탱커: 못 박힌 망령 기사는 아군 몬스터 대신 맞는다 ---
        NormalMob knight = mob(NormalMob.Kind.GHOST_KNIGHT);
        NormalMob sentry = mob(NormalMob.Kind.SENTRY);
        battle(sentry, knight);
        int knightBefore = knight.getHealth() + knight.getArmor();
        sentry.takeDamage(10);
        check("망령 기사: 아군이 맞으면 대신 피해를 받는다",
                sentry.getHealth() == sentry.getMaxHealth() && knight.getHealth() + knight.getArmor() == knightBefore - 7);
        knight.takeDamage(10_000);
        sentry.takeDamage(10);
        check("망령 기사: 쓰러지면 더는 대신 맞지 않는다", sentry.getHealth() == sentry.getMaxHealth() - 10);

        // --- 탱커: 피 묻은 방패병은 한 턴 모은 뒤 2배로 강타 ---
        NormalMob shield = mob(NormalMob.Kind.SHIELDMAN);
        Battle b2 = battle(shield);
        PartyMember front = b2.getAllies().get(0);
        int hp = front.getHealthPoint() + front.getArmor();
        check("방패병: 첫 턴은 힘 모으기 예고", shield.intentType() == Monster.Intent.CHARGE);
        turn(shield, b2);
        check("방패병: 모으는 턴에는 피해가 없다", front.getHealthPoint() + front.getArmor() == hp);
        check("방패병: 다음 턴은 강타 예고(10x2=20)",
                shield.intentType() == Monster.Intent.HEAVY_ATTACK && shield.intentDamage() == 20);
        turn(shield, b2);
        check("방패병: 강타 20은 방어도가 있는 전열에 25% 줄어 15", front.getHealthPoint() + front.getArmor() == hp - 15);

        // --- 근딜: 집행수는 공격할 때마다 공격력이 2 늘어난다 ---
        NormalMob exe = mob(NormalMob.Kind.EXECUTIONER);
        Battle b3 = battle(exe);
        turn(exe, b3);
        turn(exe, b3);
        check("집행수: 두 번 공격하면 공격력 +4", exe.getAttack() == 16 && exe.intentDamage() == 16);

        // --- 원딜: 석궁병은 조준 후 가장 약한 파티원을 저격, 기절하면 조준이 끊긴다 ---
        NormalMob bow = mob(NormalMob.Kind.CROSSBOWMAN);
        Battle b5 = battle(bow);
        PartyMember weakest = b5.getAllies().get(1);
        weakest.setHealthPoint(1);    // 사제를 체력 1만 남겨 가장 약하게 만든다
        PartyMember lowest = b5.getAllies().get(0);
        for (PartyMember p : b5.getAllies())
        {
            if (!p.isDead() && p.getHealthPoint() < lowest.getHealthPoint())
            {
                lowest = p;
            }
        }
        check("석궁병: 첫 턴은 조준 예고", bow.intentType() == Monster.Intent.AIM);
        turn(bow, b5);
        check("석궁병: 조준 다음은 저격 예고, 대상은 체력이 가장 낮은 파티원",
                bow.intentType() == Monster.Intent.SNIPE && bow.intentTarget(b5.getAllies()) == lowest);
        bow.getEffects().add(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        turn(bow, b5);
        check("석궁병: 조준 중 기절하면 조준이 끊긴다", bow.intentType() == Monster.Intent.AIM);
        turn(bow, b5);
        check("석궁병: 대상이 체력 1짜리 사제", lowest == weakest && lowest.getHealthPoint() == 1);
        int before = lowest.getHealthPoint();
        check("석궁병: 저격 예상 피해는 8x2.5=20", bow.intentDamage() == 20);
        turn(bow, b5);
        check("석궁병: 저격이 가장 약한 파티원에게 들어간다", lowest.getHealthPoint() < before || lowest.isDead());

        // --- 서폿: 성가대원은 공격력과 방어도를 번갈아 준다 ---
        NormalMob choir = mob(NormalMob.Kind.CHOIR);
        NormalMob ally = mob(NormalMob.Kind.SENTRY);
        Battle b6 = battle(ally, choir);
        turn(choir, b6);
        check("성가대원: 첫 행동은 아군 공격력 강화(+30%)",
                ally.getEffects().has(StatusEffect.Type.DAMAGE_UP) && choir.getEffects().has(StatusEffect.Type.DAMAGE_UP));
        int armor = ally.getArmor();
        turn(choir, b6);
        check("성가대원: 다음 행동은 방어도 +6", ally.getArmor() == armor + 6 && ally.getMaxArmor() >= ally.getArmor());

        // --- 서폿: 종지기는 예고 후 전체 버프와 디버프를 번갈아 건다 ---
        NormalMob bell = mob(NormalMob.Kind.BELL_RINGER);
        NormalMob ally2 = mob(NormalMob.Kind.SENTRY);
        Battle b7 = battle(ally2, bell);
        check("종지기: 먼저 준비 예고", bell.intentType() == Monster.Intent.CHARGE);
        turn(bell, b7);
        check("종지기: 준비 다음은 강화 예고", bell.intentType() == Monster.Intent.BUFF);
        turn(bell, b7);
        check("종지기: 아군 몬스터 전체가 강화된다",
                ally2.getEffects().has(StatusEffect.Type.DAMAGE_UP) && bell.getEffects().has(StatusEffect.Type.DAMAGE_UP));
        turn(bell, b7);
        check("종지기: 다음 주기는 약화 예고", bell.intentType() == Monster.Intent.DEBUFF);
        turn(bell, b7);
        check("종지기: 파티 전체가 약화된다",
                b7.getAllies().stream().allMatch(p -> p.getEffects().has(StatusEffect.Type.ATTACK_DOWN)));

        // --- 서폿: 전열이 모두 쓰러지면 직접 약하게 공격한다 ---
        for (NormalMob.Kind kind : new NormalMob.Kind[] { NormalMob.Kind.CHOIR, NormalMob.Kind.BELL_RINGER })
        {
            NormalMob support = mob(kind);
            NormalMob loneFront = mob(NormalMob.Kind.SENTRY);
            Battle alone = battle(loneFront, support);
            support.onBattleStart(alone);
            check("서폿: 전열이 있으면 공격하지 않는다", support.intentType() != Monster.Intent.ATTACK);
            loneFront.setHealthPoint(0);
            PartyMember head = alone.getAllies().get(0);
            int sum = head.getHealthPoint() + head.getArmor() + head.getTempArmor();
            check("서폿: 전열이 없으면 공격을 예고한다", support.intentType() == Monster.Intent.ATTACK);
            turn(support, alone);
            check("서폿: 전열이 없으면 맨 앞 파티원을 때린다", head.getHealthPoint() + head.getArmor() + head.getTempArmor() < sum);
        }

        // --- 정예: 거머리 숙주 ---
        EliteMob host = new EliteMob(EliteMob.Kind.LEECH_HOST);
        Battle bh = battle(host);
        PartyMember fh = bh.getAllies().get(0);
        int hpH = fh.getHealthPoint() + fh.getArmor();
        check("거머리 숙주: 거머리 3마리면 8x3 예고", host.getLeeches() == 3 && host.intentDamage() == 24
                && host.intentType() == Monster.Intent.ATTACK);
        turn(host, bh);
        check("거머리 숙주: 거머리 수만큼 연속 공격(3연타, 방어도로 25% 줄어 18)", fh.getHealthPoint() + fh.getArmor() == hpH - 18);
        host.takeDamage(4);   // 방어도로 25% 줄어 3이 들어간다
        check("거머리 숙주: 맞으면 거머리가 한 마리 떨어져 2연타(16)", host.getLeeches() == 2 && host.intentDamage() == 16);
        host.takeDamage(0);   // 피해가 없으면 맞은 것으로 세지 않는다
        check("거머리 숙주: 피해 0은 맞은 것으로 세지 않는다", host.getLeeches() == 2);
        host.takeDamage(4);   // 방어도로 25% 줄어 3이 들어간다
        check("거머리 숙주: 1마리면 1타(8)", host.getLeeches() == 1 && host.intentDamage() == 8);
        turn(host, bh);
        check("거머리 숙주: 1마리일 때 한 번만 문다(6)", fh.getHealthPoint() + fh.getArmor() == hpH - 18 - 6);
        host.takeDamage(30);   // 방어도를 넘겨 체력도 깎는다
        check("거머리 숙주: 0마리가 되면 공격 대신 거머리 모으기 예고",
                host.getLeeches() == 0 && host.intentType() == Monster.Intent.HEAL && host.intentDamage() == 0);
        int hpBeforeRecall = fh.getHealthPoint() + fh.getArmor();
        int hostHp = host.getHealth();
        turn(host, bh);
        check("거머리 숙주: 0마리인 턴에는 공격하지 않는다", fh.getHealthPoint() + fh.getArmor() == hpBeforeRecall);
        check("거머리 숙주: 거머리 3마리를 다시 모으고 체력을 조금 회복한다",
                host.getLeeches() == 3 && host.getHealth() > hostHp);
        BattleSession sh = BattleSessionTest.sessionRoll(BattleSessionTest.party(),
                BattleSessionTest.mobs(new EliteMob(EliteMob.Kind.LEECH_HOST)), 0.0);
        sh.basicAttack();   // 팔라딘이 한 번 때리고, 합동공격으로 기사가 한 번 더 때린다 (확률 판정 0.0은 발동)
        check("거머리 숙주: 합동공격까지 두 번 맞으면 거머리가 둘 떨어진다(연타 취약)",
                ((EliteMob) sh.getMonsters().get(0)).getLeeches() == 1);

        // --- 정예: 나머지 종류 ---
        EliteMob bearer = new EliteMob(EliteMob.Kind.BANNER_BEARER);
        NormalMob guard = new NormalMob(NormalMob.Kind.SENTRY);
        bearer.onBattleStart(battle(guard, bearer));
        check("깃발 기수: 살아 있는 동안 적 피해 +25%", guard.damageOf(12) == 15);
        bearer.takeDamage(500);
        check("깃발 기수: 쓰러지면 효과가 사라진다", guard.damageOf(12) == 12);

        EliteMob headsman = new EliteMob(EliteMob.Kind.HEADSMAN);
        Battle be = battle(headsman);
        headsman.onBattleStart(be);
        PartyMember dying = be.getAllies().get(1);
        dying.setHealthPoint(1);
        check("처형관: 체력 20% 이하인 아군을 3배로 노린다",
                headsman.intentTarget(be.getAllies()) == dying && headsman.intentDamage() == 36);

        EliteMob berserker = new EliteMob(EliteMob.Kind.CHAINED_BERSERKER);
        berserker.takeMagicDamage(55);
        check("광전사: 체력을 절반 잃으면 피해 1.5배", berserker.intentDamage() == 18);

        EliteMob coffin = new EliteMob(EliteMob.Kind.COFFIN_KEEPER);
        Battle bc = battle(coffin);
        turn(coffin, bc);
        check("관짝지기: 한 명을 가둔다", bc.getAllies().stream().filter(PartyMember::isStunned).count() == 1);
        coffin.takeMagicDamage(30);
        check("관짝지기: 피해 30을 받으면 풀어 준다", bc.getAllies().stream().noneMatch(PartyMember::isStunned));

        EliteMob tower = new EliteMob(EliteMob.Kind.WATCHTOWER);
        NormalMob shooter = new NormalMob(NormalMob.Kind.SENTRY);
        Battle bt = battle(shooter, tower);
        turn(tower, bt);
        PartyMember marked = bt.getAllies().stream()
                .filter(p -> p.getEffects().has(StatusEffect.Type.MARK)).findFirst().orElse(null);
        check("감시탑: 표적을 지정하면 다른 적도 표적을 노린다", marked != null && shooter.intentTarget(bt.getAllies()) == marked);
        tower.takeDamage(500);
        check("감시탑: 부수면 표적이 풀린다", bt.getAllies().stream().noneMatch(p -> p.getEffects().has(StatusEffect.Type.MARK)));

        // --- 5층 보스: 시체 공성추 ---
        CorpseRam ram = new CorpseRam();
        Battle br = battle(ram);
        turn(ram, br);
        check("공성추: 첫 턴에 방어도를 15 보강한다", ram.getArmor() == 35);
        check("공성추: 돌진 준비 턴에는 아군 전체 8", ram.intentType() == Monster.Intent.ATTACK_ALL && ram.intentDamage() == 8);
        turn(ram, br);
        check("공성추: 준비 뒤에는 아군 전체 35 돌진 예고", ram.intentType() == Monster.Intent.ATTACK_ALL && ram.intentDamage() == 35);
        ram.takeMagicDamage(69);
        check("공성추: 저지 목표에 모자라면 돌진이 유지된다", !ram.isStunned() && ram.intentType() == Monster.Intent.ATTACK_ALL);
        ram.takeMagicDamage(1);
        check("공성추: 70 피해로 저지하면 행동 불가", ram.isStunned() && ram.intentType() == Monster.Intent.ATTACK);
        ram.takeMagicDamage(200);
        check("공성추: 체력이 절반 아래면 피해 +30%", ram.intentDamage() == 26);

        // --- 10층 보스: 광신도 집행자 + 이단 심문관 ---
        ZealotEnforcer zealot = new ZealotEnforcer();
        Inquisitor judge = new Inquisitor();
        Battle bz = battle(zealot, judge);
        zealot.onBattleStart(bz);
        judge.onBattleStart(bz);
        check("심문관: 첫 행동은 아군 전체 14", judge.intentType() == Monster.Intent.ATTACK_ALL && judge.intentDamage() == 14);
        judge.takeMagicDamage(1000);
        check("집행자: 심문관이 쓰러지면 피해 +50%", zealot.intentDamage() == 36);

        ZealotEnforcer zealot2 = new ZealotEnforcer();
        Inquisitor judge2 = new Inquisitor();
        Battle bj = battle(zealot2, judge2);
        judge2.onBattleStart(bj);
        turn(judge2, bj);
        zealot2.takeMagicDamage(1000);
        check("심문관: 집행자가 쓰러지면 매 턴 아군 전체 21",
                judge2.intentType() == Monster.Intent.ATTACK_ALL && judge2.intentDamage() == 21);

        for (boolean attacks : new boolean[] { true, false })
        {
            BattleSession court = BattleSessionTest.sessionRoll(BattleSessionTest.party(),
                    BattleSessionTest.mobs(new ZealotEnforcer(), new Inquisitor()), 0.99);
            PartyMember accused = court.current();
            accused.receiveEffect(new StatusEffect(StatusEffect.Type.SENTENCE, 30, 1));
            int whole = accused.getHealthPoint() + accused.getArmor();
            if (attacks)
            {
                court.basicAttack();
            }
            else
            {
                court.skipTurn();
            }
            check(attacks ? "선고: 공격하면 30 피해" : "선고: 턴을 넘기면 무사",
                    accused.getHealthPoint() + accused.getArmor() == whole - (attacks ? 30 : 0)
                            && !accused.getEffects().has(StatusEffect.Type.SENTENCE));
        }

        // --- 15층 최종 보스: 피의 군주 ---
        FinalBoss lord = new FinalBoss();
        Battle bl = new Battle(BattleSessionTest.party(), new java.util.ArrayList<Combatant>(List.of(lord)));
        lord.onBattleStart(bl);
        lord.takeMagicDamage(1000);
        check("군주: 1페이즈가 끝나면 체력 400으로 부활", lord.isSecondPhase() && lord.getHealth() == 400
                && lord.intentType() == Monster.Intent.SUMMON);
        turn(lord, bl);
        Monster summoned = (Monster) bl.getEnemies().get(0);
        check("군주: 전열 정예를 맨 앞에 부른다", bl.getEnemies().size() == 2 && summoned instanceof EliteMob
                && ((EliteMob) summoned).getKind().isFront());
        check("군주: 2페이즈 흡혈 참격 48", lord.intentDamage() == 48);
        lord.takeMagicDamage(200);
        turn(lord, bl);
        turn(lord, bl);
        check("군주: 선고 뒤에는 폭발 42 (저지 가능)", lord.intentType() == Monster.Intent.ATTACK_ALL && lord.intentDamage() == 42);
        int lordHp = lord.getHealth();
        int servantHp = summoned.getHealth();
        turn(lord, bl);
        check("군주: 세 번째 차례에 정예를 삼켜 회복", summoned.isDead() && lord.getHealth() == Math.min(400, lordHp + servantHp));

        FinalBoss last = new FinalBoss();
        Battle bf = new Battle(BattleSessionTest.party(), new java.util.ArrayList<Combatant>(List.of(last)));
        last.onBattleStart(bf);
        last.takeMagicDamage(1000);
        turn(last, bf);
        last.takeMagicDamage(1000);
        check("군주: 쓰러지면 부하도 함께 쓰러진다", bf.getEnemies().stream().allMatch(Combatant::isDead));

        // --- 고른 적을 기본 공격 ---
        BattleSession pick = BattleSessionTest.sessionRoll(BattleSessionTest.party(), BattleSessionTest.mobs(
                new NormalMob(NormalMob.Kind.SENTRY), new NormalMob(NormalMob.Kind.CHOIR)), 0.99);
        pick.basicAttack(pick.getMonsters().get(1));
        check("기본 공격: 뒤에 선 적을 골라 때린다",
                pick.getMonsters().get(1).getHealth() < 50 && pick.getMonsters().get(0).getHealth() == 60);

        // --- 모든 종류가 전투를 끝까지 치를 수 있다 (예외 없이, 서로 이름이 달라야 한다) ---
        for (EliteMob.Kind kind : EliteMob.Kind.values())
        {
            BattleSession s = new BattleSession(BattleSessionTest.party(), BattleSessionTest.mobs(new EliteMob(kind)),
                    msg -> { }, BattleSessionTest.fixed(true));
            check("끝까지: 정예 " + kind.label() + "와 전투", BattleSessionTest.playToEnd(s) >= 0 && s.isVictory());
        }
        for (NormalMob.Kind kind : NormalMob.Kind.values())
        {
            BattleSession s = new BattleSession(BattleSessionTest.party(), BattleSessionTest.mobs(mob(kind)),
                    msg -> { }, BattleSessionTest.fixed(true));
            check("끝까지: " + kind.label() + "와 전투", BattleSessionTest.playToEnd(s) >= 0 && s.isVictory());
        }

        // --- 스테이지 구성: 역할 순서로 선다 ---
        boolean ordered = true;
        boolean distinct = true;
        Random random = new Random(7);
        for (int i = 0; i < 30; i++)
        {
            for (List<StageMap.Node> level : StageMap.generate(random).getLevels())
            {
                for (StageMap.Node node : level)
                {
                    if (node.getKind() != StageMap.Kind.NORMAL)
                    {
                        continue;
                    }
                    List<Monster> list = StageFactory.create(node, random);
                    for (int j = 1; j < list.size(); j++)
                    {
                        ordered &= ((NormalMob) list.get(j - 1)).getRole().compareTo(((NormalMob) list.get(j)).getRole()) <= 0;
                        distinct &= !list.get(j - 1).getName().equals(list.get(j).getName());
                    }
                }
            }
        }
        check("스테이지: 탱커가 앞, 서포터가 뒤에 선다", ordered);
        check("스테이지: 같은 종류가 겹치지 않는다", distinct);

        System.out.println(BattleSessionTest.failures == 0 ? "ALL PASSED" : "FAILURES: " + BattleSessionTest.failures);
        if (BattleSessionTest.failures > 0)
        {
            System.exit(1);
        }
    }
}
