package game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/* 전투 진행 규칙 확인 (화면 없이). 실행: java game.BattleSessionTest (실패가 있으면 종료 코드 1) */
public class BattleSessionTest
{
    static int failures = 0;

    static void check(String name, boolean ok)
    {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok)
        {
            failures++;
        }
    }

    static List<PartyMember> party()
    {
        return new ArrayList<>(List.of(new Paladin("팔라딘"), new Priest("사제"), new LightKnight("기사")));
    }

    /* 선공 진영을 정해 주는 난수 (true면 아군 선공) */
    static Random fixed(boolean allyFirst)
    {
        return new Random()
        {
            @Override
            public boolean nextBoolean()
            {
                return allyFirst;
            }
        };
    }

    static BattleSession session(List<Monster> monsters, boolean allyFirst)
    {
        return new BattleSession(party(), monsters, msg -> { }, fixed(allyFirst));
    }

    static List<PartyMember> p5b()
    {
        List<PartyMember> p = party();
        p.get(0).receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        return p;
    }

    static List<Monster> mobs(Monster... m)
    {
        return new ArrayList<>(List.of(m));
    }

    static String names(List<Combatant> list)
    {
        StringBuilder sb = new StringBuilder();
        for (Combatant c : list)
        {
            sb.append(c.getName()).append(' ');
        }
        return sb.toString().trim();
    }

    /* 끝날 때까지 아군은 기본 공격만 한다. 반환: 진행한 행동 수 (상한 도달 시 -1) */
    static int playToEnd(BattleSession s)
    {
        for (int i = 0; i < 5000; i++)
        {
            if (s.getPhase() == BattleSession.Phase.OVER)
            {
                return i;
            }
            if (s.getPhase() == BattleSession.Phase.PLAYER)
            {
                s.basicAttack();
            }
            else
            {
                s.enemyStep();
            }
        }
        return -1;
    }

    public static void main(String[] args)
    {
        // --- 행동 순서 ---
        List<PartyMember> a = party();
        List<Monster> e = mobs(new NormalMob1(), new NormalMob2(), new NormalMob3());
        check("순서: 아군 선공 A1-B1-B2-A2-A3-B3",
                names(BattleSession.actionOrder(a, e)).equals("팔라딘 일반몹1 일반몹2 사제 기사 일반몹3"));
        check("순서: 적 선공 B1-A1-A2-B2-B3-A3",
                names(BattleSession.actionOrder(e, a)).equals("일반몹1 팔라딘 사제 일반몹2 일반몹3 기사"));
        check("순서: 3대1이어도 모두 한 번씩",
                BattleSession.actionOrder(a, e.subList(0, 1)).size() == 4);
        check("순서: 3대4(소환 후)도 모두 한 번씩", BattleSession.actionOrder(a, mobs(new NormalMob1(),
                new NormalMob1(), new NormalMob1(), new NormalMob1())).size() == 7);

        // --- 선공이 라운드마다 무작위 ---
        boolean sawPlayerFirst = false;
        boolean sawEnemyFirst = false;
        Random shared = new Random(42); // 작은 시드는 첫 난수가 비슷해서 하나를 계속 쓴다
        for (int i = 0; i < 20; i++)
        {
            BattleSession s = new BattleSession(party(), mobs(new NormalMob1(), new NormalMob2(), new NormalMob3()),
                    msg -> { }, shared);
            if (s.getPhase() == BattleSession.Phase.PLAYER)
            {
                sawPlayerFirst = true;
            }
            else
            {
                sawEnemyFirst = true;
            }
        }
        check("선공: 아군 선공이 나온다", sawPlayerFirst);
        check("선공: 적 선공이 나온다", sawEnemyFirst);

        // --- 아군 선공이면 A1 행동 뒤 적 2마리가 연속으로 행동한다 ---
        BattleSession s1 = session(mobs(new NormalMob1(), new NormalMob2(), new NormalMob3()), true);
        s1.skipTurn();
        check("진행: A1 다음은 적 차례", s1.getPhase() == BattleSession.Phase.ENEMY);
        check("진행: 적 첫 행동 뒤에도 적 차례가 이어진다(B1-B2)", s1.enemyStep());
        check("진행: 적 두 번째 행동 뒤에는 아군 차례(A2)",
                !s1.enemyStep() && s1.getPhase() == BattleSession.Phase.PLAYER);
        check("진행: 지금 차례는 사제", s1.current().getName().equals("사제"));

        // --- 몬스터 행동: 일반몹1은 전열(팔라딘)을 공격 ---
        Monster m1 = new NormalMob1();
        BattleSession s2 = session(mobs(m1), false);
        PartyMember front = s2.getAllies().get(0);
        int armorBefore = front.getArmor();
        s2.enemyStep();
        check("몬스터: 일반몹1은 전열의 방어도를 깎는다", front.getArmor() == armorBefore - 10);
        check("몬스터: 다음 행동 예고가 나온다", m1.intent().equals("공격 10"));

        // --- 소환 ---
        Monster elite = new EliteMob1();
        BattleSession s3 = session(mobs(elite), true);
        playToEnd(s3);
        check("소환: 정예 전투에서 몬스터가 늘어난다", s3.getMonsters().size() > 1);

        // --- 합동공격: 아군 행동을 모두 소모하고 적 차례로 ---
        BattleSession s4 = session(mobs(new NormalMob1(), new NormalMob3()), true);
        check("합동공격: 라운드 시작에는 가능", s4.canCombine());
        s4.combinedAttack();
        check("합동공격: 쿨타임이 걸린다", s4.getCombinedCooldown() == 3);
        check("합동공격: 아군 행동이 끝나고 적 차례", s4.getPhase() == BattleSession.Phase.ENEMY);
        while (s4.getPhase() == BattleSession.Phase.ENEMY)
        {
            s4.enemyStep();
        }
        check("합동공격: 다음 라운드에서는 쿨타임 중이라 불가",
                s4.getPhase() != BattleSession.Phase.PLAYER || !s4.canCombine());

        // --- 기절한 아군은 건너뛴다 ---
        List<PartyMember> p5 = party();
        p5.get(0).receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        BattleSession s5 = new BattleSession(p5, mobs(new NormalMob1()), msg -> { }, fixed(true));
        check("기절: 기절한 팔라딘의 차례는 건너뛰고 바로 적 차례", s5.getPhase() == BattleSession.Phase.ENEMY);
        s5.enemyStep();
        check("기절: 그 다음은 사제", s5.current() != null && s5.current().getName().equals("사제"));

        // --- 끝까지 진행 ---
        BattleSession s6 = session(mobs(new NormalMob2(), new NormalMob1()), true);
        check("끝까지: 약한 적 2마리는 기본 공격만으로 승리", playToEnd(s6) >= 0 && s6.isVictory());

        List<PartyMember> weak = party();
        for (PartyMember p : weak)
        {
            p.takeDamage(10_000);
        }
        BattleSession s7 = new BattleSession(weak, mobs(new EliteMob1()), msg -> { }, fixed(false));
        s7.enemyStep();
        check("끝까지: 아군이 모두 쓰러지면 패배", s7.getPhase() == BattleSession.Phase.OVER && !s7.isVictory());

        // --- 이벤트 로그 ---
        List<String> lines = new ArrayList<>();
        List<BattleEvent> heard = new ArrayList<>();
        BattleSession s8 = new BattleSession(party(), mobs(new NormalMob2()), lines::add, fixed(true));
        s8.addListener(heard::add);
        List<BattleEvent> ev = s8.getEvents();
        check("이벤트: 첫 이벤트는 전투 시작, 다음은 라운드 시작",
                ev.get(0).getType() == BattleEvent.Type.BATTLE_START
                && ev.get(1).getType() == BattleEvent.Type.ROUND_START
                && "ALLY".equals(ev.get(1).getDetail()) && ev.get(1).getRound() == 1);
        check("이벤트: 라운드 시작 뒤에 적의 다음 행동이 나온다",
                ev.get(2).getType() == BattleEvent.Type.ENEMY_INTENT && ev.get(2).getActor().equals("일반몹2"));
        int before = ev.size();
        s8.basicAttack(); // 팔라딘(힘 50)이 일반몹2(체력 20)를 공격 -> 쓰러짐 -> 승리
        BattleEvent attack = ev.get(before);
        check("이벤트: 기본 공격 이벤트(행동자, 대상, 피해량)",
                attack.getType() == BattleEvent.Type.BASIC_ATTACK && attack.getActor().equals("팔라딘")
                && attack.getTarget().equals("일반몹2") && attack.getValue() == 50);
        check("이벤트: 기본 공격 다음에 체력 변화(20->0)가 이어진다",
                ev.get(before + 1).getType() == BattleEvent.Type.HEALTH_CHANGED
                && ev.get(before + 1).getFrom() == 20 && ev.get(before + 1).getTo() == 0);
        check("이벤트: 쓰러짐과 전투 끝(VICTORY)",
                ev.get(before + 2).getType() == BattleEvent.Type.UNIT_DIED
                && ev.get(before + 3).getType() == BattleEvent.Type.BATTLE_END
                && "VICTORY".equals(ev.get(before + 3).getDetail()));
        boolean seqOk = true;
        for (int i = 0; i < ev.size(); i++)
        {
            seqOk &= ev.get(i).getSeq() == i;
        }
        check("이벤트: 번호는 0부터 차례로 붙는다", seqOk);
        check("이벤트: 등록한 듣는 쪽은 그 뒤의 이벤트를 모두 받는다", heard.size() == ev.size() - before);
        check("이벤트: 글자 로그도 이벤트와 같은 수만큼 나간다", lines.size() == ev.size());

        BattleSession s9 = session(mobs(new EliteMob1()), true);
        playToEnd(s9);
        boolean appeared = false;
        int ends = 0;
        for (BattleEvent x : s9.getEvents())
        {
            appeared |= x.getType() == BattleEvent.Type.UNIT_APPEARED;
            if (x.getType() == BattleEvent.Type.BATTLE_END)
            {
                ends++;
            }
        }
        check("이벤트: 소환하면 UNIT_APPEARED가 남는다", appeared);
        check("이벤트: 전투 끝은 정확히 한 번", ends == 1);

        BattleSession s10 = new BattleSession(p5b(), mobs(new NormalMob1()), msg -> { }, fixed(true));
        boolean skipped = false;
        for (BattleEvent x : s10.getEvents())
        {
            skipped |= x.getType() == BattleEvent.Type.TURN_SKIPPED && x.getActor().equals("팔라딘");
        }
        check("이벤트: 기절한 아군의 차례는 TURN_SKIPPED", skipped);

        // --- 직업 스킬이 전투 진행 안에서 이벤트로 남는다 ---
        BattleSession s11 = session(mobs(new NormalMob1(), new NormalMob2()), true);
        s11.useSkill(s11.current().getSkills().get(0), s11.frontEnemy()); // 팔라딘 방패 강타
        boolean skillEvent = false;
        boolean stunEffect = false;
        boolean manaDrop = false;
        for (BattleEvent x : s11.getEvents())
        {
            skillEvent |= x.getType() == BattleEvent.Type.SKILL_USED && "방패 강타".equals(x.getDetail());
            stunEffect |= x.getType() == BattleEvent.Type.EFFECTS_CHANGED && x.getTarget().equals("일반몹1")
                    && x.getDetail().startsWith("기절");
            manaDrop |= x.getType() == BattleEvent.Type.MANA_CHANGED && x.getFrom() == 100 && x.getTo() == 80;
        }
        check("스킬 이벤트: 방패 강타 사용, 선두 적 기절, 마나 100->80", skillEvent && stunEffect && manaDrop);
        s11.enemyStep(); // 기절한 일반몹1의 차례
        check("스킬 이벤트: 기절한 적은 차례를 건너뛴다(TURN_SKIPPED)",
                s11.getEvents().stream().anyMatch(x -> x.getType() == BattleEvent.Type.TURN_SKIPPED
                        && x.getActor().equals("일반몹1")));

        // --- 패시브 발동이 이벤트로 남는다 ---
        // 기사 패시브: 합동공격 직후
        BattleSession s12 = session(mobs(new NormalMob1(), new NormalMob3()), true);
        s12.combinedAttack();
        List<BattleEvent> e12 = s12.getEvents();
        int combinedAt = -1;
        int passiveAt = -1;
        for (int i = 0; i < e12.size(); i++)
        {
            if (e12.get(i).getType() == BattleEvent.Type.COMBINED_ATTACK)
            {
                combinedAt = i;
            }
            if (e12.get(i).getType() == BattleEvent.Type.PASSIVE_TRIGGERED && e12.get(i).getActor().equals("기사"))
            {
                passiveAt = i;
            }
        }
        check("패시브 이벤트: 기사 패시브는 합동공격 이벤트 뒤에 나온다", combinedAt >= 0 && passiveAt > combinedAt);
        PartyMember pal12 = s12.getAllies().get(0);
        check("임시 방어도: 합동공격 뒤 전체 아군에게 기사가 준 피해량(20)이 부여된다",
                pal12.getTempArmor() == 20 && s12.getAllies().get(1).getTempArmor() == 20
                && s12.getAllies().get(2).getTempArmor() == 20);
        check("임시 방어도: 변화 이벤트(0->20)가 남는다",
                e12.stream().anyMatch(x -> x.getType() == BattleEvent.Type.TEMP_ARMOR_CHANGED
                        && x.getTarget().equals("팔라딘") && x.getFrom() == 0 && x.getTo() == 20));

        // 팔라딘 패시브, 사제 패시브: 전투 객체에서 직접
        Paladin pal = new Paladin("팔라딘");
        Priest pri = new Priest("사제");
        LightKnight kn = new LightKnight("기사");
        pal.guard(pri);
        Battle direct = new Battle(new ArrayList<>(List.of(pal, pri, kn)), new ArrayList<Combatant>(List.of(new NormalMob1())));
        List<String> passives = new ArrayList<>();
        direct.setPassiveListener((owner, detail, target, value) ->
                passives.add(owner.getName() + "/" + target + "/" + value));
        direct.start();
        pri.takeDamage(100); // 사제 방어도 10, 남은 90은 팔라딘이 대신 받음
        check("패시브 이벤트: 팔라딘이 사제의 체력 피해 90을 대신 받음", passives.contains("팔라딘/사제/90"));
        kn.takeDamage(1);
        kn.receiveEffect(new StatusEffect(StatusEffect.Type.STUN, 0, 1));
        check("패시브 이벤트: 사제가 기사의 디버프를 해제", passives.contains("사제/기사/0") && !kn.isStunned());

        // --- 전투가 끝나면 임시 방어도가 사라진다 ---
        BattleSession s13 = session(mobs(new EliteMob1()), true);
        s13.combinedAttack(); // 합동공격으로 정예(체력 80, 방어도 10)를 처치: 40+20+20
        check("전투 종료: 합동공격으로 승리", s13.getPhase() == BattleSession.Phase.OVER && s13.isVictory());
        check("전투 종료: 임시 방어도가 남지 않는다",
                s13.getAllies().stream().allMatch(p -> p.getTempArmor() == 0));
        List<BattleEvent> e13 = s13.getEvents();
        int gain = -1;
        int lose = -1;
        int endAt = -1;
        for (int i = 0; i < e13.size(); i++)
        {
            BattleEvent x = e13.get(i);
            if (x.getType() == BattleEvent.Type.TEMP_ARMOR_CHANGED && x.getTarget().equals("팔라딘"))
            {
                if (x.getTo() > x.getFrom())
                {
                    gain = i;
                }
                else
                {
                    lose = i;
                }
            }
            if (x.getType() == BattleEvent.Type.BATTLE_END)
            {
                endAt = i;
            }
        }
        check("전투 종료: 임시 방어도 20->0 이벤트가 전투 끝 이벤트보다 앞에 나온다",
                gain >= 0 && lose > gain && lose < endAt);

        // --- 전투가 끝나면 상태 효과도 사라진다 ---
        List<PartyMember> p14 = party();
        p14.get(2).receiveEffect(new StatusEffect(StatusEffect.Type.DAMAGE_UP, 0.3, 5));
        BattleSession s14 = new BattleSession(p14, mobs(new EliteMob1()), msg -> { }, fixed(true));
        s14.combinedAttack(); // 기사의 피해가 30% 늘어 있어도 정예를 처치한다
        check("전투 종료: 상태 효과가 남지 않는다", s14.isVictory() && !p14.get(2).getEffects().has(StatusEffect.Type.DAMAGE_UP));
        List<BattleEvent> e14 = s14.getEvents();
        int cleared = -1;
        int end14 = -1;
        for (int i = 0; i < e14.size(); i++)
        {
            BattleEvent x = e14.get(i);
            if (x.getType() == BattleEvent.Type.EFFECTS_CHANGED && x.getTarget().equals("기사") && "없음".equals(x.getDetail()))
            {
                cleared = i;
            }
            if (x.getType() == BattleEvent.Type.BATTLE_END)
            {
                end14 = i;
            }
        }
        check("전투 종료: 상태 효과 제거 이벤트가 전투 끝 이벤트보다 앞에 나온다", cleared >= 0 && cleared < end14);

        // --- 스킬의 대상은 플레이어가 고른 대로 적용된다 ---
        BattleSession s15 = session(mobs(new NormalMob1(), new NormalMob2()), true);
        Combatant back15 = s15.getMonsters().get(1);
        s15.useSkill(s15.current().getSkills().get(0), back15);      // 팔라딘 방패 강타를 뒤의 적에게
        check("스킬 대상: 고른 뒤의 적만 기절하고 맨 앞의 적은 그대로",
                back15.getEffects().has(StatusEffect.Type.STUN) && !s15.frontEnemy().getEffects().has(StatusEffect.Type.STUN));
        BattleSession s16 = session(mobs(new NormalMob1(), new NormalMob2()), true);
        boolean wrongSide = false;
        try
        {
            s16.useSkill(s16.current().getSkills().get(0), s16.getAllies().get(1));   // 적 대상 스킬에 아군을 고름
        }
        catch (IllegalArgumentException ex)
        {
            wrongSide = true;
        }
        boolean noTarget = false;
        try
        {
            s16.useSkill(s16.current().getSkills().get(0), null);
        }
        catch (IllegalArgumentException ex)
        {
            noTarget = true;
        }
        check("스킬 대상: 다른 편이나 대상 없음은 거부하고 마나는 쓰지 않는다",
                wrongSide && noTarget && s16.current().getMana() == s16.current().getMaxMana());

        System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
        if (failures > 0)
        {
            System.exit(1);
        }
    }
}
