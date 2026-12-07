package game;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Frame;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/* 게임을 시작할 때 함께 모험할 아군 3명을 고르는 창.
   직업 9종을 속성(열)과 주 스탯(행)으로 늘어놓고, 고른 순서대로 앞에서부터 선다. */
class PartySelectDialog extends JDialog
{
    static final int PARTY_SIZE = 3;

    private static final Color GOLD = new Color(0xE3B74D);
    private static final Color GOLD_DIM = new Color(0x8F7436);
    private static final Color PARCH = new Color(0xD8C9A3);
    private static final Color PANEL = new Color(0x14100D);

    /* 고를 수 있는 직업 한 종류. make는 고를 때마다 새 직업을 만든다. */
    private static class Job
    {
        final String name;
        final String attribute;
        final String mainStat;
        final Supplier<PartyMember> make;
        final PartyMember sample;      // 카드에 능력치와 스킬을 보여 주기 위한 견본

        Job(String name, String attribute, String mainStat, Supplier<PartyMember> make)
        {
            this.name = name;
            this.attribute = attribute;
            this.mainStat = mainStat;
            this.make = make;
            this.sample = make.get();
        }
    }

    /* 속성(열) 순서: 성, 인간, 암. 주 스탯(행) 순서: 힘, 지능, 민첩. 한 줄에 세 개씩 놓는다. */
    private static List<Job> jobs()
    {
        return List.of(
            new Job("성기사", "성", "힘", () -> new Paladin("성기사")),
            new Job("버서커", "인간", "힘", () -> new Berserker("버서커")),
            new Job("심연체", "암", "힘", () -> new PressureTank("심연체")),
            new Job("수호자", "성", "지능", () -> new Priest("수호자")),
            new Job("다락방 의사", "인간", "지능", () -> new PotionMage("다락방 의사")),
            new Job("순환의 군주", "암", "지능", () -> new Necromancer("순환의 군주")),
            new Job("발키리", "성", "민첩", () -> new LightKnight("발키리")),
            new Job("추격자", "인간", "민첩", () -> new TrapHunter("추격자")),
            new Job("공허 아귀", "암", "민첩", () -> new Executioner("공허 아귀")));
    }

    private final List<Job> all = jobs();
    private final List<Job> chosen = new ArrayList<>();
    private final List<JobCard> cards = new ArrayList<>();
    private final JLabel slots = new JLabel("", SwingConstants.CENTER);
    private final JButton go = new JButton("출발");
    private List<PartyMember> result = null;

    private PartySelectDialog(Frame owner)
    {
        super(owner, "파티 선택", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getContentPane().setBackground(PANEL);
        setLayout(new BorderLayout(0, 8));

        JLabel head = new JLabel("모험을 함께 떠날 아군 " + PARTY_SIZE + "명을 고르세요", SwingConstants.CENTER);
        head.setForeground(GOLD);
        head.setFont(new Font("Batang", Font.BOLD, 24));
        JLabel hint = new JLabel("고른 순서대로 앞에서부터 섭니다. 앞에 선 아군이 적의 공격을 먼저 받습니다.", SwingConstants.CENTER);
        hint.setForeground(PARCH);
        hint.setFont(new Font("Malgun Gothic", Font.PLAIN, 13));
        JPanel top = new JPanel(new GridLayout(2, 1, 0, 2));
        top.setOpaque(false);
        top.setBorder(BorderFactory.createEmptyBorder(14, 10, 0, 10));
        top.add(head);
        top.add(hint);
        add(top, BorderLayout.NORTH);

        // 열 머리글(속성) + 카드 9장
        JPanel headers = new JPanel(new GridLayout(1, 3, 10, 0));
        headers.setOpaque(false);
        for (String attribute : new String[] { "성", "인간", "암" })
        {
            JLabel l = new JLabel(attribute + " 속성", SwingConstants.CENTER);
            l.setForeground(GOLD);
            l.setFont(new Font("Batang", Font.BOLD, 18));
            headers.add(l);
        }
        JPanel grid = new JPanel(new GridLayout(3, 3, 10, 8));
        grid.setOpaque(false);
        for (Job j : all)
        {
            JobCard card = new JobCard(j);
            cards.add(card);
            grid.add(card);
        }
        JPanel center = new JPanel(new BorderLayout(0, 6));
        center.setOpaque(false);
        center.setBorder(BorderFactory.createEmptyBorder(4, 16, 4, 16));
        center.add(headers, BorderLayout.NORTH);
        center.add(grid, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        // 아래: 고른 파티와 버튼
        slots.setForeground(PARCH);
        slots.setFont(new Font("Malgun Gothic", Font.BOLD, 15));
        JButton reset = button("다시 고르기");
        reset.addActionListener(e ->
        {
            chosen.clear();
            refresh();
        });
        styleButton(go);
        go.addActionListener(e ->
        {
            result = new ArrayList<>();
            for (Job j : chosen)
            {
                result.add(j.make.get());
            }
            dispose();
        });
        JButton cancel = button("취소");
        cancel.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        buttons.setOpaque(false);
        buttons.add(reset);
        buttons.add(go);
        buttons.add(cancel);
        JPanel bottom = new JPanel(new GridLayout(2, 1, 0, 8));
        bottom.setOpaque(false);
        bottom.setBorder(BorderFactory.createEmptyBorder(4, 10, 14, 10));
        bottom.add(slots);
        bottom.add(buttons);
        add(bottom, BorderLayout.SOUTH);

        refresh();
        setSize(1000, 760);
        setMinimumSize(new Dimension(900, 700));
        setLocationRelativeTo(owner);
    }

    /* 창을 띄워 파티를 고르게 한다. 취소하면 null. 고른 순서가 앞에서부터의 순서다. */
    static List<PartyMember> show(Frame owner)
    {
        PartySelectDialog d = new PartySelectDialog(owner);
        d.setVisible(true);
        return d.result;
    }

    private JButton button(String text)
    {
        JButton b = new JButton(text);
        styleButton(b);
        return b;
    }

    private void styleButton(JButton b)
    {
        b.setFocusable(false);
        b.setForeground(GOLD);
        b.setBackground(new Color(0x2A211B));
        b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(GOLD_DIM),
                BorderFactory.createEmptyBorder(6, 22, 6, 22)));
        b.setFont(new Font("Malgun Gothic", Font.BOLD, 14));
    }

    private void toggle(Job j)
    {
        if (chosen.contains(j))
        {
            chosen.remove(j);
        }
        else if (chosen.size() < PARTY_SIZE)
        {
            chosen.add(j);
        }
        refresh();
    }

    private void refresh()
    {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < PARTY_SIZE; i++)
        {
            sb.append(i == 0 ? "" : "      ").append(i + 1).append(". ")
              .append(i < chosen.size() ? chosen.get(i).name : "-");
        }
        slots.setText(sb.toString());
        go.setEnabled(chosen.size() == PARTY_SIZE);
        go.setToolTipText(go.isEnabled() ? "이 파티로 시작한다" : PARTY_SIZE + "명을 모두 골라야 합니다 (지금 " + chosen.size() + "명)");
        for (JobCard c : cards)
        {
            c.repaint();
        }
    }

    /* 직업 카드: 왼쪽에 그림, 오른쪽에 이름, 속성과 주 스탯, 능력치, 패시브, 스킬 이름. 마우스를 올리면 스킬 설명 */
    private class JobCard extends JComponent
    {
        private final Job job;
        private boolean hover = false;

        JobCard(Job job)
        {
            this.job = job;
            setPreferredSize(new Dimension(300, 165));
            StringBuilder tip = new StringBuilder("<html><div style='width:320px'><b>" + job.name + "</b>");
            for (Skill s : job.sample.getSkills())
            {
                SkillText text = SkillText.of(s.getName());
                if (text != null)
                {
                    tip.append("<br><b>").append(s.getName()).append("</b> (")
                       .append(text.cost != null ? text.cost : "MP " + s.getManaCost()).append(") : ").append(text.detail);
                }
            }
            setToolTipText(tip.append("</div></html>").toString());
            addMouseListener(new MouseAdapter()
            {
                @Override
                public void mouseEntered(MouseEvent e)
                {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e)
                {
                    hover = false;
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e)
                {
                    toggle(job);
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g0)
        {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth();
            int h = getHeight();
            int order = chosen.indexOf(job);
            boolean picked = order >= 0;
            g.setPaint(new GradientPaint(0, 0, picked ? new Color(0x3A2E1A) : new Color(0x2E241D), 0, h, new Color(0x120E0B)));
            g.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 10, 10));
            g.setColor(picked ? GOLD : hover ? new Color(0xF2D27A) : GOLD_DIM);
            g.setStroke(new BasicStroke(picked ? 3f : 2f));
            g.draw(new RoundRectangle2D.Float(1, 1, w - 3, h - 3, 10, 10));

            // 직업 그림: 왼쪽 칸에, 발이 카드 아래쪽에 오게
            Graphics2D f = (Graphics2D) g.create();
            f.setClip(4, 4, 118, h - 8);
            f.translate(63, h - 14);
            double scale = Math.min(0.64, (h - 24) / 210.0);
            f.scale(scale, scale);
            Figures.draw(f, job.sample, 0);
            f.dispose();

            int x = 128;
            PartyMember m = job.sample;
            g.setFont(new Font("Batang", Font.BOLD, 19));
            g.setColor(PARCH);
            g.drawString(job.name, x, 26);
            g.setFont(new Font("Malgun Gothic", Font.PLAIN, 12));
            g.setColor(new Color(0x9FB7D6));
            g.drawString(job.attribute + " 속성 · " + job.mainStat, x, 43);
            g.setColor(new Color(0xCDBF9B));
            g.drawString("체력 " + m.getHealthPoint() + "  방어 " + m.getArmor() + "  마나 " + m.getMaxMana(), x, 63);
            g.drawString("힘 " + m.getStrength() + "  지능 " + m.getIntelligence() + "  민첩 " + m.getAgility(), x, 79);
            g.setColor(new Color(0x9FD6A7));
            g.drawString("패시브  " + m.getPassiveName(), x, 100);
            g.setColor(PARCH);
            int line = 118;
            for (Skill s : m.getSkills())
            {
                g.drawString("· " + s.getName(), x, line);
                line += 16;
            }

            if (picked)
            {
                g.setColor(GOLD);
                g.fillOval(w - 40, 10, 28, 28);
                g.setColor(new Color(0x14100D));
                g.setFont(new Font("Malgun Gothic", Font.BOLD, 16));
                FontMetrics fm = g.getFontMetrics();
                String n = String.valueOf(order + 1);
                g.drawString(n, w - 26 - fm.stringWidth(n) / 2, 30);
            }
            g.dispose();
        }
    }
}
