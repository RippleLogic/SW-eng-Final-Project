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
        int flight = 420;       // 제자리 동작에서 파문이 퍼지기까지

        Motion(Combatant actor, Combatant target, List<Combatant> rings, Color color, long start)
        {
            this.actor = actor;
            this.target = target;
            this.rings = rings;
            this.color = color;
            this.start = start;
        }

        boolean skill = false;  // 기술이면 크게 보여 주고, 기본 공격은 짧게 끝낸다

        /* 근접 공격에서 돌아오기 시작하는 시각 */
        int back()
        {
            return skill ? RETURN_MS : IMPACT_MS + 170;
        }

        int length()
        {
            return target != null ? back() + (LUNGE_MS - RETURN_MS) : Math.max(CAST_MS, flight + 650);
        }

        int impact()
        {
            return target != null ? IMPACT_MS : flight;
        }
    }

    // 근접 공격의 흐름: 다가가기 -> 몸을 젖히기 -> 휘두르기(맞는 순간부터 느리게) -> 돌아오기
    private static final int APPROACH_MS = 420;
    private static final int SWING_MS = 760;     // 휘두르기 시작
    private static final int IMPACT_MS = 860;    // 맞는 순간
    private static final int RETURN_MS = 1420;   // 돌아오기 시작
    private static final int LUNGE_MS = 1800;    // 전체 길이
    private static final int CAST_MS = 900;
    private static final int DRAW_MS = 420;      // 쏘거나 던지기 전의 준비 동작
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

    /* 마우스를 올리면 설명이 뜨는 작은 그림(상태 아이콘, 물약)의 자리. 그릴 때마다 새로 모은다 */
    private final List<Rectangle> tipAreas = new ArrayList<>();
    private final List<String> tipTexts = new ArrayList<>();
    private final Map<Combatant, Map<StatusEffect.Type, Long>> gained = new HashMap<>();   // 효과가 걸린 시각
    private final Map<Combatant, Long> pulses = new HashMap<>();                           // 장판이 피해를 준 시각
    private final Map<Combatant, double[]> spreads = new HashMap<>();                      // 장판이 번진 범위

    private final WeaponFx weapons = new WeaponFx();
    private final Map<Combatant, int[]> venom = new HashMap<>();       // 지난 화면의 {중독 스택, 체력}
    private final Map<Combatant, Long> sickened = new HashMap<>();     // 독 피해를 받은 시각
    private double zoomX = 0;                    // 카메라가 향하는 가로 위치
    private double zoom = 0;                     // 당겨진 정도 0~1
    private double zoomMax = 1.5;                // 다 당겼을 때의 배율
    private List<Combatant> cast = List.of();    // 지금 카메라가 잡은 유닛

    private final Map<Combatant, Long> trapSet = new HashMap<>();     // 덫이 놓인 시각
    private final Map<Combatant, Long> trapShut = new HashMap<>();    // 덫이 발동한 시각

    private final TideFx tide = new TideFx();

    private boolean skillMode = false;           // 지금 만드는 동작이 기술인가
    private Combatant skillUser = null;
    private String skillName = null;
    private Color skillColor = GOLD;
    private long skillSince = 0;
    private double heavy = 0;                    // 지금 카메라가 기술을 잡고 있으면 1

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
        gained.clear();
        pulses.clear();
        spreads.clear();
        weapons.clear();
        venom.clear();
        sickened.clear();
        trapSet.clear();
        trapShut.clear();
        tide.clear();
        skillMode = false;
        skillName = null;
        skillUser = null;
        zoom = 0;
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

    /* 심연체의 장판이 피해를 주는 순간 */
    void fieldPulse(String ownerName)
    {
        for (PartyMember p : session.getAllies())
        {
            if (p instanceof PressureTank && p.getName().equals(ownerName))
            {
                long at = afterImpact();
                pulses.put(p, at);
                for (Monster m : fieldTargets((PressureTank) p))
                {
                    fx.sparks(at, unitX(m), footY() - 8, new Color(0xB45CFF), 18, -90);
                }
            }
        }
    }

    /* 덫이 발동해 턱이 닫힌다 */
    void trapSnap(Combatant c)
    {
        if (c == null)
        {
            return;
        }
        long at = System.currentTimeMillis() + 120;
        trapShut.put(c, at);
        fx.sparks(at + 90, unitX(c), footY() - (int) (45 * scale()), new Color(0xFFE0A0), 34, -40);
        fx.sparks(at + 90, unitX(c), footY() - (int) (45 * scale()), new Color(0xC8201A), 18, 0);
        hits.put(c, at + 90);
        quake(at + 90, 11);
    }

    private void paintTrap(Graphics2D g, Combatant c, int x, int gy, boolean front, long now)
    {
        long snapped = now - trapShut.getOrDefault(c, 0L);
        boolean snapping = trapShut.containsKey(c) && snapped < 1300;
        boolean set = c.getEffects().has(StatusEffect.Type.TRAP);
        if (!set)
        {
            trapSet.remove(c);
        }
        if (!set && !snapping)
        {
            return;
        }
        long age = now - trapSet.computeIfAbsent(c, k -> now);
        double shut = snapping ? ease(snapped / 90.0) : 0;
        Graphics2D g2 = (Graphics2D) g.create();
        if (snapping && snapped > 900)
        {
            g2.setComposite(AlphaComposite.SrcOver.derive((float) Math.max(0, 1 - (snapped - 900) / 400.0)));
        }
        int drop = snapping ? 0 : (int) (40 * (1 - ease(age / 280.0)));      // 놓일 때 위에서 툭 떨어진다
        GroundFx.trap(g2, x, gy - drop - (int) (6 * scale()), scale() * 1.2f, shut, front, now);
        g2.dispose();
    }

    /* 순환의 파도: actor의 자리에서 일어난 파도가 맨 뒤의 적까지 밀려간다. 닿는 순간마다 맞는다 */
    void tide(Combatant actor)
    {
        if (actor == null)
        {
            return;
        }
        motions.clear();
        long now = System.currentTimeMillis();
        List<Monster> foes = new ArrayList<>();
        int far = getWidth() / 2;
        for (Monster m : session.getMonsters())
        {
            // 이 스킬로 방금 쓰러진 적도 파도를 맞고 쓰러져야 하므로 화면에서 아직 서 있는 적을 모두 센다
            if (!fallen.containsKey(m))
            {
                foes.add(m);
                far = Math.max(far, unitX(m));
            }
        }
        tide.begin(now, unitX(actor), far + (int) (60 * scale()), groundY(), scale());
        Motion m = new Motion(actor, null, List.of(actor), new Color(0xB070FF), now);
        m.flight = TideFx.RISE_MS + TideFx.TRAVEL_MS - 300;      // 다음 행동은 파도가 다 지나간 뒤에
        motions.add(m);
        long middle = now;
        for (int i = 0; i < foes.size(); i++)
        {
            Monster foe = foes.get(i);
            long at = tide.arrival(unitX(foe));
            if (i == foes.size() / 2)
            {
                middle = at;
            }
            hits.put(foe, at);
            fx.sparks(at, unitX(foe), chestY(foe), new Color(0xC890FF), 30, -50);
        }
        impactAt = Math.max(impactAt, middle);
        quake(middle, 9);
    }

    /* 기술을 쓰기 시작한다. 이름표를 띄우고 몸에 기를 모은다. skillDone()까지 만드는 동작은 기술로 보여 준다 */
    void skill(Combatant actor, String name, String element)
    {
        skillMode = true;
        skillUser = actor;
        skillName = name;
        skillColor = element.equals("holy") ? new Color(0xFFD35A) : element.equals("dark") ? new Color(0xB878FF)
            : element.equals("enemy") ? new Color(0xFF4A3A) : new Color(0xFF9A3C);
        skillSince = System.currentTimeMillis();
    }

    void skillDone()
    {
        skillMode = false;
    }

    /* 기를 모으는 고리와 빨려 드는 빛. 유닛 뒤에 그린다 */
    private void paintCharge(Graphics2D g, Combatant c, int x, int gy, long now)
    {
        long age = now - skillSince;
        if (c != skillUser || skillName == null || age < 0 || age > 900)
        {
            return;
        }
        float s = scale();
        double a = Math.min(1, age / 120.0) * (1 - ease((age - 600) / 300.0));
        int h = heightOnScreen(c);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.translate(x, gy);
        float r = (float) (h * 0.8);
        g2.setPaint(new RadialGradientPaint(0, -h * 0.45f, r, new float[] { 0f, 1f }, new Color[] {
            new Color(skillColor.getRed(), skillColor.getGreen(), skillColor.getBlue(), (int) (190 * a)),
            new Color(skillColor.getRed(), skillColor.getGreen(), skillColor.getBlue(), 0) }));
        g2.fill(new Ellipse2D.Float(-r, -h * 0.45f - r, r * 2, r * 2));
        g2.setStroke(new BasicStroke(3.5f * s, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 3; i++)
        {
            double k = (age / 420.0 + i / 3.0) % 1;
            double rx = (30 + 70 * (1 - k)) * s;
            g2.setColor(new Color(skillColor.getRed(), skillColor.getGreen(), skillColor.getBlue(), (int) (255 * a * k)));
            g2.draw(new Ellipse2D.Double(-rx, -rx * 0.28 - k * h * 0.25, rx * 2, rx * 0.56));
        }
        for (int i = 0; i < 22; i++)
        {
            double k = (age / 500.0 + i * 0.137) % 1;
            double angle = i * 2.39;
            double d = (110 * (1 - k) + 12) * s;
            double px = Math.cos(angle) * d;
            double py = -h * 0.5 + Math.sin(angle) * d;
            g2.setColor(new Color(255, 250, 235, (int) (230 * a * k)));
            g2.drawLine((int) px, (int) py, (int) (px + Math.cos(angle) * 14 * s * (1 - k)), (int) (py + Math.sin(angle) * 14 * s * (1 - k)));
        }
        g2.dispose();
    }

    /* 화면 위쪽의 기술 이름표 */
    private void paintSkillName(Graphics2D g, int w, int h, long now)
    {
        long age = now - skillSince;
        if (skillName == null || age < 0 || age > 1600)
        {
            return;
        }
        double open = ease(age / 180.0);
        float alpha = age < 1250 ? 1f : Math.max(0f, 1f - (age - 1250) / 350f);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setComposite(AlphaComposite.SrcOver.derive(alpha));
        g2.setFont(Fonts.title(34));
        int text = g2.getFontMetrics().stringWidth(skillName);
        boolean icon = !(skillUser instanceof Monster);
        int half = (int) ((text / 2 + 90) * (0.5 + 0.5 * open));
        int y = 138;
        g2.translate(w / 2, y);
        fadedBar(g2, half, -28, 56, new Color(8, 5, 6, 225));
        fadedBar(g2, half, -28, 2, skillColor);
        fadedBar(g2, half, 26, 2, skillColor);
        int left = -text / 2 + (icon ? 22 : 0);
        if (icon)
        {
            SkillIcons.draw(g2, skillName, left - 48, -19, 38, skillColor);
        }
        g2.setColor(Color.BLACK);
        g2.drawString(skillName, left + 2, 14);
        g2.setPaint(new GradientPaint(0, -18, new Color(0xFFF8E8), 0, 16, skillColor));
        g2.drawString(skillName, left, 12);
        g2.dispose();
    }

    /* 장판이 닿는 적: 앞에서부터 범위만큼 */
    private List<Monster> fieldTargets(PressureTank tank)
    {
        List<Monster> list = new ArrayList<>();
        for (Monster m : session.getMonsters())
        {
            if (!m.isDead() && list.size() < tank.getFieldRange())
            {
                list.add(m);
            }
        }
        return list;
    }

    private void paintFields(Graphics2D g, long now, boolean front)
    {
        float s = scale();
        for (PartyMember p : session.getAllies())
        {
            List<Monster> targets = p instanceof PressureTank && !p.isDead()
                    ? fieldTargets((PressureTank) p) : List.of();
            if (targets.isEmpty())
            {
                spreads.remove(p);
                continue;
            }
            double left = unitX(targets.get(0)) - 62 * s;
            double right = unitX(targets.get(targets.size() - 1)) + 62 * s;
            // {앞쪽 끝, 번져 간 끝, 마지막으로 그린 시각}. 처음에는 앞에서부터 스며 나온다
            double[] now3 = spreads.computeIfAbsent(p, k -> new double[] { left, left, now });
            double passed = Math.min(100, now - now3[2]) / 1000.0;
            now3[0] += (left - now3[0]) * (1 - Math.exp(-passed * 1.6));
            now3[1] += (right - now3[1]) * (1 - Math.exp(-passed * 1.6));
            now3[2] = now;
            long age = now - pulses.getOrDefault(p, 0L);
            double pulse = age >= 0 && age < 700 ? Math.sin(Math.PI * age / 700.0) : 0;
            if (front)
            {
                GroundFx.tentacles(g, now3[0], now3[1], groundY(), s, now, targets.size(), pulse);
            }
            else
            {
                GroundFx.field(g, now3[0], now3[1], groundY() - (int) (5 * s), s, now, pulse);
            }
        }
    }

    /* 다락방 의사 머리 위에 물약을 둥글게 띄운다. 맨 왼쪽이 아니라 적에게 가까운 오른쪽부터 던진다 */
    private void paintPotions(Graphics2D g, long now)
    {
        float s = scale();
        for (PartyMember p : session.getAllies())
        {
            if (!(p instanceof PotionMage) || p.isDead())
            {
                continue;
            }
            PotionMage mage = (PotionMage) p;
            List<PotionMage.Potion> held = mage.getPotions();
            int size = (int) (27 * s);
            int cx = unitX(p);
            int cy = groundY() - heightOnScreen(p) + (int) (26 * s);
            for (int i = 0; i < 5; i++)
            {
                double a = Math.toRadians(20 + i * 35);       // 오른쪽 아래에서 왼쪽 아래로 도는 반원
                int x = cx + (int) (74 * s * Math.cos(a));
                int y = cy - (int) (62 * s * Math.sin(a)) + (int) (3 * Math.sin(now / 300.0 + i * 1.3));
                PotionMage.Potion potion = i < held.size() ? held.get(i) : null;
                UnitFx.orb(g, potion, x, y, size, i == 0, now);
                if (potion != null)
                {
                    tipAreas.add(new Rectangle(x - size / 2, y - size / 2, size, size));
                    tipTexts.add("<html><b>" + potion.label() + " 물약</b>" + (i == 0 ? " (다음에 던짐)" : "")
                            + "<br>" + mage.describe(potion, false) + "</html>");
                }
            }
        }
    }

    /* 새로 걸린 효과는 아이콘이 크게 튀어나온다 */
    private void paintGained(Graphics2D g, long now)
    {
        for (Combatant c : allUnits())
        {
            Map<StatusEffect.Type, Long> seen = gained.computeIfAbsent(c, k -> new HashMap<>());
            if (c.isDead())
            {
                seen.clear();
                continue;
            }
            seen.keySet().removeIf(t -> !c.getEffects().has(t));
            int index = 0;
            for (StatusEffect e : c.getEffects().getAll())
            {
                Long at = seen.computeIfAbsent(e.getType(), k -> Math.max(now, impactAt));
                if (now - at >= 0 && now - at <= 800)
                {
                    UnitFx.pop(g, e.getType(), unitX(c) + (index++ % 3) * 34 - 17, chestY(c), now - at);
                }
            }
        }
    }

    /* 체력이나 방어도가 깎였을 때 */
    void damaged(Combatant c, int amount, boolean armorBroken)
    {
        long at = afterImpact();
        fx.sparks(at, unitX(c), chestY(c), new Color(0xC8201A), Math.min(24, 5 + amount / 3), 0);
        if (armorBroken)
        {
            fx.shatter(at, unitX(c), chestY(c));
            floater(c, "방어 파괴", new Color(0xCFE0EE));
        }
        if (amount >= 20)
        {
            quake(at, Math.min(14, 4 + amount / 6));
        }
    }

    void restored(Combatant c, boolean mana)
    {
        fx.restore(afterImpact(), unitX(c), footY(), heightOnScreen(c), mana ? new Color(0x6FB4FF) : new Color(0x7CEB8A));
    }

    void guarded(Combatant c)
    {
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
        if (delay == 0)
        {
            motions.clear();      // 앞의 동작이 남아 있으면 끊고 새 동작을 보여 준다
        }
        long start = System.currentTimeMillis() + delay;
        Motion m = new Motion(actor, null, List.of(target), color, start);
        m.flight = DRAW_MS + flight;
        m.skill = skillMode;
        motions.add(m);
        impactAt = Math.max(impactAt, start + m.flight);
        weapon(actor, target, start + m.flight);
        long release = start + DRAW_MS;
        int front = unitX(target) > unitX(actor) ? 40 : -40;
        int x0 = unitX(actor) + (int) (front * scale());
        int y0 = groundY() - (int) (heightOnScreen(actor) * 0.62);
        if (kind.equals("arrow"))
        {
            fx.arrow(release, x0, y0, unitX(target), chestY(target));
        }
        else if (kind.equals("orb"))
        {
            fx.orb(release, x0, y0, unitX(target), chestY(target), color);
        }
        else
        {
            fx.flask(release, x0, y0, unitX(target), chestY(target), color);
        }
    }

    private void weapon(Combatant actor, Combatant target, long at)
    {
        weapons.add(skillMode ? WeaponFx.of(actor) : WeaponFx.Kind.HIT, at, unitX(target), groundY(), heightOnScreen(target),
                unitX(target) > unitX(actor) ? 1 : -1, skillMode ? scale() * 1.4f : scale() * 0.85f);
        if (skillMode)
        {
            fx.sparks(at, unitX(target), chestY(target), skillColor, 36, -30);
            quake(at, 12);
        }
    }

    /* 게임을 새로 시작할 때: 지난 전투를 지우고 level층 배경만 남긴다 */
    void reset(int level)
    {
        session = null;
        banner = null;
        reward = null;
        callout = null;
        setTargeting(null, null);
        setLevel(level);
        repaint();
    }

    /* 공격하는 동안 카메라를 크게 당긴다. 때리는 쪽과 맞는 쪽이 모두 들어오는 만큼만 */
    private void aimCamera(long now)
    {
        double best = 0;
        for (Motion m : motions)
        {
            boolean offensive = (m.actor instanceof Monster) != (m.rings.get(0) instanceof Monster);
            long t = now - m.start;
            int end = m.length();
            if (!offensive || t < 0 || t > end)
            {
                continue;
            }
            double k = ease(t / 400.0) * (1 - ease((t - (end - 360)) / 360.0));
            if (k > best)
            {
                best = k;
                int left = unitX(m.actor);
                int right = left;
                for (Combatant r : m.rings)
                {
                    left = Math.min(left, unitX(r));
                    right = Math.max(right, unitX(r));
                }
                if (m.target != null)      // 근접: 때리는 쪽이 코앞까지 오므로 대상 가까이를 크게 잡는다
                {
                    int hit = unitX(m.target);
                    int stand = hit - (hit > unitX(m.actor) ? 1 : -1) * (int) (135 * scale());
                    left = Math.min(hit, stand);
                    right = Math.max(hit, stand);
                }
                zoomX = (left + right) / 2.0;
                zoomMax = Math.max(1.12, Math.min(m.skill ? 1.65 : 1.22, getWidth() / (right - left + 300.0 * scale())));
                heavy = m.skill ? 1 : 0;
                List<Combatant> in = new ArrayList<>(m.rings);
                in.add(m.actor);
                cast = in;
            }
        }
        zoom = best;
    }

    /* 지금 하고 있는 동작이 끝나기까지 남은 시간(ms) */
    int busyFor()
    {
        long now = System.currentTimeMillis();
        long end = now;
        for (Motion m : motions)
        {
            end = Math.max(end, m.start + m.length());
        }
        return (int) (end - now);
    }

    /* 독 스택이 줄면서 체력이 깎였으면 초록색으로 보여 준다 */
    private void watchPoison(long now)
    {
        for (Combatant c : allUnits())
        {
            int stacks = 0;
            for (StatusEffect e : c.getEffects().getAll())
            {
                if (e.getType() == StatusEffect.Type.POISON)
                {
                    stacks = e.getTurnsLeft();
                }
            }
            int health = c instanceof Monster ? ((Monster) c).getHealth() + ((Monster) c).getArmor()
                        : ((PartyMember) c).getHealthPoint() + ((PartyMember) c).getArmor();    // 방어도만 깎여도 본다
            int[] before = venom.put(c, new int[] { stacks, health });
            if (before != null && stacks < before[0] && health < before[1])
            {
                long at = afterImpact();
                sickened.put(c, at);
                fx.sparks(at, unitX(c), chestY(c), new Color(0x7CE83A), 30, -60);
                for (int i = 0; i < floaters.size(); i++)
                {
                    Floater f = floaters.get(i);
                    if (f.unit == c && f.text.startsWith("-") && now - f.born < 600)
                    {
                        floaters.set(i, new Floater(c, f.text, new Color(0x8BF04A), f.dx, f.dy, f.born));
                    }
                }
            }
        }
    }

    /* 속성별 기술 효과. element는 "holy", "dark", "human" */
    void burst(List<? extends Combatant> targets, String element)
    {
        long at = Math.max(System.currentTimeMillis() + 300, impactAt);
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
            fx.slash(System.currentTimeMillis() + IMPACT_MS + i * 220, unitX(target), chestY(target) + (i - 1) * 14,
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
        fx.shockwave(System.currentTimeMillis() + 120, unitX(actor), far - 60, footY());
        quake(System.currentTimeMillis() + 400, 9);
    }

    /* 전투에서 이겨 얻은 것을 금화와 함께 보여 준다 */
    void reward(String text)
    {
        long at = System.currentTimeMillis() + busyFor() + 500;
        reward = text;
        rewardSince = at;
        overlay.coins(at, getWidth() / 2, (int) (getHeight() * 0.82), 34);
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
        this.bannerSince = System.currentTimeMillis() + busyFor();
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
        if (delay == 0)
        {
            motions.clear();
        }
        long start = System.currentTimeMillis() + delay;
        Motion swung = new Motion(actor, target, List.of(target), new Color(0xFFE6B8), start);
        swung.skill = skillMode;
        motions.add(swung);
        impactAt = Math.max(impactAt, start + IMPACT_MS);
        weapon(actor, target, start + IMPACT_MS);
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
        impactAt = Math.max(impactAt, start + 420);
    }

    /* 화면 가운데에 큰 문구를 잠깐 띄운다 */
    void callout(String text, Color color)
    {
        this.callout = text;
        this.calloutColor = color;
        this.calloutSince = System.currentTimeMillis();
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
        for (int i = tipAreas.size() - 1; i >= 0; i--)
        {
            if (tipAreas.get(i).contains(e.getPoint()))
            {
                return tipTexts.get(i);
            }
        }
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
              .append(p.getTempArmor() > 0 ? " (+임시 " + p.getTempArmor() + ")" : "")
              .append(p.getMaxMana() > 0 ? "<br>마나 " + p.getMana() + "/" + p.getMaxMana() : "")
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
            watchPoison(now);
            aimCamera(now);
            Graphics2D still = g;
            g = (Graphics2D) still.create();
            long q = now - quakeAt;
            if (q >= 0 && q < 320)
            {
                double force = quakeSize * (1 - q / 320.0);
                g.translate(Math.sin(q * 0.11) * force, Math.cos(q * 0.17) * force * 0.6);
            }
            if (zoom > 0)
            {
                // 배경까지 함께 당겨서 다시 그린다. 발밑이 화면에서 크게 벗어나지 않게 바닥 근처를 중심으로 한다
                double k = 1 + (zoomMax - 1) * zoom;
                double half = w / (2 * k);
                double cx = w / 2.0 + (zoomX - w / 2.0) * zoom;
                cx = Math.max(half, Math.min(w - half, cx));
                g.translate(w / 2.0, groundY() + (h * 0.83 - groundY()) * zoom);
                g.scale(k, k);
                g.translate(-cx, -groundY());
                g.drawImage(backdrop, 0, 0, w, h, null);
                g.setColor(new Color(0, 0, 0, (int) ((70 + 95 * heavy) * zoom)));
                g.fillRect(-w, -h, w * 3, h * 3);
            }
            tipAreas.clear();
            tipTexts.clear();
            paintFields(g, now, false);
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
            paintFields(g, now, true);
            tide.paint(g, now);
            paintPotions(g, now);
            fx.paint(g, now);
            weapons.paint(g, now);
            paintGained(g, now);
            if (zoom < 0.05)
            {
                paintIntents(g, now);
            }
            paintAimArrow(g, now);
            paintFloaters(g, now);
            g.dispose();
            g = still;
        }
        if (zoom > 0 && session != null)
        {
            g.setColor(Color.BLACK);                      // 위아래를 가려 영화처럼
            g.fillRect(0, 0, w, (int) (44 * zoom * heavy));
            g.fillRect(0, h - (int) (44 * zoom * heavy), w, (int) (44 * zoom * heavy) + 1);
        }
        if (session != null)
        {
            paintHeader(g, w, now);
        }
        paintSkillName(g, w, h, now);
        paintCallout(g, w, h, now);
        paintBanner(g, w, h, now);
        paintReward(g, w, h, now);
        g.dispose();
    }

    /* 화면 배율에 맞춘 크기의 이미지를 돌려준다. 크기가 바뀐 경우에만 painter로 새로 그린다. */
    /* cached()로 만든 그림을 그린다. 화면 배율이 1.75배처럼 소수일 때 일반 drawImage는 그림을 한 픽셀씩 변환해서 매우 느리다.
       그림은 이미 화면 픽셀 크기라서, 변환 없이 화면 좌표에 그대로 복사하면 훨씬 빠르다. 확대나 회전 중이면 예전 방식으로 그린다. */
    static void drawCached(Graphics2D g, BufferedImage image, int w, int h)
    {
        AffineTransform t = g.getTransform();
        boolean plain = t.getShearX() == 0 && t.getShearY() == 0 && t.getScaleX() > 0 && t.getScaleY() > 0;
        if (plain && image.getWidth() == Math.round(w * t.getScaleX()) && image.getHeight() == Math.round(h * t.getScaleY()))
        {
            Graphics2D d = (Graphics2D) g.create();
            d.setTransform(new AffineTransform());
            d.drawImage(image, (int) Math.round(t.getTranslateX()), (int) Math.round(t.getTranslateY()), null);
            d.dispose();
        }
        else
        {
            g.drawImage(image, 0, 0, w, h, null);
        }
    }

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
        backdrop = cached(backdrop, g, w, h, Transparency.OPAQUE, ig ->
        {
            paintBackdrop(ig, w, h);
            bakeVignette(ig, w, h);
        });
        drawCached(g, backdrop, w, h);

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

    /* 화면 가장자리를 어둡게 한다. 움직이지 않으므로 배경 그림에 한 번만 구워 넣는다.
       (매 프레임 화면 전체에 반투명 그림을 덧그리면 화면 배율이 높은 컴퓨터에서 한 프레임의 3분의 1을 먹었다) */
    private void bakeVignette(Graphics2D ig, int w, int h)
    {
        float radius = Math.max(w, h) * 0.75f;
        ig.setPaint(new RadialGradientPaint(w / 2f, h / 2f, radius, new float[] { 0.5f, 1f },
                new Color[] { new Color(0, 0, 0, 0), new Color(0, 0, 0, 200) }));
        ig.fillRect(0, 0, w, h);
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

        double rage = 0;
        if (c instanceof Berserker && !dead)
        {
            PartyMember p = (PartyMember) c;
            rage = Math.max(0, 1 - p.getHealthPoint() / (double) p.getMaxHealth());
            if (rage > 0.1)
            {
                UnitFx.rageAura(g, drawX, gy, (int) (Figures.heightOf(c) * s), s, rage, now);
            }
        }

        if (!dead)
        {
            paintTrap(g, c, x, gy, false, now);
        }

        paintCharge(g, c, drawX, gy, now);

        // 그림
        Graphics2D f = (Graphics2D) g.create();
        long since = now - hits.getOrDefault(c, 0L);
        double shake = since >= 0 && since < 350 ? Math.sin(since * 0.09) * 7 * (1 - since / 350.0) : 0;
        if (rise < 1)
        {
            f.clipRect(0, 0, getWidth(), gy + 8);      // 바닥 아래는 가린다
        }
        f.translate(drawX + shake, gy + move[1] + (1 - rise) * Figures.heightOf(c) * s);
        f.rotate(move[2]);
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
        else if (c.getEffects().has(StatusEffect.Type.UNTARGETABLE))
        {
            f.setComposite(AlphaComposite.SrcOver.derive(0.35f));
        }
        else if (cur != null && ally && c != cur)
        {
            f.setComposite(AlphaComposite.SrcOver.derive(0.72f));
        }
        if (zoom > 0 && !cast.contains(c) && !dead)
        {
            f.setComposite(AlphaComposite.SrcOver.derive((float) (1 - 0.75 * zoom)));
        }
        if (!dead)
        {
            paintAfterImages(f, c, now);
        }
        long sick = now - sickened.getOrDefault(c, 0L);
        if (!dead && sick >= 0 && sick < 700)
        {
            UnitFx.tinted(f, c, now, new Color(90, 220, 30, (int) (185 * (1 - sick / 700.0))));
        }
        else if (rage > 0.05)
        {
            UnitFx.rageFigure(f, c, now, rage);
        }
        else
        {
            Figures.draw(f, c, now);
        }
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
            paintTrap(g, c, x, gy, true, now);
            paintAilments(g, c, drawX, gy, now);
            UnitFx.worn(g, type -> c.getEffects().has(type), drawX, gy, heightOnScreen(c), s, now);
        }
        if (active)
        {
            paintTurnMarker(g, c, x, gy, ally, now);
        }
        if (zoom < 0.2)
        {
            paintInfo(g, c, x, gy, active, dead, ally);
        }
    }

    /* 휘두르는 순간에는 조금 전 자세를 흐리게 겹쳐 그려 궤적이 보이게 한다. f는 지금 자세의 좌표 */
    private void paintAfterImages(Graphics2D f, Combatant c, long now)
    {
        for (Motion m : motions)
        {
            long t = now - m.start;
            if (m.actor != c || m.target == null || !m.skill || t < SWING_MS || t > IMPACT_MS + 260)
            {
                continue;
            }
            double[] here = motionOffset(c, now);
            double fade = 1 - Math.max(0, t - IMPACT_MS) / 260.0;
            for (int i = 3; i >= 1; i--)
            {
                double[] past = motionOffset(c, Math.max(m.start + SWING_MS, now - i * 45L));
                Graphics2D g = (Graphics2D) f.create();
                double flip = (c instanceof PartyMember ? 1 : -1) * scale();
                AffineTransform t0 = g.getTransform();
                // 지금 자세의 좌표를 화면 기준으로 되돌린 뒤 지난 자세로 다시 놓는다
                AffineTransform delta = new AffineTransform();
                delta.scale(1 / flip, 1 / scale());
                delta.rotate(-here[2]);
                delta.translate(past[0] - here[0], past[1] - here[1]);
                delta.rotate(past[2]);
                delta.scale(flip, scale());
                t0.concatenate(delta);
                g.setTransform(t0);
                g.setComposite(AlphaComposite.SrcOver.derive((float) (fade * (0.34 - 0.08 * i))));
                Figures.draw(g, c, now);
                g.dispose();
            }
        }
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

    /* 휘두르기의 진행 0~1. 처음 100ms에 대부분 지나가고 나머지는 천천히 흘러서 슬로 모션처럼 보인다 */
    private static double swing(long t, int until)
    {
        if (t < SWING_MS)
        {
            return 0;
        }
        if (t < IMPACT_MS)
        {
            return 0.7 * ease((t - SWING_MS) / (double) (IMPACT_MS - SWING_MS));
        }
        return 0.7 + 0.3 * Math.min(1, (t - IMPACT_MS) / (double) (until - IMPACT_MS));
    }

    /* 동작 중인 유닛의 자세 {가로 이동, 세로 이동, 기울기(라디안)} */
    private double[] motionOffset(Combatant c, long now)
    {
        double dx = 0;
        double dy = 0;
        double lean = 0;
        float s = scale();
        for (Motion m : motions)
        {
            long t = now - m.start;
            // 맞는 쪽: 뒤로 밀리며 젖혀졌다가 천천히 돌아온다
            long since = t - m.impact();
            if (m.actor != c && m.rings.contains(c) && since >= 0 && since < 650
                    && (m.actor instanceof Monster) != (c instanceof Monster))
            {
                double dir = Math.signum(unitX(c) - unitX(m.actor));
                double k = Math.min(1, since / 70.0) * (1 - ease((since - 250) / 400.0));
                dx += dir * 30 * s * k;
                lean += dir * 0.17 * k;
            }
            if (m.actor != c || t < 0 || t > m.length())
            {
                continue;
            }
            if (m.target == null)
            {
                // 쏘기와 시전: 몸을 뒤로 당겼다가 앞으로 뿌린다
                double dir = c instanceof PartyMember ? 1 : -1;
                double draw = ease(t / (double) DRAW_MS) * (1 - ease((t - DRAW_MS) / 90.0));
                double release = ease((t - DRAW_MS) / 90.0) * (1 - ease((t - DRAW_MS - 300) / 400.0));
                lean += dir * (-0.16 * draw + 0.15 * release);
                dx += dir * (-18 * draw + 26 * release) * s;
                dy -= 16 * s * Math.sin(Math.PI * Math.min(1, t / (double) CAST_MS));
                continue;
            }
            double gap = unitX(m.target) - unitX(c);
            double dir = Math.signum(gap);
            boolean thrust = c instanceof LightKnight;                // 창은 휘두르지 않고 찌른다
            double stand = gap - dir * (thrust ? 175 : 135) * s;      // 무기가 닿는 거리에 선다
            double windup = ease((t - APPROACH_MS) / (double) (SWING_MS - APPROACH_MS));
            double cut = swing(t, m.back());
            double back = ease((t - m.back()) / (double) (m.length() - m.back()));
            double near = ease(t / (double) APPROACH_MS);
            double x = stand * near;
            double angle;
            if (thrust)
            {
                x += dir * s * (-55 * windup * (1 - cut) + 80 * cut);
                angle = -0.05 * windup * (1 - cut) + 0.09 * cut;
            }
            else
            {
                x += dir * s * (-22 * windup * (1 - cut) + 48 * cut);
                angle = -0.34 * windup * (1 - cut) + 0.42 * cut;
            }
            dx += x * (1 - back);
            lean += dir * angle * (1 - back);
            dy -= 22 * s * Math.abs(Math.sin(Math.PI * 2 * near)) * (t < APPROACH_MS ? 1 : 0);   // 걸어가는 들썩임
            dy -= 30 * s * windup * (1 - cut) * (thrust ? 0 : 1);                           // 치켜들며 솟는다
        }
        return new double[] { dx, dy, lean };
    }

    /* 맞는 순간(또는 기술을 쓰는 순간)에 대상 주위로 퍼지는 파문 */
    private void paintMotionRings(Graphics2D g, long now)
    {
        motions.removeIf(m -> now - m.start > m.length() + 700);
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
        int tip = Math.max(112, top - (c instanceof PotionMage ? (int) (56 * s)
                : c.getEffects().has(StatusEffect.Type.BAIT) ? (int) (34 * s) : ally ? 22 : 118)) + (int) (4 * Math.sin(now / 170.0));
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
            armorBar(g, bx, y, bw, 18, p.getArmor(), p.getMaxArmor(), p.getTempArmor());
            y += 20;
            if (p.getMaxMana() > 0)      // 마나를 쓰지 않는 직업(버서커)은 마나 줄이 없다
            {
                bar(g, bx, y, bw, 18, p.getMana(), p.getMaxMana(), new Color(0x2F62A0), "마나 " + p.getMana());
                y += 21;
            }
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

    /* 상태 효과를 아이콘과 남은 턴(중독은 스택)으로 그린다. 자세한 설명은 마우스를 올리면 나온다 */
    private void paintEffects(Graphics2D g, List<StatusEffect> list, int cx, int y)
    {
        g.setFont(CHIP);
        FontMetrics fm = g.getFontMetrics();
        int perRow = Math.max(1, (barWidth() + 12) / 43);
        for (int i = 0; i < list.size(); i++)
        {
            StatusEffect e = list.get(i);
            int inRow = Math.min(perRow, list.size() - i / perRow * perRow);
            int x = cx - (inRow * 43 - 3) / 2 + i % perRow * 43;
            int top = y + i / perRow * 27;
            boolean bad = e.isDebuff();
            g.setStroke(new BasicStroke(1.5f));
            g.setColor(bad ? new Color(0x3E1412) : new Color(0x12331C));
            g.fillRoundRect(x, top, 40, 24, 8, 8);
            g.setColor(bad ? new Color(0xE0705E) : new Color(0x7FDB8C));
            g.drawRoundRect(x, top, 40, 24, 8, 8);
            boolean endless = e.getType() == StatusEffect.Type.MARK;    // 표적은 턴 수가 없다
            UnitFx.icon(g, e.getType(), x + (endless ? 20 : 13), top + 12, 17);
            if (!endless)
            {
                String n = String.valueOf(e.getTurnsLeft());
                g.setColor(Color.WHITE);
                g.drawString(n, x + 31 - fm.stringWidth(n) / 2, top + 17);
            }
            tipAreas.add(new Rectangle(x, top, 40, 24));
            tipTexts.add("<html><b>" + e.label() + "</b><br>" + e.description() + "</html>");
        }
    }

    private void healthBar(Graphics2D g, Combatant c, int x, int y, int w, int value, int max, String text)
    {
        double frac = max <= 0 ? 0 : Math.max(0, Math.min(1, value / (double) max));
        bar(g, x, y, w, 20, value, max, new Color(0xB5322B), text, trail(c, frac, System.currentTimeMillis()));
    }

    /* 방어도 줄. 임시 방어도(피의 방벽, 사기 충전 등)는 방어도 뒤에 밝은 색으로 이어 붙여 보여 준다. 최대 방어도가 0이어도 보인다. */
    private void armorBar(Graphics2D g, int x, int y, int w, int h, int armor, int maxArmor, int temp)
    {
        if (temp <= 0)
        {
            bar(g, x, y, w, h, armor, maxArmor, new Color(0x66757F), "방어 " + armor);
            return;
        }
        int total = Math.max(1, Math.max(maxArmor, armor + temp));
        g.setColor(new Color(0x0A0706));
        g.fillRect(x, y, w, h);
        int armorW = (int) ((w - 2) * Math.min(1.0, armor / (double) total));
        int tempW = (int) ((w - 2) * Math.min(1.0, (armor + temp) / (double) total)) - armorW;
        g.setPaint(new GradientPaint(0, y, new Color(0x66757F).brighter(), 0, y + h, new Color(0x66757F).darker()));
        g.fillRect(x + 1, y + 1, armorW, h - 2);
        g.setPaint(new GradientPaint(0, y, new Color(0x9ED8F5), 0, y + h, new Color(0x4C9BC4)));
        g.fillRect(x + 1 + armorW, y + 1, tempW, h - 2);
        g.setColor(new Color(0x4A3A2C));
        g.drawRect(x, y, w, h);
        g.setFont(NUM);
        FontMetrics fm = g.getFontMetrics();
        drawShadowed(g, "방어 " + armor + " (+" + temp + ")", x + w / 2, y + (h + fm.getAscent()) / 2 - 1, Color.WHITE);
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
        if (banner == null || now < bannerSince)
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
