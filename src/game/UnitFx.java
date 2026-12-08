package game;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/* 유닛에 붙어 다니는 그림: 상태 효과 아이콘, 몸에 걸린 효과, 다락방 의사의 물약, 심연체의 장판, 버서커의 분노. */
final class UnitFx
{
    private static BufferedImage rageBuffer = null;

    private UnitFx()
    {
    }

    private static Color alpha(Color c, int a)
    {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    /* ---- 상태 아이콘 ---- */

    static Color colorOf(StatusEffect.Type t)
    {
        switch (t)
        {
            case STUN:            return new Color(0xFFE066);
            case ATTACK_DOWN:     return new Color(0x7FB2F0);
            case ATTACK_NULLIFY:  return new Color(0xC9D1DA);
            case INTELLIGENCE_UP: return new Color(0x6FC8FF);
            case DAMAGE_UP:       return new Color(0xFF9A3C);
            case SKILL_BOOST:     return new Color(0xFFD35A);
            case POISON:          return new Color(0x8BE04A);
            case TRAP:            return new Color(0xD9B48A);
            case BAIT:            return new Color(0xFF8FD0);
            case FEAR:            return new Color(0xC08CFF);
            case UNTARGETABLE:    return new Color(0xA8E6E0);
            case IMPRISON:        return new Color(0xB8B8C4);
            case MARK:            return new Color(0xFF5A4A);
            default:              return new Color(0xF2EBDD);     // 선고
        }
    }

    /* (cx, cy)를 가운데로 size 크기의 상태 아이콘을 그린다 */
    static void icon(Graphics2D g, StatusEffect.Type t, double cx, double cy, double size)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.translate(cx, cy);
        g2.scale(size / 20.0, size / 20.0);         // 아래 좌표는 -10 ~ 10
        g2.setColor(colorOf(t));
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (t)
        {
            case STUN:
                star(g2, 0, 0, 10, 4, 5);
                break;
            case ATTACK_DOWN:          // 부러진 칼과 아래 화살표
                line(g2, -8, -8, -1, -1);
                line(g2, -8, -2, -2, -8);
                line(g2, 4, -6, 4, 6);
                tri(g2, 0, 3, 8, 3, 4, 9);
                break;
            case ATTACK_NULLIFY:       // 방패에 가로줄
                g2.draw(shield());
                line(g2, -4, 0, 4, 0);
                break;
            case INTELLIGENCE_UP:      // 반짝임과 위 화살표
                star(g2, -3, -1, 8, 2.2, 4);
                tri(g2, 3, 5, 10, 5, 6.5, 0);
                line(g2, 6.5, 5, 6.5, 9);
                break;
            case DAMAGE_UP:            // 칼과 위 화살표
                line(g2, -7, 8, 1, -8);
                line(g2, -8, 2, -1, 6);
                tri(g2, 2, 1, 10, 1, 6, -5);
                line(g2, 6, 1, 6, 8);
                break;
            case SKILL_BOOST:
                star(g2, 0, 0, 10, 2.6, 4);
                break;
            case POISON:               // 물방울
                Path2D drop = new Path2D.Double();
                drop.moveTo(0, -10);
                drop.curveTo(3, -4, 7, -1, 7, 3);
                drop.curveTo(7, 12, -7, 12, -7, 3);
                drop.curveTo(-7, -1, -3, -4, 0, -10);
                g2.fill(drop);
                g2.setColor(new Color(0, 0, 0, 150));
                g2.fill(new Ellipse2D.Double(-3.5, 1, 2.8, 2.8));
                g2.fill(new Ellipse2D.Double(1, 4, 2.2, 2.2));
                break;
            case TRAP:                 // 톱니 덫
                g2.draw(new Arc2D.Double(-9, -9, 18, 18, 180, 180, Arc2D.OPEN));
                line(g2, -9, 0, 9, 0);
                for (int i = -8; i < 8; i += 4)
                {
                    tri(g2, i, 0, i + 4, 0, i + 2, -7);
                }
                break;
            case BAIT:                 // 낚싯바늘
                line(g2, 2, -9, 2, 3);
                g2.draw(new Arc2D.Double(-6, -2, 8, 10, 180, 180, Arc2D.OPEN));
                line(g2, -6, 3, -6, -1);
                g2.draw(new Ellipse2D.Double(0, -10, 4, 3));
                break;
            case FEAR:                 // 놀란 눈
                g2.draw(new Ellipse2D.Double(-10, -6, 9, 11));
                g2.draw(new Ellipse2D.Double(1, -6, 9, 11));
                g2.fill(new Ellipse2D.Double(-7, -2, 3, 3));
                g2.fill(new Ellipse2D.Double(4, -2, 3, 3));
                line(g2, -5, 9, 5, 9);
                break;
            case UNTARGETABLE:         // 감은 눈에 빗금
                g2.draw(new Arc2D.Double(-9, -9, 18, 13, 200, 140, Arc2D.OPEN));
                line(g2, -5, 3, -7, 7);
                line(g2, 0, 4, 0, 8);
                line(g2, 5, 3, 7, 7);
                line(g2, -8, 8, 8, -8);
                break;
            case IMPRISON:             // 쇠창살
                g2.draw(new Rectangle2D.Double(-9, -9, 18, 18));
                line(g2, -3, -9, -3, 9);
                line(g2, 3, -9, 3, 9);
                break;
            case MARK:                 // 조준점
                g2.draw(new Ellipse2D.Double(-7, -7, 14, 14));
                line(g2, 0, -10, 0, -4);
                line(g2, 0, 4, 0, 10);
                line(g2, -10, 0, -4, 0);
                line(g2, 4, 0, 10, 0);
                break;
            default:                   // 선고: 해골
                g2.fill(new Ellipse2D.Double(-8, -10, 16, 14));
                g2.fill(new Rectangle2D.Double(-4.5, 1, 9, 7));
                g2.setColor(new Color(0x1A1010));
                g2.fill(new Ellipse2D.Double(-5.5, -5, 4.5, 4.5));
                g2.fill(new Ellipse2D.Double(1, -5, 4.5, 4.5));
                line(g2, -1.5, 5, -1.5, 8);
                line(g2, 1.5, 5, 1.5, 8);
                break;
        }
        g2.dispose();
    }

    private static void line(Graphics2D g, double x1, double y1, double x2, double y2)
    {
        g.draw(new Line2D.Double(x1, y1, x2, y2));
    }

    private static void tri(Graphics2D g, double x1, double y1, double x2, double y2, double x3, double y3)
    {
        Path2D p = new Path2D.Double();
        p.moveTo(x1, y1);
        p.lineTo(x2, y2);
        p.lineTo(x3, y3);
        p.closePath();
        g.fill(p);
    }

    private static void star(Graphics2D g, double cx, double cy, double outer, double inner, int points)
    {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < points * 2; i++)
        {
            double a = -Math.PI / 2 + i * Math.PI / points;
            double r = i % 2 == 0 ? outer : inner;
            double x = cx + r * Math.cos(a);
            double y = cy + r * Math.sin(a);
            if (i == 0)
            {
                p.moveTo(x, y);
            }
            else
            {
                p.lineTo(x, y);
            }
        }
        p.closePath();
        g.fill(p);
    }

    private static Path2D shield()
    {
        Path2D p = new Path2D.Double();
        p.moveTo(-8, -8);
        p.lineTo(8, -8);
        p.lineTo(8, 0);
        p.curveTo(7, 6, 3, 8, 0, 10);
        p.curveTo(-3, 8, -7, 6, -8, 0);
        p.closePath();
        return p;
    }

    /* ---- 몸에 걸려 있는 효과 ---- */

    /* 발밑 (x, gy)에 서 있는 키 h의 유닛 위에, 걸려 있는 효과를 계속 보여 준다 */
    static void worn(Graphics2D g, EffectsView has, int x, int gy, int h, float s, long now)
    {
        int mid = gy - h / 2;
        // 강화는 주황·파랑 갈매기가 올라가고, 약화는 파란 갈매기가 내려간다
        if (has.has(StatusEffect.Type.DAMAGE_UP))
        {
            chevrons(g, x - (int) (34 * s), gy, h, colorOf(StatusEffect.Type.DAMAGE_UP), true, now);
        }
        if (has.has(StatusEffect.Type.INTELLIGENCE_UP) || has.has(StatusEffect.Type.SKILL_BOOST))
        {
            chevrons(g, x + (int) (34 * s), gy, h, colorOf(StatusEffect.Type.INTELLIGENCE_UP), true, now + 450);
        }
        if (has.has(StatusEffect.Type.ATTACK_DOWN))
        {
            chevrons(g, x + (int) (26 * s), gy, h, colorOf(StatusEffect.Type.ATTACK_DOWN), false, now);
        }
        if (has.has(StatusEffect.Type.ATTACK_NULLIFY))
        {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(x, mid);
            g2.setColor(new Color(200, 210, 225, 70));
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f,
                    new float[] { 10f, 9f }, (now / 40) % 19));
            g2.draw(new Ellipse2D.Double(-46 * s, -h * 0.56, 92 * s, h * 1.12));
            g2.dispose();
        }
        if (has.has(StatusEffect.Type.IMPRISON))
        {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setStroke(new BasicStroke(4f * s, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(new Color(150, 150, 165, 210));
            int half = (int) (46 * s);
            for (int i = -half; i <= half; i += half / 2)
            {
                g2.drawLine(x + i, gy - h - 4, x + i, gy + 2);
            }
            g2.drawLine(x - half, gy - h - 4, x + half, gy - h - 4);
            g2.drawLine(x - half, gy + 2, x + half, gy + 2);
            g2.dispose();
        }
        if (has.has(StatusEffect.Type.MARK))
        {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.translate(x, mid);
            g2.rotate(now / 900.0);
            double r = (26 + 3 * Math.sin(now / 140.0)) * s;
            g2.setColor(new Color(255, 70, 55, 220));
            g2.setStroke(new BasicStroke(3f));
            for (int i = 0; i < 4; i++)
            {
                g2.draw(new Arc2D.Double(-r, -r, r * 2, r * 2, i * 90 + 15, 60, Arc2D.OPEN));
                g2.rotate(Math.PI / 2);
                line(g2, r * 0.6, 0, r * 1.35, 0);
            }
            g2.dispose();
        }
        // 미끼와 선고는 머리 위에 크게 매달아 둔다
        if (has.has(StatusEffect.Type.BAIT))
        {
            double swing = Math.sin(now / 320.0);
            int ix = x + (int) (8 * swing);
            int iy = gy - h - (int) (10 * s);
            g.setColor(new Color(255, 200, 230, 120));
            g.setStroke(new BasicStroke(1.5f));
            g.drawLine(x, iy - (int) (46 * s), ix, iy - (int) (12 * s));
            bubble(g, StatusEffect.Type.BAIT, ix, iy, (int) (30 * s));
        }
        if (has.has(StatusEffect.Type.SENTENCE))
        {
            bubble(g, StatusEffect.Type.SENTENCE, x, gy - h - (int) (12 * s) + (int) (4 * Math.sin(now / 240.0)), (int) (30 * s));
        }
    }

    /* 효과가 있는지만 묻는 창구 */
    interface EffectsView
    {
        boolean has(StatusEffect.Type type);
    }

    private static void chevrons(Graphics2D g, int x, int gy, int h, Color color, boolean up, long now)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setStroke(new BasicStroke(3.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 3; i++)
        {
            double k = (now / 1300.0 + i / 3.0) % 1;
            int y = (int) (up ? gy - 10 - k * h * 0.75 : gy - 10 - (1 - k) * h * 0.75);
            g2.setColor(alpha(color, (int) (230 * Math.sin(Math.PI * k))));
            int d = up ? -7 : 7;
            g2.drawPolyline(new int[] { x - 8, x, x + 8 }, new int[] { y, y + d, y }, 3);
        }
        g2.dispose();
    }

    /* 어두운 원 위에 아이콘 */
    static void bubble(Graphics2D g, StatusEffect.Type t, int cx, int cy, int size)
    {
        Color c = colorOf(t);
        g.setColor(new Color(15, 10, 12, 215));
        g.fillOval(cx - size / 2, cy - size / 2, size, size);
        g.setColor(c);
        g.setStroke(new BasicStroke(2f));
        g.drawOval(cx - size / 2, cy - size / 2, size, size);
        icon(g, t, cx, cy, size * 0.64);
    }

    /* 효과가 새로 걸리는 순간: 아이콘이 크게 나타났다가 떠오르며 사라진다. age는 걸린 지 지난 시간 */
    static void pop(Graphics2D g, StatusEffect.Type t, int cx, int cy, long age)
    {
        if (age < 0 || age > 800)
        {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        float a = age < 450 ? 1f : 1f - (age - 450) / 350f;
        g2.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, a)));
        double grow = age < 160 ? 1.8 - 0.8 * age / 160.0 : 1.0;
        bubble(g2, t, cx, cy - (int) (age * 0.04), (int) (46 * grow));
        g2.dispose();
    }

    /* ---- 다락방 의사의 물약 ---- */

    static Color potionColor(PotionMage.Potion p)
    {
        switch (p)
        {
            case HEAL:        return new Color(0x4FD07A);
            case CLEANSE:     return new Color(0xBFEFF0);
            case ATTACK_UP:   return new Color(0xFF9A3C);
            case DAMAGE:      return new Color(0xA86BF0);
            case STUN:        return new Color(0xFFD83A);
            case ATTACK_DOWN: return new Color(0x4C86E0);
            default:          return new Color(0x93C42E);
        }
    }

    /* 머리 위 구슬 한 칸. potion이 null이면 빈 칸. next면 다음에 던질 물약 */
    static void orb(Graphics2D g, PotionMage.Potion potion, int cx, int cy, int size, boolean next, long now)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        double r = size / 2.0;
        if (potion == null)
        {
            g2.setColor(new Color(10, 8, 12, 110));
            g2.fill(new Ellipse2D.Double(cx - r * 0.7, cy - r * 0.7, r * 1.4, r * 1.4));
            g2.setColor(new Color(220, 210, 190, 110));
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[] { 4f, 4f }, 0f));
            g2.draw(new Ellipse2D.Double(cx - r * 0.7, cy - r * 0.7, r * 1.4, r * 1.4));
            g2.dispose();
            return;
        }
        Color c = potionColor(potion);
        float glow = (float) (r * (next ? 1.9 + 0.2 * Math.sin(now / 180.0) : 1.5));
        g2.setPaint(new RadialGradientPaint(cx, cy, glow, new float[] { 0f, 1f },
                new Color[] { alpha(c, 150), alpha(c, 0) }));
        g2.fill(new Ellipse2D.Double(cx - glow, cy - glow, glow * 2, glow * 2));
        g2.setPaint(new RadialGradientPaint((float) (cx - r * 0.3), (float) (cy - r * 0.35), (float) (r * 1.5),
                new float[] { 0f, 0.6f, 1f }, new Color[] { Color.WHITE, c, c.darker().darker() }));
        g2.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g2.setStroke(new BasicStroke(next ? 2.5f : 1.5f));
        g2.setColor(next ? new Color(0xFFF2C8) : new Color(20, 14, 10, 200));
        g2.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));

        g2.translate(cx, cy);
        g2.scale(r / 10.0, r / 10.0);
        g2.setColor(new Color(25, 18, 22, 230));
        g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        switch (potion)
        {
            case HEAL:                 // 십자
                g2.fill(new Rectangle2D.Double(-2, -6, 4, 12));
                g2.fill(new Rectangle2D.Double(-6, -2, 12, 4));
                break;
            case CLEANSE:
                star(g2, 0, 0, 7, 2, 4);
                break;
            case ATTACK_UP:
                tri(g2, -6, 0, 6, 0, 0, -7);
                g2.fill(new Rectangle2D.Double(-2, 0, 4, 6));
                break;
            case DAMAGE:               // 번개
                Path2D bolt = new Path2D.Double();
                bolt.moveTo(2, -8);
                bolt.lineTo(-5, 1);
                bolt.lineTo(0, 1);
                bolt.lineTo(-2, 8);
                bolt.lineTo(5, -1);
                bolt.lineTo(0, -1);
                bolt.closePath();
                g2.fill(bolt);
                break;
            case STUN:
                star(g2, 0, 0, 7, 3, 5);
                break;
            case ATTACK_DOWN:
                tri(g2, -6, 0, 6, 0, 0, 7);
                g2.fill(new Rectangle2D.Double(-2, -6, 4, 6));
                break;
            default:                   // 중독: 방울 셋
                g2.fill(new Ellipse2D.Double(-6, 0, 6, 6));
                g2.fill(new Ellipse2D.Double(1, -1, 5, 5));
                g2.fill(new Ellipse2D.Double(-2, -7, 5, 5));
                break;
        }
        g2.dispose();
    }

    /* ---- 버서커의 분노 ---- */

    /* 뒤에서 타오르는 붉은 기운. rage는 잃은 체력의 비율 0~1 */
    static void rageAura(Graphics2D g, int x, int gy, int h, float s, double rage, long now)
    {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.translate(x, gy - h * 0.45);
        double pulse = 1 + (0.03 + 0.07 * rage) * Math.sin(now / (260 - 170 * rage));
        g2.scale(0.65 * pulse, pulse);
        float r = h * 0.72f;
        g2.setPaint(new RadialGradientPaint(0, 0, r, new float[] { 0f, 0.55f, 1f },
                new Color[] { new Color(255, 45, 20, (int) (210 * rage)), new Color(190, 10, 10, (int) (140 * rage)),
                              new Color(120, 0, 0, 0) }));
        g2.fill(new Ellipse2D.Float(-r, -r, r * 2, r * 2));
        g2.dispose();
        int sparks = (int) (16 * rage);
        for (int i = 0; i < sparks; i++)
        {
            double k = (now / (900.0 + 90 * (i % 4)) + i * 0.37) % 1;
            int px = x + (int) (40 * s * Math.sin(i * 2.4));
            int py = gy - (int) (k * h * 1.1);
            int size = 2 + i % 3;
            g.setColor(new Color(255, 60 + (int) (110 * (1 - k)), 30, (int) (235 * (1 - k))));
            g.fillOval(px - size, py - size, size * 2, size * 3);
        }
    }

    /* 그림 자체를 붉게 물들여 그린다. g는 발 중앙이 (0,0)인 좌표 */
    static void rageFigure(Graphics2D g, Combatant c, long now, double rage)
    {
        double beat = rage > 0.5 ? 0.08 * Math.sin(now / 130.0) : 0;
        tinted(g, c, now, new Color(215, 15, 0, (int) (255 * Math.max(0, Math.min(0.55, rage * 0.6 + beat)))));
    }

    /* 그림의 칠해진 부분에만 색을 덧입혀 그린다. g는 발 중앙이 (0,0)인 좌표 */
    static void tinted(Graphics2D g, Combatant c, long now, Color color)
    {
        double k = Math.sqrt(Math.abs(g.getTransform().getDeterminant()));
        int w = (int) Math.ceil(440 * k);
        int h = (int) Math.ceil(400 * k);
        if (rageBuffer == null || rageBuffer.getWidth() != w || rageBuffer.getHeight() != h)
        {
            rageBuffer = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB);
        }
        Graphics2D b = rageBuffer.createGraphics();
        b.setComposite(AlphaComposite.Clear);
        b.fillRect(0, 0, w, h);
        b.setComposite(AlphaComposite.SrcOver);
        b.setRenderingHints(g.getRenderingHints());
        b.scale(k, k);
        b.translate(220, 360);
        Figures.draw(b, c, now);
        b.setComposite(AlphaComposite.SrcAtop);
        b.setColor(color);
        b.fillRect(-220, -360, 440, 400);
        b.dispose();
        g.drawImage(rageBuffer, -220, -360, 440, 400, null);
    }
}
