package game;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Frame;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/* 이벤트 칸의 상점 창. 장비 9개를 골드로 사고, 골드로 두 번까지 진열을 새로 바꾼다. 닫으면 이벤트가 끝난다. */
class ShopDialog extends JDialog
{
    private static final Color GOLD = new Color(0xE3B74D);
    private static final Color GOLD_DIM = new Color(0x8F7436);
    private static final Color PARCH = new Color(0xD8C9A3);
    private static final Color PANEL = new Color(0x14100D);

    private final Run run;
    private final Shop shop;
    private final JLabel goldLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel ownedLabel = new JLabel("", SwingConstants.CENTER);
    private final JPanel grid = new JPanel(new GridLayout(3, 3, 10, 10));
    private final JButton reroll = button("");

    private ShopDialog(Frame owner, Run run, Shop shop)
    {
        super(owner, "상점", true);
        this.run = run;
        this.shop = shop;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        // 지금 있는 구간의 배경을 어둡게 깔아 둔다
        BufferedImage scenery = run.getCurrent() == null ? null
                : Backdrops.get(Backdrops.nameFor(run.getCurrent().getLevel()));
        JPanel content = new JPanel()
        {
            @Override
            protected void paintComponent(Graphics g0)
            {
                super.paintComponent(g0);
                Graphics2D g = (Graphics2D) g0.create();
                if (scenery != null)
                {
                    Backdrops.cover(g, scenery, 0, 0, getWidth(), getHeight(), 0.5, getHeight() / 2);
                    g.setColor(new Color(10, 7, 5, 195));
                    g.fillRect(0, 0, getWidth(), getHeight());
                }
                g.dispose();
            }
        };
        content.setBackground(PANEL);
        setContentPane(content);
        setLayout(new BorderLayout(0, 8));

        JLabel head = new JLabel("상점", SwingConstants.CENTER);
        head.setForeground(GOLD);
        head.setFont(Fonts.title(24));
        goldLabel.setForeground(PARCH);
        goldLabel.setFont(Fonts.ui(Font.BOLD, 16));
        JPanel top = new JPanel(new GridLayout(2, 1, 0, 2));
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(14, 10, 0, 10));
        top.add(head);
        top.add(goldLabel);
        add(top, BorderLayout.NORTH);

        grid.setOpaque(false);
        JPanel center = new JPanel(new BorderLayout());
        center.setOpaque(false);
        center.setBorder(BorderFactory.createEmptyBorder(4, 16, 4, 16));
        center.add(grid, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        ownedLabel.setForeground(new Color(0xCDBF9B));
        ownedLabel.setFont(Fonts.ui(Font.PLAIN, 16));
        reroll.addActionListener(e ->
        {
            shop.reroll();
            refresh();
        });
        JButton close = button("나가기");
        close.addActionListener(e -> dispose());
        JButton manage = button("장비 관리");
        manage.setToolTipText("산 장비를 파티원에게 낀다");
        manage.addActionListener(e ->
        {
            EquipmentDialog.show(owner, run);
            refresh();
        });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        buttons.setOpaque(false);
        buttons.add(reroll);
        buttons.add(manage);
        buttons.add(close);
        JPanel bottom = new JPanel(new GridLayout(2, 1, 0, 8));
        bottom.setOpaque(false);
        bottom.setBorder(BorderFactory.createEmptyBorder(4, 10, 14, 10));
        bottom.add(ownedLabel);
        bottom.add(buttons);
        add(bottom, BorderLayout.SOUTH);

        refresh();
        setSize(800, 740);
        setLocationRelativeTo(owner);
    }

    /* 상점 창을 띄운다. 창을 닫을 때까지 돌아오지 않는다. */
    static void show(Frame owner, Run run, Shop shop)
    {
        new ShopDialog(owner, run, shop).setVisible(true);
    }

    private static JButton button(String text)
    {
        JButton b = new JButton(text);
        b.setFocusable(false);
        b.setForeground(GOLD);
        b.setBackground(new Color(0x2A211B));
        b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(GOLD_DIM),
                BorderFactory.createEmptyBorder(6, 20, 6, 20)));
        b.setFont(Fonts.ui(Font.BOLD, 14));
        return b;
    }

    static Color gradeColor(Equipment.Grade grade)
    {
        switch (grade)
        {
            case A:  return new Color(0xE3A23C);
            case B:  return new Color(0xA97BE8);
            case C:  return new Color(0x5AA8E8);
            case D:  return new Color(0x7FC47A);
            default: return new Color(0xA8A29A);
        }
    }

    /* 진열 칸 하나: 등급 색의 보석, 이름, 가격 */
    private static class ItemCard extends JButton
    {
        private final Equipment item;
        private final boolean sold;

        ItemCard(Equipment item, boolean sold)
        {
            this.item = item;
            this.sold = sold;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusable(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g0)
        {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            boolean on = isEnabled();
            boolean hover = on && getModel().isRollover();
            Color grade = sold ? new Color(0x5A524A) : gradeColor(item.getGrade());

            g.setPaint(new GradientPaint(0, 0, new Color(hover ? 0x45352A : 0x2A211B), 0, h, new Color(0x120D0A)));
            g.fillRoundRect(1, 1, w - 3, h - 3, 14, 14);
            g.setColor(hover ? GOLD : grade.darker());
            g.setStroke(new BasicStroke(hover ? 3f : 1.5f));
            g.drawRoundRect(1, 1, w - 3, h - 3, 14, 14);

            // 등급 보석
            int cx = w / 2;
            int r = Math.min(20, h / 7);
            int cy = r + 12;
            Polygon gem = new Polygon(new int[] { cx, cx + r, cx + r, cx, cx - r, cx - r },
                    new int[] { cy - r - 4, cy - r / 2, cy + r / 2, cy + r + 4, cy + r / 2, cy - r / 2 }, 6);
            g.setPaint(new GradientPaint(cx - r, cy - r, grade, cx + r, cy + r, grade.darker().darker()));
            g.fill(gem);
            g.setColor(grade.brighter());
            g.draw(gem);
            g.setFont(Fonts.title(24));
            text(g, item.getGrade().name(), cx, cy + 8, Color.WHITE);

            // 이름, 부위와 계열, 올려 주는 능력치 (두 개씩 한 줄)
            Color dim = new Color(0x8A8078);
            g.setFont(Fonts.ui(Font.BOLD, 14));
            text(g, item.getName(), cx, cy + r + 22, sold ? dim : PARCH);
            g.setFont(Fonts.ui(Font.PLAIN, 12));
            text(g, item.getSlot().label() + (item.getFamily() != null ? " · " + item.getFamily().label() + " 계열" : " · 모든 직업"),
                    cx, cy + r + 38, sold ? dim : new Color(0x9FB7D6));
            String[] parts = item.describe().split(", ");
            int line = cy + r + 55;
            for (int i = 0; i < parts.length; i += 2)
            {
                text(g, i + 1 < parts.length ? parts[i] + "   " + parts[i + 1] : parts[i], cx, line, sold ? dim : new Color(0xCDBF9B));
                line += 15;
            }

            g.setFont(Fonts.ui(Font.BOLD, 14));
            if (sold)
            {
                text(g, "판매 완료", cx, h - 12, dim);
            }
            else
            {
                String price = item.getPrice() + " 골드";
                int left = cx - (g.getFontMetrics().stringWidth(price) + 18) / 2;
                g.setColor(GOLD);
                g.fillOval(left, h - 23, 12, 12);
                g.setColor(GOLD_DIM);
                g.drawOval(left, h - 23, 12, 12);
                g.setColor(on ? GOLD : new Color(0xD9604F));     // 골드가 모자라면 붉은 글씨
                g.drawString(price, left + 18, h - 12);
            }
            if (!on)
            {
                g.setColor(new Color(0, 0, 0, sold ? 90 : 70));
                g.fillRoundRect(1, 1, w - 3, h - 3, 14, 14);
            }
            g.dispose();
        }

        private static void text(Graphics2D g, String s, int cx, int baseline, Color color)
        {
            FontMetrics fm = g.getFontMetrics();
            g.setColor(Color.BLACK);
            g.drawString(s, cx - fm.stringWidth(s) / 2 + 1, baseline + 1);
            g.setColor(color);
            g.drawString(s, cx - fm.stringWidth(s) / 2, baseline);
        }
    }

    private void refresh()
    {
        goldLabel.setText("보유 골드 " + run.getGold());
        grid.removeAll();
        List<Equipment> stock = shop.getStock();
        for (int i = 0; i < stock.size(); i++)
        {
            int index = i;
            Equipment item = stock.get(i);
            boolean sold = shop.isSold(i);
            JButton b = new ItemCard(item, sold);
            b.setEnabled(!sold && run.getGold() >= item.getPrice());
            b.setToolTipText(sold ? "이미 샀습니다" : run.getGold() >= item.getPrice() ? "골드 " + item.getPrice() + "로 산다" : "골드가 모자랍니다");
            b.addActionListener(e ->
            {
                shop.buy(index);
                refresh();
            });
            grid.add(b);
        }
        reroll.setText("새로 고침 (남은 " + shop.getRerollsLeft() + "회 · " + Shop.REROLL_COST + " 골드)");
        reroll.setEnabled(shop.getRerollsLeft() > 0 && run.getGold() >= Shop.REROLL_COST);
        reroll.setToolTipText(shop.getRerollsLeft() == 0 ? "더 바꿀 수 없습니다" : run.getGold() < Shop.REROLL_COST ? "골드가 모자랍니다" : "진열을 새로 바꾼다");

        Map<Equipment.Grade, Integer> owned = new TreeMap<>();
        for (Equipment e : run.getInventory())
        {
            owned.merge(e.getGrade(), 1, Integer::sum);
        }
        StringBuilder sb = new StringBuilder("보유 장비: ");
        if (owned.isEmpty())
        {
            sb.append("없음");
        }
        for (Map.Entry<Equipment.Grade, Integer> e : owned.entrySet())
        {
            sb.append(e.getKey().label()).append(" x").append(e.getValue()).append("   ");
        }
        ownedLabel.setText(sb.toString());
        grid.revalidate();
        grid.repaint();
    }
}
