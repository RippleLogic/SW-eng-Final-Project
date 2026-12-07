package game;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.image.BufferedImage;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;

/* 게임 시작 화면: 제목, 파티 그림, 시작·방법·종료 버튼 */
class TitlePanel extends JPanel
{
    private static final Color GOLD = new Color(0xE3B74D);
    private static final Color GOLD_DIM = new Color(0x8F7436);
    private static final Color PARCH = new Color(0xD8C9A3);
    private static final Font TITLE = new Font("Batang", Font.BOLD, 60);
    private static final Font SUB = new Font("Batang", Font.PLAIN, 20);
    private static final Font BUTTON = new Font("Batang", Font.BOLD, 20);

    // 그림에만 쓰는 파티. 게임의 파티는 새 게임을 시작할 때 따로 만든다.
    private final List<PartyMember> models =
            List.of(new Paladin("성기사"), new Priest("수호자"), new LightKnight("발키리"));

    private BufferedImage backdrop = null;     // 움직이지 않는 배경, 제목, 바닥선

    TitlePanel(Runnable onStart, Runnable onHelp, Runnable onQuit)
    {
        super(new BorderLayout());
        setBackground(Color.BLACK);

        JPanel menu = new JPanel(new GridLayout(0, 1, 0, 12));
        menu.setOpaque(false);
        menu.add(button("게임 시작", onStart));
        menu.add(button("게임 방법", onHelp));
        menu.add(button("종    료", onQuit));

        JPanel bottom = new JPanel();
        bottom.setOpaque(false);
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 0, 40, 0));
        bottom.add(menu);
        add(bottom, BorderLayout.SOUTH);
    }

    private JButton button(String text, Runnable action)
    {
        JButton b = new JButton(text);
        b.setFont(BUTTON);
        b.setFocusPainted(false);
        b.setForeground(GOLD);
        b.setBackground(new Color(0x2A211B));
        b.setBorder(BorderFactory.createLineBorder(GOLD_DIM, 2));
        b.setPreferredSize(new Dimension(260, 48));
        b.addActionListener(e -> action.run());
        return b;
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
        int ground = (int) (h * 0.66);
        backdrop = ScenePanel.cached(backdrop, g, w, h, Transparency.OPAQUE, ig -> paintBackdrop(ig, w, h, ground));
        g.drawImage(backdrop, 0, 0, w, h, null);

        // 파티
        double scale = Math.max(0.6, h / 780.0);
        long now = System.currentTimeMillis();
        for (int i = 0; i < models.size(); i++)
        {
            Graphics2D f = (Graphics2D) g.create();
            f.translate(w / 2 + (i - 1) * 170, ground);
            f.scale(scale, scale);
            Figures.draw(f, models.get(i), now);
            f.dispose();
        }
        g.dispose();
    }

    private static void paintBackdrop(Graphics2D g, int w, int h, int ground)
    {
        BufferedImage scenery = Backdrops.get("stage_throne");
        if (scenery != null)
        {
            Backdrops.cover(g, scenery, 0, 0, w, h, 0.72, ground);
            // 위의 제목과 아래의 버튼이 잘 보이도록 위아래를 어둡게 덮는다
            g.setPaint(new GradientPaint(0, 0, new Color(0, 0, 0, 225), 0, h * 0.42f, new Color(0, 0, 0, 40)));
            g.fillRect(0, 0, w, (int) (h * 0.42));
            g.setPaint(new GradientPaint(0, ground - 30, new Color(0, 0, 0, 0), 0, h, new Color(0, 0, 0, 220)));
            g.fillRect(0, ground - 30, w, h - ground + 30);
        }
        else
        {
            g.setPaint(new GradientPaint(0, 0, new Color(0x0B0807), 0, h, new Color(0x2B1B14)));
            g.fillRect(0, 0, w, h);
        }
        drawCentered(g, "턴제 로그라이크 RPG", TITLE, GOLD, w / 2, (int) (h * 0.18));
        drawCentered(g, "파티를 이끌고 " + StageMap.LAST_LEVEL + "층의 최종 보스를 쓰러뜨려라", SUB, PARCH, w / 2, (int) (h * 0.18) + 44);
        if (scenery == null)
        {
            g.setColor(new Color(0x4A3A2C));
            g.drawLine(w / 2 - 280, ground, w / 2 + 280, ground);
        }
    }

    private static void drawCentered(Graphics2D g, String text, Font font, Color color, int cx, int y)
    {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int x = cx - fm.stringWidth(text) / 2;
        g.setColor(Color.BLACK);
        g.drawString(text, x + 3, y + 3);
        g.setColor(color);
        g.drawString(text, x, y);
    }
}
