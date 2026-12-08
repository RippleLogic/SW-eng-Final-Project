package game;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Point;
import java.awt.Shape;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

/* 전투 장면: 지하 던전 배경 위에 아군(왼쪽)과 적(오른쪽)이 마주 선다. 전열이 가운데에 가깝다. */
class ScenePanel extends JPanel
{
    /* 대상을 고르는 중에 플레이어가 대상을 클릭했을 때 */
    interface TargetPick
    {
        void picked(Combatant unit);
    }

    private static class Floater
    {
        final Combatant unit;
        final String text;
        final Color color;
        final long born;
        final int dx;
        final int dy;

        Floater(Combatant unit, String text, Color color, int dx, int dy, long born)
        {
            this.born = born;
            this.unit = unit;
            this.text = text;
            this.color = color;
            this.dx = dx;
            this.dy = dy;
        }
    }

    private static final Color PARCH = new Color(0xD8C9A3);
    private static final Color GOLD = new Color(0xE3B74D);
    private static final Color BLOOD = new Color(0xC0392B);
    private static final Font TITLE = Fonts.title(24);
    private static final Font BIG = Fonts.title(76);
    private static final Font CALLOUT = Fonts.title(46);
    private static final Font UI = Fonts.ui(Font.PLAIN, 12);
    private static final Font TURN = Fonts.title(21);
    private static final Font UI_BOLD = Fonts.ui(Font.BOLD, 17);
    private static final Font NUM = Fonts.ui(Font.BOLD, 15);
    private static final Font CHIP = Fonts.ui(Font.BOLD, 14);
    private static final int BAR_WIDTH = 146;
    private static final Font FLOAT = Fonts.title(30);
    private static final int PILLAR_STEP = 240;

    // 변하지 않는 그림은 한 번만 그려 두고 재사용한다
    private BufferedImage backdrop = null;
    private BufferedImage vignette = null;
    private BufferedImage scenery = null;      // 이번 층의 배경 그림. 없으면 직접 그린 던전을 쓴다

    private BattleSession session;
    private Skill.Target aim = null;           // 대상을 고르는 중이면 그 종류, 아니면 null
    private String hint = null;
    private String banner = null;
    private Color bannerColor = GOLD;
    private long bannerSince = 0;
    private Combatant hoverUnit = null;      // 지금 포인터가 가리키는, 고를 수 있는 대상
    private Point mouse = null;
    private TargetPick listener;
    private Runnable cancelListener;
    private final List<Floater> floaters = new ArrayList<>();
    private final Map<Combatant, Long> hits = new HashMap<>();

    /* 공격과 시전 동작. 달려들기(target이 있음)나 제자리 시전을 보여 주고, 맞는 순간에 rings 대상에 파문을 띄운다. */
    private static class Motion
    {
        final Combatant actor;
        final Combatant target;
        final List<Combatant> rings;
        final Color color;
        final long start;
        int flight = 200;       // 제자리 동작에서 파문이 퍼지기까지

        Motion(Combatant actor, Combatant target, List<Combatant> rings, Color color, long start)
        {
            this.actor = actor;
            this.target = target;
            this.rings = rings;
            this.color = color;
            this.start = start;
        }

        int length()
        {
            return target != null ? LUNGE_MS : CAST_MS;
        }

        int impact()
        {
            return target != null ? IMPACT_MS : flight;
        }
    }

    private static final int LUNGE_MS = 520;     // 달려들어 베고 돌아오기까지
    private static final int IMPACT_MS = 230;    // 달려들기 시작 후 맞는 순간
    private static final int CAST_MS = 450;
    private final List<Motion> motions = new ArrayList<>();
    private long impactAt = 0;                   // 이 시각 전에는 숫자와 피격 효과를 띄우지 않는다
    private String announce = null;              // 방금 일어난 행동을 알리는 문장
    private Color announceColor = GOLD;
    private long announceSince = 0;
    private String callout = null;               // 화면 가운데에 잠깐 크게 띄우는 문구 (합동 공격! 등)
    private Color calloutColor = GOLD;
    private long calloutSince = 0;
    private final BattleFx fx = new BattleFx();
    private final Map<Combatant, Long> fallen = new HashMap<>();   // 쓰러지는 동작을 시작한 시각
    private long quakeAt = 0;                    // 화면 흔들림
    private int quakeSize = 0;
    private boolean secondPhaseShown = false;

    private static final int FALL_MS = 900;
    private static final int ENTER_MS = 600;     // 전투 시작: 양쪽에서 걸어 들어오기
    private static final int RISE_MS = 750;      // 소환: 바닥에서 솟아오르기
    private long enteredAt = 0;
    private final Map<Combatant, Long> appeared = new HashMap<>();  // 나타난 시각 (처음부터 있던 유닛은 0)
    private final Map<Combatant, double[]> trails = new HashMap<>();  // 체력 막대의 잔상 {남은 비율, 마지막으로 그린 시각}
    private final BattleFx overlay = new BattleFx();               // 결과 문구 위에 그리는 효과
    private String reward = null;
    private long rewardSince = 0;

    ScenePanel()
    {
        setBackground(Color.BLACK);
        setPreferredSize(new Dimension(1000, 520));
        ToolTipManager.sharedInstance().registerComponent(this);

        addMouseMotionListener(new MouseAdapter()
        {
            @Override
            public void mouseMoved(MouseEvent e)
            {
                mouse = e.getPoint();
                Combatant u = unitAt(mouse);
                hoverUnit = isValid(u) ? u : null;
                if (aim != null)
                {
                    setCursor(Cursor.getPredefinedCursor(hoverUnit != null ? Cursor.HAND_CURSOR : Cursor.CROSSHAIR_CURSOR));
                }
            }
        });
        addMouseListener(new MouseAdapter()
        {
            @Override
            public void mouseExited(MouseEvent e)
            {
                mouse = null;
                hoverUnit = null;
            }

            @Override
            public void mouseClicked(MouseEvent e)
            {
                if (aim == null)
                {
                    return;
                }
                if (SwingUtilities.isRightMouseButton(e))
                {
                    if (cancelListener != null)
                    {
                        cancelListener.run();
                    }
                    return;
                }
                Combatant u = unitAt(e.getPoint());
                if (isValid(u) && listener != null)
                {
                    listener.picked(u);
                }
            }
        });
    }

    /* ---- 외부에서 쓰는 메서드 ---- */

    void setSession(BattleSession session)
    {
        this.session = session;
        floaters.clear();
        hits.clear();
        motions.clear();
        callout = null;
        announce = null;
        impactAt = 0;
        banner = null;
        fx.clear();
        fallen.clear();
        quakeSize = 0;
        secondPhaseShown = false;
        overlay.clear();
        reward = null;
        appeared.clear();
        trails.clear();
        enteredAt = System.currentTimeMillis();
        for (Combatant c : allUnits())
        {
            appeared.put(c, 0L);
            if (c.isDead())
            {
                fallen.put(c, 0L);     // 처음부터 쓰러져 있으면 동작 없이 누워 있는다
            }
        }
        introduceBoss();
        setTargeting(null, null);
    }

    /* 보스가 있는 전투는 시작할 때 이름을 크게 알린다 */
    private void introduceBoss()
    {
        List<String> names = new ArrayList<>();
        for (Monster m : session.getMonsters())
        {
            if (m instanceof BossArt && m.getGrade() != Monster.Grade.ELITE)
            {
                names.add(m.getName());
            }
        }
        if (!names.isEmpty())
        {
            callout(String.join(" · ", names), new Color(0xD6483A));
        }
    }

    /* ---- 효과 ---- */

    private int footY()
    {
        return groundY();
    }

    private int heightOnScreen(Combatant c)
    {
        return (int) (Figures.heightOf(c) * scale());
    }

    private int chestY(Combatant c)
    {
        return groundY() - heightOnScreen(c) / 2;
    }

    private long afterImpact()
    {
        return Math.max(System.currentTimeMillis(), impactAt);
    }

    private void quake(long at, int size)
    {
        if (at > quakeAt + 200 || size >= quakeSize)
        {
            quakeAt = at;
            quakeSize = size;
        }
    }

    /* 체력이나 방어도가 깎였을 때 */
    void damaged(Combatant c, int amount, boolean armorBroken)
    {
        long at = afterImpact();
        fx.sparks(at, unitX(c), chestY(c), new Color(0xC8201A), Math.min(24, 5 + amount / 3), 0);
        Sound.play(amount >= 20 ? "heavy" : "hit", at - System.currentTimeMillis());
        if (armorBroken)
        {
            fx.shatter(at, unitX(c), chestY(c));
            Sound.play("shatter", at - System.currentTimeMillis());
            floater(c, "방어 파괴", new Color(0xCFE0EE));
        }
        if (amount >= 20)
        {
            quake(at, Math.min(14, 4 + amount / 6));
        }
    }

    void restored(Combatant c, boolean mana)
    {
        Sound.play("heal", afterImpact() - System.currentTimeMillis());
        fx.restore(afterImpact(), unitX(c), footY(), heightOnScreen(c), mana ? new Color(0x6FB4FF) : new Color(0x7CEB8A));
    }

    void guarded(Combatant c)
    {
        Sound.play("guard", afterImpact() - System.currentTimeMillis());
        fx.shield(afterImpact(), unitX(c), chestY(c));
    }

    /* 활, 마법, 물약처럼 날아가는 공격. kind는 "arrow", "orb", "flask" */
    void shoot(Combatant actor, Combatant target, String kind, Color color, long delay)
    {
        if (actor == null || target == null)
        {
            return;
        }
        int flight = kind.equals("arrow") ? 240 : kind.equals("orb") ? 280 : 340;
        long start = System.currentTimeMillis() + delay;
        Motion m = new Motion(actor, null, List.of(target), color, start);
        m.flight = flight;
        motions.add(m);
        Sound.play(kind.equals("arrow") ? "arrow" : kind.equals("orb") ? "magic" : "potion", delay);
        if (kind.equals("flask"))
        {
            Sound.play("glass", delay + flight);
        }
        impactAt = Math.max(impactAt, start + flight);
        int front = unitX(target) > unitX(actor) ? 40 : -40;
        int x0 = unitX(actor) + (int) (front * scale());
        int y0 = groundY() - (int) (heightOnScreen(actor) * 0.62);
        if (kind.equals("arrow"))
        {
            fx.arrow(start, x0, y0, unitX(target), chestY(target));
        }
        else if (kind.equals("orb"))
        {
            fx.orb(start, x0, y0, unitX(target), chestY(target), color);
        }
        else
        {
            fx.flask(start, x0, y0, unitX(target), chestY(target), color);
        }
    }

    /* 속성별 기술 효과. element는 "holy", "dark", "human" */
    void burst(List<? extends Combatant> targets, String element)
    {
        long at = System.currentTimeMillis() + 150;
        Sound.play(element.equals("holy") ? "holy" : element.equals("dark") ? "dark" : "slash", 150);
        for (Combatant c : targets)
        {
            if (element.equals("holy"))
            {
                fx.holy(at, unitX(c), footY(), heightOnScreen(c));
            }
            else if (element.equals("dark"))
            {
                fx.dark(at, unitX(c), footY(), heightOnScreen(c));
            }
            else
            {
                fx.slashes(at, unitX(c), footY(), heightOnScreen(c));
            }
        }
    }

    /* 연속 공격: 칼자국을 타격 횟수만큼 번갈아 긋는다 */
    void flurry(Combatant target, int count)
    {
        for (int i = 0; i < count; i++)
        {
            fx.slash(System.currentTimeMillis() + IMPACT_MS + i * 140, unitX(target), chestY(target) + (i - 1) * 14,
                    90 * scale(), i % 2 == 0 ? 1 : -1);
        }
    }

    /* 적의 전체 공격 */
    void sweep(Combatant actor, List<? extends Combatant> targets)
    {
        if (targets.isEmpty())
        {
            return;
        }
        int far = unitX(targets.get(targets.size() - 1));
        Sound.play("quake", 120);
        fx.shockwave(System.currentTimeMillis() + 120, unitX(actor), far - 60, footY());
        quake(System.currentTimeMillis() + 400, 9);
    }

    /* 전투에서 이겨 얻은 것을 금화와 함께 보여 준다 */
    void reward(String text)
    {
        long at = afterImpact() + 500;
        reward = text;
        rewardSince = at;
        overlay.coins(at, getWidth() / 2, (int) (getHeight() * 0.82), 34);
        Sound.play("coins", at - System.currentTimeMillis() + 500);
    }

    private void paintReward(Graphics2D g, int w, int h, long now)
    {
        overlay.paint(g, now);
        if (reward == null || now < rewardSince)
        {
            return;
        }
        double k = ease((now - rewardSince) / 350.0);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setComposite(AlphaComposite.SrcOver.derive((float) k));
        g2.setFont(TURN);
        drawShadowed(g2, reward, w / 2, h / 2 + 70 - (int) (14 * k), GOLD);
        g2.dispose();
    }

    /* 체력이 깎이면 깎인 만큼이 잠깐 밝게 남았다가 줄어든다. 돌려주는 값은 잔상까지의 비율. */
    private double trail(Combatant c, double current, long now)
    {
        double[] t = trails.computeIfAbsent(c, k -> new double[] { current, now });
        double passed = Math.min(100, now - t[1]) / 1000.0;
        t[1] = now;
        if (current >= t[0])
        {
            t[0] = current;
        }
        else if (now > impactAt + 280)       // 맞고 나서 잠깐 머문 뒤 줄어든다
        {
            t[0] = Math.max(current, t[0] - Math.max(0.25, (t[0] - current) * 3) * passed);
        }
        return t[0];
    }

    /* 보스가 두 번째 모습으로 일어서는 순간 */
    private void watchSecondPhase()
    {
        for (Monster m : session.getMonsters())
        {
            if (!secondPhaseShown && m instanceof FinalBoss && ((FinalBoss) m).isSecondPhase())
            {
                secondPhaseShown = true;
                long at = afterImpact();
                callout("군주가 다시 일어선다", new Color(0xD6483A));
                calloutSince = at;
                fx.dark(at, unitX(m), footY(), heightOnScreen(m));
                fx.sparks(at, unitX(m), chestY(m), new Color(0xFF3028), 40, 0);
                quake(at, 16);
            }
        }
    }

    /* 기절, 중독, 공포는 걸려 있는 동안 계속 보여 준다 */
    private void paintAilments(Graphics2D g, Combatant c, int x, int gy, long now)
    {
        int top = gy - heightOnScreen(c);
        if (c.getEffects().has(StatusEffect.Type.STUN))
        {
            g.setColor(new Color(0xFFE066));
            for (int i = 0; i < 3; i++)
            {
                double a = now / 260.0 + i * Math.PI * 2 / 3;
                int sx = x + (int) (30 * Math.cos(a));
                int sy = top + 14 + (int) (9 * Math.sin(a));
                g.fillPolygon(new int[] { sx - 7, sx - 2, sx, sx + 2, sx + 7, sx + 2, sx, sx - 2 },
                        new int[] { sy, sy - 2, sy - 7, sy - 2, sy, sy + 2, sy + 7, sy + 2 }, 8);
            }
        }
        boolean poison = c.getEffects().has(StatusEffect.Type.POISON);
        boolean fear = c.getEffects().has(StatusEffect.Type.FEAR);
        for (int i = 0; (poison || fear) && i < 7; i++)
        {
            double k = (now / 1400.0 + i / 7.0) % 1;
            int px = x + (int) (34 * Math.sin(i * 2.4));
            int py = gy - (int) (k * heightOnScreen(c) * 0.8);
            int r = 3 + i % 3;
            Color base = poison && (!fear || i % 2 == 0) ? new Color(0x8BE04A) : new Color(0xB07CE8);
            g.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), (int) (210 * (1 - k))));
            g.fillOval(px - r, py - r, r * 2, r * 2);
        }
    }


    /* 층에 맞는 배경 그림을 고른다. 파일이 없는 구간은 직접 그린 던전 배경이 나온다. */
    void setLevel(int level)
    {
        scenery = Backdrops.get(Backdrops.nameFor(level));
        backdrop = null;
    }

    void setListener(TargetPick listener)
    {
        this.listener = listener;
    }

    void setCancelListener(Runnable cancelListener)
    {
        this.cancelListener = cancelListener;
    }

    /* aim이 null이면 대상 선택을 끝낸다. 아니면 그 종류의 대상을 고르게 하고 화살표가 포인터를 따라다닌다. */
    void setTargeting(Skill.Target aim, String hint)
    {
        this.aim = aim;
        this.hint = aim != null ? hint : null;
        hoverUnit = null;
        setCursor(aim != null ? Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR) : Cursor.getDefaultCursor());
    }

    /* 지금 고르는 종류에서 c를 대상으로 고를 수 있는지 */
    private boolean isValid(Combatant c)
    {
        if (aim == null || c == null || c.isDead() || session == null)
        {
            return false;
        }
        switch (aim)
        {
            case ENEMY:
            case ALL_ENEMIES:
                return c instanceof Monster;
            case SELF:
                return c == session.current();
            case OTHER_ALLY:
                return c instanceof PartyMember && c != session.current();
            case ANY:
                return true;
            default:
                return c instanceof PartyMember;
        }
    }

    /* 적 전체나 아군 전체를 향하는 종류는 한 명에 포인터를 대면 전체가 강조된다 */
    private boolean aimsAtGroup()
    {
        return aim == Skill.Target.ALL_ENEMIES || aim == Skill.Target.ALL_ALLIES;
    }

    void setBanner(String text, Color color)
    {
        this.banner = text;
        this.bannerColor = color;
        this.bannerSince = System.currentTimeMillis();
        Sound.play(text.startsWith("전") ? "lose" : "win", 250);
    }

    /* 유닛 머리 위에 숫자를 띄운다 */
    void floater(Combatant unit, String text, Color color)
    {
        int alive = 0;
        for (Floater f : floaters)
        {
            if (f.unit == unit)
            {
                alive++;
            }
        }
        floaters.add(new Floater(unit, text, color, (alive % 3 - 1) * 22, alive * 26,
                Math.max(System.currentTimeMillis(), impactAt)));
    }

    /* 피격 연출(흔들림 + 베기 효과) */
    void hit(Combatant unit)
    {
        hits.put(unit, Math.max(System.currentTimeMillis(), impactAt));
    }

    /* actor가 target에게 달려들어 베고 돌아온다 */
    void attack(Combatant actor, Combatant target, long delay)
    {
        if (actor == null || target == null)
        {
            return;
        }
        long start = System.currentTimeMillis() + delay;
        motions.add(new Motion(actor, target, List.of(target), new Color(0xFFE6B8), start));
        impactAt = Math.max(impactAt, start + IMPACT_MS);
        Sound.play("slash", delay + IMPACT_MS - 60);
    }

    /* actor가 제자리에서 기술을 쓴다. targets에 파문이 퍼지고, 비어 있으면 actor 자신에게 퍼진다. */
    void cast(Combatant actor, List<? extends Combatant> targets, Color color, long delay)
    {
        if (actor == null)
        {
            return;
        }
        long start = System.currentTimeMillis() + delay;
        List<Combatant> rings = new ArrayList<>(targets);
        if (rings.isEmpty())
        {
            rings.add(actor);
        }
        motions.add(new Motion(actor, null, rings, color, start));
        impactAt = Math.max(impactAt, start + 200);
    }

    /* 화면 가운데에 큰 문구를 잠깐 띄운다 */
    void callout(String text, Color color)
    {
        this.callout = text;
        this.calloutColor = color;
        this.calloutSince = System.currentTimeMillis();
        Sound.play("horn");
    }

    /* 방금 일어난 행동을 화면 위쪽에 잠시 알린다 */
    void announce(String text, Color color)
    {
        this.announce = text;
        this.announceColor = color;
        this.announceSince = System.currentTimeMillis();
    }

    /* ---- 배치 ---- */

    private float scale()
    {
        return Math.max(0.6f, getHeight() / 620f);
    }

    private int groundY()
    {
        return (int) (getHeight() * 0.71);
    }

    /* 같은 편 유닛 사이의 간격 */
    private double spacing()
    {
        float s = scale();
        int slots = Math.max(3, session.getMonsters().size() - 1); // 소환으로 적이 늘어도 화면 안에 둔다
        return Math.min(170 * s, (getWidth() / 2 - 85 * s - 70 * s) / slots);
    }

    /* 체력 막대의 폭. 유닛이 촘촘하면 옆과 겹치지 않게 줄인다 */
    private int barWidth()
    {
        return (int) Math.max(108, Math.min(BAR_WIDTH, spacing() - 12));
    }

    private int unitX(Combatant c)
    {
        int cx = getWidth() / 2;
        float s = scale();
        double gap = 85 * s;
        List<Monster> monsters = session.getMonsters();
        double spacing = spacing();
        int i = session.getAllies().indexOf(c);
        if (i >= 0)
        {
            return (int) (cx - gap - i * spacing);
        }
        i = monsters.indexOf(c);
        if (c instanceof CorpseRam)
        {
            i++;            // 가로로 긴 대형 보스는 파티와 겹치지 않게 한 칸 뒤에 선다
        }
        else if (c instanceof BossArt)
        {
            return (int) (cx + gap + (0.45 + i * 1.4) * spacing);   // 덩치 큰 보스끼리는 간격을 더 벌린다
        }
        return (int) (cx + gap + i * spacing);
    }

    private Rectangle bounds(Combatant c)
    {
        float s = scale();
        int h = (int) (Figures.heightOf(c) * s);
        int half = (int) ((c instanceof CorpseRam ? 175 : c instanceof BossArt ? 90 : 50) * s);     // 대형 보스는 그림 전체를 클릭할 수 있게
        return new Rectangle(unitX(c) - half, groundY() - h - 14, half * 2, h + 80);
    }

    private List<Combatant> allUnits()
    {
        List<Combatant> all = new ArrayList<>();
        all.addAll(session.getAllies());
        all.addAll(session.getMonsters());
        return all;
    }

    private Combatant unitAt(Point p)
    {
        if (session == null)
        {
            return null;
        }
        for (Combatant c : allUnits())
        {
            if (bounds(c).contains(p))
            {
                return c;
            }
        }
        return null;
    }

    @Override
    public String getToolTipText(MouseEvent e)
    {
        Combatant c = session == null ? null : unitAt(e.getPoint());
        if (c == null)
        {
            return null;
        }
        StringBuilder sb = new StringBuilder("<html><b>").append(c.getName()).append("</b>");
        if (c instanceof PartyMember)
        {
            PartyMember p = (PartyMember) c;
            sb.append("<br>체력 ").append(p.getHealthPoint()).append("/").append(p.getMaxHealth())
              .append("<br>방어도 ").append(p.getArmor()).append("/").append(p.getMaxArmor())
              .append("<br>마나 ").append(p.getMana()).append("/").append(p.getMaxMana())
              .append("<br>힘 ").append(p.getStrength()).append("  지능 ").append(p.getIntelligence())
              .append("  민첩 ").append(p.getAgility());
        }
        else if (c instanceof Monster)
        {
            Monster m = (Monster) c;
            sb.append("<br>체력 ").append(m.getHealth()).append("/").append(m.getMaxHealth())
              .append("<br>방어도 ").append(m.getArmor()).append("/").append(m.getMaxArmor())
              .append("<br>공격력 ").append(m.getAttack())
              .append("<br>다음 행동: ").append(IntentIcon.describe(m, session.getAllies()));
        }
        for (StatusEffect effect : c.getEffects().getAll())
        {
            sb.append("<br><font color='").append(effect.isDebuff() ? "#B03020" : "#207030").append("'><b>")
              .append(effect.label()).append("</b></font> : ").append(effect.description());
        }
        sb.append("</html>");
        return sb.toString();
    }

    /* ---- 그리기 ---- */

    @Override
    protected void paintComponent(Graphics g0)
    {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        long now = System.currentTimeMillis();
        int w = getWidth();
        int h = getHeight();

        paintBackground(g, w, h, now);
        if (session != null)
        {
            watchSecondPhase();
            Graphics2D still = g;
            g = (Graphics2D) still.create();
            long q = now - quakeAt;
            if (q >= 0 && q < 320)
            {
                double force = quakeSize * (1 - q / 320.0);
                g.translate(Math.sin(q * 0.11) * force, Math.cos(q * 0.17) * force * 0.6);
            }
            List<Combatant> units = allUnits();
            for (Combatant c : units)
            {
                if (c.isDead())
                {
                    paintUnit(g, c, now);
                }
            }
            for (Combatant c : units)
            {
                if (!c.isDead() && !isMoving(c, now))
                {
                    paintUnit(g, c, now);
                }
            }
            for (Combatant c : units)
            {
                if (!c.isDead() && isMoving(c, now))
                {
                    paintUnit(g, c, now);     // 달려드는 유닛이 다른 유닛 위에 보이도록 마지막에 그린다
                }
            }
            paintMotionRings(g, now);
            fx.paint(g, now);
            paintIntents(g, now);
            paintAimArrow(g, now);
            paintFloaters(g, now);
            g.dispose();
            g = still;
        }
        paintVignette(g, w, h);
        if (session != null)
        {
            paintHeader(g, w, now);
        }
        paintCallout(g, w, h, now);
        paintBanner(g, w, h, now);
        paintReward(g, w, h, now);
        g.dispose();
    }

    /* 화면 배율에 맞춘 크기의 이미지를 돌려준다. 크기가 바뀐 경우에만 painter로 새로 그린다. */
    static BufferedImage cached(BufferedImage old, Graphics2D g, int w, int h, int transparency,
                                 Consumer<Graphics2D> painter)
    {
        int pw = Math.max(1, (int) Math.round(w * g.getTransform().getScaleX()));
        int ph = Math.max(1, (int) Math.round(h * g.getTransform().getScaleY()));
        if (old != null && old.getWidth() == pw && old.getHeight() == ph)
        {
            return old;
        }
        BufferedImage image = g.getDeviceConfiguration().createCompatibleImage(pw, ph, transparency);
        Graphics2D ig = image.createGraphics();
        ig.setRenderingHints(g.getRenderingHints());
        ig.scale(pw / (double) w, ph / (double) h);
        painter.accept(ig);
        ig.dispose();
        return image;
    }

    private void paintBackground(Graphics2D g, int w, int h, long now)
    {
        int gy = groundY();
        backdrop = cached(backdrop, g, w, h, Transparency.OPAQUE, ig -> paintBackdrop(ig, w, h));
        g.drawImage(backdrop, 0, 0, w, h, null);

        // 횃불 (기둥 두 개마다 하나). 배경 그림이 있으면 그리지 않는다
        for (int x = 40; scenery == null && x < w + PILLAR_STEP; x += PILLAR_STEP * 2)
        {
            double flick = 0.85 + 0.15 * Math.sin(now / 90.0 + x);
            int ty = (int) (gy * 0.36);
            float r = (float) (150 * flick);
            g.setPaint(new RadialGradientPaint(x + 30, ty, r, new float[] { 0f, 1f },
                    new Color[] { new Color(255, 150, 50, 95), new Color(255, 120, 30, 0) }));
            g.fill(new Ellipse2D.Float(x + 30 - r, ty - r, r * 2, r * 2));
            g.setColor(new Color(0x3A2A1C));
            g.fillRect(x + 27, ty, 6, 30);
            g.setColor(new Color(255, (int) (170 * flick), 60));
            g.fillOval(x + 22, ty - 20, 16, 26);
            g.setColor(new Color(255, 230, 150));
            g.fillOval(x + 26, ty - 10, 8, 14);
        }
        // 안개
        for (int k = 0; k < 3; k++)
        {
            double fx = ((now / 45.0 + k * 520) % (w + 700)) - 350;
            g.setColor(new Color(120, 130, 150, 14));
            g.fill(new Ellipse2D.Double(fx - 300, gy - 50 + k * 18, 600, 110));
        }
    }

    /* 움직이지 않는 배경: 벽, 바닥, 기둥과 아치 */
    private void paintBackdrop(Graphics2D g, int w, int h)
    {
        int gy = groundY();
        if (scenery != null)
        {
            paintScenery(g, w, h, gy);
            return;
        }
        g.setPaint(new GradientPaint(0, 0, new Color(0x070504), 0, gy, new Color(0x2A1E17)));
        g.fillRect(0, 0, w, gy);
        g.setPaint(new GradientPaint(0, gy, new Color(0x1C1510), 0, h, new Color(0x080605)));
        g.fillRect(0, gy, w, h - gy);

        // 기둥과 아치
        for (int x = 40; x < w + PILLAR_STEP; x += PILLAR_STEP)
        {
            g.setColor(new Color(0x15100C));
            g.fillRect(x - 24, 0, 48, gy);
            g.setColor(new Color(0x2B2019));
            g.fillRect(x - 24, 0, 5, gy);
            g.setColor(new Color(0x15100C));
            g.setStroke(new BasicStroke(16f));
            g.draw(new Arc2D.Double(x + 24, -70, PILLAR_STEP - 48, 260, 0, 180, Arc2D.OPEN));
            g.setColor(new Color(0x2B2019));
            g.setStroke(new BasicStroke(3f));
            g.draw(new Arc2D.Double(x + 24, -62, PILLAR_STEP - 48, 260, 0, 180, Arc2D.OPEN));
        }
        g.setStroke(new BasicStroke(1f));

        // 바닥 선
        g.setColor(new Color(0, 0, 0, 90));
        for (int i = 1; i <= 5; i++)
        {
            int y = gy + (int) ((h - gy) * Math.pow(i / 5.0, 1.7));
            g.drawLine(0, y, w, y);
        }
    }

    /* 배경 그림을 화면에 꽉 채우고, 그림 속 바닥이 유닛의 발밑에 오도록 위아래를 맞춘다 */
    private void paintScenery(Graphics2D g, int w, int h, int gy)
    {
        Backdrops.cover(g, scenery, 0, 0, w, h, 0.72, gy);
        g.setColor(new Color(0, 0, 0, 45));      // 유닛과 글자가 잘 보이도록 살짝 어둡게
        g.fillRect(0, 0, w, h);
    }

    private void paintVignette(Graphics2D g, int w, int h)
    {
        vignette = cached(vignette, g, w, h, Transparency.TRANSLUCENT, ig ->
        {
            float radius = Math.max(w, h) * 0.75f;
            ig.setPaint(new RadialGradientPaint(w / 2f, h / 2f, radius, new float[] { 0.5f, 1f },
                    new Color[] { new Color(0, 0, 0, 0), new Color(0, 0, 0, 200) }));
            ig.fillRect(0, 0, w, h);
        });
        g.drawImage(vignette, 0, 0, w, h, null);
    }

    /* 정예 뒤에서 천천히 일렁이는 검붉은 빛 */
    private void paintEliteAura(Graphics2D g, int x, int gy, float height, long now)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        double pulse = 1 + 0.06 * Math.sin(now / 330.0 + x);
        g2.translate(x, gy - height * 0.45);
        g2.scale(0.62 * pulse, pulse);
        float r = height * 0.68f;
        g2.setPaint(new RadialGradientPaint(0, 0, r, new float[] { 0f, 0.55f, 1f },
                new Color[] { new Color(215, 35, 30, 170), new Color(150, 15, 40, 105), new Color(90, 0, 30, 0) }));
        g2.fill(new Ellipse2D.Float(-r, -r, r * 2, r * 2));
        g2.dispose();
    }

    private void paintUnit(Graphics2D g, Combatant c, long now)
    {
        boolean ally = c instanceof PartyMember;
        boolean dead = c.isDead();
        double fall = 0;       // 쓰러지는 정도 0~1
        long falling = -1;
        if (dead)
        {
            Long at = fallen.get(c);
            if (at == null)
            {
                at = Math.max(now, impactAt);
                fallen.put(c, at);
                Sound.play("death", at - now);
                fx.sparks(at, unitX(c), chestY(c), new Color(0x9A8E86), 26, -70);
                quake(at, 7);
            }
            falling = now - at;
            dead = falling >= 0;                   // 맞는 순간 전까지는 서 있다
            fall = ease(falling / (double) FALL_MS);
        }
        else
        {
            fallen.remove(c);
        }
        float s = scale();
        int gy = groundY();
        PartyMember cur = session.current();
        boolean enemyActing = session.getPhase() == BattleSession.Phase.ENEMY && c == session.getLastEnemy();
        boolean active = !dead && (c == cur || enemyActing);
        int x = unitX(c);
        if (active)
        {
            x += (int) ((ally ? 14 : -14) * s);   // 행동하는 쪽이 한 걸음 앞으로
        }
        double[] move = motionOffset(c, now);
        if (!appeared.containsKey(c))
        {
            appeared.put(c, now);       // 전투 중에 소환된 적
            Sound.play("dark");
            fx.dark(now, x, gy, (int) (Figures.heightOf(c) * s));
            fx.sparks(now + 150, x, gy - 10, new Color(0xB07CE8), 24, -80);
        }
        double rise = appeared.get(c) == 0 ? 1 : ease((now - appeared.get(c)) / (double) RISE_MS);
        double enter = appeared.get(c) == 0 ? ease((now - enteredAt) / (double) ENTER_MS) : 1;
        move[0] += (ally ? -1 : 1) * 260 * s * (1 - enter);
        int drawX = x + (int) move[0];               // 그림만 달려든다. 이름표와 막대는 제자리에 둔다

        // 그림자
        g.setColor(new Color(0, 0, 0, 120));
        g.fillOval(drawX - (int) (42 * s), gy - (int) (7 * s), (int) (84 * s), (int) (15 * s));

        boolean elite = c instanceof Monster && ((Monster) c).getGrade() == Monster.Grade.ELITE;
        if (elite && !dead)
        {
            paintEliteAura(g, drawX, gy, Figures.heightOf(c) * s, now);
        }

        // 강조 조명 / 대상 선택 링
        if (active)
        {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(x, gy);
            g2.scale(1, 0.32);
            float r = 110 * s;
            g2.setPaint(new RadialGradientPaint(0, 0, r, new float[] { 0f, 1f },
                    new Color[] { enemyActing ? new Color(200, 60, 40, 170) : new Color(255, 205, 110, 170),
                                  new Color(255, 200, 100, 0) }));
            g2.fill(new Ellipse2D.Float(-r, -r, r * 2, r * 2));
            g2.dispose();
        }
        if (isValid(c))
        {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(x, gy);
            g2.scale(1, 0.32);
            double pulse = 0.7 + 0.3 * Math.sin(now / 160.0);
            boolean hov = hoverUnit != null && (c == hoverUnit || aimsAtGroup());
            Color ring = ally ? new Color(110, 220, 120) : new Color(230, 80, 60);
            g2.setColor(new Color(ring.getRed(), ring.getGreen(), ring.getBlue(), (int) ((hov ? 255 : 170) * pulse)));
            g2.setStroke(new BasicStroke(hov ? 7f : 4f));
            float r = 62 * s;
            g2.draw(new Ellipse2D.Float(-r, -r, r * 2, r * 2));
            g2.dispose();
        }

        // 그림
        Graphics2D f = (Graphics2D) g.create();
        long since = now - hits.getOrDefault(c, 0L);
        double shake = since >= 0 && since < 350 ? Math.sin(since * 0.09) * 7 * (1 - since / 350.0) : 0;
        if (rise < 1)
        {
            f.clipRect(0, 0, getWidth(), gy + 8);      // 바닥 아래는 가린다
        }
        f.translate(drawX + shake, gy + move[1] + (1 - rise) * Figures.heightOf(c) * s);
        float breath = 1 + 0.012f * (float) Math.sin(now / 420.0 + x);
        f.scale((ally ? 1 : -1) * s, s * breath);
        if (dead)
        {
            f.translate(0, -24 * fall);
            f.rotate(Math.PI / 2 * fall);
            boolean blink = falling < 300 && falling / 60 % 2 == 1;
            f.setComposite(AlphaComposite.SrcOver.derive(blink ? 0.15f : (float) (1 - 0.65 * fall)));
        }
        else if (enter < 1)
        {
            f.setComposite(AlphaComposite.SrcOver.derive((float) enter));
        }
        else if (cur != null && ally && c != cur)
        {
            f.setComposite(AlphaComposite.SrcOver.derive(0.72f));
        }
        Figures.draw(f, c, now);
        f.dispose();

        // 베기 효과
        if (since >= 0 && since < 230)
        {
            Rectangle b = bounds(c);
            float a = 1 - since / 230f;
            g.setColor(new Color(1f, 1f, 1f, a));
            g.setStroke(new BasicStroke(4f));
            g.drawLine(b.x + 4, b.y + (int) (b.height * 0.15), b.x + b.width - 4, b.y + (int) (b.height * 0.6));
            g.setColor(new Color(0.9f, 0.1f, 0.1f, a));
            g.setStroke(new BasicStroke(2f));
            g.drawLine(b.x + 10, b.y + (int) (b.height * 0.12), b.x + b.width - 10, b.y + (int) (b.height * 0.52));
        }

        if (!dead)
        {
            paintAilments(g, c, drawX, gy, now);
        }
        if (active)
        {
            paintTurnMarker(g, c, x, gy, ally, now);
        }
        paintInfo(g, c, x, gy, active, dead, ally);
    }

    private static double ease(double t)
    {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private boolean isMoving(Combatant c, long now)
    {
        for (Motion m : motions)
        {
            if (m.actor == c && now >= m.start && now - m.start <= m.length())
            {
                return true;
            }
        }
        return false;
    }

    /* 동작 중인 유닛이 원래 자리에서 벗어난 만큼 {가로, 세로} */
    private double[] motionOffset(Combatant c, long now)
    {
        double dx = 0;
        double dy = 0;
        float s = scale();
        for (Motion m : motions)
        {
            long t = now - m.start;
            if (m.actor != c || t < 0 || t > m.length())
            {
                continue;
            }
            if (m.target == null)
            {
                dy -= 14 * s * Math.sin(Math.PI * t / CAST_MS);      // 제자리에서 솟아오른다
                continue;
            }
            double gap = unitX(m.target) - unitX(c);
            double dir = Math.signum(gap);
            double dist = gap - dir * 64 * s;                         // 적 바로 앞까지
            double back = -dir * 14 * s;                              // 살짝 물러났다가
            if (t < 140)
            {
                dx += back * ease(t / 140.0);
            }
            else if (t < IMPACT_MS)
            {
                dx += back + (dist - back) * ease((t - 140) / (double) (IMPACT_MS - 140));    // 빠르게 달려든다
            }
            else
            {
                dx += dist * (1 - ease((t - IMPACT_MS) / (double) (LUNGE_MS - IMPACT_MS)));  // 돌아온다
            }
        }
        return new double[] { dx, dy };
    }

    /* 맞는 순간(또는 기술을 쓰는 순간)에 대상 주위로 퍼지는 파문 */
    private void paintMotionRings(Graphics2D g, long now)
    {
        motions.removeIf(m -> now - m.start > 900);
        float s = scale();
        for (Motion m : motions)
        {
            long t = now - m.start - m.impact();
            if (t < 0 || t > 360)
            {
                continue;
            }
            double k = t / 360.0;
            for (Combatant r : m.rings)
            {
                int cx = unitX(r);
                int cy = groundY() - (int) (Figures.heightOf(r) * s * 0.5);
                double rad = (16 + 52 * k) * s;
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(new Color(m.color.getRed(), m.color.getGreen(), m.color.getBlue(), (int) (230 * (1 - k))));
                g2.setStroke(new BasicStroke((float) (1 + 5 * (1 - k))));
                g2.draw(new Ellipse2D.Double(cx - rad, cy - rad, rad * 2, rad * 2));
                g2.dispose();
            }
        }
    }

    /* 지금 행동하는 유닛 머리 위의 ▼ 표시 */
    private void paintTurnMarker(Graphics2D g, Combatant c, int x, int gy, boolean ally, long now)
    {
        float s = scale();
        int top = gy - (int) (Figures.heightOf(c) * s);
        int tip = Math.max(112, top - (ally ? 22 : 118)) + (int) (4 * Math.sin(now / 170.0));
        int w = (int) (11 * s);
        int[] xs = { x - w, x + w, x };
        int[] ys = { tip - (int) (15 * s), tip - (int) (15 * s), tip };
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawPolygon(xs, ys, 3);
        g.setColor(ally ? GOLD : new Color(0xE0503F));
        g.fillPolygon(xs, ys, 3);
    }

    /* 살아 있는 몬스터 머리 위에 다음 행동을 보여 준다 */
    private void paintIntents(Graphics2D g, long now)
    {
        if (session.getPhase() == BattleSession.Phase.OVER)
        {
            return;
        }
        float s = scale();
        for (Monster m : session.getMonsters())
        {
            if (!m.isDead())
            {
                int x = unitX(m);
                int bob = (int) (3 * Math.sin(now / 300.0 + x));
                int y = Math.max(134, groundY() - (int) (Figures.heightOf(m) * s) - 70) + bob;
                IntentIcon.draw(g, m, session.getAllies(), x, y);
            }
        }
    }

    private void paintInfo(Graphics2D g, Combatant c, int x, int gy, boolean active, boolean dead, boolean ally)
    {
        int bw = barWidth();
        int bx = x - bw / 2;
        int y = gy + 10;
        g.setFont(UI_BOLD);
        boolean elite = c instanceof Monster && ((Monster) c).getGrade() == Monster.Grade.ELITE;
        String name = elite ? "◆ " + c.getName() : c.getName();
        drawShadowed(g, dead ? name + " (쓰러짐)" : name, x, y + 14,
                dead ? new Color(0x777777) : (elite ? new Color(0xFFA030) : active ? GOLD : PARCH));
        if (dead)
        {
            return;
        }
        y += 21;
        if (ally)
        {
            PartyMember p = (PartyMember) c;
            healthBar(g, c, bx, y, bw, p.getHealthPoint(), p.getMaxHealth(),
                    "체력 " + p.getHealthPoint() + "/" + p.getMaxHealth());
            y += 22;
            bar(g, bx, y, bw, 18, p.getArmor(), p.getMaxArmor(), new Color(0x66757F), "방어 " + p.getArmor());
            y += 20;
            bar(g, bx, y, bw, 18, p.getMana(), p.getMaxMana(), new Color(0x2F62A0), "마나 " + p.getMana());
            y += 21;
            if (p.getExtraStat() != null)
            {
                drawShadowed(g, p.getExtraStat(), x, y + 13, new Color(0xB98BF0));   // 직업 전용 자원(정신력)은 숫자로만
                y += 19;
            }
        }
        else
        {
            Monster m = (Monster) c;
            healthBar(g, c, bx, y, bw, m.getHealth(), m.getMaxHealth(),
                    "체력 " + m.getHealth() + "/" + m.getMaxHealth());
            y += 22;
            bar(g, bx, y, bw, 18, m.getArmor(), m.getMaxArmor(), new Color(0x66757F), "방어 " + m.getArmor());
            y += 21;
        }
        paintEffects(g, c.getEffects().getAll(), x, y);
    }

    /* 상태 효과를 이름과 남은 턴이 적힌 이름표로 그린다. 한 줄에 다 안 들어가면 다음 줄로 넘긴다. */
    private void paintEffects(Graphics2D g, List<StatusEffect> list, int cx, int y)
    {
        g.setStroke(new BasicStroke(1f));
        g.setFont(CHIP);
        FontMetrics fm = g.getFontMetrics();
        List<StatusEffect> row = new ArrayList<>();
        int width = 0;
        for (int i = 0; i <= list.size(); i++)
        {
            int w = i < list.size() ? fm.stringWidth(chipText(list.get(i))) + 10 : 0;
            if (i == list.size() || (!row.isEmpty() && width + w > barWidth() + 8))
            {
                int x = cx - (width - 3) / 2;
                for (StatusEffect e : row)
                {
                    String t = chipText(e);
                    int cw = fm.stringWidth(t) + 10;
                    boolean bad = e.isDebuff();
                    g.setColor(bad ? new Color(0x6A1E1A) : new Color(0x1F5229));
                    g.fillRoundRect(x, y, cw, 20, 6, 6);
                    g.setColor(bad ? new Color(0xE0705E) : new Color(0x7FDB8C));
                    g.drawRoundRect(x, y, cw, 20, 6, 6);
                    g.setColor(Color.WHITE);
                    g.drawString(t, x + 5, y + 15);
                    x += cw + 3;
                }
                row.clear();
                width = 0;
                y += 22;
            }
            if (i < list.size())
            {
                row.add(list.get(i));
                width += w + 3;
            }
        }
    }

    /* 이름표에 쓰는 짧은 글. 턴 수가 정해지지 않은 표적은 이름만 */
    private static String chipText(StatusEffect e)
    {
        String name = shortName(e.getType());
        return e.getType() == StatusEffect.Type.MARK ? name : name + (e.getType() == StatusEffect.Type.POISON ? " x" : " ") + e.getTurnsLeft();
    }

    private static String shortName(StatusEffect.Type t)
    {
        switch (t)
        {
            case STUN:            return "기절";
            case ATTACK_DOWN:     return "약화";
            case ATTACK_NULLIFY:  return "공격무효";
            case INTELLIGENCE_UP: return "지능↑";
            case DAMAGE_UP:       return "피해↑";
            case POISON:          return "중독";
            case BAIT:            return "미끼";
            case FEAR:            return "공포";
            case UNTARGETABLE:    return "은신";
            case TRAP:            return "덫";
            case IMPRISON:        return "감금";
            case MARK:            return "표적";
            case SENTENCE:        return "선고";
            default:              return "스킬↑";
        }
    }

    private void healthBar(Graphics2D g, Combatant c, int x, int y, int w, int value, int max, String text)
    {
        double frac = max <= 0 ? 0 : Math.max(0, Math.min(1, value / (double) max));
        bar(g, x, y, w, 20, value, max, new Color(0xB5322B), text, trail(c, frac, System.currentTimeMillis()));
    }

    private void bar(Graphics2D g, int x, int y, int w, int h, int value, int max, Color color, String text)
    {
        bar(g, x, y, w, h, value, max, color, text, 0);
    }

    private void bar(Graphics2D g, int x, int y, int w, int h, int value, int max, Color color, String text, double trail)
    {
        g.setColor(new Color(0x0A0706));
        g.fillRect(x, y, w, h);
        double frac = max <= 0 ? 0 : Math.max(0, Math.min(1, value / (double) max));
        if (trail > frac)
        {
            g.setColor(new Color(0xF4DFC0));
            g.fillRect(x + 1, y + 1, (int) ((w - 2) * trail), h - 2);
        }
        g.setPaint(new GradientPaint(0, y, color.brighter(), 0, y + h, color.darker()));
        g.fillRect(x + 1, y + 1, (int) ((w - 2) * frac), h - 2);
        g.setColor(new Color(0x4A3A2C));
        g.drawRect(x, y, w, h);
        g.setFont(NUM);
        FontMetrics fm = g.getFontMetrics();
        drawShadowed(g, text, x + w / 2, y + (h + fm.getAscent()) / 2 - 1, Color.WHITE);
    }

    /* 가운데 정렬된 글자 + 검은 그림자 */
    private void drawShadowed(Graphics2D g, String text, int cx, int baseline, Color color)
    {
        FontMetrics fm = g.getFontMetrics();
        int tx = cx - fm.stringWidth(text) / 2;
        g.setColor(new Color(0, 0, 0, 210));
        g.drawString(text, tx + 1, baseline + 1);
        g.setColor(color);
        g.drawString(text, tx, baseline);
    }

    /* 행동하는 아군에서 포인터까지 포물선 화살표. 고를 수 있는 대상 위에 있으면 대상에 달라붙고 색이 진해진다. */
    private void paintAimArrow(Graphics2D g, long now)
    {
        PartyMember actor = session.current();
        if (aim == null || actor == null || mouse == null)
        {
            return;
        }
        float s = scale();
        double x0 = unitX(actor) + 14 * s;
        double y0 = groundY() - Figures.heightOf(actor) * s * 0.6;
        double x1 = mouse.x;
        double y1 = mouse.y;
        boolean locked = hoverUnit != null;
        if (locked)
        {
            x1 = unitX(hoverUnit);
            y1 = groundY() - Figures.heightOf(hoverUnit) * s * 0.55;
        }
        boolean toAllies = aim == Skill.Target.ALLY || aim == Skill.Target.ALL_ALLIES || aim == Skill.Target.SELF || aim == Skill.Target.OTHER_ALLY;
        Color base = toAllies ? new Color(110, 220, 120) : new Color(0xD64532);
        Color color = locked ? base : new Color(0xE3B74D);

        // 제어점을 두 점의 가운데 위쪽에 둔 2차 곡선: 멀수록 더 높이 솟는다
        double dist = Math.hypot(x1 - x0, y1 - y0);
        double cx = (x0 + x1) / 2;
        double cy = Math.min(y0, y1) - Math.max(70, dist * 0.35);

        int dots = 22;
        for (int i = 1; i <= dots; i++)
        {
            double t = 0.93 * i / dots;
            double u = 1 - t;
            double px = u * u * x0 + 2 * u * t * cx + t * t * x1;
            double py = u * u * y0 + 2 * u * t * cy + t * t * y1;
            double r = 3 + 6 * t;
            g.setColor(new Color(0, 0, 0, 150));
            g.fill(new Ellipse2D.Double(px - r - 1.5, py - r - 1.5, (r + 1.5) * 2, (r + 1.5) * 2));
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), locked ? 235 : 170));
            g.fill(new Ellipse2D.Double(px - r, py - r, r * 2, r * 2));
        }

        // 화살촉: 곡선 끝의 접선 방향
        double ang = Math.atan2(y1 - cy, x1 - cx);
        double size = (locked ? 26 : 22) + (locked ? 3 * Math.sin(now / 120.0) : 0);
        Path2D head = new Path2D.Double();
        head.moveTo(x1, y1);
        head.lineTo(x1 - size * Math.cos(ang - 0.45), y1 - size * Math.sin(ang - 0.45));
        head.lineTo(x1 - size * 0.6 * Math.cos(ang), y1 - size * 0.6 * Math.sin(ang));
        head.lineTo(x1 - size * Math.cos(ang + 0.45), y1 - size * Math.sin(ang + 0.45));
        head.closePath();
        g.setColor(new Color(0, 0, 0, 170));
        g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(head);
        g.setColor(color);
        g.fill(head);
    }

    private void paintFloaters(Graphics2D g, long now)
    {
        floaters.removeIf(f -> now - f.born > 1300);
        g.setFont(FLOAT);
        float s = scale();
        for (Floater f : floaters)
        {
            long age = now - f.born;
            if (age < 0)
            {
                continue;
            }
            int x = unitX(f.unit) + f.dx;
            int y = groundY() - (int) (Figures.heightOf(f.unit) * s) - 10 - f.dy - (int) (age * 0.05);
            float alpha = age < 800 ? 1f : Math.max(0f, 1f - (age - 800) / 500f);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.SrcOver.derive(alpha));
            boolean heavy = f.text.matches("-[0-9]+") && Integer.parseInt(f.text.substring(1)) >= 20;
            double pop = heavy ? 1 + 0.6 * (1 - ease(age / 200.0)) : 1;
            g2.setFont(heavy ? g.getFont().deriveFont((float) (42 * pop)) : g.getFont());
            FontMetrics fm = g2.getFontMetrics();
            int tx = x - fm.stringWidth(f.text) / 2;
            g2.setColor(Color.BLACK);
            for (int dx = -2; dx <= 2; dx += 2)
            {
                for (int dy = -2; dy <= 2; dy += 2)
                {
                    g2.drawString(f.text, tx + dx, y + dy);
                }
            }
            g2.setColor(f.color);
            g2.drawString(f.text, tx, y);
            g2.dispose();
        }
    }

    private void paintHeader(Graphics2D g, int w, long now)
    {
        g.setFont(TITLE);
        drawShadowed(g, "제 " + session.getRound() + " 라운드", w / 2, 34, PARCH);
        String text = "";
        Color color = PARCH;
        if (session.getPhase() == BattleSession.Phase.PLAYER)
        {
            text = "▶ " + session.current().getName() + "의 차례";
            color = GOLD;
        }
        else if (session.getPhase() == BattleSession.Phase.ENEMY)
        {
            text = "◀ 적의 차례";
            color = new Color(0xE0503F);
        }
        g.setFont(TURN);
        drawShadowed(g, text, w / 2, 64, color);

        // 둘째 줄: 대상을 고르는 중이면 안내, 아니면 방금 일어난 행동
        g.setFont(UI_BOLD);
        if (aim != null && hint != null)
        {
            String[] lines = hint.split("\n");
            for (int i = 0; i < lines.length; i++)
            {
                drawShadowed(g, lines[i], w / 2, 90 + 24 * i, i == 0 ? new Color(0x7BE08A) : new Color(0xF2E6B8));
            }
            return;
        }
        long age = now - announceSince;
        if (announce != null && age < 2600)
        {
            float alpha = age < 1900 ? 1f : Math.max(0f, 1f - (age - 1900) / 700f);
            FontMetrics fm = g.getFontMetrics();
            int tw = fm.stringWidth(announce) + 30;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.SrcOver.derive(alpha));
            g2.setColor(new Color(0, 0, 0, 150));
            g2.fillRoundRect(w / 2 - tw / 2, 74, tw, 28, 14, 14);
            g2.setColor(announceColor);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawRoundRect(w / 2 - tw / 2, 74, tw, 28, 14, 14);
            g2.setFont(g.getFont());
            g2.setColor(PARCH);
            g2.drawString(announce, w / 2 - fm.stringWidth(announce) / 2, 93);
            g2.dispose();
        }
        else if (session.getPhase() == BattleSession.Phase.PLAYER)
        {
            drawShadowed(g, "행동을 고른 뒤 대상을 클릭하세요", w / 2, 90, new Color(0xB8A98A));
        }
    }

    /* 화면을 가로지르는 어두운 띠 위에 문구를 띄운다. 띠가 펼쳐지며 글자가 제자리를 잡고, 끝에서 사라진다. */
    private void paintCallout(Graphics2D g, int w, int h, long now)
    {
        long age = now - calloutSince;
        if (callout == null || age > 1500)
        {
            return;
        }
        double open = ease(age / 200.0);
        float alpha = age < 1100 ? 1f : Math.max(0f, 1f - (age - 1100) / 400f);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setComposite(AlphaComposite.SrcOver.derive(alpha));
        g2.translate(w / 2.0, h * 0.34);

        int half = (int) (Math.min(380, w / 2) * (0.4 + 0.6 * open));
        fadedBar(g2, half, -46, 92, new Color(10, 8, 6, 215));
        Color line = calloutColor;
        fadedBar(g2, half, -46, 1, line);
        fadedBar(g2, half, 45, 1, line);

        double pop = 1 + 0.18 * (1 - open);
        g2.scale(pop, pop);
        Map<TextAttribute, Object> spacing = new HashMap<>();
        spacing.put(TextAttribute.TRACKING, 0.12);
        Shape text = new TextLayout(callout, CALLOUT.deriveFont(spacing), g2.getFontRenderContext()).getOutline(null);
        Rectangle2D box = text.getBounds2D();
        text = AffineTransform.getTranslateInstance(-box.getCenterX(), -box.getCenterY()).createTransformedShape(text);
        Rectangle2D at = text.getBounds2D();

        g2.setColor(new Color(0, 0, 0, 170));
        g2.fill(AffineTransform.getTranslateInstance(0, 3).createTransformedShape(text));
        g2.setPaint(new GradientPaint(0, (float) at.getMinY(), new Color(0xFFF4D6), 0, (float) at.getMaxY(), calloutColor));
        g2.fill(text);

        // 문구 양옆의 작은 마름모
        g2.setColor(calloutColor);
        for (int side = -1; side <= 1; side += 2)
        {
            int cx = (int) (side * (at.getWidth() / 2 + 26));
            g2.fillPolygon(new int[] { cx - 6, cx, cx + 6, cx }, new int[] { 0, -6, 0, 6 }, 4);
        }
        g2.dispose();
    }

    /* 가운데는 진하고 양 끝으로 갈수록 투명해지는 가로 띠 */
    private static void fadedBar(Graphics2D g, int half, int y, int height, Color color)
    {
        Color clear = new Color(color.getRed(), color.getGreen(), color.getBlue(), 0);
        g.setPaint(new LinearGradientPaint(-half, 0, half, 0, new float[] { 0f, 0.28f, 0.72f, 1f },
                new Color[] { clear, color, color, clear }));
        g.fillRect(-half, y, half * 2, height);
    }

    private void paintBanner(Graphics2D g, int w, int h, long now)
    {
        if (banner == null)
        {
            return;
        }
        float a = Math.min(1f, (now - bannerSince) / 700f);
        g.setColor(new Color(0f, 0f, 0f, 0.55f * a));
        g.fillRect(0, 0, w, h);
        g.setFont(BIG);
        FontMetrics fm = g.getFontMetrics();
        int tx = (w - fm.stringWidth(banner)) / 2;
        int ty = h / 2 + fm.getAscent() / 3;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setComposite(AlphaComposite.SrcOver.derive(a));
        g2.setFont(BIG);
        g2.setColor(Color.BLACK);
        g2.drawString(banner, tx + 4, ty + 4);
        g2.setColor(bannerColor);
        g2.drawString(banner, tx, ty);
        g2.dispose();
    }
}
