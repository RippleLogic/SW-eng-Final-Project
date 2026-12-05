package game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/* 스테이지 구성과 진행 확인. 실행: java game.RunTest */
public class RunTest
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

    private static List<PartyMember> party()
    {
        return new ArrayList<>(List.of(new Paladin("팔라딘"), new Priest("사제"), new LightKnight("기사")));
    }

    /* 적을 모두 쓰러뜨리고 아군 차례의 행동 한 번으로 전투를 끝낸다 */
    private static void win(BattleSession s)
    {
        while (s.getPhase() == BattleSession.Phase.ENEMY)
        {
            s.enemyStep();
        }
        for (Monster m : s.getMonsters())
        {
            m.takeDamage(100000);
        }
        s.skipTurn();
    }

    /* 아군은 아무것도 하지 않고 전멸할 때까지 진행한다 */
    private static void lose(BattleSession s)
    {
        for (PartyMember p : s.getAllies())
        {
            p.takeDamage(p.getArmor() + p.getHealthPoint() - 1);
        }
        for (int i = 0; i < 1000 && s.getPhase() != BattleSession.Phase.OVER; i++)
        {
            if (s.getPhase() == BattleSession.Phase.PLAYER)
            {
                s.skipTurn();
            }
            else
            {
                s.enemyStep();
            }
        }
    }

    public static void main(String[] args)
    {
        // --- 적 구성 ---
        Random random = new Random(1);
        boolean sizes = true;
        boolean oneElite = true;
        boolean distinct = true;
        boolean sawElite = false;
        boolean sawNoElite = false;
        for (int i = 0; i < 300; i++)
        {
            int stage = i % (StageFactory.BOSS_STAGE - 1) + 1;     // 일반 스테이지 1~4
            List<Monster> monsters = StageFactory.create(stage, random);
            long elites = monsters.stream().filter(m -> m.getGrade() == Monster.Grade.ELITE).count();
            sizes &= monsters.size() == (stage == 1 ? 2 : 3);
            oneElite &= elites <= 1;
            distinct &= monsters.stream().map(Monster::getName).distinct().count() == monsters.size();
            sawElite |= elites == 1;
            sawNoElite |= elites == 0;
        }
        check("구성: 1스테이지는 2마리, 2~4스테이지는 3마리", sizes);
        check("구성: 정예는 최대 1마리", oneElite);
        check("구성: 정예가 나올 때도 안 나올 때도 있다", sawElite && sawNoElite);
        check("구성: 처음 적 이름은 겹치지 않는다", distinct);
        List<Monster> boss = StageFactory.create(StageFactory.BOSS_STAGE, random);
        check("구성: 5스테이지는 중간 보스 1마리",
                boss.size() == 1 && boss.get(0).getGrade() == Monster.Grade.MID_BOSS);

        // --- 진행 ---
        Run run = new Run(party(), new Random(2));
        check("진행: 1스테이지에서 시작", run.getStage() == 1 && run.getState() == Run.State.READY);

        BattleSession first = run.startStage(msg -> { });
        PartyMember priest = run.getParty().get(1);
        PartyMember knight = run.getParty().get(2);
        priest.setMana(100);
        knight.takeDamage(100000);
        int priestHealth = priest.getHealthPoint();
        int priestArmor = priest.getArmor();
        win(first);
        check("진행: 승리하면 2스테이지 준비", run.finishStage() == Run.State.READY && run.getStage() == 2);
        check("이어짐: 체력, 방어도, 마나 유지", priest.getHealthPoint() == priestHealth
                && priest.getArmor() == priestArmor && priest.getMana() == 100);
        check("부활: 쓰러진 아군은 최대 체력의 30%로 되살아난다",
                knight.getHealthPoint() == (int) (knight.getMaxHealth() * Run.REVIVE_RATE));

        BattleSession second = run.startStage(msg -> { });
        check("진행: 새 전투에 같은 파티가 들어간다", second != first && second.getAllies() == run.getParty());
        win(second);
        run.finishStage();
        while (run.getStage() < Run.LAST_STAGE)
        {
            win(run.startStage(msg -> { }));
            run.finishStage();
        }
        BattleSession last = run.startStage(msg -> { });
        check("진행: 마지막 스테이지에는 보스가 나온다",
                last.getMonsters().get(0).getGrade() == Monster.Grade.MID_BOSS);
        win(last);
        check("진행: 5스테이지에서 이기면 클리어", run.finishStage() == Run.State.CLEARED && run.getStage() == 5);

        boolean refused = false;
        try
        {
            run.startStage(msg -> { });
        }
        catch (IllegalStateException e)
        {
            refused = true;
        }
        check("진행: 클리어 뒤에는 스테이지를 시작할 수 없다", refused);

        Run losing = new Run(party(), new Random(3));
        BattleSession s = losing.startStage(msg -> { });
        lose(s);
        check("패배: 전멸하면 게임 오버", s.getPhase() == BattleSession.Phase.OVER
                && losing.finishStage() == Run.State.GAME_OVER);

        System.out.println(failed == 0 ? "ALL PASSED" : failed + " FAILED");
        if (failed > 0)
        {
            System.exit(1);
        }
    }
}
