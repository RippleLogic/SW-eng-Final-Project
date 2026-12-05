package game;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/* 캐릭터 그림. 이미지 파일 없이 도형으로 그린다.
   좌표계: 발 중앙이 (0,0), 위쪽이 -y, 오른쪽을 바라본다. (적은 호출하는 쪽에서 좌우 반전) */
final class Figures
{
    private Figures()
    {
    }

    /* 그림의 대략적인 키 (좌표 단위) */
    static int heightOf(Combatant u)
    {
        if (u instanceof Paladin)
        {
            return 190;
        }
        if (u instanceof Priest)
        {
            return 200;
        }
        if (u instanceof LightKnight)
        {
            return 190;
        }
        if (u instanceof PartyMember)
        {
            return 180;
        }
        switch (u.getName())
        {
            case "슬라임": case "일반몹2": return 70;
            case "고블린": case "일반몹1": return 130;
            case "오크":   case "일반몹3": return 215;
            default:       return 170;
        }
    }

    static void draw(Graphics2D g, Combatant u, long t)
    {
        g.setStroke(new BasicStroke(2f));
        if (u instanceof Paladin)
        {
            paladin(g);
        }
        else if (u instanceof Priest)
        {
            priest(g, t);
        }
        else if (u instanceof LightKnight)
        {
            knight(g);
        }
        else if (u instanceof PartyMember)
        {
            adventurer(g, u);
        }
        else
        {
            switch (u.getName())
            {
                case "슬라임": case "일반몹2": slime(g, t); break;
                case "고블린": case "일반몹1": goblin(g); break;
                case "오크":   case "일반몹3": orc(g); break;
                default:       generic(g);
            }
        }
    }

    /* ---- 아군 ---- */

    private static void paladin(Graphics2D g)
    {
        Color steelL = new Color(0x9AA6B1);
        Color steelD = new Color(0x363D44);
        part(g, new RoundRectangle2D.Float(-19, -72, 14, 72, 4, 4), steelL, steelD);
        part(g, new RoundRectangle2D.Float(5, -72, 14, 72, 4, 4), steelL, steelD);
        // 철퇴
        g.setColor(new Color(0x4A3A2A));
        g.setStroke(new BasicStroke(5f));
        g.drawLine(-32, -84, -40, -160);
        g.setColor(steelL);
        g.fillOval(-49, -178, 18, 18);
        g.setStroke(new BasicStroke(2f));
        part(g, new RoundRectangle2D.Float(-27, -138, 54, 72, 16, 16), steelL, steelD);
        part(g, new Ellipse2D.Float(-38, -148, 26, 20), steelL, steelD);
        part(g, new Ellipse2D.Float(-13, -170, 26, 30), steelL, steelD);
        g.setColor(Color.BLACK);
        g.fillRect(-9, -157, 18, 3);
        g.setColor(new Color(0x8B1A1A));
        g.fill(poly(-3, -168, 3, -192, 13, -170));
        // 방패
        part(g, new RoundRectangle2D.Float(14, -134, 32, 70, 12, 12), new Color(0xC09A44), new Color(0x6B5220));
        g.setColor(new Color(0x2A1D0A));
        g.setStroke(new BasicStroke(3f));
        g.drawLine(30, -124, 30, -76);
        g.drawLine(20, -108, 40, -108);
    }

    private static void priest(Graphics2D g, long t)
    {
        Color robeL = new Color(0xD9CFB4);
        Color robeD = new Color(0x6E654F);
        part(g, poly(-24, 0, 24, 0, 15, -128, -15, -128), robeL, robeD);
        g.setColor(new Color(0x8B1A1A));
        g.setStroke(new BasicStroke(4f));
        g.drawLine(-19, -50, 19, -50);
        g.setStroke(new BasicStroke(2f));
        part(g, new Ellipse2D.Float(-22, -140, 44, 22), robeL, robeD);
        part(g, new Ellipse2D.Float(-14, -166, 28, 32), robeL, robeD);
        g.setColor(new Color(0x14100D));
        g.fill(new Ellipse2D.Float(-8, -156, 16, 16));
        // 지팡이
        g.setColor(new Color(0x5A4630));
        g.setStroke(new BasicStroke(4f));
        g.drawLine(32, 0, 32, -176);
        float pulse = 0.8f + 0.2f * (float) Math.sin(t / 250.0);
        float r = 22 * pulse;
        g.setPaint(new RadialGradientPaint(32, -184, r, new float[] { 0f, 1f },
                new Color[] { new Color(255, 230, 140, 220), new Color(255, 200, 80, 0) }));
        g.fill(new Ellipse2D.Float(32 - r, -184 - r, r * 2, r * 2));
        g.setColor(new Color(0xFFE9A8));
        g.fillOval(27, -189, 10, 10);
    }

    private static void knight(Graphics2D g)
    {
        // 망토
        g.setColor(new Color(0x6B1D1D));
        g.fill(poly(-16, -130, -40, -62, -12, -60));
        part(g, new RoundRectangle2D.Float(-14, -72, 11, 72, 4, 4), new Color(0x6A6275), new Color(0x2B2733));
        part(g, new RoundRectangle2D.Float(3, -72, 11, 72, 4, 4), new Color(0x6A6275), new Color(0x2B2733));
        // 창
        g.setColor(new Color(0x5A4630));
        g.setStroke(new BasicStroke(3.5f));
        g.drawLine(-26, -60, 62, -168);
        g.setColor(new Color(0xD5D8DD));
        g.fill(poly(58, -156, 74, -182, 64, -164));
        g.setStroke(new BasicStroke(2f));
        part(g, new RoundRectangle2D.Float(-19, -134, 38, 66, 12, 12), new Color(0x7E748C), new Color(0x35303F));
        part(g, new Ellipse2D.Float(-12, -164, 24, 28), new Color(0xA7A9B3), new Color(0x4A4B55));
        g.setColor(Color.BLACK);
        g.fillRect(-2, -152, 14, 3);
        g.setColor(new Color(0x8B1A1A));
        g.fill(poly(-12, -160, -26, -150, -10, -150));
    }

    /* 아직 전용 그림이 없는 직업: 직업마다 색과 소지품이 다른 모험가 */
    private static void adventurer(Graphics2D g, Combatant u)
    {
        Color body;
        Color trim;
        if (u instanceof Berserker)
        {
            body = new Color(0x8A5A32);
            trim = new Color(0xB5322B);
        }
        else if (u instanceof PotionMage)
        {
            body = new Color(0x4F8A4B);
            trim = new Color(0xB8E58A);
        }
        else if (u instanceof TrapHunter)
        {
            body = new Color(0x6B6B3A);
            trim = new Color(0xC9B27A);
        }
        else if (u instanceof PressureTank)
        {
            body = new Color(0x6A2A3A);
            trim = new Color(0xD9603C);
        }
        else if (u instanceof Necromancer)
        {
            body = new Color(0x5A3A7A);
            trim = new Color(0x6FE0D0);
        }
        else
        {
            body = new Color(0x3A3A44);
            trim = new Color(0xC9CDD3);
        }
        Color dark = body.darker().darker();
        part(g, new RoundRectangle2D.Float(-17, -68, 14, 68, 4, 4), body, dark);
        part(g, new RoundRectangle2D.Float(3, -68, 14, 68, 4, 4), body, dark);
        part(g, new RoundRectangle2D.Float(-24, -134, 48, 72, 14, 14), body, dark);
        g.setColor(trim);
        g.setStroke(new BasicStroke(4f));
        g.drawLine(-22, -96, 22, -96);
        g.setStroke(new BasicStroke(2f));
        part(g, new Ellipse2D.Float(-14, -164, 28, 32), new Color(0xD9C3A0), new Color(0x7A6A52));
        part(g, new Ellipse2D.Float(-17, -172, 34, 18), body, dark);
        // 손에 든 물건
        g.setColor(trim);
        g.setStroke(new BasicStroke(4f));
        g.drawLine(30, -70, 30, -150);
        g.fillOval(24, -160, 12, 12);
        g.setStroke(new BasicStroke(2f));
    }

    /* ---- 적 ---- */

    private static void slime(Graphics2D g, long t)
    {
        double wob = Math.sin(t / 220.0) * 3;
        Path2D blob = new Path2D.Double();
        blob.moveTo(-40, 0);
        blob.curveTo(-44, -50 - wob, -20, -74 + wob, 0, -74 + wob);
        blob.curveTo(20, -74 + wob, 44, -50 - wob, 40, 0);
        blob.closePath();
        g.setPaint(new GradientPaint(0, -74, new Color(0x7FD06A), 0, 0, new Color(0x2E6B2A)));
        g.fill(blob);
        g.setColor(new Color(0, 0, 0, 150));
        g.draw(blob);
        g.setColor(new Color(255, 255, 255, 90));
        g.fill(new Ellipse2D.Double(-22, -60 + wob, 18, 10));
        g.setColor(Color.WHITE);
        g.fillOval(-16, -42, 11, 13);
        g.fillOval(5, -42, 11, 13);
        g.setColor(Color.BLACK);
        g.fillOval(-12, -38, 5, 7);
        g.fillOval(9, -38, 5, 7);
    }

    private static void goblin(Graphics2D g)
    {
        Color skinL = new Color(0x78A04A);
        Color skinD = new Color(0x2F4A22);
        part(g, new RoundRectangle2D.Float(-12, -44, 9, 44, 3, 3), skinL, skinD);
        part(g, new RoundRectangle2D.Float(3, -44, 9, 44, 3, 3), skinL, skinD);
        // 단검
        g.setColor(new Color(0xD5D8DD));
        g.setStroke(new BasicStroke(4f));
        g.drawLine(26, -64, 54, -96);
        g.setColor(new Color(0x4A3A2A));
        g.drawLine(22, -60, 28, -66);
        g.setStroke(new BasicStroke(2f));
        part(g, new RoundRectangle2D.Float(-18, -92, 36, 52, 14, 14), new Color(0x6B5233), new Color(0x2E2314));
        g.setColor(skinL.darker());
        g.fill(poly(-17, -112, -46, -126, -16, -122));
        g.fill(poly(17, -112, 46, -126, 16, -122));
        part(g, new Ellipse2D.Float(-19, -134, 38, 40), skinL, skinD);
        g.setColor(new Color(0xFFE066));
        g.fillOval(-12, -118, 9, 9);
        g.fillOval(3, -118, 9, 9);
        g.setColor(Color.BLACK);
        g.fillOval(-9, -116, 3, 6);
        g.fillOval(6, -116, 3, 6);
    }

    private static void orc(Graphics2D g)
    {
        Color skinL = new Color(0x6C8550);
        Color skinD = new Color(0x26331C);
        part(g, new RoundRectangle2D.Float(-28, -86, 22, 86, 6, 6), new Color(0x4A3A2A), new Color(0x1E1710));
        part(g, new RoundRectangle2D.Float(6, -86, 22, 86, 6, 6), new Color(0x4A3A2A), new Color(0x1E1710));
        // 도끼
        g.setColor(new Color(0x4A3A2A));
        g.setStroke(new BasicStroke(6f));
        g.drawLine(48, -60, 48, -214);
        g.setStroke(new BasicStroke(2f));
        part(g, poly(48, -208, 84, -198, 84, -164, 48, -172), new Color(0xB4B8BF), new Color(0x4C5057));
        part(g, new RoundRectangle2D.Float(-42, -178, 84, 100, 26, 26), skinL, skinD);
        part(g, new RoundRectangle2D.Float(-58, -172, 20, 82, 10, 10), skinL, skinD);
        part(g, new RoundRectangle2D.Float(32, -172, 20, 72, 10, 10), skinL, skinD);
        // 가죽 갑옷
        g.setColor(new Color(0x3A2C1E));
        g.fill(new RoundRectangle2D.Float(-30, -150, 60, 40, 12, 12));
        part(g, new Ellipse2D.Float(-15, -208, 30, 34), skinL, skinD);
        g.setColor(new Color(0xF2EBD0));
        g.fill(poly(-9, -182, -6, -194, -3, -182));
        g.fill(poly(3, -182, 6, -194, 9, -182));
        g.setColor(new Color(0xFF5A3C));
        g.fillOval(-9, -198, 6, 6);
        g.fillOval(3, -198, 6, 6);
    }

    private static void generic(Graphics2D g)
    {
        part(g, new RoundRectangle2D.Float(-22, -140, 44, 140, 16, 16), new Color(0x888888), new Color(0x333333));
    }

    /* ---- 도구 ---- */

    private static void part(Graphics2D g, Shape s, Color light, Color dark)
    {
        Rectangle2D r = s.getBounds2D();
        g.setPaint(new GradientPaint((float) r.getMinX(), 0, light, (float) r.getMaxX(), 0, dark));
        g.fill(s);
        g.setColor(new Color(0, 0, 0, 170));
        g.draw(s);
    }

    private static Path2D poly(float... p)
    {
        Path2D path = new Path2D.Float();
        path.moveTo(p[0], p[1]);
        for (int i = 2; i < p.length; i += 2)
        {
            path.lineTo(p[i], p[i + 1]);
        }
        path.closePath();
        return path;
    }
}
