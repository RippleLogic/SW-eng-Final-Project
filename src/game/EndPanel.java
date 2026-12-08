package game;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Transparency;
import java.awt.event.HierarchyEvent;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.Timer;

/* 게임이 끝난 뒤의 화면: 결과(클리어 / 전멸), 함께한 아군, 도달한 층과 얻은 것, 다시 하기 / 타이틀로.
   클리어하면 커다란 제목, 퍼지는 빛줄기, 터지는 불꽃, 떨어지는 색종이로 크고 화려하게 보여 준다. */
final class EndPanel extends JPanel
{
    private static final Color GOLD = new Color(0xE3B74D);
    private static final Color RED = new Color(0xD64532);
    private static final Color PARCH = new Color(0xD8C9A3);
    private static final Font BIG = Fonts.title(72);
    private static final Font SUB = Fonts.ui(Font.PLAIN, 20);
    private static final Font NAME = Fonts.ui(Font.BOLD, 17);
    private static final Font STAT = Fonts.ui(Font.BOLD, 22);
    // 불꽃과 색종이 색
    private static final Color[] PALETTE = { new Color(0xFFD24D), new Color(0xFF8A3D), new Color(0xFFF2B8), new Color(0xFF5A4D),
            new Color(0x7FD6FF), new Color(0xB98BF0), new Color(0x8BE04A) };

    private boolean cleared = false;
    private List<PartyMember> party = List.of();
    private String result = "";
    private BufferedImage backdrop = null;

    // 클리어 연출
    private final Timer timer = new Timer(33, e -> repaint());
    private final Random fx = new Random();
    private final List<double[]> sparks = new ArrayList<>();    // x, y, 속도x, 속도y, 남은 시간, 전체 시간, 색 번호, 크기
    private final List<double[]> confetti = new ArrayList<>();  // x, y, 낙하 속도, 위상, 크기, 색 번호
    private long shownAt = 0;
    private long lastFrame = 0;
    private double nextBurst = 0;

    EndPanel(Runnable again, Runnable toTitle)
    {
        super(null);
        setBackground(new Color(0x0E0A08));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 0));
        buttons.setOpaque(false);
        buttons.add(button("다시 도전", again));
        buttons.add(button("타이틀로", toTitle));
        add(buttons);
        // 화면에 보이는 동안만 움직인다
        addHierarchyListener(e ->
        {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0)
            {
                if (isShowing() && cleared)
                {
                    startFx();
                }
                else
                {
                    timer.stop();
                }
            }
        });
    }

    private static JButton button(String text, Runnable action)
    {
        JButton b = new JButton(text);
        b.setFont(Fonts.ui(Font.BOLD, 20));
        b.setForeground(GOLD);
        b.setBackground(new Color(0x2A211B));
        b.setBorder(BorderFactory.createLineBorder(new Color(0x8F7436), 2));
        b.setFocusable(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setPreferredSize(new Dimension(220, 50));
        b.addActionListener(e -> action.run());
        return b;
    }

    void show(boolean cleared, List<PartyMember> party, String stage, int gold, int equipment)
    {
        this.cleared = cleared;
        this.backdrop = null;     // 결과에 따라 덮는 색이 다르다
        this.party = party;
        this.result = "도달 스테이지 " + stage + "      골드 " + gold + "      장비 " + equipment + "개";
        if (cleared)
        {
            startFx();
        }
        else
        {
            timer.stop();
        }
        repaint();
    }

    private void startFx()
    {
        shownAt = System.currentTimeMillis();
        lastFrame = shownAt;
        nextBurst = 0.15;
        sparks.clear();
        confetti.clear();
        timer.start();
    }

    @Override
    public void doLayout()
    {
        getComponent(0).setBounds(0, (int) (getHeight() * 0.84), getWidth(), 54);
    }

    private void paintBackdrop(Graphics2D g, int w, int h)
    {
        g.setColor(getBackground());
        g.fillRect(0, 0, w, h);
        BufferedImage scenery = Backdrops.get("stage_throne");
        if (scenery != null)
        {
            Backdrops.cover(g, scenery, 0, 0, w, h, 0.5, h / 2);
        }
        g.setColor(cleared ? new Color(8, 6, 4, 175) : new Color(22, 3, 3, 205));
        g.fillRect(0, 0, w, h);
    }

    @Override
    protected void paintComponent(Graphics g0)
    {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        // 배경은 크기가 바뀔 때만 새로 만든다 (매번 확대하면 느리다)
        backdrop = ScenePanel.cached(backdrop, g, w, h, Transparency.OPAQUE, ig -> paintBackdrop(ig, w, h));
        ScenePanel.drawCached(g, backdrop, w, h);

        long now = System.currentTimeMillis();
        double t = (now - shownAt) / 1000.0;
        double dt = Math.min(0.1, (now - lastFrame) / 1000.0);
        lastFrame = now;
        if (cleared)
        {
            paintRays(g, w / 2, (int) (h * 0.19), w, h, t);
        }

        if (cleared)
        {
            paintVictoryTitle(g, w, h, t);
        }
        else
        {
            g.setFont(BIG);
            center(g, "전  멸", w / 2, (int) (h * 0.17), RED);
            g.setFont(SUB);
            center(g, "파티가 모두 쓰러졌습니다", w / 2, (int) (h * 0.24), PARCH);
        }

        int floor = (int) (h * 0.66);
        double scale = h / 760.0;
        if (cleared)
        {
            // 아군 뒤의 따뜻한 빛
            g.setPaint(new RadialGradientPaint(w / 2f, floor - 40f, w * 0.38f, new float[] { 0f, 1f },
                    new Color[] { new Color(255, 214, 110, 70), new Color(255, 214, 110, 0) }));
            g.fillRect(0, floor - (int) (h * 0.3), w, (int) (h * 0.45));
        }
        for (int i = 0; i < party.size(); i++)
        {
            PartyMember p = party.get(i);
            int x = w / 2 + (i - (party.size() - 1) / 2) * 210;
            Graphics2D f = (Graphics2D) g.create();
            f.translate(x, floor);
            f.scale(scale, scale);
            Figures.draw(f, p, System.currentTimeMillis());
            f.dispose();
            g.setFont(NAME);
            center(g, p.getName(), x, floor + 28, PARCH);
        }
        g.setFont(STAT);
        center(g, result, w / 2, (int) (h * 0.77), GOLD);

        if (cleared)
        {
            paintFireworks(g, w, h, t, dt);
            paintConfetti(g, w, h, t, dt);
            if (t < 0.9)
            {
                g.setColor(new Color(1f, 1f, 1f, (float) (0.85 * (1 - t / 0.9))));     // 시작할 때 번쩍인다
                g.fillRect(0, 0, w, h);
            }
        }
        g.dispose();
    }

    /* 제목 뒤에서 천천히 도는 빛줄기와 후광 */
    private void paintRays(Graphics2D g, int cx, int cy, int w, int h, double t)
    {
        double len = Math.hypot(w, h);
        float fade = (float) Math.min(1, t / 0.8);
        Graphics2D r = (Graphics2D) g.create();
        r.translate(cx, cy);
        r.rotate(t * 0.14);
        r.setPaint(new RadialGradientPaint(0f, 0f, (float) len, new float[] { 0f, 1f },
                new Color[] { new Color(255, 214, 110, (int) (58 * fade)), new Color(255, 214, 110, 0) }));
        int rays = 16;
        double half = Math.PI / rays * 0.42;
        for (int i = 0; i < rays; i++)
        {
            double a = Math.PI * 2 * i / rays;
            Path2D p = new Path2D.Double();
            p.moveTo(0, 0);
            p.lineTo(len * Math.cos(a - half), len * Math.sin(a - half));
            p.lineTo(len * Math.cos(a + half), len * Math.sin(a + half));
            p.closePath();
            r.fill(p);
        }
        r.dispose();
        double pulse = 0.75 + 0.25 * Math.sin(t * 2.4);
        g.setPaint(new RadialGradientPaint(cx, cy, (float) (w * 0.3), new float[] { 0f, 1f },
                new Color[] { new Color(255, 226, 140, (int) (90 * pulse * fade)), new Color(255, 226, 140, 0) }));
        g.fillRect(0, 0, w, (int) (h * 0.5));
    }

    /* "클 리 어": 크게 튀어나오듯 나타나고, 금빛으로 빛난다 */
    private void paintVictoryTitle(Graphics2D g, int w, int h, double t)
    {
        int size = Math.max(96, (int) (h * 0.2));
        Font font = Fonts.title(size);
        GlyphVector gv = font.createGlyphVector(g.getFontRenderContext(), "클 리 어");
        Rectangle2D box = gv.getVisualBounds();
        double p = Math.min(1, t / 0.75);
        double back = 1 + 2.70158 * Math.pow(p - 1, 3) + 1.70158 * Math.pow(p - 1, 2);     // 살짝 넘쳤다가 자리 잡는다
        double s = Math.max(0.05, back);
        float alpha = (float) Math.min(1, t / 0.25);
        int baseline = (int) (h * 0.265);

        Graphics2D a = (Graphics2D) g.create();
        a.setComposite(AlphaComposite.SrcOver.derive(alpha));
        AffineTransform at = new AffineTransform();
        at.translate(w / 2.0, baseline);
        at.scale(s, s);
        at.translate(-box.getCenterX(), 0);
        Shape shape = at.createTransformedShape(gv.getOutline());
        double glow = 0.6 + 0.4 * Math.sin(t * 3.2);
        for (int k = 4; k >= 1; k--)
        {
            a.setStroke(new BasicStroke(k * 7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            a.setColor(new Color(255, 200, 80, (int) (26 * glow)));
            a.draw(shape);
        }
        a.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        a.setColor(new Color(0x4A2C0A));
        a.draw(shape);
        a.setPaint(new GradientPaint(0, baseline - size * 0.8f, new Color(0xFFF3B0), 0, baseline, new Color(0xD8901E)));
        a.fill(shape);
        a.dispose();

        if (t > 0.5)
        {
            float f = (float) Math.min(1, (t - 0.5) / 0.6);
            Graphics2D b = (Graphics2D) g.create();
            b.setComposite(AlphaComposite.SrcOver.derive(f));
            // 위쪽 영문 한 줄, 제목 아래 장식선, 그 아래 한 줄
            b.setFont(Fonts.ui(Font.BOLD, 22));
            center(b, "-  V I C T O R Y  -", w / 2, baseline - (int) (size * 0.95), new Color(0xFFE9A0));
            int ly = baseline + (int) (size * 0.2);
            int half = (int) (w * 0.22);
            b.setPaint(new GradientPaint(w / 2f - half, ly, new Color(255, 214, 110, 0), w / 2f, ly, new Color(255, 226, 140, 255)));
            b.fillRect(w / 2 - half, ly, half, 3);
            b.setPaint(new GradientPaint(w / 2f, ly, new Color(255, 226, 140, 255), w / 2f + half, ly, new Color(255, 214, 110, 0)));
            b.fillRect(w / 2, ly, half, 3);
            Path2D diamond = new Path2D.Double();
            diamond.moveTo(w / 2.0, ly - 9);
            diamond.lineTo(w / 2.0 + 9, ly + 1.5);
            diamond.lineTo(w / 2.0, ly + 12);
            diamond.lineTo(w / 2.0 - 9, ly + 1.5);
            diamond.closePath();
            b.setColor(new Color(0xFFE9A0));
            b.fill(diamond);
            b.setFont(Fonts.ui(Font.BOLD, 26));
            center(b, "피의 왕좌를 무너뜨렸습니다", w / 2, ly + 46, PARCH);
            b.dispose();
        }
    }

    /* 여기저기서 터지는 불꽃 */
    private void paintFireworks(Graphics2D g, int w, int h, double t, double dt)
    {
        while (t >= nextBurst)
        {
            double cx = w * (0.12 + 0.76 * fx.nextDouble());
            double cy = h * (0.08 + 0.38 * fx.nextDouble());
            int color = fx.nextInt(PALETTE.length);
            for (int i = 0; i < 46; i++)
            {
                double ang = fx.nextDouble() * Math.PI * 2;
                double speed = 110 + fx.nextDouble() * 230;
                double life = 0.9 + fx.nextDouble() * 0.8;
                int c = fx.nextInt(4) == 0 ? fx.nextInt(PALETTE.length) : color;
                sparks.add(new double[] { cx, cy, Math.cos(ang) * speed, Math.sin(ang) * speed, life, life, c, 2 + fx.nextDouble() * 2.5 });
            }
            nextBurst = t + 0.3 + fx.nextDouble() * 0.45;
        }
        for (int i = sparks.size() - 1; i >= 0; i--)
        {
            double[] s = sparks.get(i);
            s[4] -= dt;
            if (s[4] <= 0)
            {
                sparks.remove(i);
                continue;
            }
            s[0] += s[2] * dt;
            s[1] += s[3] * dt;
            s[3] += 230 * dt;                       // 아래로 떨어진다
            s[2] *= Math.max(0, 1 - 0.9 * dt);
            double life = s[4] / s[5];
            Color c = PALETTE[(int) s[6]];
            g.setStroke(new BasicStroke((float) (s[7] * 0.6), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (130 * life)));
            g.drawLine((int) s[0], (int) s[1], (int) (s[0] - s[2] * 0.045), (int) (s[1] - s[3] * 0.045));
            double r = s[7] * (0.5 + life);
            g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (255 * Math.min(1, life * 1.4))));
            g.fillOval((int) (s[0] - r), (int) (s[1] - r), (int) (r * 2), (int) (r * 2));
        }
    }

    /* 천천히 떨어지는 색종이 */
    private void paintConfetti(Graphics2D g, int w, int h, double t, double dt)
    {
        if (confetti.isEmpty())
        {
            for (int i = 0; i < 90; i++)
            {
                confetti.add(new double[] { fx.nextDouble() * w, -fx.nextDouble() * h * 0.8, 70 + fx.nextDouble() * 90,
                        fx.nextDouble() * 6.28, 6 + fx.nextDouble() * 6, fx.nextInt(PALETTE.length) });
            }
        }
        for (double[] c : confetti)
        {
            c[1] += c[2] * dt;
            if (c[1] > h + 10)
            {
                c[0] = fx.nextDouble() * w;
                c[1] = -10;
            }
            double x = c[0] + Math.sin(c[3] + t * 2.2) * 28;
            Graphics2D r = (Graphics2D) g.create();
            r.translate(x, c[1]);
            r.rotate(c[3] + t * 1.5);
            r.scale(1, Math.cos(c[3] * 3 + t * 5));         // 팔랑거리며 뒤집힌다
            Color col = PALETTE[(int) c[5]];
            r.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 215));
            r.fill(new Rectangle2D.Double(-c[4] / 2, -c[4] / 4, c[4], c[4] / 2));
            r.dispose();
        }
    }

    private static void center(Graphics2D g, String text, int cx, int baseline, Color color)
    {
        FontMetrics fm = g.getFontMetrics();
        int x = cx - fm.stringWidth(text) / 2;
        g.setColor(new Color(0, 0, 0, 200));
        g.drawString(text, x + 2, baseline + 2);
        g.setColor(color);
        g.drawString(text, x, baseline);
    }
}
