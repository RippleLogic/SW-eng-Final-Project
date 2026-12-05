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
import java.awt.Point;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.JPanel;
import javax.swing.ToolTipManager;

/* 전투 장면: 지하 던전 배경 위에 아군(왼쪽)과 적(오른쪽)이 마주 선다. 전열이 가운데에 가깝다. */
class ScenePanel extends JPanel
{
    interface AllyClick
    {
        void clicked(PartyMember ally);
    }

    private static class Floater
    {
        final Combatant unit;
        final String text;
        final Color color;
        final long born = System.currentTimeMillis();
        final int dx;
        final int dy;

        Floater(Combatant unit, String text, Color color, int dx, int dy)
        {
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
    private static final Font TITLE = new Font("Batang", Font.BOLD, 24);
    private static final Font BIG = new Font("Batang", Font.BOLD, 76);
    private static final Font UI = new Font("Malgun Gothic", Font.PLAIN, 12);
    private static final Font UI_BOLD = new Font("Malgun Gothic", Font.BOLD, 13);
    private static final Font NUM = new Font("Malgun Gothic", Font.BOLD, 10);
    private static final Font FLOAT = new Font("Batang", Font.BOLD, 30);
    private static final int PILLAR_STEP = 240;

    // 변하지 않는 그림은 한 번만 그려 두고 재사용한다
    private BufferedImage backdrop = null;
    private BufferedImage vignette = null;

    private BattleSession session;
    private boolean targeting = false;
    private String hint = null;
    private String banner = null;
    private Color bannerColor = GOLD;
    private long bannerSince = 0;
    private Combatant hoverAlly = null;
    private AllyClick listener;
    private final List<Floater> floaters = new ArrayList<>();
    private final Map<Combatant, Long> hits = new HashMap<>();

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
                Combatant u = unitAt(e.getPoint());
                hoverAlly = (targeting && u instanceof PartyMember && !u.isDead()) ? u : null;
                setCursor(hoverAlly != null ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
            }
        });
        addMouseListener(new MouseAdapter()
        {
            @Override
            public void mouseClicked(MouseEvent e)
            {
                Combatant u = unitAt(e.getPoint());
                if (targeting && listener != null && u instanceof PartyMember && !u.isDead())
                {
                    listener.clicked((PartyMember) u);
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
        banner = null;
        targeting = false;
        hint = null;
    }

    void setListener(AllyClick listener)
    {
        this.listener = listener;
    }

    void setTargeting(boolean on, String hint)
    {
        this.targeting = on;
        this.hint = on ? hint : null;
        if (!on)
        {
            hoverAlly = null;
            setCursor(Cursor.getDefaultCursor());
        }
    }

    void setBanner(String text, Color color)
    {
        this.banner = text;
        this.bannerColor = color;
        this.bannerSince = System.currentTimeMillis();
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
        floaters.add(new Floater(unit, text, color, (alive % 3 - 1) * 22, alive * 26));
    }

    /* 피격 연출(흔들림 + 베기 효과) */
    void hit(Combatant unit)
    {
        hits.put(unit, System.currentTimeMillis());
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

    private int unitX(Combatant c)
    {
        int cx = getWidth() / 2;
        float s = scale();
        double gap = 85 * s;
        List<Monster> monsters = session.getMonsters();
        int slots = Math.max(3, monsters.size() - 1); // 소환으로 적이 늘어도 화면 안에 둔다
        double spacing = Math.min(170 * s, (cx - gap - 70 * s) / slots);
        int i = session.getAllies().indexOf(c);
        if (i >= 0)
        {
            return (int) (cx - gap - i * spacing);
        }
        i = monsters.indexOf(c);
        return (int) (cx + gap + i * spacing);
    }

    private Rectangle bounds(Combatant c)
    {
        float s = scale();
        int h = (int) (Figures.heightOf(c) * s);
        return new Rectangle(unitX(c) - (int) (50 * s), groundY() - h - 14, (int) (100 * s), h + 80);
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
        sb.append("<br>상태: ").append(BattleSession.effectsText(c)).append("</html>");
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
                if (!c.isDead())
                {
                    paintUnit(g, c, now);
                }
            }
            paintTargetBracket(g, now);
            paintIntents(g, now);
            paintFloaters(g, now);
        }
        paintVignette(g, w, h);
        if (session != null)
        {
            paintHeader(g, w);
        }
        paintBanner(g, w, h, now);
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

        // 횃불 (기둥 두 개마다 하나)
        for (int x = 40; x < w + PILLAR_STEP; x += PILLAR_STEP * 2)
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

    private void paintUnit(Graphics2D g, Combatant c, long now)
    {
        boolean ally = c instanceof PartyMember;
        boolean dead = c.isDead();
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

        // 그림자
        g.setColor(new Color(0, 0, 0, 120));
        g.fillOval(x - (int) (42 * s), gy - (int) (7 * s), (int) (84 * s), (int) (15 * s));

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
        if (targeting && ally && !dead)
        {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(x, gy);
            g2.scale(1, 0.32);
            double pulse = 0.7 + 0.3 * Math.sin(now / 160.0);
            boolean hov = c == hoverAlly;
            g2.setColor(new Color(110, 220, 120, (int) ((hov ? 255 : 170) * pulse)));
            g2.setStroke(new BasicStroke(hov ? 7f : 4f));
            float r = 62 * s;
            g2.draw(new Ellipse2D.Float(-r, -r, r * 2, r * 2));
            g2.dispose();
        }

        // 그림
        Graphics2D f = (Graphics2D) g.create();
        long since = now - hits.getOrDefault(c, 0L);
        double shake = since < 350 ? Math.sin(since * 0.09) * 7 * (1 - since / 350.0) : 0;
        f.translate(x + shake, gy);
        float breath = 1 + 0.012f * (float) Math.sin(now / 420.0 + x);
        f.scale((ally ? 1 : -1) * s, s * breath);
        if (dead)
        {
            f.translate(0, -24);
            f.rotate(Math.PI / 2);
            f.setComposite(AlphaComposite.SrcOver.derive(0.35f));
        }
        else if (cur != null && ally && c != cur)
        {
            f.setComposite(AlphaComposite.SrcOver.derive(0.72f));
        }
        Figures.draw(f, c, now);
        f.dispose();

        // 베기 효과
        if (since < 230)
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

        paintInfo(g, c, x, gy, active, dead, ally);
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
                int y = groundY() - (int) (Figures.heightOf(m) * s) - 54 + bob;
                IntentIcon.draw(g, m, session.getAllies(), x, y);
            }
        }
    }

    private void paintInfo(Graphics2D g, Combatant c, int x, int gy, boolean active, boolean dead, boolean ally)
    {
        int bw = 96;
        int bx = x - bw / 2;
        int y = gy + 14;
        g.setFont(UI_BOLD);
        drawShadowed(g, dead ? c.getName() + " (쓰러짐)" : c.getName(), x, y + 11,
                dead ? new Color(0x777777) : (active ? GOLD : PARCH));
        if (dead)
        {
            return;
        }
        y += 17;
        if (ally)
        {
            PartyMember p = (PartyMember) c;
            bar(g, bx, y, bw, 13, p.getHealthPoint(), p.getMaxHealth(), new Color(0xB5322B), "체력 " + p.getHealthPoint());
            y += 15;
            bar(g, bx, y, bw, 10, p.getArmor(), p.getMaxArmor(), new Color(0x7D8C97), "방어 " + p.getArmor());
            y += 12;
            bar(g, bx, y, bw, 10, p.getMana(), p.getMaxMana(), new Color(0x3A74B8), "마나 " + p.getMana());
            y += 14;
        }
        else
        {
            Monster m = (Monster) c;
            bar(g, bx, y, bw, 13, m.getHealth(), m.getMaxHealth(), new Color(0xB5322B), "체력 " + m.getHealth());
            y += 15;
            bar(g, bx, y, bw, 10, m.getArmor(), m.getMaxArmor(), new Color(0x7D8C97), "방어 " + m.getArmor());
            y += 14;
        }
        // 상태 효과 아이콘
        List<StatusEffect> list = c.getEffects().getAll();
        int n = list.size();
        int iconW = 24;
        int ix = x - (n * (iconW + 2)) / 2;
        for (StatusEffect e : list)
        {
            boolean bad = e.isDebuff();
            g.setColor(bad ? new Color(0x5A1A17) : new Color(0x1E4A27));
            g.fillRoundRect(ix, y, iconW, 16, 5, 5);
            g.setColor(bad ? new Color(0xD65A4A) : new Color(0x6FCF7C));
            g.drawRoundRect(ix, y, iconW, 16, 5, 5);
            g.setFont(NUM);
            String t = shortName(e.getType()) + e.getTurnsLeft();
            FontMetrics fm = g.getFontMetrics();
            g.setColor(Color.WHITE);
            g.drawString(t, ix + (iconW - fm.stringWidth(t)) / 2, y + 12);
            ix += iconW + 2;
        }
    }

    private static String shortName(StatusEffect.Type t)
    {
        switch (t)
        {
            case STUN:            return "기";
            case ATTACK_DOWN:     return "약";
            case ATTACK_NULLIFY:  return "무";
            case INTELLIGENCE_UP: return "지";
            case DAMAGE_UP:       return "공";
            default:              return "강";
        }
    }

    private void bar(Graphics2D g, int x, int y, int w, int h, int value, int max, Color color, String text)
    {
        g.setColor(new Color(0x0A0706));
        g.fillRect(x, y, w, h);
        double frac = max <= 0 ? 0 : Math.max(0, Math.min(1, value / (double) max));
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

    private void paintTargetBracket(Graphics2D g, long now)
    {
        if (session.getPhase() != BattleSession.Phase.PLAYER || targeting)
        {
            return;
        }
        Combatant front = session.frontEnemy();
        if (front == null)
        {
            return;
        }
        Rectangle b = bounds(front);
        int pad = 6 + (int) (3 * Math.sin(now / 200.0));
        int x1 = b.x - pad;
        int y1 = b.y - pad;
        int x2 = b.x + b.width + pad;
        int y2 = b.y + b.height - 66 + pad;
        int len = 20;
        g.setColor(new Color(0xD64532));
        g.setStroke(new BasicStroke(3f));
        g.drawLine(x1, y1, x1 + len, y1);
        g.drawLine(x1, y1, x1, y1 + len);
        g.drawLine(x2, y1, x2 - len, y1);
        g.drawLine(x2, y1, x2, y1 + len);
        g.drawLine(x1, y2, x1 + len, y2);
        g.drawLine(x1, y2, x1, y2 - len);
        g.drawLine(x2, y2, x2 - len, y2);
        g.drawLine(x2, y2, x2, y2 - len);
    }

    private void paintFloaters(Graphics2D g, long now)
    {
        floaters.removeIf(f -> now - f.born > 1300);
        g.setFont(FLOAT);
        float s = scale();
        for (Floater f : floaters)
        {
            long age = now - f.born;
            int x = unitX(f.unit) + f.dx;
            int y = groundY() - (int) (Figures.heightOf(f.unit) * s) - 10 - f.dy - (int) (age * 0.05);
            float alpha = age < 800 ? 1f : Math.max(0f, 1f - (age - 800) / 500f);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.SrcOver.derive(alpha));
            g2.setFont(g.getFont());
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

    private void paintHeader(Graphics2D g, int w)
    {
        g.setFont(TITLE);
        drawShadowed(g, "제 " + session.getRound() + " 라운드", w / 2, 36, PARCH);
        g.setFont(UI_BOLD);
        String text;
        Color color;
        if (targeting && hint != null)
        {
            text = hint;
            color = new Color(0x7BE08A);
        }
        else if (session.getPhase() == BattleSession.Phase.PLAYER)
        {
            text = session.current().getName() + "의 차례";
            color = GOLD;
        }
        else if (session.getPhase() == BattleSession.Phase.ENEMY)
        {
            text = "적의 차례";
            color = BLOOD;
        }
        else
        {
            text = "";
            color = PARCH;
        }
        drawShadowed(g, text, w / 2, 58, color);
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
