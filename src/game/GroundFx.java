package game;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/* 바닥에 놓이는 그림: 추격자의 쇠덫과 심연체의 장판. */
final class GroundFx
{
    private static final float[] NOISE = new float[64 * 64];
    private static BufferedImage pool = null;

    static
    {
        Random random = new Random(7);
        for (int i = 0; i < NOISE.length; i++)
        {
            NOISE[i] = random.nextFloat();
        }
    }

    private GroundFx()
    {
    }

    /* ---- 심연체의 장판 ---- */

    private static double noise(double x, double y)
    {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        double fx = x - xi;
        double fy = y - yi;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        float a = NOISE[(yi & 63) * 64 + (xi & 63)];
        float b = NOISE[(yi & 63) * 64 + (xi + 1 & 63)];
        float c = NOISE[(yi + 1 & 63) * 64 + (xi & 63)];
        float d = NOISE[(yi + 1 & 63) * 64 + (xi + 1 & 63)];
        return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
    }

    private static double smooth(double from, double to, double v)
    {
        double t = Math.max(0, Math.min(1, (v - from) / (to - from)));
        return t * t * (3 - 2 * t);
    }

    private static int mix(int a, int b, double t)
    {
        return (int) (a + (b - a) * t);
    }

    /* 검보라 늪이 left에서 right까지 깔린다. 무늬는 작은 그림에 계산한 뒤 늘려 그려서 부드럽고 가볍다. pulse는 피해를 준 순간 */
    static void field(Graphics2D g, double left, double right, int gy, float s, long now, double pulse)
    {
        double width = right - left;
        if (width < 4)
        {
            return;
        }
        double x0 = left - 26 * s;
        double x1 = right + 34 * s;
        double halfH = 40 * s * (1 + 0.15 * pulse);
        int cell = 3;                                                // 그림 한 점이 화면의 3픽셀
        int w = Math.max(2, (int) ((x1 - x0) / cell));
        int h = Math.max(2, (int) (halfH * 2 / cell));
        if (pool == null || pool.getWidth() != w || pool.getHeight() != h)
        {
            pool = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        }
        double time = now / 1000.0;
        for (int j = 0; j < h; j++)
        {
            double v = (j + 0.5) / h * 2 - 1;                        // -1 ~ 1
            for (int i = 0; i < w; i++)
            {
                double px = x0 + i * cell;
                double u = (i + 0.5) / w * 2 - 1;
                double nx = px / (26.0 * s);
                double ny = v * 2.6;                                 // 바닥에 눕힌 것처럼 세로로 눌린 무늬
                // 무늬를 다른 노이즈로 비틀어 소용돌이치게 한다
                double warpX = noise(nx * 0.7 + time * 0.35, ny + 11) - 0.5;
                double warpY = noise(nx * 0.7 - time * 0.28, ny + 29) - 0.5;
                double n = noise(nx + warpX * 2.4 - time * 0.22, ny + warpY * 2.4) * 0.65
                         + noise(nx * 2.3 + warpY * 3, ny * 2.1 + time * 0.5) * 0.35;
                double edge = Math.pow(Math.pow(Math.abs(u), 4) + Math.pow(Math.abs(v), 2), 0.5);
                edge += (noise(nx * 1.4 + time * 0.5, ny * 1.3 - time * 0.3) - 0.5) * 0.75;
                double alpha = 1 - smooth(0.55, 1.0, edge);
                if (alpha <= 0)
                {
                    pool.setRGB(i, j, 0);
                    continue;
                }
                double vein = 1 - smooth(0.0, 0.085, Math.abs(n - 0.5));       // 가느다란 빛줄기
                double rim = smooth(0.4, 0.7, edge) * (1 - smooth(0.75, 0.95, edge));
                double glow = Math.min(1, vein * (0.85 + pulse) + rim * 0.55 + pulse * 0.3);
                int red = mix(mix(14, 74, n), 214, glow);
                int green = mix(mix(2, 14, n), 140, glow);
                int blue = mix(mix(30, 128, n), 255, glow);
                int a = (int) (255 * alpha * Math.min(1, 0.8 + glow * 0.2));
                pool.setRGB(i, j, a << 24 | red << 16 | green << 8 | blue);
            }
        }
        Graphics2D g2 = (Graphics2D) g.create();
        // 바닥에 번지는 은은한 빛
        Graphics2D light = (Graphics2D) g2.create();
        light.translate((x0 + x1) / 2, gy);
        light.scale((x1 - x0) / 2 + 30 * s, halfH + 22 * s);
        light.setPaint(new RadialGradientPaint(0, 0, 1, new float[] { 0.4f, 1f },
                new Color[] { new Color(150, 60, 240, (int) (80 + 90 * pulse)), new Color(150, 60, 240, 0) }));
        light.fill(new Ellipse2D.Double(-1, -1, 2, 2));
        light.dispose();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.drawImage(pool, (int) x0, (int) (gy - halfH), w * cell, h * cell, null);

        // 떠오르는 기포와 불씨
        int motes = (int) (width / (14 * s));
        for (int i = 0; i < motes; i++)
        {
            double k = (time / (1.6 + 0.15 * (i % 5)) + i * 0.618) % 1;
            double px = left + width * ((i * 0.381) % 1) + 10 * s * Math.sin(time + i + k * 4);
            double py = gy + 12 * s * Math.sin(i * 2.4) - k * (70 + 70 * pulse) * s;
            double r = (3.6 - 2.4 * k) * s;
            int a = (int) (230 * Math.sin(Math.PI * k));
            g2.setColor(new Color(170, 90, 250, a / 4));
            g2.fill(new Ellipse2D.Double(px - r * 2.6, py - r * 2.6, r * 5.2, r * 5.2));
            g2.setColor(new Color(225, 185, 255, a));
            g2.fill(new Ellipse2D.Double(px - r, py - r, r * 2, r * 2));
        }
        g2.dispose();
    }

    /* 늪에서 솟아 흐느적거리는 촉수. 유닛을 그린 뒤에 부르며, 몸을 가리지 않게 적과 적 사이와 양 끝에서 솟는다 */
    static void tentacles(Graphics2D g, double left, double right, int gy, float s, long now, int targets, double pulse)
    {
        if (right - left < 60 * s)
        {
            return;
        }
        double time = now / 1000.0;
        for (int i = 0; i <= targets; i++)
        {
            for (int side = -1; side <= 1; side += 2)
            {
                double bx = left + (right - left) * i / targets + side * 11 * s;
                double breathe = 0.75 + 0.25 * Math.sin(time * 1.3 + i * 2.1 + side);
                double length = (side < 0 ? 92 : 62) * s * breathe * (1 + 0.45 * pulse);
                tentacle(g, bx, gy + (side < 0 ? 2 : 9) * s, length, (side < 0 ? 15 : 11) * s, time * 2.0 + i * 1.7 + side, side);
            }
        }
    }

    /* 밑동이 굵고 끝이 가늘어지는 촉수 하나 */
    private static void tentacle(Graphics2D g, double x, double y, double length, double thick, double phase, int curl)
    {
        int n = 18;
        double[] px = new double[n + 1];
        double[] py = new double[n + 1];
        px[0] = x;
        py[0] = y;
        for (int i = 1; i <= n; i++)
        {
            double t = i / (double) n;
            double angle = -Math.PI / 2 + 0.55 * Math.sin(phase - t * 3.4) * t + curl * 1.9 * t * t * t;
            px[i] = px[i - 1] + Math.cos(angle) * length / n;
            py[i] = py[i - 1] + Math.sin(angle) * length / n;
        }
        Path2D body = new Path2D.Double();
        Path2D shine = new Path2D.Double();
        double[] bx = new double[n + 1];
        double[] by = new double[n + 1];
        for (int i = 0; i <= n; i++)
        {
            double dx = px[Math.min(n, i + 1)] - px[Math.max(0, i - 1)];
            double dy = py[Math.min(n, i + 1)] - py[Math.max(0, i - 1)];
            double len = Math.max(0.001, Math.hypot(dx, dy));
            double half = thick / 2 * (1 - i / (double) n) + 0.6;
            double ox = -dy / len * half;
            double oy = dx / len * half;
            bx[i] = px[i] - ox;
            by[i] = py[i] - oy;
            if (i == 0)
            {
                body.moveTo(px[i] + ox, py[i] + oy);
                shine.moveTo(px[i] + ox * 0.45, py[i] + oy * 0.45);
            }
            else
            {
                body.lineTo(px[i] + ox, py[i] + oy);
                shine.lineTo(px[i] + ox * 0.45, py[i] + oy * 0.45);
            }
        }
        for (int i = n; i >= 0; i--)
        {
            body.lineTo(bx[i], by[i]);
        }
        body.closePath();
        g.setPaint(new GradientPaint((float) x, (float) y, new Color(28, 4, 52, 240),
                (float) x, (float) (y - length), new Color(112, 44, 180, 235)));
        g.fill(body);
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(190, 120, 255, 190));
        g.draw(body);
        g.setColor(new Color(235, 205, 255, 120));
        g.draw(shine);
    }

    /* ---- 쇠덫 ---- */

    /* front가 false면 유닛 뒤에 그리는 부분(바닥판과 뒤쪽 턱), true면 앞쪽 턱.
       shut 0은 벌어진 상태, 1은 닫힌 상태 */
    static void trap(Graphics2D g, int x, int gy, float s, double shut, boolean front, long now)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.translate(x, gy + 3 * s);
        g2.scale(s, s);
        double rx = 62 - 8 * shut;
        if (!front)
        {
            g2.setColor(new Color(0, 0, 0, 110));
            g2.fill(new Ellipse2D.Double(-70, -17, 140, 36));
            chain(g2, 64, 4);
            g2.setStroke(new BasicStroke(5f));
            g2.setColor(new Color(0x2E2A28));
            g2.draw(new Ellipse2D.Double(-rx, -13, rx * 2, 26));
            g2.setColor(new Color(0x6E655C));
            g2.fill(new Ellipse2D.Double(-19, -7, 38, 14));          // 밟는 판
            g2.setColor(new Color(0xA89C8C));
            g2.setStroke(new BasicStroke(1.5f));
            g2.draw(new Ellipse2D.Double(-19, -7, 38, 14));
            g2.draw(new Ellipse2D.Double(-9, -3.5, 18, 7));
        }
        double lift = front ? 14 - 70 * shut : -14 - 50 * shut;
        jaw(g2, rx, lift, shut, front);
        if (front)
        {
            for (int side = -1; side <= 1; side += 2)                // 양옆의 용수철 축
            {
                g2.setColor(new Color(0x4A433C));
                g2.fill(new Ellipse2D.Double(side * rx - 8, -8, 16, 16));
                g2.setColor(new Color(0xC8BBA6));
                g2.setStroke(new BasicStroke(1.5f));
                g2.draw(new Ellipse2D.Double(side * rx - 8, -8, 16, 16));
                g2.draw(new Ellipse2D.Double(side * rx - 3, -3, 6, 6));
            }
            double glint = (now % 2200) / 2200.0;                    // 날이 번뜩인다
            if (shut == 0 && glint < 0.18)
            {
                double gx = -rx + rx * 2 * glint / 0.18;
                double gyy = 14 * Math.sqrt(Math.max(0, 1 - gx * gx / (rx * rx))) - 10;
                g2.setColor(new Color(255, 255, 240, (int) (255 * Math.sin(Math.PI * glint / 0.18))));
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine((int) gx - 7, (int) gyy, (int) gx + 7, (int) gyy);
                g2.drawLine((int) gx, (int) gyy - 7, (int) gx, (int) gyy + 7);
            }
        }
        g2.dispose();
    }

    /* 톱니가 난 반원형 턱. lift는 가운데가 바닥에서 벗어난 높이 (음수가 위) */
    private static void jaw(Graphics2D g, double rx, double lift, double shut, boolean front)
    {
        int teeth = 11;
        double tooth = 17 + 6 * shut;
        double dir = -1 + 2 * shut;                                  // 벌어지면 위로, 닫히면 아래(가운데)로 향한다
        if (!front)
        {
            dir = -1 + 1.9 * shut;
        }
        for (int i = 0; i < teeth; i++)
        {
            double a0 = Math.PI * (i + 0.12) / teeth;
            double a1 = Math.PI * (i + 0.88) / teeth;
            double am = Math.PI * (i + 0.5) / teeth;
            double tall = tooth * (i % 2 == 0 ? 1 : 0.72) * (Math.abs(dir) < 0.25 ? 0.25 : dir);
            Path2D t = new Path2D.Double();
            t.moveTo(-rx * Math.cos(a0), lift * Math.sin(a0));
            t.lineTo(-rx * Math.cos(am), lift * Math.sin(am) + tall);
            t.lineTo(-rx * Math.cos(a1), lift * Math.sin(a1));
            t.closePath();
            g.setPaint(new GradientPaint(0, (float) (lift + tall), new Color(0xF2EEE6),
                    0, (float) lift, new Color(0x7A7068)));
            g.fill(t);
            g.setColor(new Color(0x1C1714));
            g.setStroke(new BasicStroke(1f));
            g.draw(t);
        }
        Path2D bar = new Path2D.Double();
        for (int i = 0; i <= 30; i++)
        {
            double a = Math.PI * i / 30;
            double px = -rx * Math.cos(a);
            double py = lift * Math.sin(a);
            if (i == 0)
            {
                bar.moveTo(px, py);
            }
            else
            {
                bar.lineTo(px, py);
            }
        }
        g.setStroke(new BasicStroke(9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0x15110F));
        g.draw(bar);
        g.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(front ? 0x8A8078 : 0x645C55));
        g.draw(bar);
        g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0xD8CFC0));
        g.translate(0, -1.8);
        g.draw(bar);
        g.translate(0, 1.8);
    }

    private static void chain(Graphics2D g, int x, int y)
    {
        g.setStroke(new BasicStroke(2.6f));
        for (int i = 0; i < 5; i++)
        {
            g.setColor(new Color(i % 2 == 0 ? 0x8A8078 : 0x544C45));
            g.draw(new Ellipse2D.Double(x + i * 8, y + i * 1.6, i % 2 == 0 ? 11 : 9, i % 2 == 0 ? 6 : 4));
        }
        g.setColor(new Color(0x6E655C));
        g.fillRect(x + 40, y + 1, 5, 14);                            // 바닥에 박은 말뚝
        g.setColor(new Color(0xB8AC9A));
        g.fillRect(x + 38, y, 9, 4);
    }
}
