package game;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;

/* 일러스트의 무기에 맞춘 타격 효과. 맞는 순간에 대상 위에 그린다. */
final class WeaponFx
{
    enum Kind
    {
        HAMMER,     // 성기사의 망치
        LIGHT,      // 수호자의 등불
        SPEAR,      // 발키리의 창
        AXE,        // 버서커의 도끼, 집행관
        SPLASH,     // 다락방 의사의 물약
        ARROW,      // 추격자의 활, 석궁
        ANCHOR,     // 심연체의 닻
        SOUL,       // 순환의 군주의 영혼
        MAW,        // 공허 아귀의 아가리
        SLASH,      // 칼
        CRUSH,      // 둔기와 방패, 충차
        BELL,       // 종소리
        BLOOD,      // 피의 군주, 수혈관, 거머리
        HIT         // 기본 공격: 짧고 작은 타격
    }

    private static final int LENGTH = 1000;

    private static class Strike
    {
        final Kind kind;
        final long start;
        final int x, ground, height, dir;       // dir: 공격이 향하는 쪽 (+1 오른쪽)
        final float s;

        Strike(Kind kind, long start, int x, int ground, int height, int dir, float s)
        {
            this.kind = kind;
            this.start = start;
            this.x = x;
            this.ground = ground;
            this.height = height;
            this.dir = dir;
            this.s = s;
        }
    }

    private final List<Strike> strikes = new ArrayList<>();

    static Kind of(Combatant actor)
    {
        if (actor instanceof Paladin)
        {
            return Kind.HAMMER;
        }
        if (actor instanceof Priest)
        {
            return Kind.LIGHT;
        }
        if (actor instanceof LightKnight)
        {
            return Kind.SPEAR;
        }
        if (actor instanceof Berserker)
        {
            return Kind.AXE;
        }
        if (actor instanceof PotionMage)
        {
            return Kind.SPLASH;
        }
        if (actor instanceof TrapHunter)
        {
            return Kind.ARROW;
        }
        if (actor instanceof PressureTank)
        {
            return Kind.ANCHOR;
        }
        if (actor instanceof Necromancer)
        {
            return Kind.SOUL;
        }
        if (actor instanceof Executioner)
        {
            return Kind.MAW;
        }
        if (actor instanceof NormalMob)
        {
            switch (((NormalMob) actor).getKind())
            {
                case SHIELDMAN:
                case EXECUTIONER:   return Kind.CRUSH;
                case CROSSBOWMAN:   return Kind.ARROW;
                case BELL_RINGER:   return Kind.BELL;
                case CHOIR:         return Kind.BLOOD;
                default:            return Kind.SLASH;
            }
        }
        if (actor instanceof EliteMob)
        {
            switch (((EliteMob) actor).getKind())
            {
                case HEADSMAN:
                case CHAINED_BERSERKER:  return Kind.AXE;
                case COFFIN_KEEPER:      return Kind.CRUSH;
                case WATCHTOWER:         return Kind.ARROW;
                case LEECH_HOST:
                case BLOOD_PRIEST:       return Kind.BLOOD;
                default:                 return Kind.SLASH;
            }
        }
        if (actor instanceof CorpseRam || actor instanceof ZealotEnforcer)
        {
            return Kind.CRUSH;
        }
        return actor instanceof FinalBoss || actor instanceof Inquisitor ? Kind.BLOOD : Kind.SLASH;
    }

    void add(Kind kind, long start, int x, int ground, int height, int dir, float s)
    {
        strikes.add(new Strike(kind, start, x, ground, height, dir, s));
    }

    void clear()
    {
        strikes.clear();
    }

    /* 지난 시간 -> 효과의 진행 0~1. 맞은 직후는 빠르게, 그다음은 슬로 모션, 마지막은 다시 흘러간다 */
    private static double slowed(long age)
    {
        if (age < 120)
        {
            return 0.28 * age / 120.0;
        }
        if (age < 560)
        {
            return 0.28 + 0.22 * (age - 120) / 440.0;
        }
        return 0.5 + 0.5 * (age - 560) / (double) (LENGTH - 560);
    }

    private static Color a(int rgb, double alpha)
    {
        return new Color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) (255 * Math.max(0, Math.min(1, alpha))));
    }

    private static BasicStroke pen(double w)
    {
        return new BasicStroke((float) Math.max(0.5, w), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    private static void glow(Graphics2D g, double r, int rgb, double alpha)
    {
        if (r < 1)
        {
            return;
        }
        g.setPaint(new RadialGradientPaint(0, 0, (float) r, new float[] { 0f, 1f },
                new Color[] { a(rgb, alpha), a(rgb, 0) }));
        g.fill(new Ellipse2D.Double(-r, -r, r * 2, r * 2));
    }

    /* 바깥은 색, 안쪽은 밝게 두 번 긋는다 */
    private static void bright(Graphics2D g, java.awt.Shape shape, int rgb, double width, double alpha)
    {
        g.setColor(a(rgb, alpha * 0.8));
        g.setStroke(pen(width));
        g.draw(shape);
        g.setColor(a(0xFFFFFF, alpha));
        g.setStroke(pen(width * 0.35));
        g.draw(shape);
    }

    void paint(Graphics2D g0, long now)
    {
        strikes.removeIf(k -> now - k.start > LENGTH);
        for (Strike k : strikes)
        {
            if (now >= k.start)
            {
                Graphics2D g = (Graphics2D) g0.create();
                g.translate(k.x, k.ground - k.height * 0.5);      // 대상의 가슴이 (0,0)
                double t = k.kind == Kind.HIT ? (now - k.start) / 320.0 : slowed(now - k.start);
                if (t < 1)
                {
                    draw(g, k, t);
                }
                g.dispose();
            }
        }
    }

    private static void draw(Graphics2D g, Strike k, double t)
    {
        double s = k.s;
        double fade = 1 - t;
        double fast = Math.min(1, t / 0.3);          // 처음 30% 동안 휘두른다
        double feet = k.height * 0.5;
        switch (k.kind)
        {
            case HAMMER:
            {
                glow(g, 110 * s * (0.4 + t), 0xFFD35A, fade * 0.8);
                for (int i = 0; i < 8; i++)
                {
                    double an = i * Math.PI / 4 + 0.3;
                    bright(g, new Line2D.Double(24 * s * Math.cos(an), 24 * s * Math.sin(an),
                            (40 + 60 * t) * s * Math.cos(an), (40 + 60 * t) * s * Math.sin(an)), 0xF2B83A, 7 * s * fade, fade);
                }
                g.translate(0, feet);
                double r = (20 + 100 * t) * s;
                bright(g, new Ellipse2D.Double(-r, -r * 0.28, r * 2, r * 0.56), 0xF2B83A, 8 * s * fade, fade);
                break;
            }
            case LIGHT:
            {
                double w = 52 * s * Math.sin(Math.PI * Math.min(1, t * 1.3));
                g.setColor(a(0xFFE9A0, fade * 0.5));
                g.fillRect((int) -w, (int) -k.height * 2, (int) (w * 2), (int) (k.height * 2 + feet));
                g.setColor(a(0xFFFFFF, fade * 0.8));
                g.fillRect((int) (-w * 0.35), -k.height * 2, (int) (w * 0.7), (int) (k.height * 2 + feet));
                g.translate(0, feet);
                glow(g, 80 * s, 0xFFD35A, fade);
                break;
            }
            case SPEAR:
            {
                g.scale(k.dir, 1);
                double tip = -110 * s + 200 * s * fast;
                Path2D lance = new Path2D.Double();
                lance.moveTo(tip + 40 * s, 0);
                lance.lineTo(tip, -11 * s);
                lance.lineTo(tip - 170 * s * fast, 0);
                lance.lineTo(tip, 11 * s);
                lance.closePath();
                g.setColor(a(0xFFE08A, fade));
                g.fill(lance);
                for (int i = -1; i <= 1; i += 2)
                {
                    bright(g, new Line2D.Double(tip - 150 * s, i * 22 * s, tip - 30 * s, i * 12 * s), 0xFFD35A, 5 * s * fade, fade);
                }
                g.translate(tip, 0);
                glow(g, 46 * s, 0xFFFFFF, fade);
                break;
            }
            case AXE:
            {
                glow(g, 90 * s, 0xD01810, fade * 0.6);
                g.scale(k.dir, 1);
                double r = 82 * s;
                bright(g, new Arc2D.Double(-r - 18 * s, -r, r * 2, r * 2, 100, -210 * fast, Arc2D.OPEN), 0xE02A18, 24 * s * fade, fade);
                bright(g, new Arc2D.Double(-r - 40 * s, -r * 0.8, r * 1.7, r * 1.6, 90, -180 * fast, Arc2D.OPEN), 0x9A0A06, 9 * s * fade, fade * 0.8);
                break;
            }
            case SPLASH:
            {
                glow(g, 90 * s * (0.3 + t), 0x9CE04A, fade * 0.85);
                for (int i = 0; i < 18; i++)
                {
                    double an = i * 2.39;
                    double d = (20 + (i % 5) * 18) * s * Math.sqrt(t);
                    double r = (7 - i % 3 * 1.5) * s * fade;
                    g.setColor(a(i % 3 == 0 ? 0xE8FFB0 : i % 3 == 1 ? 0x8BE04A : 0x4FD0A0, fade));
                    g.fill(new Ellipse2D.Double(d * Math.cos(an) - r, d * Math.sin(an) + 70 * s * t * t - r, r * 2, r * 2));
                }
                break;
            }
            case ARROW:
            {
                g.scale(k.dir, 1);
                for (int i = 0; i < 3; i++)
                {
                    double y = (i - 1) * 22 * s;
                    double in = Math.min(1, t * 6 - i * 0.5);
                    if (in <= 0)
                    {
                        continue;
                    }
                    double x = -60 * s + 50 * s * in;
                    g.setColor(a(0xD8B080, fade));
                    g.setStroke(pen(3 * s));
                    g.draw(new Line2D.Double(x - 46 * s, y - 5 * s, x, y));
                    g.setColor(a(0xB070E0, fade));            // 독 묻은 깃
                    g.draw(new Line2D.Double(x - 46 * s, y - 5 * s, x - 56 * s, y - 13 * s));
                    g.draw(new Line2D.Double(x - 46 * s, y - 5 * s, x - 56 * s, y + 3 * s));
                    bright(g, new Line2D.Double(x - 4 * s, y - 14 * s, x + 12 * s, y + 14 * s), 0xFFD9A0, 4 * s * fade, fade * (1 - in * 0.4));
                }
                break;
            }
            case ANCHOR:
            {
                glow(g, 100 * s, 0x7A2AC8, fade * 0.85);
                Graphics2D an = (Graphics2D) g.create();
                an.scale(k.dir, 1);
                an.rotate(-1.4 + 1.9 * fast, -50 * s, -40 * s);      // 위에서 내려찍는다
                Path2D anchor = new Path2D.Double();
                anchor.moveTo(0, -62 * s);
                anchor.lineTo(0, 30 * s);
                anchor.moveTo(-18 * s, -42 * s);
                anchor.lineTo(18 * s, -42 * s);
                anchor.append(new Arc2D.Double(-36 * s, -34 * s, 72 * s, 64 * s, 200, 140, Arc2D.OPEN), false);
                anchor.append(new Ellipse2D.Double(-9 * s, -80 * s, 18 * s, 18 * s), false);
                bright(an, anchor, 0x8A38E0, 13 * s * (0.4 + 0.6 * fade), fade);
                an.dispose();
                g.translate(0, feet);
                for (int i = -3; i <= 3; i++)
                {
                    double h = (50 - Math.abs(i) * 8) * s * Math.sin(Math.PI * t);
                    bright(g, new Line2D.Double(i * 20 * s, 0, i * 26 * s, -h), 0x8A38E0, 7 * s * fade, fade);
                }
                break;
            }
            case SOUL:
            {
                glow(g, 80 * s, 0x40D8D0, fade * 0.6);
                for (int i = 0; i < 6; i++)
                {
                    for (int j = 0; j < 6; j++)
                    {
                        double an = i * Math.PI / 3 + t * 7 - j * 0.16;
                        double d = (75 - 70 * t) * s;
                        double r = (9 - j) * s;
                        g.setColor(a(i % 2 == 0 ? 0x7CF0E8 : 0xB488F8, fade * (1 - j / 6.0) + 0.05));
                        g.fill(new Ellipse2D.Double(d * Math.cos(an) - r, d * Math.sin(an) * 0.8 - r, r * 2, r * 2));
                    }
                }
                break;
            }
            case MAW:
            {
                double open = (1 - fast) * 56 * s + 6 * s;
                double keep = t < 0.7 ? 1 : (1 - t) / 0.3;
                glow(g, 90 * s, 0x3A0860, keep * 0.8);
                for (int side = -1; side <= 1; side += 2)
                {
                    Path2D jaw = new Path2D.Double();
                    jaw.moveTo(-62 * s, side * (open + 6 * s));
                    for (int i = 0; i < 6; i++)
                    {
                        double x = -62 * s + i * 21 * s;
                        jaw.lineTo(x + 10 * s, side * (open - 20 * s));
                        jaw.lineTo(x + 21 * s, side * (open + 6 * s));
                    }
                    jaw.curveTo(48 * s, side * (open + 48 * s), -48 * s, side * (open + 48 * s), -62 * s, side * (open + 6 * s));
                    jaw.closePath();
                    g.setColor(a(0x2A0A42, keep * 0.95));
                    g.fill(jaw);
                    g.setColor(a(0xD2A8FF, keep));
                    g.setStroke(pen(2.5 * s));
                    g.draw(jaw);
                }
                break;
            }
            case SLASH:
            {
                g.scale(k.dir, 1);
                double r = 62 * s;
                bright(g, new Arc2D.Double(-r - 12 * s, -r, r * 2, r * 2, 80, -150 * fast, Arc2D.OPEN), 0xE8D8B8, 12 * s * fade, fade);
                break;
            }
            case CRUSH:
            {
                glow(g, 80 * s * (0.4 + t), 0xC04020, fade * 0.7);
                g.translate(0, feet);
                double r = (24 + 90 * t) * s;
                bright(g, new Ellipse2D.Double(-r, -r * 0.26, r * 2, r * 0.52), 0xB06A40, 9 * s * fade, fade);
                for (int i = 0; i < 12; i++)
                {
                    double x = (i - 5.5) * 13 * s * (0.5 + t);
                    double y = -(40 + (i % 4) * 22) * s * Math.sin(Math.PI * t);
                    double d = (4 + i % 3 * 2) * s;
                    g.setColor(a(0x8A7258, fade));
                    g.fill(new Ellipse2D.Double(x - d, y - d, d * 2, d * 2));
                }
                break;
            }
            case BELL:
            {
                for (int i = 0; i < 3; i++)
                {
                    double u = t * 1.4 - i * 0.18;
                    if (u > 0 && u < 1)
                    {
                        double r = (16 + 100 * u) * s;
                        bright(g, new Ellipse2D.Double(-r, -r, r * 2, r * 2), 0xD04838, 6 * s * (1 - u), 1 - u);
                    }
                }
                break;
            }
            case HIT:
            {
                glow(g, 34 * s, 0xFFFFFF, fade * 0.8);
                for (int i = 0; i < 6; i++)
                {
                    double an = i * Math.PI / 3 + 0.4;
                    double in = (8 + 24 * t) * s;
                    double out = (24 + 30 * t) * s;
                    bright(g, new Line2D.Double(in * Math.cos(an), in * Math.sin(an), out * Math.cos(an), out * Math.sin(an)),
                            0xF0E0C0, 5 * s * fade, fade);
                }
                break;
            }
            default:                                // BLOOD
            {
                glow(g, 80 * s, 0xA00818, fade * 0.7);
                Graphics2D b = (Graphics2D) g.create();
                b.scale(k.dir, 1);
                double r = 66 * s;
                bright(b, new Arc2D.Double(-r - 10 * s, -r, r * 2, r * 2, 75, -150 * fast, Arc2D.OPEN), 0xB0101C, 15 * s * fade, fade);
                b.dispose();
                for (int i = 0; i < 12; i++)
                {
                    double x = (i - 5.5) * 11 * s;
                    double y = -30 * s + (i % 4) * 14 * s + 110 * s * t * t;
                    g.setColor(a(0xB0101C, fade));
                    g.fill(new Ellipse2D.Double(x - 3 * s, y - 4 * s, 6 * s, 11 * s));
                }
                break;
            }
        }
    }
}
