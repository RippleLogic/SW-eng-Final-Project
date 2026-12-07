package game;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridLayout;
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
        getContentPane().setBackground(PANEL);
        setLayout(new BorderLayout(0, 8));

        JLabel head = new JLabel("상점", SwingConstants.CENTER);
        head.setForeground(GOLD);
        head.setFont(new Font("Batang", Font.BOLD, 24));
        goldLabel.setForeground(PARCH);
        goldLabel.setFont(new Font("Malgun Gothic", Font.BOLD, 16));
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
        ownedLabel.setFont(new Font("Malgun Gothic", Font.PLAIN, 13));
        reroll.addActionListener(e ->
        {
            shop.reroll();
            refresh();
        });
        JButton close = button("나가기");
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        buttons.setOpaque(false);
        buttons.add(reroll);
        buttons.add(close);
        JPanel bottom = new JPanel(new GridLayout(2, 1, 0, 8));
        bottom.setOpaque(false);
        bottom.setBorder(BorderFactory.createEmptyBorder(4, 10, 14, 10));
        bottom.add(ownedLabel);
        bottom.add(buttons);
        add(bottom, BorderLayout.SOUTH);

        refresh();
        setSize(760, 560);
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
        b.setFont(new Font("Malgun Gothic", Font.BOLD, 14));
        return b;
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
            JButton b = button("<html><center>" + item.getName() + "<br>" + (sold ? "판매 완료" : item.getPrice() + " 골드") + "</center></html>");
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
