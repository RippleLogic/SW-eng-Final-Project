package game;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/* 전투 중에 잠깐 나타나는 효과들. 좌표는 효과를 만들 때 정해 두고, 지난 시간의 비율(0~1)로 그린다.
   그림 파일 없이 도형으로만 그린다. */
final class BattleFx
{
    private interface Painter
    {
        void paint(Graphics2D g, double k);
    }

    private static class Effect
    {
        final long start;
        final int length;
        final Painter painter;

        Effect(long start, int length, Painter painter)
        {
            this.start = start;
            this.length = length;
            this.painter = painter;
        }
    }

    private final List<Effect> effects = new ArrayList<>();
    private final Random random = new Random();

    void clear()
    {
        effects.clear();
    }

    void paint(Graphics2D g, long now)
    {
        effects.removeIf(e -> now > e.start + e.length);
        for (Effect e : effects)
        {
            if (now >= e.start)
            {
                Graphics2D g2 = (Graphics2D) g.create();
                e.painter.paint(g2, (now - e.start) / (double) e.length);
                g2.dispose();
            }
        }
    }

    private void add(long start, int length, Painter painter)
    {
        effects.add(new Effect(start, length, painter));
    }

    private static Color fade(Color c, double alpha)
    {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (255 * Math.max(0, Math.min(1, alpha))));
    }

    /* 처음과 끝에서 흐려진다 */
    private static double swell(double k)
    {
        return Math.sin(Math.PI * Math.max(0, Math.min(1, k)));
    }

    /* ---- 속성별 기술 효과. (x, foot)은 대상의 발밑, h는 대상의 키 ---- */

    /* 성: 하늘에서 내려오는 빛기둥과 떠오르는 빛 조각 */
    void holy(long start, int x, int foot, int h)
    {
        Color light = new Color(0xFFE39A);
        add(start, 700, (g, k) ->
        {
            int w = (int) (h * 0.42 * Math.min(1, k * 4));
            g.setPaint(new GradientPaint(x, 0, fade(light, 0), x, foot, fade(light, 0.75 * swell(k))));
            g.fillRect(x - w / 2, 0, w, foot);
            g.setColor(fade(Color.WHITE, 0.85 * swell(k)));
            g.fillRect(x - w / 8, 0, w / 4, foot);
            g.setColor(fade(light, swell(k)));
            g.setStroke(new BasicStroke(3f));
            g.draw(new Ellipse2D.Double(x - w * 0.8, foot - w * 0.18, w * 1.6, w * 0.36));
        });
        sparks(start + 120, x, foot - h / 3, light, 12, -90);
    }

    /* 암: 안쪽으로 감겨 드는 보라색 소용돌이 */
    void dark(long start, int x, int foot, int h)
    {
        Color violet = new Color(0xA877F0);
        add(start, 750, (g, k) ->
        {
            double cy = foot - h * 0.5;
            double r = h * 0.45 * (1 - 0.65 * k);
            g.setColor(fade(new Color(20, 0, 40), 0.6 * swell(k)));
            g.fill(new Ellipse2D.Double(x - r, cy - r, r * 2, r * 2));
            for (int i = 0; i < 4; i++)
            {
                double rr = r * (1.15 - i * 0.2);
                g.setColor(fade(violet, swell(k)));
                g.setStroke(new BasicStroke(6f - i, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Arc2D.Double(x - rr, cy - rr, rr * 2, rr * 2, i * 90 + k * 620, 110, Arc2D.OPEN));
            }
        });
    }

    /* 인간: 크게 두 번 긋는 칼자국 */
    void slashes(long start, int x, int foot, int h)
    {
        slash(start, x, foot - h / 2, h * 0.55, 1);
        slash(start + 110, x, foot - h / 2, h * 0.55, -1);
    }

    /* 칼자국 하나. dir이 1이면 왼쪽 위에서, -1이면 오른쪽 위에서 긋는다 */
    void slash(long start, int x, int y, double size, int dir)
    {
        add(start, 300, (g, k) ->
        {
            double reach = Math.min(1, k * 2.5);
            double x0 = x - dir * size / 2;
            double y0 = y - size / 2;
            double x1 = x0 + dir * size * reach;
            double y1 = y0 + size * reach;
            Path2D blade = new Path2D.Double();
            blade.moveTo(x0, y0);
            blade.quadTo((x0 + x1) / 2 + dir * 18, (y0 + y1) / 2 - 18, x1, y1);
            blade.quadTo((x0 + x1) / 2 + dir * 4, (y0 + y1) / 2 - 4, x0, y0);
            g.setColor(fade(new Color(0xFF5038), 1 - k));
            g.setStroke(new BasicStroke(5f));
            g.draw(blade);
            g.setColor(fade(Color.WHITE, 1 - k));
            g.fill(blade);
        });
    }

    /* 적의 전체 공격: 바닥을 따라 퍼지는 붉은 충격파 */
    void shockwave(long start, int fromX, int toX, int floor)
    {
        add(start, 520, (g, k) ->
        {
            double head = fromX + (toX - fromX) * k;
            double dir = Math.signum(toX - fromX);
            for (int i = 0; i < 7; i++)
            {
                double x = head - dir * i * 26;
                if ((x - fromX) * dir < 0)
                {
                    break;      // 아직 출발점 뒤쪽이면 그리지 않는다
                }
                double h = (95 - i * 11) * (1 - k * 0.45);
                Path2D spike = new Path2D.Double();
                spike.moveTo(x - 17, floor + 6);
                spike.lineTo(x + dir * 10, floor - h);
                spike.lineTo(x + 15, floor + 6);
                spike.closePath();
                g.setColor(fade(new Color(0xC8281C), (0.9 - i * 0.11) * (1 - k * 0.4)));
                g.fill(spike);
                g.setColor(fade(new Color(0xFFC08A), (0.9 - i * 0.12) * (1 - k)));
                g.setStroke(new BasicStroke(2f));
                g.draw(spike);
            }
        });
    }

    /* ---- 날아가는 것 ---- */

    void arrow(long start, int x0, int y0, int x1, int y1)
    {
        add(start, 240, (g, k) ->
        {
            double x = x0 + (x1 - x0) * k;
            double y = y0 + (y1 - y0) * k - 40 * swell(k);
            double angle = Math.atan2(y1 - y0 - 40 * Math.PI * Math.cos(Math.PI * k), x1 - x0);
            g.translate(x, y);
            g.rotate(angle);
            g.setColor(fade(Color.WHITE, 0.35));
            g.fillRect(-70, -1, 45, 2);
            g.setColor(new Color(0x8A6038));
            g.setStroke(new BasicStroke(4f));
            g.drawLine(-28, 0, 8, 0);
            g.setColor(new Color(0xE8E8E8));
            g.fillPolygon(new int[] { 18, 6, 6 }, new int[] { 0, -6, 6 }, 3);
            g.setColor(new Color(0xB5322B));
            g.fillPolygon(new int[] { -22, -32, -32 }, new int[] { 0, -7, 7 }, 3);
        });
    }

    /* 마법 구슬 */
    void orb(long start, int x0, int y0, int x1, int y1, Color color)
    {
        add(start, 280, (g, k) ->
        {
            for (int i = 5; i >= 0; i--)
            {
                double t = Math.max(0, k - i * 0.055);
                double x = x0 + (x1 - x0) * t;
                double y = y0 + (y1 - y0) * t - 30 * swell(t);
                double r = 13 - i * 1.8;
                g.setColor(fade(color, 0.9 - i * 0.14));
                g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
                if (i == 0)
                {
                    g.setColor(Color.WHITE);
                    g.fill(new Ellipse2D.Double(x - 5, y - 5, 10, 10));
                }
            }
        });
        sparks(start + 280, x1, y1, color, 10, 0);
    }

    /* 포물선으로 날아가 깨지는 물약병 */
    void flask(long start, int x0, int y0, int x1, int y1, Color liquid)
    {
        add(start, 340, (g, k) ->
        {
            g.translate(x0 + (x1 - x0) * k, y0 + (y1 - y0) * k - 150 * swell(k));
            g.rotate(k * 9);
            g.setColor(liquid);
            g.fillOval(-11, -8, 22, 22);
            g.setColor(new Color(0xD8E4EC));
            g.setStroke(new BasicStroke(2f));
            g.drawOval(-11, -8, 22, 22);
            g.fillRect(-4, -16, 8, 9);
        });
        sparks(start + 340, x1, y1, liquid, 18, 0);
    }

    /* ---- 맞거나 회복할 때 ---- */

    /* 사방으로 튀는 조각. lift가 음수면 위로 몰려 떠오른다 */
    void sparks(long start, int x, int y, Color color, int count, int lift)
    {
        double[][] parts = new double[count][3];
        for (double[] p : parts)
        {
            double angle = random.nextDouble() * Math.PI * 2;
            double speed = 25 + random.nextDouble() * 55;
            p[0] = Math.cos(angle) * speed;
            p[1] = Math.sin(angle) * speed * (lift == 0 ? 1 : 0.4) + lift;
            p[2] = 2 + random.nextDouble() * 4;
        }
        add(start, 520, (g, k) ->
        {
            g.setColor(fade(color, 1 - k));
            for (double[] p : parts)
            {
                double px = x + p[0] * k;
                double py = y + p[1] * k + (lift == 0 ? 70 * k * k : 0);
                g.fill(new Ellipse2D.Double(px - p[2], py - p[2], p[2] * 2, p[2] * 2));
            }
        });
    }

    /* 체력 회복(초록)이나 마나 회복(파랑): 떠오르는 십자 */
    void restore(long start, int x, int foot, int h, Color color)
    {
        for (int i = 0; i < 6; i++)
        {
            int px = x + random.nextInt(81) - 40;
            int py = foot - h / 4 - random.nextInt(h / 2 + 1);
            int size = 4 + random.nextInt(4);
            add(start + i * 70, 650, (g, k) ->
            {
                int y = py - (int) (50 * k);
                g.setColor(fade(color, swell(k)));
                g.fillRect(px - size, y - size / 3, size * 2, Math.max(2, size * 2 / 3));
                g.fillRect(px - size / 3, y - size, Math.max(2, size * 2 / 3), size * 2);
            });
        }
    }

    /* 방어도를 얻을 때: 앞을 가리는 방패 */
    void shield(long start, int x, int y)
    {
        add(start, 650, (g, k) ->
        {
            double size = 38 + 10 * Math.min(1, k * 3);
            Path2D s = new Path2D.Double();
            s.moveTo(x - size, y - size);
            s.lineTo(x + size, y - size);
            s.quadTo(x + size, y + size * 0.5, x, y + size * 1.2);
            s.quadTo(x - size, y + size * 0.5, x - size, y - size);
            g.setColor(fade(new Color(0x7FB4E8), 0.3 * swell(k)));
            g.fill(s);
            g.setColor(fade(new Color(0xCFE6FF), swell(k)));
            g.setStroke(new BasicStroke(3f));
            g.draw(s);
        });
    }

    /* 승리 보상: 위로 솟았다가 떨어지는 금화 */
    void coins(long start, int x, int y, int count)
    {
        for (int i = 0; i < count; i++)
        {
            double vx = random.nextDouble() * 420 - 210;
            double vy = -(220 + random.nextDouble() * 260);
            double phase = random.nextDouble() * 6;
            add(start + random.nextInt(250), 1300, (g, k) ->
            {
                g.setComposite(AlphaComposite.SrcOver.derive((float) Math.max(0, Math.min(1, 3 * (1 - k)))));
                double px = x + vx * k;
                double py = y + vy * k + 620 * k * k;
                double w = 4 + 10 * Math.abs(Math.cos(phase + k * 11));     // 돌면서 납작해 보인다
                g.setColor(new Color(0xF2C94C));
                g.fill(new Ellipse2D.Double(px - w / 2, py - 8, w, 16));
                g.setColor(new Color(0x8A6A1C));
                g.setStroke(new BasicStroke(1.5f));
                g.draw(new Ellipse2D.Double(px - w / 2, py - 8, w, 16));
            });
        }
    }

    /* 방어도가 다 깎였을 때: 흩어지는 쇳조각 */
    void shatter(long start, int x, int y)
    {
        for (int i = 0; i < 10; i++)
        {
            double vx = random.nextDouble() * 160 - 80;
            double vy = random.nextDouble() * -90 - 10;
            double spin = random.nextDouble() * 10 - 5;
            add(start, 620, (g, k) ->
            {
                g.setComposite(AlphaComposite.SrcOver.derive((float) Math.max(0, 1 - k)));
                g.translate(x + vx * k, y + vy * k + 170 * k * k);
                g.rotate(spin * k);
                g.setColor(new Color(0xAFC0CC));
                g.fillPolygon(new int[] { -9, 8, -2 }, new int[] { -6, -2, 10 }, 3);
            });
        }
    }
}
