package game;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;

/* 순환의 군주의 "순환의 파도": 군주의 발밑에서 일어난 영혼의 파도가 앞으로 밀려간다. */
final class TideFx
{
    static final int RISE_MS = 320;      // 파도가 일어서는 시간
    static final int TRAVEL_MS = 1100;   // 끝까지 밀려가는 시간
    static final int FADE_MS = 420;      // 부서져 사라지는 시간

    private long start = 0;
    private int from;
    private int to;
    private int ground;
    private float s;
    private boolean running = false;

    void begin(long start, int from, int to, int ground, float s)
    {
        this.start = start;
        this.from = from;
        this.to = to;
        this.ground = ground;
        this.s = s;
        running = true;
    }

    void clear()
    {
        running = false;
    }

    /* 파도 머리가 x에 닿는 시각 */
    long arrival(int x)
    {
        double want = Math.max(0, Math.min(1, (x - from) / (double) Math.max(1, to - from)));
        int low = 0;
        int high = TRAVEL_MS;
        while (low < high)
        {
            int mid = (low + high) / 2;
            if (travel(mid) < want)
            {
                low = mid + 1;
            }
            else
            {
                high = mid;
            }
        }
        return start + RISE_MS + low;
    }

    /* 밀려가기 시작한 지 t ms일 때 지나온 비율. 처음에 느리고 점점 빨라진다 */
    private static double travel(long t)
    {
        double k = Math.max(0, Math.min(1, t / (double) TRAVEL_MS));
        return 0.45 * k + 0.55 * k * k;
    }

    private static double ease(double t)
    {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static Color rgb(int c, double alpha)
    {
        return new Color(c >> 16 & 255, c >> 8 & 255, c & 255, (int) (255 * Math.max(0, Math.min(1, alpha))));
    }

    private static BasicStroke pen(double width)
    {
        return new BasicStroke((float) Math.max(0.5, width), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    void paint(Graphics2D g0, long now)
    {
        long age = now - start;
        if (!running || age < 0)
        {
            return;
        }
        if (age > RISE_MS + TRAVEL_MS + FADE_MS)
        {
            running = false;
            return;
        }
        double rise = ease(age / (double) RISE_MS);
        double broken = ease((age - RISE_MS - TRAVEL_MS) / (double) FADE_MS);
        double front = from + (to - from) * travel(age - RISE_MS) + 70 * s * broken;
        double height = 200 * s * rise * (1 - 0.75 * broken);
        double fade = 1 - broken;
        double time = now / 1000.0;

        Graphics2D g = (Graphics2D) g0.create();
        wake(g, front, fade * rise, time);
        // 뒤에서 앞으로 세 겹: 먼 파도는 어둡고 낮게, 앞 파도는 밝고 투명하게
        wave(g, front - 120 * s, height * 0.62, 190 * s, time + 1.3, 0x12062A, 0x35146A, 0x8458D8, fade * 0.72);
        wave(g, front - 55 * s, height * 0.82, 220 * s, time + 0.6, 0x1C0840, 0x5A1EA8, 0xB888F8, fade * 0.78);
        wave(g, front, height, 250 * s, time, 0x260A4A, 0x8A32D8, 0xF0DCFF, fade * 0.84);
        runes(g, front, height, time, fade * rise);
        spray(g, front, height, time, fade * rise, broken);
        g.dispose();
    }

    /* 파도가 지나간 자리에 남는 빛나는 물길 */
    private void wake(Graphics2D g, double front, double alpha, double time)
    {
        double left = from - 40 * s;
        if (front - left < 20)
        {
            return;
        }
        g.setPaint(new LinearGradientPaint((float) left, 0, (float) front + 1, 0, new float[] { 0f, 1f },
                new Color[] { rgb(0x4A20A0, 0), rgb(0xA050F0, alpha * 0.55) }));
        g.fill(new Ellipse2D.Double(left, ground - 20 * s, front - left, 40 * s));
        g.setStroke(pen(2 * s));
        for (int i = 0; i < 9; i++)
        {
            double k = (time * 0.7 + i / 9.0) % 1;
            double x = left + (front - left) * k;
            double r = (10 + 26 * (1 - k)) * s;
            g.setColor(rgb(0xE0C0FF, alpha * 0.6 * k));
            g.draw(new Arc2D.Double(x - r, ground - r * 0.3 + 8 * s * Math.sin(i * 2.4), r * 2, r * 0.6, 200, 140, Arc2D.OPEN));
        }
    }

    /* 앞쪽으로 말려 넘어가는 파도 한 겹. tip은 말린 끝의 가로 위치 */
    private void wave(Graphics2D g, double tip, double h, double length, double time,
                      int deep, int body, int foam, double alpha)
    {
        if (h < 4 || alpha <= 0)
        {
            return;
        }
        double gy = ground + 12 * s;
        double bob = 7 * s * Math.sin(time * 9);
        double crestX = tip - 52 * s;
        double crestY = gy - h + bob;
        double lipX = tip + 18 * s;
        double lipY = gy - h * 0.58 + bob;

        // 뒷등: 꼬리에서 마루까지 일렁이며 솟는다
        Path2D back = new Path2D.Double();
        back.moveTo(tip - length, gy);
        int n = 28;
        double[] sx = new double[n + 1];
        double[] sy = new double[n + 1];
        for (int i = 0; i <= n; i++)
        {
            double k = i / (double) n;
            sx[i] = tip - length + (crestX - (tip - length)) * k;
            sy[i] = gy - (gy - crestY) * Math.pow(k, 2.1) + 6 * s * Math.sin(k * 13 - time * 11) * k * (1 - k) * 3;
            back.lineTo(sx[i], sy[i]);
        }
        Path2D shape = (Path2D) back.clone();
        shape.curveTo(crestX + 36 * s, crestY - 16 * s, lipX + 16 * s, crestY + h * 0.08, lipX, lipY);     // 마루에서 말린 끝으로
        shape.curveTo(lipX - 14 * s, lipY - h * 0.2, crestX + 22 * s, crestY + h * 0.14, crestX - 4 * s, crestY + h * 0.3);  // 말린 안쪽
        shape.curveTo(crestX - 24 * s, crestY + h * 0.5, crestX + 4 * s, gy - h * 0.18, tip + 6 * s, gy);   // 앞면이 바닥으로
        shape.closePath();

        g.setPaint(new LinearGradientPaint(new Point2D.Double(tip, gy), new Point2D.Double(tip - 70 * s, crestY - 1),
                new float[] { 0f, 0.5f, 0.86f, 1f },
                new Color[] { rgb(deep, alpha), rgb(body, alpha * 0.9), rgb(body, alpha * 0.95), rgb(foam, alpha) }));
        g.fill(shape);

        // 물살 결
        Graphics2D inside = (Graphics2D) g.create();
        inside.clip(shape);
        for (int j = 1; j <= 6; j++)
        {
            double drop = h * 0.13 * j;
            Path2D flow = new Path2D.Double();
            for (int i = 0; i <= n; i++)
            {
                double y = sy[i] + drop * (0.25 + 0.75 * i / n) + 3 * s * Math.sin(i * 0.7 - time * 13 + j);
                if (i == 0)
                {
                    flow.moveTo(sx[i], y);
                }
                else
                {
                    flow.lineTo(sx[i], y);
                }
            }
            flow.curveTo(crestX + 34 * s, crestY + drop * 0.7, lipX, crestY + drop, lipX - 8 * s, lipY + drop * 0.6);
            float dash = (float) (34 * s + j * 5);
            inside.setStroke(new BasicStroke((float) ((j % 2 == 0 ? 3.2 : 1.6) * s), BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND, 10f, new float[] { dash, dash * 0.55f },
                    (float) (((1 - (time * 2.2 + j * 0.17) % 1)) * dash * 1.55)));
            inside.setColor(rgb(foam, alpha * (0.62 - j * 0.07)));
            inside.draw(flow);
        }
        inside.dispose();

        // 마루를 따라 빛나는 가장자리와 물거품
        Path2D rim = (Path2D) back.clone();
        rim.curveTo(crestX + 36 * s, crestY - 16 * s, lipX + 16 * s, crestY + h * 0.08, lipX, lipY);
        g.setStroke(pen(11 * s));
        g.setColor(rgb(foam, alpha * 0.25));
        g.draw(rim);
        g.setStroke(pen(3.5 * s));
        g.setColor(rgb(foam, alpha));
        g.draw(rim);
        for (int i = 0; i < 22; i++)
        {
            double k = i / 21.0;
            // 마루에서 말린 끝까지의 곡선 위
            double u = 1 - k;
            double x = u * u * u * crestX + 3 * u * u * k * (crestX + 36 * s) + 3 * u * k * k * (lipX + 16 * s) + k * k * k * lipX;
            double y = u * u * u * crestY + 3 * u * u * k * (crestY - 16 * s) + 3 * u * k * k * (crestY + h * 0.08) + k * k * k * lipY;
            double r = (3 + 5 * Math.abs(Math.sin(i * 1.7 + time * 8))) * s * (0.6 + 0.6 * k);
            g.setColor(rgb(i % 3 == 0 ? 0xFFFFFF : foam, alpha * 0.9));
            g.fill(new Ellipse2D.Double(x - r + 4 * s * Math.sin(i * 3.1), y - r + 4 * s * Math.cos(i * 2.3 + time * 6), r * 2, r * 2));
        }
    }

    /* 파도 속에서 도는 순환의 문양 (서로 꼬리를 쫓는 두 화살) */
    private void runes(Graphics2D g, double front, double height, double time, double alpha)
    {
        for (int i = 0; i < 3; i++)
        {
            Graphics2D r = (Graphics2D) g.create();
            r.translate(front - (50 + i * 68) * s, ground - height * (0.42 - i * 0.08) + 8 * s * Math.sin(time * 7 + i * 2));
            r.rotate(time * (4.5 - i) + i);
            double radius = (22 - i * 4) * s;
            r.setPaint(new RadialGradientPaint(0, 0, (float) (radius * 2 + 1), new float[] { 0f, 1f },
                    new Color[] { rgb(0xC890FF, alpha * 0.45), rgb(0xC890FF, 0) }));
            r.fill(new Ellipse2D.Double(-radius * 2, -radius * 2, radius * 4, radius * 4));
            for (int half = 0; half < 2; half++)
            {
                r.setStroke(pen(3.2 * s));
                r.setColor(rgb(0xF6EAFF, alpha * 0.9));
                r.draw(new Arc2D.Double(-radius, -radius, radius * 2, radius * 2, 20, 130, Arc2D.OPEN));
                double a = Math.toRadians(-150);
                double hx = radius * Math.cos(a);
                double hy = radius * Math.sin(a);
                Path2D head = new Path2D.Double();
                head.moveTo(hx - 6 * s, hy - 2 * s);
                head.lineTo(hx + 7 * s, hy - 5 * s);
                head.lineTo(hx + 1 * s, hy + 8 * s);
                head.closePath();
                r.fill(head);
                r.rotate(Math.PI);
            }
            r.dispose();
        }
    }

    /* 마루에서 튀는 물보라와 영혼 */
    private void spray(Graphics2D g, double front, double height, double time, double alpha, double broken)
    {
        for (int i = 0; i < 54; i++)
        {
            double k = (time * (1.3 + (i % 5) * 0.2) + i * 0.618) % 1;
            double spread = 1 + 1.6 * broken;
            double x = front - 40 * s + (((i * 37) % 90) - 40) * s * spread + 85 * s * k;
            double y = ground - height * (0.95 - 0.25 * ((i * 13) % 10) / 10.0) - (60 * k - 110 * k * k) * s;
            double r = (1.2 + (i % 4)) * s * (1 - k * 0.5);
            g.setColor(rgb(i % 4 == 0 ? 0xFFFFFF : i % 4 == 1 ? 0xB89CFF : 0xD4A8FF, alpha * (1 - k)));
            g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        }
        // 파도에 실려 가는 영혼
        for (int i = 0; i < 4; i++)
        {
            double x = front - (30 + i * 55) * s;
            double y = ground - height * (0.75 - 0.1 * i) + 18 * s * Math.sin(time * 8 + i * 2.2);
            for (int j = 7; j >= 0; j--)
            {
                double r = (7.5 - j * 0.8) * s;
                g.setColor(rgb(j == 0 ? 0xFFFFFF : 0xC080FF, alpha * (1 - j / 8.0)));
                g.fill(new Ellipse2D.Double(x - j * 9 * s - r, y + 8 * s * Math.sin(time * 8 + i * 2.2 - j * 0.5) - 8 * s * Math.sin(time * 8 + i * 2.2) - r, r * 2, r * 2));
            }
        }
    }
}
