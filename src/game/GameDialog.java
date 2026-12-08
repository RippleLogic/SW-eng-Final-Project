package game;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Frame;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;

/* 게임 분위기에 맞춘 팝업 창. 윈도우 기본 창(JOptionPane) 대신 쓴다.
   선택지는 카드로 보여 주고, 클릭하거나 숫자 키로 고른다. 닫으면(Esc 포함) -1이다. */
final class GameDialog extends JDialog
{
    /* 선택지 하나. detail(설명)과 figure(그림)는 없으면 null */
    static final class Choice
    {
        final String label;
        final String detail;
        final Combatant figure;
        javax.swing.Icon icon = null;       // 장비 아이콘

        /* 장비를 고르는 선택지 */
        static Choice item(Equipment equipment, String label, String detail, Combatant figure)
        {
            Choice choice = new Choice(label, detail, figure);
            choice.icon = GearIcons.of(equipment, 68);
            return choice;
        }

        Choice(String label, String detail, Combatant figure)
        {
            this.label = label;
            this.detail = detail;
            this.figure = figure;
        }

        Choice(String label)
        {
            this(label, null, null);
        }
    }

    private static final Color GOLD = new Color(0xE3B74D);
    private static final Color GOLD_DIM = new Color(0x8F7436);
    private static final Color PARCH = new Color(0xD8C9A3);
    private static final Color PANEL = new Color(0x14100D);

    private int picked = -1;

    GameDialog(Frame owner, String title, String html, List<Choice> choices)
    {
        this(owner, title, html, choices, null, null);
    }

    /* extraLabel이 있으면 선택지 아래에 버튼을 하나 더 둔다. 누르면 extra를 실행하고(창은 닫히지 않는다), E 키로도 누른다. */
    GameDialog(Frame owner, String title, String html, List<Choice> choices, String extraLabel, Runnable extra)
    {
        super(owner, title, true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(PANEL);
        root.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(GOLD_DIM, 2),
                BorderFactory.createEmptyBorder(18, 24, 18, 24)));

        JLabel head = new JLabel(title, SwingConstants.CENTER);
        head.setForeground(GOLD);
        head.setFont(Fonts.title(24));
        root.add(head, BorderLayout.NORTH);

        JLabel body = new JLabel("<html>" + html + "</html>", SwingConstants.CENTER);
        body.setForeground(PARCH);
        body.setFont(Fonts.ui(Font.PLAIN, 16));
        root.add(body, BorderLayout.CENTER);

        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        row.setOpaque(false);
        for (int i = 0; i < choices.size(); i++)
        {
            int index = i;
            Card card = new Card(choices.get(i));
            card.addActionListener(e -> pick(index));
            row.add(card);
            root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_1 + i, 0), "pick" + i);
            root.getActionMap().put("pick" + i, action(() -> pick(index)));
        }
        JPanel south = new JPanel(new BorderLayout(0, 12));
        south.setOpaque(false);
        south.add(row, BorderLayout.CENTER);
        if (extraLabel != null && extra != null)
        {
            JButton button = new JButton(extraLabel + " (E)");
            button.setFocusable(false);
            button.setForeground(GOLD);
            button.setBackground(new Color(0x2A211B));
            button.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(GOLD_DIM),
                    BorderFactory.createEmptyBorder(6, 22, 6, 22)));
            button.setFont(Fonts.ui(Font.BOLD, 15));
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.addActionListener(e -> extra.run());
            JPanel extraRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
            extraRow.setOpaque(false);
            extraRow.add(button);
            south.add(extraRow, BorderLayout.SOUTH);
            root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_E, 0), "extra");
            root.getActionMap().put("extra", action(extra));
        }
        root.add(south, BorderLayout.SOUTH);
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
        root.getActionMap().put("close", action(this::dispose));

        setContentPane(root);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private static AbstractAction action(Runnable run)
    {
        return new AbstractAction()
        {
            @Override
            public void actionPerformed(ActionEvent e)
            {
                run.run();
            }
        };
    }

    private void pick(int index)
    {
        picked = index;
        dispose();
    }

    /* 선택지를 보여 주고 고른 번호를 돌려준다. 닫으면 -1 */
    static int choose(Frame owner, String title, String html, List<Choice> choices)
    {
        GameDialog dialog = new GameDialog(owner, title, html, choices);
        dialog.setVisible(true);       // 모달이라 닫힐 때까지 여기서 기다린다
        return dialog.picked;
    }

    /* 선택지 아래에 버튼(예: 장비 확인)이 하나 더 있는 선택 창 */
    static int choose(Frame owner, String title, String html, List<Choice> choices, String extraLabel, Runnable extra)
    {
        GameDialog dialog = new GameDialog(owner, title, html, choices, extraLabel, extra);
        dialog.setVisible(true);
        return dialog.picked;
    }

    static int choose(Frame owner, String title, String html, String... labels)
    {
        List<Choice> choices = new ArrayList<>();
        for (String label : labels)
        {
            choices.add(new Choice(label));
        }
        return choose(owner, title, html, choices);
    }

    static void inform(Frame owner, String title, String html)
    {
        choose(owner, title, html, "확인");
    }

    /* 선택지 카드. 그림이 있으면 위에 그리고, 설명이 있으면 이름 아래에 줄을 나눠 쓴다. */
    private static final class Card extends JButton
    {
        private final Choice choice;

        Card(Choice choice)
        {
            this.choice = choice;
            setPreferredSize(choice.figure != null ? new Dimension(160, 220)
                    : choice.detail != null ? new Dimension(210, 120) : new Dimension(130, 42));
            if (choice.icon != null)
            {
                setPreferredSize(new Dimension(230, 214));
            }
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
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
            boolean hover = getModel().isRollover();
            g.setPaint(new GradientPaint(0, 0, new Color(hover ? 0x46362A : 0x2E241D), 0, h, new Color(0x120E0B)));
            g.fillRoundRect(0, 0, w - 1, h - 1, 10, 10);
            g.setColor(hover ? new Color(0xF2D27A) : GOLD_DIM);
            g.setStroke(new BasicStroke(hover ? 3f : 2f));
            g.drawRoundRect(1, 1, w - 3, h - 3, 10, 10);

            int y = choice.detail == null && choice.figure == null ? h / 2 + 6 : 30;
            if (choice.figure != null)
            {
                Graphics2D f = (Graphics2D) g.create();
                f.setClip(4, 4, w - 8, h - 50);
                f.translate(w / 2, h - 46);
                f.scale(0.82, 0.82);
                Figures.draw(f, choice.figure, 0);
                f.dispose();
                y = h - 24;
            }
            if (choice.icon != null)
            {
                choice.icon.paintIcon(this, g, (w - choice.icon.getIconWidth()) / 2, 14);
                y = 106;
            }
            g.setFont(Fonts.ui(Font.BOLD, 17));
            centered(g, choice.label, w, y, hover ? new Color(0xF2D27A) : PARCH);
            if (choice.detail != null)
            {
                g.setFont(Fonts.ui(Font.PLAIN, 15));
                int line = choice.figure != null ? h - 8 : y + 28;
                for (String text : choice.detail.split("\n"))
                {
                    centered(g, text, w, line, new Color(0xBFAF8A));
                    line += 18;
                }
            }
            g.dispose();
        }

        private static void centered(Graphics2D g, String text, int w, int y, Color color)
        {
            FontMetrics fm = g.getFontMetrics();
            g.setColor(color);
            g.drawString(text, (w - fm.stringWidth(text)) / 2, y);
        }
    }
}
