package game;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;

/* 지도의 그림: 스테이지 아이콘, 오솔길과 발자국, 현재 위치 표시. */
final class MapArt
{
    private static final Color BONE = new Color(0xF4EAD0);
    private static final Color INK = new Color(0x1A1210);

    private MapArt()
    {
    }

    /* ---- 스테이지 아이콘 ---- */

    /* 반지름 r인 원판 위에 종류별 그림을 올린다 */
    static void emblem(Graphics2D g, StageMap.Kind kind, boolean last, int cx, int cy, double r)
    {
        if (kind == StageMap.Kind.NORMAL)          // 엇갈린 칼
        {
            int size = (int) (r * 1.6);
            SkillIcons.draw(g, "공격", cx - size / 2 + 1, cy - size / 2 + 1, size, INK);
            SkillIcons.draw(g, "공격", cx - size / 2, cy - size / 2, size, BONE);
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.translate(cx, cy);
        g2.scale(r / 18.0, r / 18.0);              // 아래 좌표는 -15 ~ 15
        g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (kind)
        {
            case ELITE:                            // 뿔 달린 해골
                for (int side = -1; side <= 1; side += 2)
                {
                    Path2D horn = new Path2D.Double();
                    horn.moveTo(side * 6, -7);
                    horn.curveTo(side * 12, -8, side * 15, -11, side * 14, -16);
                    horn.curveTo(side * 19, -9, side * 16, -1, side * 8, -1);
                    horn.closePath();
                    shape(g2, horn, new Color(0xE0B060));
                }
                shape(g2, new Ellipse2D.Double(-9, -10, 18, 17), BONE);
                shape(g2, new java.awt.geom.Rectangle2D.Double(-5, 4, 10, 7), BONE);
                g2.setColor(INK);
                g2.fill(new Ellipse2D.Double(-6.5, -4, 5, 5));
                g2.fill(new Ellipse2D.Double(1.5, -4, 5, 5));
                g2.drawLine(-2, 7, -2, 11);
                g2.drawLine(2, 7, 2, 11);
                break;
            case BOSS:
                if (last)
                {
                    bloodCrown(g2);
                }
                else
                {
                    demonSkull(g2);
                }
                break;
            default:                               // 이벤트: 깃발 꽂은 천막
                Path2D tent = new Path2D.Double();
                tent.moveTo(-14, 11);
                tent.lineTo(0, -7);
                tent.lineTo(14, 11);
                tent.closePath();
                shape(g2, tent, BONE);
                Path2D door = new Path2D.Double();
                door.moveTo(-5, 11);
                door.lineTo(0, 0);
                door.lineTo(5, 11);
                door.closePath();
                shape(g2, door, INK);
                g2.setColor(BONE);
                g2.drawLine(0, -7, 0, -14);
                Path2D flag = new Path2D.Double();
                flag.moveTo(0, -14);
                flag.lineTo(9, -11.5);
                flag.lineTo(0, -9);
                flag.closePath();
                shape(g2, flag, new Color(0xFFD35A));
                break;
        }
        g2.dispose();
    }

    private static void shape(Graphics2D g, java.awt.Shape s, Color fill)
    {
        g.setColor(fill);
        g.fill(s);
        g.setColor(INK);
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

    /* 최종 보스: 가시처럼 솟은 검붉은 왕관에서 피가 흘러내린다 */
    private static void bloodCrown(Graphics2D g)
    {
        Path2D crown = poly(-13, 6, -16, -12, -9, -3, -7, -14, -3.5, -4, 0, -17, 3.5, -4, 7, -14, 9, -3, 16, -12, 13, 6);
        g.setPaint(new java.awt.GradientPaint(0, -16, new Color(0xE0182A), 0, 9, new Color(0x4A0410)));
        g.fill(crown);
        g.setColor(new Color(0xFF6A6A));
        g.setStroke(new BasicStroke(0.9f));
        g.draw(crown);
        shape(g, new java.awt.geom.Rectangle2D.Double(-13, 5, 26, 5), new Color(0x2A0208));
        // 흘러내리는 핏방울
        g.setColor(new Color(0xC8101E));
        double[][] drips = { { -9, 7 }, { -2, 4 }, { 6, 9 } };
        for (double[] d : drips)
        {
            g.fill(new java.awt.geom.RoundRectangle2D.Double(d[0], 9, 2.6, d[1], 2.6, 2.6));
            g.fill(new Ellipse2D.Double(d[0] - 0.7, 8 + d[1], 4, 4));
        }
        // 가운데의 붉은 눈
        shape(g, new Ellipse2D.Double(-4.5, -3, 9, 7), new Color(0xFFB0A0));
        g.setColor(new Color(0x5A0008));
        g.fill(new Ellipse2D.Double(-1.2, -2.5, 2.4, 6));
    }

    /* 중간 보스: 정예의 해골보다 사악하게. 크게 휜 뿔, 이마의 문양, 불타는 눈, 송곳니 */
    private static void demonSkull(Graphics2D g)
    {
        for (int side = -1; side <= 1; side += 2)
        {
            Path2D horn = new Path2D.Double();
            horn.moveTo(side * 5, -8);
            horn.curveTo(side * 15, -7, side * 20, -12, side * 15, -21);
            horn.curveTo(side * 24, -15, side * 23, -1, side * 9, 1);
            horn.closePath();
            shape(g, horn, new Color(0x2A1418));
            g.setColor(new Color(0xB03030));
            g.drawLine(side * 12, -7, side * 17, -13);
        }
        shape(g, poly(-9, -8, -4, -11, 4, -11, 9, -8, 10, 0, 6, 4, 5, 12, -5, 12, -6, 4, -10, 0), new Color(0xD8C4A8));
        // 치켜뜬 눈구멍과 붉은 눈빛
        for (int side = -1; side <= 1; side += 2)
        {
            g.setColor(INK);
            g.fill(poly(side * 8, -6, side * 1.5, -1.5, side * 3, 2, side * 8, 0));
            g.setColor(new Color(255, 40, 30, 120));
            g.fill(new Ellipse2D.Double(side * 5 - 3.5, -5, 7, 7));
            g.setColor(new Color(0xFF3A28));
            g.fill(new Ellipse2D.Double(side * 5 - 1.7, -3.2, 3.4, 3.4));
        }
        g.setColor(new Color(0xB0101C));
        g.fill(poly(0, -10.5, 2, -7, 0, -4, -2, -7));
        g.setColor(INK);
        g.fill(poly(0, 2, 1.8, 5, -1.8, 5));
        g.fill(poly(-5, 7, 5, 7, 4, 11, -4, 11));
        g.setColor(new Color(0xF0E4CC));
        g.fill(poly(-5, 7, -2.6, 7, -3.6, 12.5));
        g.fill(poly(5, 7, 2.6, 7, 3.6, 12.5));
        g.fill(poly(-1.6, 7, 1.6, 7, 0, 9.5));
    }

    /* ---- 오솔길 ---- */

    /* (x1, y1)에서 (x2, y2)까지 발자국이 이어진다. taken은 지나온 길, live는 지금 갈 수 있는 길 */
    static void trail(Graphics2D g, int x1, int y1, int x2, int y2, boolean taken, boolean live, long now)
    {
        // 길마다 휘는 방향과 정도를 끝점 좌표로 정해서, 다시 그려도 같은 모양이 나온다
        double bend = ((x1 * 31 + y1 * 17 + x2 * 13 + y2 * 7) % 41) - 20;
        double len = Math.max(1, Math.hypot(x2 - x1, y2 - y1));
        double mx = (x1 + x2) / 2.0 - (y2 - y1) / len * bend;
        double my = (y1 + y2) / 2.0 + (x2 - x1) / len * bend;
        // 양 끝의 아이콘에 가리지 않는 구간에만 찍는다
        double margin = Math.min(0.3, 25 / len);
        int steps = Math.max(2, (int) ((len * (1 - margin * 2)) / 17));
        for (int i = 0; i <= steps; i++)
        {
            double t = margin + (1 - margin * 2) * i / steps;
            double px = curve(x1, mx, x2, t);
            double py = curve(y1, my, y2, t);
            double angle = Math.atan2(curve(y1, my, y2, t + 0.02) - py, curve(x1, mx, x2, t + 0.02) - px);
            Color color = new Color(0xB59C78);
            if (taken)
            {
                color = new Color(0xFFD566);
            }
            else if (live)      // 갈 수 있는 길은 발자국이 차례로 밝아진다
            {
                double phase = (now / 150.0 - i) % (steps + 3);
                phase = phase < 0 ? phase + steps + 3 : phase;
                color = new Color(150, 255, 160, (int) Math.max(110, 255 - phase * 40));
            }
            footprint(g, px, py, angle, i % 2 == 0 ? 1 : -1, color, taken || live ? 1.15 : 0.95);
        }
    }

    private static double curve(double a, double control, double b, double t)
    {
        double u = 1 - t;
        return u * u * a + 2 * u * t * control + t * t * b;
    }

    /* 진행 방향 angle로 찍힌 신발 자국 하나. side는 왼발(-1)과 오른발(1) */
    private static void footprint(Graphics2D g, double x, double y, double angle, int side, Color color, double size)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.translate(x, y);
        g2.rotate(angle);
        g2.translate(0, side * 4.5);
        g2.rotate(side * 0.12);               // 발끝이 살짝 바깥을 향한다
        g2.scale(size, side * size);
        Path2D sole = new Path2D.Double();    // 앞창: 앞이 둥글고 안쪽이 파였다
        sole.moveTo(-1, -2.6);
        sole.curveTo(2, -4.6, 8.5, -4.6, 8.5, -0.4);
        sole.curveTo(8.5, 3.4, 4, 3.8, -1, 2.4);
        sole.closePath();
        Path2D heel = new Path2D.Double();    // 뒤꿈치
        heel.moveTo(-3.5, -2.5);
        heel.curveTo(-9.5, -3.8, -9.5, 3.4, -3.5, 2.3);
        heel.closePath();
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(new Color(15, 8, 5, 200));
        g2.draw(sole);
        g2.draw(heel);
        g2.setColor(color);
        g2.fill(sole);
        g2.fill(heel);
        g2.dispose();
    }

    /* ---- 현재 위치 ---- */

    /* (x, y) 위에 "현재 위치" 핀을 세우고 둘레에 빛을 퍼뜨린다. 글꼴은 g의 것을 쓴다 */
    static void here(Graphics2D g, int x, int y, long now)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        float glow = 46;
        g2.setPaint(new RadialGradientPaint(x, y, glow, new float[] { 0.35f, 1f },
                new Color[] { new Color(255, 215, 90, 90), new Color(255, 215, 90, 0) }));
        g2.fill(new Ellipse2D.Float(x - glow, y - glow, glow * 2, glow * 2));
        for (int i = 0; i < 2; i++)
        {
            double k = (now / 1300.0 + i * 0.5) % 1;
            double r = 24 + 24 * k;
            g2.setColor(new Color(255, 220, 110, (int) (220 * (1 - k))));
            g2.setStroke(new BasicStroke(3f));
            g2.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        }
        int tip = y - 24 - (int) (6 * Math.abs(Math.sin(now / 280.0)));
        Path2D pin = new Path2D.Double();
        pin.moveTo(x, tip);
        pin.curveTo(x - 6, tip - 12, x - 15, tip - 17, x - 15, tip - 27);
        pin.curveTo(x - 15, tip - 47, x + 15, tip - 47, x + 15, tip - 27);
        pin.curveTo(x + 15, tip - 17, x + 6, tip - 12, x, tip);
        pin.closePath();
        g2.setColor(new Color(0xE8402C));
        g2.fill(pin);
        g2.setColor(new Color(0xFFF0C0));
        g2.setStroke(new BasicStroke(2.5f));
        g2.draw(pin);
        g2.fill(new Ellipse2D.Double(x - 6, tip - 34, 12, 12));

        String label = "현재 위치";
        FontMetrics fm = g2.getFontMetrics();
        int w = fm.stringWidth(label) + 16;
        int left = x + 22;
        int top = tip - 38;
        g2.setColor(new Color(20, 12, 8, 235));
        g2.fillRoundRect(left, top, w, 24, 10, 10);
        g2.setColor(new Color(0xFFD35A));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(left, top, w, 24, 10, 10);
        g2.drawString(label, left + 8, top + 17);
        g2.dispose();
    }
}
