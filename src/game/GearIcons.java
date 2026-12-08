package game;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.Icon;

/* 장비 아이콘. 장비 이름의 종류(장검, 로브, 반지 등)에 맞는 그림을 등급 색 바탕 위에 그린다. */
final class GearIcons
{
    private static final Color STEEL = new Color(0xDDE3EA);
    private static final Color WOOD = new Color(0xB98552);
    private static final Color GOLD = new Color(0xF2C75A);
    private static final Color LEATHER = new Color(0xB07A48);
    private static final Color CLOTH = new Color(0x8F7AD8);
    private static final Color GEM = new Color(0x6FE0F0);

    private GearIcons()
    {
    }

    static Icon of(Equipment item, int size)
    {
        return new Icon()
        {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y)
            {
                draw((Graphics2D) g, item, x, y, size);
            }

            @Override
            public int getIconWidth()
            {
                return size;
            }

            @Override
            public int getIconHeight()
            {
                return size;
            }
        };
    }

    /* (x, y)에서 size 크기의 칸에 그린다 */
    static void draw(Graphics2D g0, Equipment item, int x, int y, int size)
    {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(x, y);
        g.scale(size / 40.0, size / 40.0);          // 아래 좌표는 0 ~ 40
        Color grade = ShopDialog.gradeColor(item.getGrade());
        g.setPaint(new GradientPaint(0, 0, grade.darker().darker(), 0, 40, new Color(0x15100C)));
        g.fill(new RoundRectangle2D.Double(1, 1, 38, 38, 9, 9));
        g.setColor(grade);
        g.setStroke(new BasicStroke(1.6f));
        g.draw(new RoundRectangle2D.Double(1, 1, 38, 38, 9, 9));
        g.translate(20, 20);                        // 가운데가 (0,0), 대략 -15 ~ 15
        String n = item.getName();
        if (item.getSlot() == Equipment.Slot.WEAPON)
        {
            weapon(g, n);
        }
        else if (item.getSlot() == Equipment.Slot.ARMOR)
        {
            armor(g, n);
        }
        else
        {
            accessory(g, n);
        }
        g.dispose();
    }

    private static void line(Graphics2D g, Color c, float w, double x1, double y1, double x2, double y2)
    {
        g.setColor(c);
        g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(x1, y1, x2, y2));
    }

    private static void fill(Graphics2D g, Color c, Shape s)
    {
        g.setColor(c);
        g.fill(s);
        g.setColor(new Color(0, 0, 0, 170));
        g.setStroke(new BasicStroke(1f));
        g.draw(s);
    }

    private static Path2D poly(double... p)
    {
        Path2D path = new Path2D.Double();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2)
        {
            path.lineTo(p[i], p[i + 1]);
        }
        path.closePath();
        return path;
    }

    private static void blade(Graphics2D g, double length)
    {
        fill(g, STEEL, poly(-2.5, 6, -2.5, -length + 4, 0, -length, 2.5, -length + 4, 2.5, 6));
        line(g, GOLD, 3f, -7, 7, 7, 7);
        line(g, WOOD, 3.5f, 0, 8, 0, 13);
    }

    private static void weapon(Graphics2D g, String n)
    {
        Graphics2D r = (Graphics2D) g.create();
        if (n.endsWith("장검"))
        {
            r.rotate(Math.PI / 4);
            blade(r, 16);
        }
        else if (n.endsWith("단검"))
        {
            r.rotate(Math.PI / 4);
            blade(r, 9);
        }
        else if (n.endsWith("쌍검"))
        {
            for (int side = -1; side <= 1; side += 2)
            {
                Graphics2D b = (Graphics2D) g.create();
                b.rotate(side * Math.PI / 4.4);
                blade(b, 15);
                b.dispose();
            }
        }
        else if (n.endsWith("창"))
        {
            r.rotate(Math.PI / 4);
            line(r, WOOD, 3f, 0, 15, 0, -7);
            fill(r, STEEL, poly(0, -17, 5, -9, 0, -5, -5, -9));
        }
        else if (n.endsWith("도끼"))
        {
            r.rotate(Math.PI / 5);
            line(r, WOOD, 3.5f, 0, 15, 0, -13);
            Path2D head = new Path2D.Double();
            head.moveTo(0, -12);
            head.curveTo(7, -15, 12, -13, 13, -16);
            head.curveTo(17, -7, 15, 0, 11, 3);
            head.curveTo(9, -2, 5, -3, 0, -2);
            head.closePath();
            fill(r, STEEL, head);
        }
        else if (n.endsWith("철퇴"))
        {
            r.rotate(Math.PI / 4);
            line(r, WOOD, 3.5f, 0, 15, 0, -4);
            for (int i = 0; i < 8; i++)
            {
                double a = i * Math.PI / 4;
                line(r, STEEL, 2.4f, 0, -9, 10 * Math.cos(a), -9 + 10 * Math.sin(a));
            }
            fill(r, STEEL.darker(), new Ellipse2D.Double(-6, -15, 12, 12));
        }
        else if (n.endsWith("지팡이"))
        {
            r.rotate(Math.PI / 6);
            line(r, WOOD, 3f, 0, 15, 0, -8);
            r.setColor(GOLD);
            r.setStroke(new BasicStroke(2f));
            r.draw(new Arc2D.Double(-6, -16, 12, 12, 200, 250, Arc2D.OPEN));
            fill(r, GEM, new Ellipse2D.Double(-3.5, -13.5, 7, 7));
        }
        else if (n.endsWith("완드"))
        {
            r.rotate(Math.PI / 4);
            line(r, WOOD, 3f, 0, 13, 0, -6);
            Path2D star = new Path2D.Double();
            for (int i = 0; i < 10; i++)
            {
                double a = -Math.PI / 2 + i * Math.PI / 5;
                double rad = i % 2 == 0 ? 8 : 3.2;
                if (i == 0)
                {
                    star.moveTo(rad * Math.cos(a), -10 + rad * Math.sin(a));
                }
                else
                {
                    star.lineTo(rad * Math.cos(a), -10 + rad * Math.sin(a));
                }
            }
            star.closePath();
            fill(r, GOLD, star);
        }
        else if (n.endsWith("고서"))
        {
            fill(r, new Color(0x8E3B34), new RoundRectangle2D.Double(-11, -13, 22, 26, 4, 4));
            fill(r, new Color(0xEADFC2), new Rectangle2D.Double(8, -11, 3, 22));
            fill(r, GOLD, poly(-2, -6, 3, 0, -2, 6, -7, 0));
        }
        else if (n.endsWith("구슬"))
        {
            fill(r, GOLD.darker(), poly(-8, 13, 8, 13, 4, 6, -4, 6));
            fill(r, GEM, new Ellipse2D.Double(-10, -13, 20, 20));
            r.setColor(new Color(255, 255, 255, 200));
            r.fill(new Ellipse2D.Double(-6, -10, 6, 5));
        }
        else if (n.endsWith("장궁"))
        {
            r.setColor(WOOD);
            r.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            r.draw(new Arc2D.Double(-18, -14, 28, 28, -80, 160, Arc2D.OPEN));
            line(r, STEEL, 1.2f, -2, -14, -2, 14);
            line(r, STEEL, 1.8f, -14, 0, 11, 0);
            fill(r, STEEL, poly(15, 0, 9, -3.5, 9, 3.5));
        }
        else                                        // 쇠뇌
        {
            r.rotate(Math.PI / 4);
            line(r, WOOD, 4f, 0, 13, 0, -11);
            r.setColor(STEEL);
            r.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            r.draw(new Arc2D.Double(-13, -11, 26, 14, 0, 180, Arc2D.OPEN));
            line(r, STEEL, 1.2f, -13, -4, 0, 4);
            line(r, STEEL, 1.2f, 13, -4, 0, 4);
        }
        r.dispose();
    }

    private static void armor(Graphics2D g, String n)
    {
        if (n.endsWith("로브"))
        {
            fill(g, CLOTH, poly(-5, -13, 5, -13, 14, -3, 9, 1, 7, -3, 11, 14, -11, 14, -7, -3, -9, 1, -14, -3));
            line(g, GOLD, 2f, 0, -10, 0, 13);
            return;
        }
        boolean plate = n.endsWith("판금 갑옷") || n.endsWith("흉갑");
        boolean chain = n.endsWith("사슬 갑옷");
        Color body = plate || chain ? STEEL.darker() : LEATHER;
        fill(g, body, poly(-12, -12, -4, -13, 0, -8, 4, -13, 12, -12, 14, -2, 9, -2, 9, 13, -9, 13, -9, -2, -14, -2));
        if (plate)
        {
            line(g, STEEL, 2f, 0, -8, 0, 12);
            line(g, STEEL, 1.5f, -8, 3, 8, 3);
        }
        else if (chain)
        {
            g.setColor(STEEL);
            g.setStroke(new BasicStroke(1f));
            for (int yy = -5; yy < 11; yy += 4)
            {
                for (int xx = -8; xx < 7; xx += 4)
                {
                    g.draw(new Ellipse2D.Double(xx + (yy % 8 == 0 ? 1.5 : 0), yy, 3.5, 3.5));
                }
            }
        }
        else
        {
            line(g, new Color(0x5A3A20), 2.5f, -9, 5, 9, 5);
            line(g, GOLD, 1.2f, -2, -5, 2, -1);
            line(g, GOLD, 1.2f, 2, -5, -2, -1);
        }
    }

    private static void accessory(Graphics2D g, String n)
    {
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(GOLD);
        if (n.endsWith("반지"))
        {
            g.draw(new Ellipse2D.Double(-9, -5, 18, 18));
            fill(g, GEM, poly(0, -14, 6, -8, 0, -2, -6, -8));
        }
        else if (n.endsWith("목걸이"))
        {
            g.draw(new Arc2D.Double(-11, -18, 22, 26, 180, 180, Arc2D.OPEN));
            fill(g, GEM, poly(0, 6, 5, 11, 0, 16, -5, 11));
        }
        else if (n.endsWith("부적"))
        {
            fill(g, new Color(0xE8D9A8), new Rectangle2D.Double(-8, -14, 16, 28));
            line(g, new Color(0xB0302A), 2.2f, 0, -10, 0, 9);
            line(g, new Color(0xB0302A), 2.2f, -4, -6, 4, -6);
            line(g, new Color(0xB0302A), 2.2f, -5, 2, 5, -1);
        }
        else if (n.endsWith("팔찌"))
        {
            g.setStroke(new BasicStroke(5f));
            g.draw(new Ellipse2D.Double(-12, -8, 24, 17));
            fill(g, GEM, new Ellipse2D.Double(-4, 5, 8, 8));
        }
        else                                        // 귀걸이
        {
            for (int side = -1; side <= 1; side += 2)
            {
                g.setColor(GOLD);
                g.setStroke(new BasicStroke(2f));
                g.draw(new Arc2D.Double(side * 7 - 4, -13, 8, 10, -30, 240, Arc2D.OPEN));
                line(g, GOLD, 1.5f, side * 7, -3, side * 7, 3);
                fill(g, GEM, poly(side * 7, 3, side * 7 + 4, 9, side * 7, 14, side * 7 - 4, 9));
            }
        }
    }
}
