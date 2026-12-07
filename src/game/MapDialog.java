package game;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Transparency;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.ToolTipManager;

/* 15층까지의 지도 전체를 보여 주는 창. 아래(1층)에서 위(보스)로 올라간다.
   고르는 창(selectable)이면 갈 수 있는 스테이지를 클릭해서 고르고, 아니면 보기만 한다. */
class MapDialog extends JDialog
{
    private enum Look
    {
        VISITED, CURRENT, CHOICE, FUTURE
    }

    private static final Color GOLD = new Color(0xE3B74D);
    private static final Color PARCH = new Color(0xD8C9A3);
    private static final Color PANEL = new Color(0x14100D);
    private static final Font TITLE = new Font("Batang", Font.BOLD, 22);
    private static final Font UI = new Font("Malgun Gothic", Font.PLAIN, 12);
    private static final Font UI_BOLD = new Font("Malgun Gothic", Font.BOLD, 13);
    private static final int LEFT = 80;
    private static final int RIGHT = 40;
    private static final int ROW_GAP = 100;     // 층 사이의 간격. 지도가 이 높이보다 길면 위아래로 스크롤한다.
    private static final int TOP = 104;
    private static final int BOTTOM = 84;
    private static final int HIT = 28;

    private final Run run;
    private final boolean selectable;
    private final Map<StageMap.Node, Integer> rowOf = new HashMap<>();
    private final Map<StageMap.Node, Integer> pathIndex = new HashMap<>();
    private final MapPanel panel = new MapPanel();
    private final Timer pulse = new Timer(60, e -> panel.repaint());
    private StageMap.Node picked = null;
    private StageMap.Node hover = null;

    private MapDialog(Frame owner, Run run, boolean selectable)
    {
        super(owner, selectable ? "다음 스테이지 선택" : "지도", true);
        this.run = run;
        this.selectable = selectable;
        List<List<StageMap.Node>> rows = run.getMap().getLevels();
        for (int r = 0; r < rows.size(); r++)
        {
            for (StageMap.Node n : rows.get(r))
            {
                rowOf.put(n, r);
            }
        }
        List<StageMap.Node> path = run.getPath();
        for (int i = 0; i < path.size(); i++)
        {
            pathIndex.put(path.get(i), i);
        }

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getContentPane().setBackground(PANEL);
        panel.setPreferredSize(new Dimension(700, TOP + BOTTOM + (rows.size() - 1) * ROW_GAP));
        JScrollPane scroll = new JScrollPane(panel, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(40);
        add(scroll, BorderLayout.CENTER);
        // 열릴 때 지금 고를 수 있는 층(없으면 현재 층, 시작 전에는 1층)이 가운데에 오게 한다
        addWindowListener(new WindowAdapter()
        {
            @Override
            public void windowOpened(WindowEvent e)
            {
                SwingUtilities.invokeLater(() ->
                {
                    StageMap.Node focus = !run.choices().isEmpty() ? run.choices().get(0) : run.getCurrent();
                    int y = focus == null ? panel.getHeight() : panel.y(focus);
                    int view = scroll.getViewport().getHeight();
                    int top = Math.max(0, Math.min(panel.getHeight() - view, y - view / 2));
                    scroll.getViewport().setViewPosition(new Point(0, top));
                });
            }
        });
        if (!selectable)
        {
            JButton close = new JButton("닫기");
            close.addActionListener(e -> dispose());
            JPanel south = new JPanel();
            south.setBackground(PANEL);
            south.add(close);
            add(south, BorderLayout.SOUTH);
        }
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(1000, screen.width - 60), Math.min(screen.height - 70, 980));
        setMinimumSize(new Dimension(640, 600));
        setLocationRelativeTo(owner);
    }

    /* 지도를 띄우고 닫힐 때까지 기다린다. 고르는 창에서 스테이지를 골랐으면 그것을, 아니면 null을 돌려준다. */
    static StageMap.Node show(Frame owner, Run run, boolean selectable)
    {
        MapDialog d = new MapDialog(owner, run, selectable);
        d.pulse.start();
        d.setVisible(true);
        d.pulse.stop();
        return d.picked;
    }

    private class MapPanel extends JPanel implements Scrollable
    {
        private BufferedImage land = null;         // 구간별 배경 (한 번만 그려 둔다)
        // 보스 층 옆에 세워 두는 그림
        private final Map<Integer, List<Monster>> bosses = Map.of(
                5, List.of(new CorpseRam()),
                10, List.of(new ZealotEnforcer(), new Inquisitor()),
                15, List.of(new FinalBoss()));

        MapPanel()
        {
            setBackground(PANEL);
            ToolTipManager.sharedInstance().registerComponent(this);
            addMouseMotionListener(new MouseAdapter()
            {
                @Override
                public void mouseMoved(MouseEvent e)
                {
                    hover = nodeAt(e.getX(), e.getY());
                    boolean clickable = selectable && hover != null && run.choices().contains(hover);
                    setCursor(clickable ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
                }
            });
            addMouseListener(new MouseAdapter()
            {
                @Override
                public void mouseClicked(MouseEvent e)
                {
                    StageMap.Node n = nodeAt(e.getX(), e.getY());
                    if (selectable && n != null && run.choices().contains(n))
                    {
                        picked = n;
                        dispose();
                    }
                }
            });
        }

        @Override
        public Dimension getPreferredScrollableViewportSize()
        {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction)
        {
            return 40;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction)
        {
            return Math.max(40, visible.height - 80);
        }

        @Override
        public boolean getScrollableTracksViewportWidth()
        {
            return true;
        }

        /* 창이 지도보다 높으면 늘려서 채우고, 낮으면 지도 높이를 지키고 스크롤한다 */
        @Override
        public boolean getScrollableTracksViewportHeight()
        {
            return getParent() instanceof JViewport && getParent().getHeight() > getPreferredSize().height;
        }

        @Override
        public String getToolTipText(MouseEvent e)
        {
            StageMap.Node n = nodeAt(e.getX(), e.getY());
            if (n == null)
            {
                return null;
            }
            String kind = n.getKind() == StageMap.Kind.BOSS ? "보스 전투" : n.getKind() == StageMap.Kind.ELITE ? "정예 전투"
                    : n.getKind() == StageMap.Kind.EVENT ? "이벤트 (상점 또는 여관, 전투 없음)" : "일반 전투";
            String where = n.getLabel() + "층";
            return where + " · " + kind;
        }

        /* 노드가 놓이는 위치. 한 줄에 n개면 가로로 고르게 나눈다. */
        private int x(StageMap.Node n)
        {
            return LEFT + (int) ((n.getColumn() + 0.5) * (getWidth() - LEFT - RIGHT) / StageMap.COLUMNS);
        }

        int y(StageMap.Node n)
        {
            int rows = run.getMap().getLevels().size();
            return getHeight() - BOTTOM - rowOf.get(n) * (getHeight() - TOP - BOTTOM) / (rows - 1);
        }

        private StageMap.Node nodeAt(int px, int py)
        {
            StageMap.Node best = null;
            double bestDist = HIT;
            for (StageMap.Node n : rowOf.keySet())
            {
                double d = Math.hypot(px - x(n), py - y(n));
                if (d <= bestDist)
                {
                    best = n;
                    bestDist = d;
                }
            }
            return best;
        }

        private Look look(StageMap.Node n)
        {
            if (run.choices().contains(n))
            {
                return Look.CHOICE;
            }
            if (n == run.getCurrent())
            {
                return Look.CURRENT;
            }
            return pathIndex.containsKey(n) ? Look.VISITED : Look.FUTURE;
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
            List<List<StageMap.Node>> rows = run.getMap().getLevels();
            land = ScenePanel.cached(land, g, w, h, Transparency.OPAQUE, ig -> paintLand(ig, rows, w, h));
            g.drawImage(land, 0, 0, w, h, null);

            g.setFont(TITLE);
            center(g, selectable ? "다음 스테이지를 고르세요" : "지도", w / 2, 36, GOLD);
            g.setFont(UI);
            center(g, "아래에서 위로 올라갑니다. 어느 길로 갈지 정하세요.", w / 2, 54, PARCH);

            paintBosses(g, rows);
            paintRowLabels(g, rows);
            paintEdges(g, rows);
            long now = System.currentTimeMillis();
            for (List<StageMap.Node> row : rows)
            {
                for (StageMap.Node n : row)
                {
                    drawNode(g, n.getKind(), x(n), y(n), look(n), n == hover, now);
                }
            }
            paintLegend(g, w, h);
            g.dispose();
        }

        /* 아래에서부터 성벽, 심문소, 왕성, 옥좌. 길과 노드가 잘 보이도록 어둡게 덮는다 */
        private void paintLand(Graphics2D g, List<List<StageMap.Node>> rows, int w, int h)
        {
            g.setPaint(new GradientPaint(0, 0, new Color(0x1E1611), 0, h, new Color(0x0B0807)));
            g.fillRect(0, 0, w, h);
            int[][] zones = { { 1, 5 }, { 6, 10 }, { 11, 14 }, { 15, 15 } };
            String[] names = { "무너진 성벽", "이단 심문소", "피의 왕성", "옥좌" };
            for (int i = 0; i < zones.length; i++)
            {
                int top = zones[i][1] >= rows.size() ? 0 : y(rows.get(zones[i][1] - 1).get(0)) - ROW_GAP / 2;
                int bottom = zones[i][0] == 1 ? h : y(rows.get(zones[i][0] - 1).get(0)) + ROW_GAP / 2;
                BufferedImage image = Backdrops.get(Backdrops.nameFor(zones[i][0]));
                if (image != null)
                {
                    Backdrops.cover(g, image, 0, top, w, bottom - top, 0.4, (top + bottom) / 2);
                }
                g.setColor(new Color(8, 5, 4, 165));
                g.fillRect(0, top, w, bottom - top);
                // 구간 경계는 위아래로 어둡게 번지게 해서 이어 붙인 티를 줄인다
                g.setPaint(new GradientPaint(0, top, new Color(8, 5, 4, 255), 0, top + 46, new Color(8, 5, 4, 0)));
                g.fillRect(0, top, w, 46);
                g.setPaint(new GradientPaint(0, bottom - 46, new Color(8, 5, 4, 0), 0, bottom, new Color(8, 5, 4, 255)));
                g.fillRect(0, bottom - 46, w, 46);
                if (zones[i][1] < rows.size())
                {
                    g.setFont(TITLE);
                    g.setColor(new Color(216, 201, 163, 150));
                    g.drawString(names[i], w - g.getFontMetrics().stringWidth(names[i]) - 18, top + 34);
                }
            }
        }

        private void paintBosses(Graphics2D g, List<List<StageMap.Node>> rows)
        {
            long now = System.currentTimeMillis();
            for (Map.Entry<Integer, List<Monster>> e : bosses.entrySet())
            {
                StageMap.Node n = rows.get(e.getKey() - 1).get(0);
                int bx = x(n) + 150;
                for (Monster m : e.getValue())
                {
                    Graphics2D f = (Graphics2D) g.create();
                    f.translate(bx, y(n) + 36);
                    f.scale(-0.36, 0.36);
                    Figures.draw(f, m, now);
                    f.dispose();
                    bx += 70;
                }
            }
        }

        private void paintRowLabels(Graphics2D g, List<List<StageMap.Node>> rows)
        {
            g.setFont(UI_BOLD);
            for (List<StageMap.Node> row : rows)
            {
                StageMap.Node n = row.get(0);
                String label = n.getLabel() + (n.getKind() == StageMap.Kind.BOSS ? " 보스" : "");
                center(g, label, LEFT / 2 - 4, y(n) + 5, n.getKind() == StageMap.Kind.BOSS ? GOLD : new Color(0x9C8E6E));
            }
        }

        private void paintEdges(Graphics2D g, List<List<StageMap.Node>> rows)
        {
            for (List<StageMap.Node> row : rows)
            {
                for (StageMap.Node a : row)
                {
                    for (StageMap.Node b : a.getNext())
                    {
                        boolean taken = pathIndex.containsKey(a) && pathIndex.containsKey(b)
                                && pathIndex.get(b) == pathIndex.get(a) + 1;
                        boolean live = a == run.getCurrent() && run.choices().contains(b);
                        g.setColor(taken ? GOLD : live ? new Color(0x7BE08A) : new Color(0x4A3D30));
                        g.setStroke(new BasicStroke(taken ? 4f : live ? 3f : 2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g.draw(new Line2D.Float(x(a), y(a), x(b), y(b)));
                    }
                }
            }
            // 아직 시작 전이면 1층 전체가 시작점이다
            if (run.getCurrent() == null)
            {
                g.setColor(new Color(0x7BE08A));
                g.setStroke(new BasicStroke(3f));
                int base = getHeight() - BOTTOM + 30;
                for (StageMap.Node n : run.getMap().getFirstChoices())
                {
                    g.draw(new Line2D.Float(getWidth() / 2f, base, x(n), y(n)));
                }
                g.setFont(UI_BOLD);
                center(g, "시작", getWidth() / 2, base + 14, new Color(0x7BE08A));
            }
        }

        private void paintLegend(Graphics2D g, int w, int h)
        {
            StageMap.Kind[] kinds = { StageMap.Kind.NORMAL, StageMap.Kind.ELITE, StageMap.Kind.BOSS, StageMap.Kind.EVENT };
            String[] names = { "일반", "정예", "보스", "이벤트" };
            int ly = h - 16;
            for (int i = 0; i < kinds.length; i++)
            {
                int lx = w / 2 - 170 + i * 110;
                drawNode(g, kinds[i], lx, ly, Look.FUTURE, false, 0, 0.55);
                g.setFont(UI);
                g.setColor(PARCH);
                g.drawString(names[i], lx + 26, ly + 4);
            }
        }
    }

    /* 노드 하나. 모양은 종류로, 밝기와 테두리는 상태로 구분한다. */
    private static void drawNode(Graphics2D g, StageMap.Kind kind, int cx, int cy, Look look, boolean hover, long now)
    {
        drawNode(g, kind, cx, cy, look, hover, now, 1.0);
    }

    private static void drawNode(Graphics2D g, StageMap.Kind kind, int cx, int cy, Look look, boolean hover, long now,
                                 double size)
    {
        double r = (kind == StageMap.Kind.BOSS ? 26 : 18) * size;
        Color base;
        switch (kind)
        {
            case ELITE: base = new Color(0xC0392B); break;
            case BOSS:  base = new Color(0xD98E1F); break;
            case EVENT:  base = new Color(0x4FA860); break;
            default:    base = new Color(0x9C8E6E); break;
        }
        float alpha = look == Look.FUTURE ? 0.62f : 1f;
        Color fill = look == Look.VISITED ? base.darker().darker() : base;
        Color line = look == Look.CURRENT || look == Look.VISITED ? GOLD : new Color(0xF1E6C8);

        if (look == Look.CHOICE)
        {
            double pulse = 0.5 + 0.5 * Math.sin(now / 200.0);
            double ring = r + 7 + 3 * pulse + (hover ? 3 : 0);
            g.setColor(new Color(123, 224, 138, hover ? 255 : 190));
            g.setStroke(new BasicStroke(hover ? 4f : 3f));
            g.draw(new Ellipse2D.Double(cx - ring, cy - ring, ring * 2, ring * 2));
        }
        else if (look == Look.CURRENT)
        {
            g.setColor(new Color(0xE3B74D));
            g.setStroke(new BasicStroke(3f));
            g.draw(new Ellipse2D.Double(cx - r - 7, cy - r - 7, (r + 7) * 2, (r + 7) * 2));
        }

        java.awt.Shape shape;
        switch (kind)
        {
            case ELITE:
                shape = new Polygon(new int[] { cx, (int) (cx + r * 1.2), cx, (int) (cx - r * 1.2) },
                        new int[] { (int) (cy - r * 1.35), cy, (int) (cy + r * 1.35), cy }, 4);
                break;
            case BOSS:
                shape = star(cx, cy, r * 1.25, r * 0.55);
                break;
            case EVENT:
                shape = new RoundRectangle2D.Double(cx - r, cy - r, r * 2, r * 2, 8, 8);
                break;
            default:
                shape = new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2);
                break;
        }
        java.awt.Composite old = g.getComposite();
        g.setComposite(java.awt.AlphaComposite.SrcOver.derive(alpha));
        g.setColor(fill);
        g.fill(shape);
        g.setColor(line);
        g.setStroke(new BasicStroke(look == Look.FUTURE ? 1.5f : 2.5f));
        g.draw(shape);
        // 안쪽 표시
        g.setColor(new Color(0, 0, 0, 120));
        if (kind == StageMap.Kind.EVENT)
        {
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(3f));
            g.draw(new Line2D.Double(cx - r * 0.5, cy, cx + r * 0.5, cy));
            g.draw(new Line2D.Double(cx, cy - r * 0.5, cx, cy + r * 0.5));
        }
        else if (kind == StageMap.Kind.NORMAL)
        {
            g.fill(new Ellipse2D.Double(cx - r * 0.35, cy - r * 0.35, r * 0.7, r * 0.7));
        }
        else if (kind == StageMap.Kind.ELITE)
        {
            g.fill(new Polygon(new int[] { cx, (int) (cx + r * 0.45), cx, (int) (cx - r * 0.45) },
                    new int[] { (int) (cy - r * 0.6), cy, (int) (cy + r * 0.6), cy }, 4));
        }
        if (look == Look.VISITED)
        {
            Path2D check = new Path2D.Double();
            check.moveTo(cx - r * 0.45, cy);
            check.lineTo(cx - r * 0.1, cy + r * 0.4);
            check.lineTo(cx + r * 0.5, cy - r * 0.35);
            g.setColor(new Color(0, 0, 0, 200));
            g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(check);
            g.setColor(new Color(0xFFE08A));
            g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(check);
        }
        g.setComposite(old);
    }

    private static Polygon star(int cx, int cy, double outer, double inner)
    {
        Polygon p = new Polygon();
        for (int i = 0; i < 10; i++)
        {
            double radius = i % 2 == 0 ? outer : inner;
            double angle = -Math.PI / 2 + i * Math.PI / 5;
            p.addPoint((int) Math.round(cx + radius * Math.cos(angle)), (int) Math.round(cy + radius * Math.sin(angle)));
        }
        return p;
    }

    private static void center(Graphics2D g, String text, int cx, int baseline, Color color)
    {
        FontMetrics fm = g.getFontMetrics();
        int tx = cx - fm.stringWidth(text) / 2;
        g.setColor(new Color(0, 0, 0, 200));
        g.drawString(text, tx + 1, baseline + 1);
        g.setColor(color);
        g.drawString(text, tx, baseline);
    }
}
