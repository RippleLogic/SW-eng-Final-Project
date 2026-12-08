package game;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;

/* 장비 창. 파티원마다 무기, 방어구, 장신구 칸이 있고, 가방의 장비를 골라서 칸을 누르면 낀다.
   칸을 누르면(가방에서 고른 장비가 없을 때) 낀 장비를 벗는다. 전투 중에는 열지 않는다. */
class EquipmentDialog extends JDialog
{
    private static final Color GOLD = new Color(0xE3B74D);
    private static final Color GOLD_DIM = new Color(0x8F7436);
    private static final Color PARCH = new Color(0xD8C9A3);
    private static final Color PANEL = new Color(0x14100D);

    private final Run run;
    private final JPanel members = new JPanel(new GridLayout(1, 3, 12, 0));
    private final JPanel bag = new JPanel(new GridLayout(0, 2, 8, 8));
    private final JLabel hint = new JLabel("", SwingConstants.CENTER);
    private Equipment selected = null;      // 가방에서 고른 장비

    private EquipmentDialog(Frame owner, Run run)
    {
        super(owner, "장비", true);
        this.run = run;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout(0, 10));
        root.setBackground(PANEL);
        root.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        setContentPane(root);

        JLabel head = new JLabel("장비", SwingConstants.CENTER);
        head.setForeground(GOLD);
        head.setFont(Fonts.title(24));
        hint.setForeground(PARCH);
        hint.setFont(Fonts.ui(Font.PLAIN, 14));
        JPanel top = new JPanel(new GridLayout(2, 1, 0, 2));
        top.setOpaque(false);
        top.add(head);
        top.add(hint);
        root.add(top, BorderLayout.NORTH);

        members.setOpaque(false);
        bag.setOpaque(false);
        JPanel bagPanel = new JPanel(new BorderLayout());
        bagPanel.setOpaque(false);
        JPanel bagHolder = new JPanel(new BorderLayout());
        bagHolder.setOpaque(false);
        bagHolder.add(bag, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(bagHolder);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createLineBorder(new Color(0x3A2E24)));
        scroll.setPreferredSize(new Dimension(780, 190));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        JLabel bagTitle = new JLabel("가방", SwingConstants.LEFT);
        bagTitle.setForeground(GOLD);
        bagTitle.setFont(Fonts.ui(Font.BOLD, 16));
        bagPanel.add(bagTitle, BorderLayout.NORTH);
        bagPanel.add(scroll, BorderLayout.CENTER);
        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.setOpaque(false);
        center.add(members, BorderLayout.CENTER);
        center.add(bagPanel, BorderLayout.SOUTH);
        root.add(center, BorderLayout.CENTER);

        JButton close = button("닫기");
        close.addActionListener(e -> dispose());
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.CENTER));
        bottom.setOpaque(false);
        bottom.add(close);
        root.add(bottom, BorderLayout.SOUTH);

        refresh();
        setSize(820, 700);
        setLocationRelativeTo(owner);
    }

    /* 장비 창을 띄운다. 닫을 때까지 돌아오지 않는다. */
    static void show(Frame owner, Run run)
    {
        new EquipmentDialog(owner, run).setVisible(true);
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

    private static String html(Equipment e)
    {
        return "<html><b>" + e.getGrade().name() + "</b>  " + e.getName() + "<br><span style='font-size:90%'>"
                + e.getSlot().label() + (e.getFamily() != null ? " · " + e.getFamily().label() + " 계열" : "") + " · " + e.describe()
                + "</span></html>";
    }

    private void refresh()
    {
        hint.setText(selected == null ? "가방에서 장비를 고른 뒤, 낄 직업의 칸을 누르세요. 칸을 바로 누르면 벗습니다."
                : "[" + selected.getName() + "]을(를) 낄 직업의 칸을 누르세요. 다시 누르면 고르기를 취소합니다.");
        members.removeAll();
        for (PartyMember m : run.getParty())
        {
            members.add(memberPanel(m));
        }
        bag.removeAll();
        List<Equipment> items = new ArrayList<>(run.getInventory());
        if (items.isEmpty())
        {
            JLabel empty = new JLabel("가방이 비어 있습니다");
            empty.setForeground(new Color(0xA89E86));
            empty.setFont(Fonts.ui(Font.PLAIN, 14));
            bag.add(empty);
        }
        for (Equipment e : items)
        {
            JButton b = new JButton(html(e));
            b.setIcon(GearIcons.of(e, 40));
            b.setIconTextGap(10);
            b.setFocusable(false);
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setForeground(ShopDialog.gradeColor(e.getGrade()));
            b.setBackground(e == selected ? new Color(0x4A3A22) : new Color(0x2A211B));
            b.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(e == selected ? GOLD : GOLD_DIM, e == selected ? 2 : 1),
                    BorderFactory.createEmptyBorder(6, 10, 6, 10)));
            b.setFont(Fonts.ui(Font.PLAIN, 14));
            b.addActionListener(ev ->
            {
                selected = selected == e ? null : e;
                refresh();
            });
            bag.add(b);
        }
        members.revalidate();
        members.repaint();
        bag.revalidate();
        bag.repaint();
    }

    private JPanel memberPanel(PartyMember m)
    {
        JPanel p = new JPanel(new GridLayout(0, 1, 0, 6));
        p.setBackground(new Color(0x1C1612));
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(GOLD_DIM),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));
        JLabel name = new JLabel(m.getName() + (m.getFamily() != null ? "  (" + m.getFamily().label() + " 계열)" : ""), SwingConstants.CENTER);
        name.setForeground(GOLD);
        name.setFont(Fonts.ui(Font.BOLD, 16));
        p.add(name);
        JLabel stats = new JLabel("<html><center>체력 " + m.getMaxHealth() + "  방어도 " + m.getMaxArmor() + "  마나 " + m.getMaxMana()
                + "<br>힘 " + m.getStrength() + "  지능 " + m.getIntelligence() + "  민첩 " + m.getAgility()
                + (m.getCooldownCut() > 0 ? "<br>스킬 쿨타임 -" + m.getCooldownCut() : "") + "</center></html>", SwingConstants.CENTER);
        stats.setForeground(PARCH);
        stats.setFont(Fonts.ui(Font.PLAIN, 13));
        p.add(stats);
        for (Equipment.Slot slot : Equipment.Slot.values())
        {
            Equipment worn = m.getEquipped(slot);
            boolean fits = selected != null && selected.getSlot() == slot && m.canEquip(selected);
            JButton b = new JButton(worn == null ? "<html><b>" + slot.label() + "</b><br><span style='font-size:90%'>비어 있음</span></html>"
                    : "<html><b>" + slot.label() + "</b>  " + worn.getName() + "<br><span style='font-size:90%'>" + worn.describe() + "</span></html>");
            b.setFocusable(false);
            b.setHorizontalAlignment(SwingConstants.LEFT);
            if (worn != null)
            {
                b.setIcon(GearIcons.of(worn, 36));
                b.setIconTextGap(8);
            }
            b.setForeground(worn == null ? new Color(0xA89E86) : ShopDialog.gradeColor(worn.getGrade()));
            b.setBackground(fits ? new Color(0x2F4A2A) : new Color(0x2A211B));
            b.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(fits ? new Color(0x7BE08A) : GOLD_DIM, fits ? 2 : 1),
                    BorderFactory.createEmptyBorder(6, 8, 6, 8)));
            b.setFont(Fonts.ui(Font.PLAIN, 13));
            b.setToolTipText(selected != null ? (fits ? "여기에 낀다" : "낄 수 없는 칸입니다 (부위나 주 스탯 계열이 다릅니다)")
                    : worn == null ? "비어 있습니다" : "눌러서 벗는다");
            b.addActionListener(ev -> onSlot(m, slot));
            p.add(b);
        }
        return p;
    }

    private void onSlot(PartyMember m, Equipment.Slot slot)
    {
        if (selected != null)
        {
            if (selected.getSlot() == slot && m.canEquip(selected))
            {
                run.equip(m, selected);
                selected = null;
            }
            else
            {
                selected = null;         // 맞지 않는 칸을 누르면 고르기를 취소한다
            }
        }
        else if (m.getEquipped(slot) != null)
        {
            run.unequip(m, slot);
        }
        refresh();
    }
}
