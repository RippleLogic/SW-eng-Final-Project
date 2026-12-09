package game;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;

/* 다키스트 던전 풍 전투 화면. 실행: java game.GameWindow */
public class GameWindow extends JFrame
{
    private static final Color GOLD = new Color(0xE3B74D);
    private static final Color GOLD_DIM = new Color(0x8F7436);
    private static final Color PARCH = new Color(0xD8C9A3);
    private static final Color PANEL = new Color(0x14100D);
    private static final Font GLYPH = Fonts.title(26);
    private static final Font NAME = Fonts.ui(Font.BOLD, 24);
    private static final Font BUTTON_TITLE = Fonts.ui(Font.BOLD, 16);
    private static final Font BUTTON_SUMMARY = Fonts.ui(Font.BOLD, 15);
    private static final Font BUTTON_SUB = Fonts.ui(Font.PLAIN, 14);
    private static final Font BUTTON_KEY = Fonts.ui(Font.BOLD, 14);
    private static final Font STAT = Fonts.ui(Font.PLAIN, 16);
    private static final Font STATE = Fonts.ui(Font.PLAIN, 15);

    private Run run;
    private BattleSession session;
    private Consumer<Combatant> pendingAction = null;     // 대상을 고르는 중이면, 고른 대상에게 할 일
    private final JLabel stageLabel = new JLabel();
    private final JLabel goldLabel = new JLabel("", SwingConstants.CENTER);

    // 시작 화면과 전투 화면을 바꿔 가며 보여 준다
    private final CardLayout cards = new CardLayout();
    private final JPanel screens = new JPanel(cards);
    private final TitlePanel title = new TitlePanel(this::newGame, this::showHelp, () -> System.exit(0));
    private final ScenePanel scene = new ScenePanel();
    private final Fader fader = new Fader();
    private final EndPanel end = new EndPanel(this::newGame, () -> showScreen("title"));
    private final JPanel skillBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 12));
    private final PortraitPanel portrait = new PortraitPanel();
    private final BattleLog logArea = new BattleLog();
    private final List<SkillButton> buttons = new ArrayList<>();
    private final Timer enemyTimer = new Timer(850, e -> enemyTick());
    private final Timer animTimer = new Timer(33, e ->
    {
        if ((getExtendedState() & ICONIFIED) != 0)
        {
            return;     // 최소화 중에는 다시 그리지 않는다
        }
        if (title.isShowing())      // 보이는 화면만 다시 그린다
        {
            title.repaint();
        }
        else if (end.isShowing())
        {
            end.repaint();
        }
        else
        {
            scene.repaint();
            portrait.repaint();
        }
    });

    public GameWindow()
    {
        super("파티 전투");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        getContentPane().setBackground(PANEL);

        // 상단 막대
        JButton restart = new JButton("새 게임");
        restart.setFocusable(false);
        restart.setForeground(GOLD);
        restart.setBackground(new Color(0x2A211B));
        restart.setBorder(BorderFactory.createLineBorder(GOLD_DIM));
        restart.addActionListener(e -> newGame());
        JButton mapButton = new JButton("지도");
        mapButton.setFocusable(false);
        mapButton.setForeground(GOLD);
        mapButton.setBackground(new Color(0x2A211B));
        mapButton.setBorder(BorderFactory.createLineBorder(GOLD_DIM));
        mapButton.addActionListener(e ->
        {
            if (run != null)
            {
                cancelTargeting();
                MapDialog.show(this, run, false);
            }
        });
        JButton equipButton = new JButton("장비");
        equipButton.setFocusable(false);
        equipButton.setForeground(GOLD);
        equipButton.setBackground(new Color(0x2A211B));
        equipButton.setBorder(BorderFactory.createLineBorder(GOLD_DIM));
        equipButton.addActionListener(e -> openEquipment());
        JPanel buttonsTop = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buttonsTop.setOpaque(false);
        buttonsTop.add(equipButton);
        buttonsTop.add(mapButton);
        buttonsTop.add(restart);
        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(PANEL);
        top.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        top.add(buttonsTop, BorderLayout.EAST);
        stageLabel.setForeground(GOLD);
        stageLabel.setFont(Fonts.ui(Font.BOLD, 21));
        top.add(stageLabel, BorderLayout.WEST);
        goldLabel.setForeground(PARCH);
        goldLabel.setFont(Fonts.ui(Font.BOLD, 19));
        top.add(goldLabel, BorderLayout.CENTER);

        // 하단 HUD: 초상화 | 스킬바 | 로그
        skillBar.setOpaque(false);
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setPreferredSize(new Dimension(260, 0));
        logScroll.setBorder(BorderFactory.createLineBorder(new Color(0x3A2E24)));

        JPanel hud = new JPanel(new BorderLayout(8, 0));
        hud.setBackground(PANEL);
        hud.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(2, 0, 0, 0, GOLD_DIM),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        hud.setPreferredSize(new Dimension(0, 212));
        hud.add(portrait, BorderLayout.WEST);
        hud.add(skillBar, BorderLayout.CENTER);
        hud.add(logScroll, BorderLayout.EAST);

        JPanel battleScreen = new JPanel(new BorderLayout());
        battleScreen.add(top, BorderLayout.NORTH);
        battleScreen.add(scene, BorderLayout.CENTER);
        battleScreen.add(hud, BorderLayout.SOUTH);
        screens.add(title, "title");        // 먼저 넣은 시작 화면이 처음에 보인다
        screens.add(battleScreen, "battle");
        screens.add(end, "end");
        add(screens, BorderLayout.CENTER);
        setGlassPane(fader);
        setSize(1240, 830);
        setMinimumSize(new Dimension(1200, 740));
        setLocationRelativeTo(null);

        scene.setListener(unit ->
        {
            Consumer<Combatant> action = pendingAction;
            if (action != null)
            {
                action.accept(unit);
            }
        });
        scene.setCancelListener(this::cancelTargeting);
        installKeys();
        animTimer.start();
    }

    /* 화면을 바꾸면서 어두운 상태에서 밝아지게 한다 */
    private void showScreen(String name)
    {
        cards.show(screens, name);
        fader.start();
    }

    private void installKeys()
    {
        javax.swing.InputMap in = getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        javax.swing.ActionMap act = getRootPane().getActionMap();
        for (int i = 0; i < 6; i++)
        {
            int idx = i;
            in.put(KeyStroke.getKeyStroke(KeyEvent.VK_1 + i, 0), "slot" + i);
            act.put("slot" + i, new AbstractAction()
            {
                @Override
                public void actionPerformed(ActionEvent e)
                {
                    if (idx < buttons.size())
                    {
                        buttons.get(idx).trigger();
                    }
                }
            });
        }
        installDemoKeys(in, act);
        in.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
        act.put("cancel", new AbstractAction()
        {
            @Override
            public void actionPerformed(ActionEvent e)
            {
                cancelTargeting();
            }
        });
    }

    /* ---- 시연용 관리자 모드 ----
       F12: 켜기/끄기, F2: 지금 전투 바로 승리, F3: 파티 전체 회복, F4: 골드와 A급 장비 지급.
       지도 창에서는 ] 한 층 건너뛰기, [ 한 층 뒤로, F5 다음 보스 앞으로. */

    private boolean demoMode = false;

    private void installDemoKeys(javax.swing.InputMap in, javax.swing.ActionMap act)
    {
        demoKey(in, act, KeyEvent.VK_F12, this::toggleDemo);
        demoKey(in, act, KeyEvent.VK_F2, () ->
        {
            if (demoMode && run != null && run.getState() == Run.State.BATTLE && session != null
                    && session.getPhase() != BattleSession.Phase.OVER)
            {
                enemyTimer.stop();
                cancelTargeting();
                session.demoWin();
                appendLog("[시연] 전투를 바로 승리로 끝낸다");
                refreshHud();
                proceed();
            }
        });
        demoKey(in, act, KeyEvent.VK_F3, () ->
        {
            if (demoMode && run != null)
            {
                run.demoRestore();
                appendLog("[시연] 파티를 모두 회복했다");
                if (session != null)
                {
                    refreshHud();
                }
            }
        });
        demoKey(in, act, KeyEvent.VK_F4, () ->
        {
            if (demoMode && run != null)
            {
                run.demoLoot();
                appendLog("[시연] 골드 +500, A급 장비 3개를 받았다");
                updateGold();
            }
        });
    }

    private void demoKey(javax.swing.InputMap in, javax.swing.ActionMap act, int key, Runnable action)
    {
        in.put(KeyStroke.getKeyStroke(key, 0), "demo" + key);
        act.put("demo" + key, new AbstractAction()
        {
            @Override
            public void actionPerformed(ActionEvent e)
            {
                action.run();
            }
        });
    }

    private void toggleDemo()
    {
        demoMode = !demoMode;
        if (run != null)
        {
            run.setDemo(demoMode);
        }
        setTitle(demoMode ? "파티 전투  [시연 모드]" : "파티 전투");
        appendLog(demoMode ? "[시연 모드 켜짐] F2 전투 승리 / F3 파티 회복 / F4 보상 / 지도: ] [ F5" : "[시연 모드 꺼짐]");
    }

    /* ---- 게임 / 스테이지 시작 ---- */

    private void showHelp()
    {
        GameDialog.inform(this, "게임 방법", HELP);
    }

    private static final String HELP = "<div style='width:520px'>"
            + "<b><font color='#E3B74D'>진행</font></b><br>"
            + "· 지도에서 길을 골라 올라가 15층의 보스를 쓰러뜨리면 클리어 (● 일반, ◆ 정예, ★ 보스, ＋ 이벤트)<br>"
            + "· 아군 3명을 고르며, 고른 순서대로 앞에서부터 섭니다<br>"
            + "· 체력은 이어지고, 방어도와 마나는 전투가 끝나면 가득 찹니다<br>"
            + "· 이벤트 칸에서는 상점(장비 구입)과 여관(체력 25% 회복, 피로도 제거) 중 하나를 고릅니다<br><br>"
            + "<b><font color='#E3B74D'>전투</font></b><br>"
            + "· 하단 버튼 또는 숫자 키 1~6으로 행동을 고르고 대상을 클릭 (Esc / 우클릭: 취소)<br>"
            + "· 합동 공격: 아군이 공격하면 민첩 직업이 민첩 수치(%)의 확률로 함께 공격 (한 라운드에 한 번)<br>"
            + "· 마나는 행동을 마칠 때마다 5씩 차오릅니다<br>"
            + "· 피로도: 스테이지를 지날 때마다 1스택, 스택당 아군 피해 -2%<br><br>"
            + "<b><font color='#E3B74D'>화면 읽기</font></b><br>"
            + "· 적 머리 위는 다음 행동: 빨강 = 공격(숫자는 예상 피해), 주황 = 힘 모으기, 보라 = 소환, 초록 = 회복<br>"
            + "· 캐릭터에 마우스를 올리면 능력치와 걸린 효과의 설명이 나옵니다<br>"
            + "· 전투에서 이기면 골드를 얻고 장비가 나올 수 있습니다 (정예 B등급, 보스 A등급까지 확정)<br><br>"
            + "<font color='#8A8070'>아이콘: game-icons.net (Lorc, Delapouite, Skoll, sbed), CC BY 3.0</font>"
            + "</div>";

    private static final String STORY = "<div style='width:520px; text-align:center'><br>"
            + "왕이 영생을 얻으려 금지된 피의 의식을 치렀다.<br>"
            + "그날 이후 왕성은 핏빛으로 물들었고, 백성들은 괴물이 되었다.<br><br>"
            + "교단의 성기사, 떠돌이 사냥꾼, 그리고 어둠에 몸을 판 자들.<br>"
            + "서로 믿지 않는 세 사람이 <font color='#E0503F'><b>피의 군주</b></font>를 끝내기 위해<br>"
            + "무너진 성벽 앞에 선다.<br><br></div>";

    /* 새 게임: 함께할 아군 3명을 고르고, 지도에서 길을 고르면 시작한다. 파티 선택을 취소하면 아무것도 바뀌지 않는다.
       성기사가 지킬 아군은 게임 시작이 아니라 매 전투가 시작될 때 고른다 (startStage) */
    private void newGame()
    {
        cancelTargeting();
        GameDialog.inform(this, "프롤로그", STORY);
        List<PartyMember> party = PartySelectDialog.show(this);
        if (party != null)
        {
            startRun(party);
        }
    }

    /* 고른 파티로 새로 시작하고 지도 선택부터 한다 */
    void startRun(List<PartyMember> party)
    {
        enemyTimer.stop();
        logArea.setText("");
        run = new Run(new ArrayList<>(party));
        run.setDemo(demoMode);
        updateGold();
        session = null;
        stageLabel.setText("");
        scene.reset(1);          // 지도를 고르는 동안 지난 전투나 임시 배경이 보이지 않게
        showScreen("battle");
        pickStage();         // 처음에는 낄 장비가 없으니 장비 창 없이 지도부터
    }

    /* 다음 스테이지로 넘어가기 전에 반드시 장비 창을 먼저 연다. 닫으면 지도로 간다. */
    private void chooseNext()
    {
        openEquipment();
        pickStage();
    }

    /* 지도 전체를 보여 주고, 플레이어가 고른 스테이지로 들어간다. */
    private void pickStage()
    {
        StageMap.Node node = null;
        while (node == null)
        {
            node = MapDialog.show(this, run, true);
            if (node == null && GameDialog.choose(this, "지도", "스테이지를 고르지 않았습니다. 게임을 종료할까요?",
                    "종료한다", "돌아간다") == 0)
            {
                System.exit(0);
            }
        }
        if (node.getKind() == StageMap.Kind.EVENT)
        {
            run.enterEvent(node);
            appendLog("=== 이벤트 " + node.getLabel() + " ===");
            eventStage();
            run.finishEvent();
            updateGold();
            chooseNext();
            return;
        }
        startStage(node);
    }

    /* 이벤트 칸: 상점과 여관 중 하나를 고른다. 창을 그냥 닫으면 다시 묻는다. */
    private void eventStage()
    {
        int pick = -1;
        while (pick < 0)
        {
            pick = GameDialog.choose(this, "이벤트", "무엇을 할까요?", List.of(
                    new GameDialog.Choice("상점", "골드로 장비를 산다\n보유 골드 " + run.getGold(), null),
                    new GameDialog.Choice("여관", "모두 체력 25% 회복\n피로도 제거 (지금 " + run.getFatigue() + ")", null)));
        }
        if (pick == 0)
        {
            appendLog("상점에 들어간다");
            ShopDialog.show(this, run, run.openShop());
        }
        else
        {
            int cleared = run.stayAtInn();
            appendLog("여관에서 쉬었다: 모든 팀원의 체력을 25% 회복" + (cleared > 0 ? ", 피로도 " + cleared + "스택 제거" : ""));
            GameDialog.inform(this, "여관", "<center>모든 팀원이 최대 체력의 25%를 회복했습니다.<br>"
                    + (cleared > 0 ? "피로도 " + cleared + "스택이 모두 사라졌습니다." : "사라질 피로도가 없었습니다.") + "</center>");
        }
    }

    /* 장비 창. 전투 중에는 열지 않는다. 장비를 바꾸면 화면의 능력치도 다시 그린다. */
    private void openEquipment()
    {
        if (run == null)
        {
            return;
        }
        if (run.getState() == Run.State.BATTLE)
        {
            GameDialog.inform(this, "장비", "<center>전투 중에는 장비를 바꿀 수 없습니다.<br>전투가 끝난 뒤에 열어 주세요.</center>");
            return;
        }
        cancelTargeting();
        claimLoot();
        EquipmentDialog.show(this, run);
        if (session != null)
        {
            refreshHud();
        }
        updateGold();
    }

    /* 정예를 쓰러뜨렸으면 장비 후보 중 하나를 고르게 한다. 창을 그냥 닫으면 다시 묻는다. */
    private void claimLoot()
    {
        List<Equipment> options = new ArrayList<>(run.getPendingLoot());
        if (options.isEmpty())
        {
            return;
        }
        List<GameDialog.Choice> choices = new ArrayList<>();
        for (Equipment e : options)
        {
            choices.add(GameDialog.Choice.item(e, e.getGrade().name() + "  " + e.getName(),
                    e.getSlot().label() + (e.getFamily() != null ? " · " + e.getFamily().label() + " 계열" : " · 모든 직업") + "\n" + e.describe(), null));
        }
        String who = run.getCurrent() != null && run.getCurrent().getKind() == StageMap.Kind.BOSS ? "보스" : "정예";
        int pick = -1;
        while (pick < 0)
        {
            pick = GameDialog.choose(this, who + " 보상", "<center>" + who + " 몬스터를 쓰러뜨렸습니다.<br>장비 하나를 고르세요. 고르지 않은 장비는 사라집니다.<br>"
                    + "지금 낀 장비는 아래 버튼으로 확인하고 바꿀 수 있습니다.</center>", choices, "장비 확인", () ->
            {
                EquipmentDialog.show(this, run);
                if (session != null)
                {
                    refreshHud();
                }
                updateGold();
            });
        }
        run.pickLoot(options.get(pick));
        appendLog(who + " 보상: " + options.get(pick).getName());
        updateGold();
    }

    private void updateGold()
    {
        goldLabel.setText(run == null ? "" : "골드 " + run.getGold() + "   장비 " + run.getInventory().size() + "개");
    }

    private void startStage(StageMap.Node node)
    {
        enemyTimer.stop();
        pendingAction = null;
        stageLabel.setText("스테이지 " + node.getLevel() + " / " + StageMap.LAST_LEVEL
                + (node.getKind() == StageMap.Kind.BOSS ? "  [보스]" : node.getKind() == StageMap.Kind.ELITE ? "  [정예]" : ""));
        appendLog("=== 스테이지 " + node.getLevel() + " ===");
        int fatigue = run.getFatigue();
        if (fatigue > 0)
        {
            int cut = (int) Math.round(fatigue * Battle.FATIGUE_REDUCTION * 100);
            stageLabel.setText(stageLabel.getText() + "   피로도 " + fatigue + " (아군 피해 -" + cut + "%)");
            appendLog("피로도 " + fatigue + ": 아군이 주는 피해 -" + cut + "%");
        }
        chooseGuard();
        fader.start();
        session = run.startStage(node, this::appendLog);
        scene.setSession(session);
        scene.setLevel(node.getLevel());
        session.addListener(this::onEvent);
        refreshHud();
        proceed();
    }

    /* ---- 일어난 일 -> 공격 동작과 안내 문장 ---- */

    private Combatant unitNamed(String name)
    {
        if (name == null)
        {
            return null;
        }
        for (PartyMember p : session.getAllies())
        {
            if (p.getName().equals(name))
            {
                return p;
            }
        }
        for (Monster m : session.getMonsters())
        {
            if (m.getName().equals(name))
            {
                return m;
            }
        }
        return null;
    }

    private List<Combatant> alive(List<? extends Combatant> units)
    {
        List<Combatant> result = new ArrayList<>();
        for (Combatant c : units)
        {
            if (!c.isDead())
            {
                result.add(c);
            }
        }
        return result;
    }

    private void onEvent(BattleEvent e)
    {
        Color enemyColor = new Color(0xE0503F);
        Combatant actor = unitNamed(e.getActor());
        Combatant target = unitNamed(e.getTarget());
        switch (e.getType())
        {
            case BASIC_ATTACK:
                strikeMotion(actor, target, 0);
                scene.announce(e.getActor() + "  공격  →  " + e.getTarget(), GOLD);
                break;
            case SKILL_USED:
                skillMotion(e, actor, target);
                break;
            case WAIT:
                scene.announce(e.getActor() + "  대기", GOLD);
                break;
            case COMBINED_ATTACK:
                strikeMotion(actor, target, Math.max(300, scene.busyFor() - 250));        // 먼저 공격한 아군 뒤에 이어서 공격한다
                scene.callout("합동 공격", new Color(0xD9A441));
                scene.announce(e.getActor() + "  —  합동 공격  →  " + e.getTarget(), new Color(0xD9A441));
                break;
            case MONSTER_ACT:
            {
                Monster m = (Monster) actor;
                PartyMember victim = m.intentTarget(session.getAllies());
                String text = e.getActor() + "  —  " + e.getDetail();
                if (m.intentType().isAttack() && victim != null)
                {
                    // 강타, 저격, 처형처럼 예고하는 큰 공격은 기술처럼 보여 준다
                    String big = e.getDetail().startsWith("처형") ? "처형" : m.intentType() == Monster.Intent.HEAVY_ATTACK ? "강타"
                            : m.intentType() == Monster.Intent.SNIPE ? "저격" : null;
                    if (big != null)
                    {
                        scene.skill(m, big, "enemy");
                    }
                    strikeMotion(m, victim, 0);
                    scene.skillDone();
                    if (m.intentHits() > 1)
                    {
                        scene.flurry(victim, m.intentHits());
                    }
                    text += "  →  " + victim.getName();
                }
                else if (m.intentType() == Monster.Intent.ATTACK_ALL)
                {
                    scene.cast(m, alive(session.getAllies()), enemyColor, 0);
                    scene.sweep(m, alive(session.getAllies()));
                    text += "  →  아군 전체";
                }
                else
                {
                    Color c = m.intentType() == Monster.Intent.HEAL ? new Color(0x6FE07C)
                            : m.intentType() == Monster.Intent.SUMMON ? new Color(0xB07CE8) : new Color(0xF0A030);
                    scene.cast(m, List.of(), c, 0);
                }
                scene.announce(text, enemyColor);
                break;
            }
            case PASSIVE_TRIGGERED:
                if (e.getDetail().startsWith("공허 장판"))
                {
                    scene.fieldPulse(e.getActor());
                }
                break;
            case TURN_SKIPPED:
                if ("TRAP".equals(e.getDetail()))
                {
                    scene.trapSnap(actor);
                }
                scene.announce("TRAP".equals(e.getDetail()) ? e.getActor() + "  덫에 걸림  —  공격이 취소된다"
                        : "IMPRISON".equals(e.getDetail()) ? e.getActor() + "  감금  —  행동하지 못한다"
                        : "FEAR".equals(e.getDetail()) ? e.getActor() + "  공포  —  행동하지 못한다"
                        : e.getActor() + "  기절  —  행동하지 못한다", new Color(0x9A9A9A));
                break;
            default:
                break;
        }
    }

    /* 활과 마법을 쓰는 쪽은 제자리에서 쏘고, 나머지는 달려들어 벤다 */
    private void strikeMotion(Combatant actor, Combatant target, long delay)
    {
        NormalMob.Kind mob = actor instanceof NormalMob ? ((NormalMob) actor).getKind() : null;
        if (actor instanceof TrapHunter || mob == NormalMob.Kind.CROSSBOWMAN)
        {
            scene.shoot(actor, target, "arrow", new Color(0xFFE6B8), delay);
        }
        else if (actor instanceof Priest)
        {
            scene.shoot(actor, target, "orb", new Color(0xFFD566), delay);
        }
        else if (actor instanceof Necromancer)
        {
            scene.shoot(actor, target, "orb", new Color(0xA877F0), delay);
        }
        else if (mob == NormalMob.Kind.CHOIR || actor instanceof Inquisitor)
        {
            scene.shoot(actor, target, "orb", new Color(0xE0503F), delay);
        }
        else
        {
            scene.attack(actor, target, delay);
        }
    }

    private void skillMotion(BattleEvent e, Combatant actor, Combatant target)
    {
        String text = e.getActor() + "  —  " + e.getDetail();
        String element = actor instanceof Paladin || actor instanceof Priest || actor instanceof LightKnight ? "holy"
                : actor instanceof PressureTank || actor instanceof Necromancer || actor instanceof Executioner ? "dark" : "human";
        boolean potion = e.getDetail().startsWith("물약 던지기");     // 다락방 의사의 기본 공격
        if (!potion)
        {
            scene.skill(actor, e.getDetail(), element);
        }
        if (e.getDetail().equals("순환의 파도"))
        {
            scene.tide(actor);
            scene.skillDone();
            scene.announce(text + "  →  적 전체", GOLD);
            return;
        }
        if (e.getDetail().startsWith("물약 던지기") && target != null)
        {
            scene.shoot(actor, target, "flask", new Color(target instanceof Monster ? 0xA6D83A : 0x58D890), 0);
            text += "  →  " + e.getTarget();
        }
        else if (target instanceof Monster)
        {
            strikeMotion(actor, target, 0);
            scene.burst(List.of(target), element);
            text += "  →  " + e.getTarget();
        }
        else if (target != null)
        {
            scene.cast(actor, List.of(target), new Color(0x6FE07C), 0);
            if (!element.equals("human"))
            {
                scene.burst(List.of(target), element);
            }
            text += "  →  " + e.getTarget();
        }
        else
        {
            Skill skill = null;
            for (Skill s : ((PartyMember) actor).getSkills())
            {
                if (s.getName().equals(e.getDetail()))
                {
                    skill = s;
                }
            }
            boolean foes = skill != null && skill.getTarget() == Skill.Target.ALL_ENEMIES;
            boolean self = skill != null && skill.getTarget() == Skill.Target.SELF;
            scene.cast(actor, foes ? alive(session.getMonsters()) : self ? List.of(actor) : alive(session.getAllies()),
                    foes ? new Color(0xF0A030) : new Color(0x5AA2F0), 0);
            if (foes || !element.equals("human"))
            {
                scene.burst(foes ? alive(session.getMonsters()) : self ? List.of(actor) : alive(session.getAllies()), element);
            }
            text += foes ? "  →  적 전체" : self ? "" : "  →  아군 전체";
        }
        scene.skillDone();
        scene.announce(text, GOLD);
    }

    /* 전투를 시작하기 전에 성기사가 이번 전투에서 지킬 아군을 고른다. 창을 닫으면 첫 번째 아군을 지킨다. */
    private void chooseGuard()
    {
        Paladin paladin = null;
        for (PartyMember m : run.getParty())
        {
            if (m instanceof Paladin)
            {
                paladin = (Paladin) m;
            }
        }
        List<PartyMember> allies = new ArrayList<>();
        for (PartyMember m : run.getParty())
        {
            if (m != paladin && !m.isDead())
            {
                allies.add(m);
            }
        }
        if (paladin == null || paladin.isDead() || allies.isEmpty())
        {
            return;     // 성기사가 파티에 없거나 쓰러졌으면 지킬 아군을 고르지 않는다
        }
        List<GameDialog.Choice> choices = new ArrayList<>();
        for (PartyMember m : allies)
        {
            choices.add(new GameDialog.Choice(m.getName(), "체력 " + m.getHealthPoint() + "/" + m.getMaxHealth(), m));
        }
        int pick = GameDialog.choose(this, "빛의 가호",
                "<center>이번 전투에서 성기사가 지켜 줄 아군을 고르세요.<br>그 아군의 체력 피해를 성기사가 대신 받습니다.</center>", choices);
        PartyMember guarded = allies.get(Math.max(pick, 0));
        paladin.guard(guarded);
        appendLog("성기사가 " + guarded.getName() + "을(를) 지킨다.");
    }

    /* ---- 행동 처리 ---- */

    private void perform(Runnable action)
    {
        cancelTargeting();
        Map<Combatant, int[]> before = snapshot();
        action.run();
        spawnChanges(before, snapshot());
        refreshHud();
        proceed();
    }

    /* 행동을 고르면 화살표가 포인터를 따라다니고, 대상을 클릭하면 action이 실행된다 */
    private void aim(Skill.Target kind, String actionName, Consumer<Combatant> action)
    {
        aim(kind, actionName, null, action);
    }

    /* detail이 있으면 안내 아래 줄에 그 행동의 정확한 효과를 보여 준다 */
    private void aim(Skill.Target kind, String actionName, String detail, Consumer<Combatant> action)
    {
        String who = kind == Skill.Target.ENEMY ? "공격할 적을 클릭하세요"
                : kind == Skill.Target.ALL_ENEMIES ? "아무 적이나 클릭 (적 전체에 적용)"
                : kind == Skill.Target.ALLY ? "아군을 클릭하세요"
                : kind == Skill.Target.SELF ? "자신을 클릭하세요"
                : kind == Skill.Target.OTHER_ALLY ? "다른 아군을 클릭하세요"
                : kind == Skill.Target.ANY ? "아군이나 적을 클릭하세요" : "아무 아군이나 클릭 (아군 전체에 적용)";
        pendingAction = action;
        scene.setTargeting(kind, actionName + " — " + who + "  (우클릭: 취소)" + (detail != null ? "\n" + detail : ""));
    }

    private void onSkill(Skill skill)
    {
        List<Skill.Target> plan = skill.targetPlan(session.current());
        if (plan != null)
        {
            collectTargets(skill, plan, new ArrayList<>());
            return;
        }
        aim(skill.getTarget(), skill.getName(),
                target -> perform(() -> session.useSkill(skill, skill.needsTarget() ? target : null)));
    }

    /* 대상을 여러 번 고르는 스킬(폭포수): 물약마다 대상을 하나씩 고르고, 모두 골랐으면 쓴다 */
    private void collectTargets(Skill skill, List<Skill.Target> plan, List<Combatant> picked)
    {
        int i = picked.size();
        String note = skill.planLabel(session.current(), i);
        aim(plan.get(i), skill.getName() + " " + (i + 1) + "/" + plan.size() + (note != null ? " · " + note : ""),
                skill.planDetail(session.current(), i), target ->
        {
            picked.add(target);
            if (picked.size() < plan.size())
            {
                collectTargets(skill, plan, picked);
            }
            else
            {
                perform(() -> session.useSkillMulti(skill, picked));
            }
        });
    }

    private void cancelTargeting()
    {
        pendingAction = null;
        scene.setTargeting(null, null);
    }

    private void proceed()
    {
        switch (session.getPhase())
        {
            case ENEMY:
            enemyTimer.setInitialDelay(Math.max(850, scene.busyFor() + 400));   // 앞의 동작을 다 보여 준 뒤에
            enemyTimer.restart();
            break;
            case OVER:
                endStage();
                break;
            default:
                break;
        }
    }

    /* 끝난 전투를 진행에 반영하고 결과를 보여 준다. 이미 반영했으면 아무것도 하지 않는다. */
    private void endStage()
    {
        if (run.getState() != Run.State.BATTLE)
        {
            return;
        }
        switch (run.finishStage())
        {
            case MAP:
                scene.setBanner("승  리", GOLD);
                break;
            case CLEARED:
                scene.setBanner("클 리 어", GOLD);
                showEndLater(true);
                break;
            default:
                scene.setBanner("전  멸", new Color(0xB5322B));
                showEndLater(false);
                break;
        }
        Loot loot = run.getLastLoot();
        if (loot != null)
        {
            appendLog("골드 +" + loot.gold + (loot.equipment != null ? ",  장비 획득: " + loot.equipment.getName()
                    : !loot.choices.isEmpty() ? ",  보상: 장비 " + loot.choices.size() + "개 중 하나를 고른다" : ""));
            updateGold();
            if (run.getState() != Run.State.GAME_OVER)
            {
                scene.reward("골드 +" + loot.gold + (loot.equipment != null ? "   " + loot.equipment.getName() + " 획득" : ""));
            }
        }
        refreshHud();
    }

    /* 마지막 장면을 잠깐 보여 준 뒤 종료 화면으로 넘어간다. 그 사이에 새 게임을 시작했으면 넘어가지 않는다. */
    private void showEndLater(boolean cleared)
    {
        Run finished = run;
        Timer timer = new Timer(2200 + scene.busyFor(), e ->
        {
            if (run == finished)
            {
                StageMap.Node last = run.getCurrent();
                end.show(cleared, run.getParty(), last == null ? "-" : last.getLabel(), run.getGold(), run.getInventory().size());
                showScreen("end");
            }
        });
        timer.setRepeats(false);
        timer.start();
    }

    private void enemyTick()
    {
        Map<Combatant, int[]> before = snapshot();
        boolean more = session.enemyStep();
        spawnChanges(before, snapshot());
        refreshHud();
        if (!more)
        {
            enemyTimer.stop();
            proceed();
        }
    }

    /* ---- 변화 -> 떠오르는 숫자 ---- */

    private Map<Combatant, int[]> snapshot()
    {
        Map<Combatant, int[]> map = new HashMap<>();
        for (PartyMember p : session.getAllies())
        {
            map.put(p, new int[] { p.getHealthPoint(), p.getArmor(), p.getMana() });
        }
        for (Monster m : session.getMonsters())
        {
            map.put(m, new int[] { m.getHealth(), m.getArmor(), 0 });
        }
        return map;
    }

    private void spawnChanges(Map<Combatant, int[]> before, Map<Combatant, int[]> after)
    {
        Color red = new Color(0xFF4B3A);
        Color grey = new Color(0xB8C4CE);
        Color green = new Color(0x6FE07C);
        Color steel = new Color(0x8FB8E8);
        Color blue = new Color(0x5AA2F0);
        for (Combatant c : before.keySet())
        {
            int[] b = before.get(c);
            int[] a = after.get(c);
            int lost = Math.max(0, b[0] - a[0]) + Math.max(0, b[1] - a[1]);
            if (lost > 0)
            {
                scene.damaged(c, lost, b[1] > 0 && a[1] == 0);
            }
            if (a[0] < b[0])
            {
                scene.floater(c, "-" + (b[0] - a[0]), red);
                scene.hit(c);
            }
            else if (a[0] > b[0])
            {
                scene.floater(c, "+" + (a[0] - b[0]), green);
                scene.restored(c, false);
            }
            if (a[1] < b[1])
            {
                scene.floater(c, "-" + (b[1] - a[1]), grey);
                scene.hit(c);
            }
            else if (a[1] > b[1])
            {
                scene.floater(c, "+" + (a[1] - b[1]), steel);
                scene.guarded(c);
            }
            if (a[2] > b[2])
            {
                scene.floater(c, "+" + (a[2] - b[2]) + " MP", blue);
                if (a[2] - b[2] > 5)       // 행동마다 조금씩 차는 마나는 효과를 내지 않는다
                {
                    scene.restored(c, true);
                }
            }
        }
    }

    /* ---- HUD ---- */

    private void appendLog(String message)
    {
        logArea.add(message);
    }

    private void refreshHud()
    {
        buttons.clear();
        skillBar.removeAll();
        PartyMember m = session.current();
        if (m == null && session.getPhase() == BattleSession.Phase.OVER && run.getState() == Run.State.MAP)
        {
            addButton(new SkillButton("다음 층", "스테이지 " + run.getStageLabel(), GOLD, true,
                    "지도에서 다음 스테이지를 고른다. 쓰러진 아군은 체력 일부를 되찾는다.", this::chooseNext));
        }
        else if (m == null)
        {
            JLabel l = new JLabel(session.getPhase() == BattleSession.Phase.OVER
                    ? "전투가 끝났습니다" : "적의 차례입니다. 잠시 기다려 주세요");
            l.setForeground(PARCH);
            l.setFont(Fonts.ui(Font.BOLD, 20));
            skillBar.add(Box.createVerticalStrut(90));
            skillBar.add(l);
        }
        else
        {
            PotionMage.Potion potion = m instanceof PotionMage ? ((PotionMage) m).nextPotion() : null;
            if (potion != null)
            {
                // 다락방 의사의 기본 공격은 먼저 만든 물약을 던지는 것이다
                String effect = ((PotionMage) m).describe(potion, false);
                addButton(new SkillButton("물약", "", new Color(0x4FA66B), true,
                        "<html><div style='width:240px'>먼저 만든 물약(" + potion.label() + ")을 " + (potion.isHarmful() ? "적" : "아군")
                        + "에게 던진다<br>" + effect + "</div></html>",
                        () -> aim(potion.isHarmful() ? Skill.Target.ENEMY : Skill.Target.ALLY, "물약 던지기 · " + potion.label() + " 물약", effect,
                                target -> perform(() -> session.throwPotion(target))))
                        .summary(potion.label(), potion.isHarmful() ? "적에게" : "아군에게"));
            }
            else
            {
                addButton(new SkillButton("공격", "적 선택",
                        new Color(0xB5322B), true, "고른 적을 공격한다 (힘만큼 피해)",
                        () -> aim(Skill.Target.ENEMY, "공격", target -> perform(() -> session.basicAttack(target))))
                        .summary("적 1명", "피해 " + m.damageOf(m.getStrength())));
            }
            for (Skill s : m.getSkills())
            {
                SkillText text = SkillText.of(s.getName());
                String cost = text != null && text.cost != null ? text.cost : "MP " + s.getManaCost();
                String sub = cost + (s.getCooldownLeft() > 0 ? " · 쿨 " + s.getCooldownLeft() : "");
                String why = s.unusableReason(m);
                boolean ok = why == null;
                String tip = "<html><div style='width:260px'><b>" + s.getName() + "</b> (" + cost + ")"
                        + (text != null ? "<br>" + text.detail : "")
                        + (ok ? "" : "<br><font color='#B03020'>" + why + "</font>") + "</div></html>";
                SkillButton button = new SkillButton(s.getName(), sub, GOLD_DIM, ok, tip, () -> onSkill(s));
                addButton(text != null ? button.summary(text.line1, text.line2) : button);
            }
            skillBar.add(Box.createHorizontalStrut(8));
            int sentence = (int) m.getEffects().total(StatusEffect.Type.SENTENCE);
            addButton(new SkillButton("턴 넘기기", sentence > 0 ? "선고 회피" : "", new Color(sentence > 0 ? 0xE0A030 : 0x666666), true,
                    sentence > 0 ? "선고를 받았다! 공격이나 스킬을 쓰면 " + sentence + " 피해. 턴을 넘기면 무사하다" : "아무것도 하지 않고 턴을 넘긴다",
                    () -> perform(session::skipTurn)).summary("아무것도", "하지 않음"));
        }
        skillBar.revalidate();
        skillBar.repaint();
    }

    private void addButton(SkillButton b)
    {
        buttons.add(b);
        b.setKey(buttons.size());
        skillBar.add(b);
    }

    /* 스킬 버튼: 어두운 사각 슬롯 + 아이콘 + 단축키 번호 */
    private static class SkillButton extends JComponent
    {
        private final String title;
        private final String sub;
        private String[] summary = {};      // 버튼 가운데에 보여 주는 효과 요약
        private final Color ring;
        private final boolean enabled;
        private final Runnable action;
        private boolean hover = false;
        private int key = 0;

        SkillButton(String title, String sub, Color ring, boolean enabled, String tip, Runnable action)
        {
            this.title = title;
            this.sub = sub;
            this.ring = ring;
            this.enabled = enabled;
            this.action = action;
            setPreferredSize(new Dimension(116, 160));
            setToolTipText(tip);
            addMouseListener(new MouseAdapter()
            {
                @Override
                public void mouseEntered(MouseEvent e)
                {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e)
                {
                    hover = false;
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e)
                {
                    trigger();
                }
            });
        }

        SkillButton summary(String... lines)
        {
            this.summary = lines;
            return this;
        }

        void setKey(int key)
        {
            this.key = key;
        }

        void trigger()
        {
            if (enabled)
            {
                action.run();
            }
        }

        @Override
        protected void paintComponent(Graphics g0)
        {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            g.setPaint(new GradientPaint(0, 0, new Color(0x2E241D), 0, h, new Color(0x120E0B)));
            g.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 8, 8));
            g.setColor(!enabled ? new Color(0x3A3029) : (hover ? new Color(0xF2D27A) : GOLD_DIM));
            g.setStroke(new java.awt.BasicStroke(hover && enabled ? 3f : 2f));
            g.draw(new RoundRectangle2D.Float(1, 1, w - 3, h - 3, 8, 8));

            // 아이콘. 없는 버튼(다음 층)은 이름의 첫 글자를 둥근 틀에 넣는다
            Color tint = !enabled ? new Color(0x6A6252) : title.equals("턴 넘기기") && sub.length() > 0 ? ring : null;
            FontMetrics fm;
            if (!SkillIcons.draw(g, title, w / 2 - 21, 7, 42, tint))
            {
                g.setColor(new Color(0x0C0908));
                g.fill(new Ellipse2D.Float(w / 2f - 19, 8, 38, 38));
                g.setColor(enabled ? ring : ring.darker().darker());
                g.setStroke(new java.awt.BasicStroke(3f));
                g.draw(new Ellipse2D.Float(w / 2f - 19, 8, 38, 38));
                g.setFont(GLYPH);
                fm = g.getFontMetrics();
                String glyph = title.substring(0, 1);
                g.setColor(enabled ? new Color(0xEBDDB5) : new Color(0x6A6252));
                g.drawString(glyph, (w - fm.stringWidth(glyph)) / 2, 35);
            }

            g.setFont(BUTTON_TITLE);
            fm = g.getFontMetrics();
            g.setColor(enabled ? PARCH : new Color(0x7A7260));
            g.drawString(title, (w - fm.stringWidth(title)) / 2, 71);
            g.setFont(BUTTON_SUMMARY);
            fm = g.getFontMetrics();
            g.setColor(enabled ? new Color(0xE8C98A) : new Color(0x6E6650));
            for (int i = 0; i < summary.length; i++)
            {
                g.drawString(summary[i], (w - fm.stringWidth(summary[i])) / 2, 97 + i * 20);
            }
            g.setFont(BUTTON_SUB);
            fm = g.getFontMetrics();
            g.setColor(enabled ? new Color(0x9FB7D6) : new Color(0x8A6A60));
            g.drawString(sub, (w - fm.stringWidth(sub)) / 2, h - 12);

            g.setFont(BUTTON_KEY);
            g.setColor(GOLD);
            g.drawString(String.valueOf(key), 9, 20);

            if (!enabled)
            {
                g.setColor(new Color(0, 0, 0, 110));
                g.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 8, 8));
            }
            g.dispose();
        }
    }

    /* 왼쪽 초상화 패널: 지금 행동하는 캐릭터의 상반신과 능력치 */
    private class PortraitPanel extends JPanel
    {
        PortraitPanel()
        {
            setPreferredSize(new Dimension(280, 0));
            setBackground(new Color(0x0E0A08));
            setBorder(BorderFactory.createLineBorder(new Color(0x3A2E24)));
        }

        @Override
        protected void paintComponent(Graphics g0)
        {
            super.paintComponent(g0);
            if (session == null)
            {
                return;
            }
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Combatant c = session.current();
            if (c == null)
            {
                c = session.getLastEnemy();
            }
            if (c == null)
            {
                g.dispose();
                return;
            }
            // 초상화
            Graphics2D f = (Graphics2D) g.create();
            f.setClip(4, 4, 130, getHeight() - 8);
            f.translate(68, getHeight() - 8);
            double sc = 0.78;
            boolean ally = c instanceof PartyMember;
            f.scale(ally ? sc : -sc, sc);
            Figures.draw(f, c, System.currentTimeMillis());
            f.dispose();

            int x = 144;
            int y = 30;
            g.setFont(NAME);
            g.setColor(GOLD);
            g.drawString(c.getName(), x, y);
            g.setFont(STAT);
            g.setColor(PARCH);
            y += 26;
            if (c instanceof PartyMember)
            {
                PartyMember p = (PartyMember) c;
                g.drawString("체력   " + p.getHealthPoint() + " / " + p.getMaxHealth(), x, y);
                y += 21;
                g.drawString("방어도 " + p.getArmor() + " / " + p.getMaxArmor() + (p.getTempArmor() > 0 ? "  (+임시 " + p.getTempArmor() + ")" : ""), x, y);
                y += 21;
                if (p.getMaxMana() > 0)       // 마나를 쓰지 않는 직업(버서커)은 마나를 보여 주지 않는다
                {
                    g.drawString("마나   " + p.getMana() + " / " + p.getMaxMana(), x, y);
                    y += 21;
                }
                if (p.getExtraStat() != null)
                {
                    g.drawString(p.getExtraStat(), x, y);
                    y += 21;
                }
                g.drawString("힘 " + p.getStrength() + "   지능 " + p.getIntelligence(), x, y);
                y += 21;
                g.drawString("민첩 " + p.getAgility(), x, y);
            }
            else
            {
                Monster m = (Monster) c;
                g.drawString("체력   " + m.getHealth() + " / " + m.getMaxHealth(), x, y);
                y += 21;
                g.drawString("방어도 " + m.getArmor() + " / " + m.getMaxArmor(), x, y);
                y += 21;
                g.drawString("공격력 " + m.getAttack(), x, y);
            }
            y += 24;
            g.setColor(new Color(0xB9A98A));
            g.setFont(STATE);
            String fx = "상태: " + BattleSession.effectsText(c);
            g.drawString(fx.length() > 12 ? fx.substring(0, 11) + "…" : fx, x, y);
            g.dispose();
        }
    }

    /* ---- 실행 ---- */

    static void installLook()
    {
        try
        {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        }
        catch (Exception ignored)
        {
        }
        Font font = Fonts.ui(Font.PLAIN, 16);
        for (Object key : Collections.list(UIManager.getDefaults().keys()))
        {
            if (UIManager.get(key) instanceof Font)
            {
                UIManager.put(key, new FontUIResource(font));
            }
        }
        // 대화상자도 어둡게
        Color dark = new Color(0x1B1511);
        UIManager.put("OptionPane.background", dark);
        UIManager.put("Panel.background", dark);
        UIManager.put("OptionPane.messageForeground", PARCH);
        UIManager.put("Label.foreground", PARCH);
        UIManager.put("Button.background", new Color(0x2E241D));
        UIManager.put("Button.foreground", GOLD);
        UIManager.put("Button.select", new Color(0x3B2E24));
        UIManager.put("ToolTip.background", new Color(0x1B1511));
        UIManager.put("ToolTip.foreground", PARCH);
    }

    public static void main(String[] args)
    {
        SwingUtilities.invokeLater(() ->
        {
            installLook();
            GameWindow w = new GameWindow();
            w.setVisible(true);
        });
    }
}
