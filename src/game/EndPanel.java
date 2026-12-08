package game;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.image.BufferedImage;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;

/* 게임이 끝난 뒤의 화면: 결과(클리어 / 전멸), 함께한 아군, 도달한 층과 얻은 것, 다시 하기 / 타이틀로 */
final class EndPanel extends JPanel
{
    private static final Color GOLD = new Color(0xE3B74D);
    private static final Color RED = new Color(0xD64532);
    private static final Color PARCH = new Color(0xD8C9A3);
    private static final Font BIG = Fonts.title(72);
    private static final Font SUB = Fonts.ui(Font.PLAIN, 20);
    private static final Font NAME = Fonts.ui(Font.BOLD, 17);
    private static final Font STAT = Fonts.ui(Font.BOLD, 22);

    private boolean cleared = false;
    private List<PartyMember> party = List.of();
    private String result = "";
    private BufferedImage backdrop = null;

    EndPanel(Runnable again, Runnable toTitle)
    {
        super(null);
        setBackground(new Color(0x0E0A08));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 0));
        buttons.setOpaque(false);
        buttons.add(button("다시 도전", again));
        buttons.add(button("타이틀로", toTitle));
        add(buttons);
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
        repaint();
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
        g.drawImage(backdrop, 0, 0, w, h, null);

        g.setFont(BIG);
        center(g, cleared ? "클 리 어" : "전  멸", w / 2, (int) (h * 0.17), cleared ? GOLD : RED);
        g.setFont(SUB);
        center(g, cleared ? "피의 왕좌를 무너뜨렸습니다" : "파티가 모두 쓰러졌습니다", w / 2, (int) (h * 0.24), PARCH);

        int floor = (int) (h * 0.66);
        double scale = h / 760.0;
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
        g.dispose();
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
