package game;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.swing.Icon;

/* 장비 일러스트. 장비 종류(장검, 로브, 반지 등)에 맞는 그림을 등급 틀 안에 그린다.
   assets/items/<종류 이름>.png 가 있으면 코드 그림 대신 그 파일을 쓴다. (예: assets/items/장검.png) */
final class GearIcons
{
    private static final String[] TYPES = {
        "장검", "창", "전투 도끼", "철퇴", "지팡이", "마법 완드", "고서", "수정 구슬", "단검", "장궁", "쇠뇌", "쌍검",
        "판금 갑옷", "사슬 갑옷", "강철 흉갑", "견습 로브", "마법사 로브", "학자의 로브", "가죽 갑옷", "경갑", "사냥꾼 외투",
        "반지", "목걸이", "부적", "팔찌", "귀걸이" };
    private static final Map<String, BufferedImage> PICTURES = new HashMap<>();

    /* 재질: 밝은 면, 바탕, 어두운 면 */
    private static final Color[] STEEL = { new Color(0xF4F8FC), new Color(0x9AA8B8), new Color(0x46505E) };
    private static final Color[] DARKSTEEL = { new Color(0xC2CBD6), new Color(0x687484), new Color(0x2A303A) };
    private static final Color[] GOLD = { new Color(0xFFF2B8), new Color(0xE0A83A), new Color(0x7A4E10) };
    private static final Color[] WOOD = { new Color(0xC99462), new Color(0x8A5A34), new Color(0x3E2614) };
    private static final Color[] LEATHER = { new Color(0xC88A58), new Color(0x8C5530), new Color(0x44260F) };
    private static final Color[] PAPER = { new Color(0xFFF8E2), new Color(0xE2CF9C), new Color(0x9A8458) };
    private static final Color[] RED = { new Color(0xFF8A78), new Color(0xB4262A), new Color(0x4E0A10) };
    private static final Color[] VIOLET = { new Color(0xB49CF0), new Color(0x6A4BB8), new Color(0x2A1A58) };
    private static final Color[] BLUE = { new Color(0x8FC4F0), new Color(0x3468A8), new Color(0x122A50) };
    private static final Color[] GREEN = { new Color(0x8FD0A0), new Color(0x356E4C), new Color(0x12301E) };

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
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.translate(x, y);
        g.scale(size / 100.0, size / 100.0);          // 아래 좌표는 0 ~ 100
        Color grade = ShopDialog.gradeColor(item.getGrade());
        int tier = item.getGrade().tier();
        backdrop(g, grade, tier);

        String type = typeOf(item);
        BufferedImage picture = picture(type);
        if (picture != null)
        {
            double k = Math.min(84.0 / picture.getWidth(), 84.0 / picture.getHeight());
            int w = (int) (picture.getWidth() * k);
            int h = (int) (picture.getHeight() * k);
            g.drawImage(picture, 50 - w / 2, 50 - h / 2, w, h, null);
        }
        else
        {
            Graphics2D art = (Graphics2D) g.create();
            art.translate(50, 50);                    // 가운데가 (0,0), 대략 -38 ~ 38
            paint(art, type, tier);
            art.dispose();
        }
        frame(g, grade, tier);
        g.dispose();
    }

    private static String typeOf(Equipment item)
    {
        for (String type : TYPES)
        {
            if (item.getName().endsWith(type))
            {
                return type;
            }
        }
        return "";
    }

    private static BufferedImage picture(String type)
    {
        return PICTURES.computeIfAbsent(type, t ->
        {
            File file = new File("assets/items", t + ".png");
            try
            {
                return file.isFile() ? ImageIO.read(file) : null;
            }
            catch (IOException e)
            {
                System.err.println("장비 그림을 읽지 못했습니다: " + file);
                return null;
            }
        });
    }

    /* ---- 틀 ---- */

    private static Color alpha(Color c, int a)
    {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }

    private static void backdrop(Graphics2D g, Color grade, int tier)
    {
        Shape box = new RoundRectangle2D.Double(2, 2, 96, 96, 18, 18);
        g.setPaint(new GradientPaint(0, 0, new Color(0x2A2420), 0, 100, new Color(0x0C0908)));
        g.fill(box);
        // 등급이 높을수록 뒤에서 더 밝게 빛난다
        g.setPaint(new RadialGradientPaint(50, 48, 52, new float[] { 0f, 0.6f, 1f },
                new Color[] { alpha(grade, 70 + tier * 32), alpha(grade, 25 + tier * 12), alpha(grade, 0) }));
        g.fill(box);
        if (tier >= 4)
        {
            Graphics2D rays = (Graphics2D) g.create();
            rays.clip(box);
            rays.translate(50, 48);
            rays.setColor(new Color(255, 230, 160, 38));
            for (int i = 0; i < 12; i++)
            {
                Path2D ray = new Path2D.Double();
                ray.moveTo(0, 0);
                ray.lineTo(80, -7);
                ray.lineTo(80, 7);
                ray.closePath();
                rays.fill(ray);
                rays.rotate(Math.PI / 6);
            }
            rays.dispose();
        }
    }

    private static void frame(Graphics2D g, Color grade, int tier)
    {
        g.setStroke(new BasicStroke(5f));
        g.setPaint(new GradientPaint(0, 0, grade.brighter(), 100, 100, grade.darker().darker()));
        g.draw(new RoundRectangle2D.Double(3.5, 3.5, 93, 93, 16, 16));
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(new Color(0, 0, 0, 160));
        g.draw(new RoundRectangle2D.Double(7, 7, 86, 86, 11, 11));
        if (tier >= 3)                                // 상위 등급은 모서리 장식
        {
            for (int[] corner : new int[][] { { 9, 9 }, { 91, 9 }, { 9, 91 }, { 91, 91 } })
            {
                shaded(g, poly(corner[0], corner[1] - 6, corner[0] + 6, corner[1], corner[0], corner[1] + 6, corner[0] - 6, corner[1]), GOLD);
            }
        }
        if (tier >= 4)
        {
            sparkle(g, 76, 24, 9);
            sparkle(g, 24, 72, 6);
        }
    }

    private static void sparkle(Graphics2D g, double x, double y, double r)
    {
        g.setColor(new Color(255, 250, 225, 235));
        g.fill(poly(x, y - r, x + r * 0.18, y - r * 0.18, x + r, y, x + r * 0.18, y + r * 0.18,
                x, y + r, x - r * 0.18, y + r * 0.18, x - r, y, x - r * 0.18, y - r * 0.18));
    }

    /* ---- 그리기 도구 ---- */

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

    private static Shape circle(double x, double y, double r)
    {
        return new Ellipse2D.Double(x - r, y - r, r * 2, r * 2);
    }

    /* 왼쪽 위에서 빛을 받는 입체 면: 그림자, 그라데이션, 윗면 하이라이트, 외곽선 */
    private static void shaded(Graphics2D g, Shape s, Color[] m)
    {
        Rectangle2D b = s.getBounds2D();
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(AffineTransform.getTranslateInstance(2, 2.5).createTransformedShape(s));
        g.setPaint(new LinearGradientPaint((float) b.getMinX(), (float) b.getMinY(),
                (float) b.getMaxX() + 0.1f, (float) b.getMaxY() + 0.1f,
                new float[] { 0f, 0.45f, 1f }, new Color[] { m[0], m[1], m[2] }));
        g.fill(s);
        Area edge = new Area(s);                      // 위쪽 가장자리를 따라 가는 밝은 선
        edge.subtract(new Area(AffineTransform.getTranslateInstance(1.4, 1.6).createTransformedShape(s)));
        g.setColor(new Color(255, 255, 255, 140));
        g.fill(edge);
        g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0x14100E));
        g.draw(s);
    }

    /* 굵은 선(자루, 끈)을 입체로 */
    private static void rod(Graphics2D g, Shape line, float width, Color[] m)
    {
        Shape body = new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(line);
        shaded(g, body, m);
    }

    private static Line2D line(double x1, double y1, double x2, double y2)
    {
        return new Line2D.Double(x1, y1, x2, y2);
    }

    private static void ink(Graphics2D g, Shape s, float width, Color color)
    {
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(color);
        g.draw(s);
    }

    /* 깎은 보석: 어두운 둘레, 밝은 면, 반짝임 */
    private static void gem(Graphics2D g, double x, double y, double r, Color[] m)
    {
        Shape outer = poly(x - r * 0.55, y - r, x + r * 0.55, y - r, x + r, y - r * 0.3, x, y + r, x - r, y - r * 0.3);
        shaded(g, outer, m);
        g.setColor(alpha(m[0], 170));
        g.fill(poly(x - r * 0.45, y - r * 0.7, x + r * 0.45, y - r * 0.7, x + r * 0.62, y - r * 0.3, x - r * 0.62, y - r * 0.3));
        ink(g, line(x - r * 0.62, y - r * 0.3, x, y + r * 0.85), 0.8f, alpha(Color.WHITE, 90));
        ink(g, line(x + r * 0.62, y - r * 0.3, x, y + r * 0.85), 0.8f, alpha(Color.BLACK, 90));
        g.setColor(Color.WHITE);
        g.fill(circle(x - r * 0.3, y - r * 0.55, r * 0.13));
    }

    private static void orb(Graphics2D g, double x, double y, double r, Color[] m)
    {
        g.setPaint(new RadialGradientPaint((float) x, (float) y, (float) r * 1.9f, new float[] { 0.3f, 1f },
                new Color[] { alpha(m[0], 150), alpha(m[0], 0) }));
        g.fill(circle(x, y, r * 1.9));
        g.setPaint(new RadialGradientPaint((float) (x - r * 0.35), (float) (y - r * 0.4), (float) r * 1.5f,
                new float[] { 0f, 0.35f, 1f }, new Color[] { Color.WHITE, m[0], m[2] }));
        g.fill(circle(x, y, r));
        ink(g, circle(x, y, r), 1.6f, new Color(0x14100E));
        g.setColor(new Color(255, 255, 255, 200));
        g.fill(new Ellipse2D.Double(x - r * 0.62, y - r * 0.68, r * 0.55, r * 0.35));
    }

    /* ---- 장비별 그림 ---- */

    private static void paint(Graphics2D g, String type, int tier)
    {
        Color[] trim = tier >= 3 ? GOLD : DARKSTEEL;              // 상위 등급은 금장식
        Color[] jewel = tier >= 4 ? RED : tier >= 3 ? VIOLET : tier >= 2 ? BLUE : GREEN;
        switch (type)
        {
            case "장검":
                rotated(g, Math.PI / 4, b -> sword(b, 44, 7.5, trim, jewel));
                break;
            case "단검":
                rotated(g, Math.PI / 4, b ->
                {
                    b.translate(0, -6);
                    b.scale(1.18, 1.18);
                    sword(b, 26, 7, trim, jewel);
                });
                break;
            case "쌍검":
                rotated(g, -Math.PI / 4.2, b -> sword(b, 40, 5.5, trim, jewel));
                rotated(g, Math.PI / 4.2, b -> sword(b, 40, 5.5, trim, jewel));
                break;
            case "창":
                rotated(g, Math.PI / 4, b ->
                {
                    rod(b, line(0, 44, 0, -20), 5.5f, WOOD);
                    shaded(b, poly(0, -48, 10, -27, 3, -17, -3, -17, -10, -27), STEEL);
                    ink(b, line(0, -44, 0, -20), 1.4f, new Color(60, 70, 84));
                    shaded(b, new RoundRectangle2D.Double(-6, -18, 12, 6, 3, 3), trim);
                    shaded(b, poly(-3, -12, -13, 4, -7, 3, -8, 11, -1, -4), RED);       // 창 끝의 술
                });
                break;
            case "전투 도끼":
                rotated(g, Math.PI / 5, b ->
                {
                    b.translate(-6, 2);
                    b.scale(0.94, 0.94);
                    rod(b, line(0, 42, 0, -36), 6.5f, WOOD);
                    Path2D head = new Path2D.Double();
                    head.moveTo(2, -32);
                    head.curveTo(14, -34, 22, -36, 28, -45);
                    head.curveTo(40, -28, 38, -6, 24, 6);
                    head.curveTo(21, -8, 13, -13, 2, -12);
                    head.closePath();
                    shaded(b, head, STEEL);
                    ink(b, new java.awt.geom.QuadCurve2D.Double(28, -39, 38, -20, 25, 0), 2.4f, new Color(255, 255, 255, 210));
                    shaded(b, poly(-2, -30, -18, -22, -2, -15), DARKSTEEL);
                    shaded(b, new RoundRectangle2D.Double(-5, -34, 10, 24, 4, 4), trim);
                    for (int i = 0; i < 4; i++)
                    {
                        ink(b, line(-3.5, 20 + i * 6, 3.5, 16 + i * 6), 2.4f, LEATHER[2]);
                    }
                });
                break;
            case "철퇴":
                rotated(g, Math.PI / 4, b ->
                {
                    rod(b, line(0, 42, 0, -8), 7f, WOOD);
                    for (int i = 0; i < 8; i++)
                    {
                        double a = i * Math.PI / 4;
                        shaded(b, poly(14 * Math.cos(a - 0.3), -22 + 14 * Math.sin(a - 0.3), 28 * Math.cos(a), -22 + 28 * Math.sin(a),
                                14 * Math.cos(a + 0.3), -22 + 14 * Math.sin(a + 0.3)), STEEL);
                    }
                    shaded(b, circle(0, -22, 16), DARKSTEEL);
                    shaded(b, circle(0, -22, 5.5), trim);
                    shaded(b, new RoundRectangle2D.Double(-6, -7, 12, 7, 3, 3), trim);
                    shaded(b, circle(0, 43, 5), trim);
                });
                break;
            case "지팡이":
                rotated(g, Math.PI / 7, b ->
                {
                    Path2D shaft = new Path2D.Double();
                    shaft.moveTo(2, 45);
                    shaft.curveTo(-5, 18, 6, 4, 0, -16);
                    rod(b, shaft, 6f, WOOD);
                    Path2D claw = new Path2D.Double();
                    claw.moveTo(0, -13);
                    claw.curveTo(-18, -18, -19, -38, -6, -44);
                    claw.moveTo(0, -13);
                    claw.curveTo(18, -18, 19, -38, 6, -44);
                    rod(b, claw, 4f, trim);
                    orb(b, 0, -28, 11, jewel);
                });
                break;
            case "마법 완드":
                rotated(g, Math.PI / 4, b ->
                {
                    rod(b, line(0, 40, 0, -14), 6f, DARKSTEEL);
                    shaded(b, new RoundRectangle2D.Double(-5, 22, 10, 14, 3, 3), LEATHER);
                    shaded(b, circle(0, 42, 5), trim);
                    Path2D star = new Path2D.Double();
                    for (int i = 0; i < 10; i++)
                    {
                        double a = -Math.PI / 2 + i * Math.PI / 5;
                        double r = i % 2 == 0 ? 20 : 8.5;
                        if (i == 0)
                        {
                            star.moveTo(r * Math.cos(a), -26 + r * Math.sin(a));
                        }
                        else
                        {
                            star.lineTo(r * Math.cos(a), -26 + r * Math.sin(a));
                        }
                    }
                    star.closePath();
                    shaded(b, star, GOLD);
                    orb(b, 0, -26, 6, jewel);
                    sparkle(b, 18, -32, 5);
                    sparkle(b, -17, -14, 4);
                });
                break;
            case "고서":
                rotated(g, -0.16, b ->
                {
                    shaded(b, new RoundRectangle2D.Double(-23, -30, 52, 66, 6, 6), PAPER);
                    for (int i = 0; i < 5; i++)
                    {
                        ink(b, line(22, -24 + i * 13, 27.5, -24 + i * 13), 0.9f, PAPER[2]);
                    }
                    shaded(b, new RoundRectangle2D.Double(-29, -36, 52, 68, 7, 7), RED);
                    shaded(b, new Rectangle2D.Double(-29, -36, 10, 68), LEATHER);
                    ink(b, new RoundRectangle2D.Double(-14, -30, 31, 56, 4, 4), 1.8f, GOLD[1]);
                    for (int[] c : new int[][] { { -14, -30 }, { 17, -30 }, { -14, 26 }, { 17, 26 } })
                    {
                        shaded(b, circle(c[0], c[1], 3.4), GOLD);
                    }
                    shaded(b, circle(1.5, -2, 12), GOLD);
                    gem(b, 1.5, -2, 7.5, jewel);
                });
                break;
            case "수정 구슬":
                shaded(g, poly(-24, 38, 24, 38, 18, 28, 8, 22, -8, 22, -18, 28), trim);
                for (int side = -1; side <= 1; side += 2)
                {
                    Path2D claw = new Path2D.Double();
                    claw.moveTo(side * 12, 24);
                    claw.curveTo(side * 30, 18, side * 30, 2, side * 24, -4);
                    rod(g, claw, 5f, trim);
                }
                orb(g, 0, -6, 26, jewel);
                Path2D mist = new Path2D.Double();
                mist.moveTo(-14, 6);
                mist.curveTo(-2, -4, 8, 16, 16, 0);
                ink(g, mist, 3f, new Color(255, 255, 255, 90));
                sparkle(g, 9, -15, 6);
                break;
            case "장궁":
                rotated(g, -0.5, b ->
                {
                    Path2D bow = new Path2D.Double();
                    bow.moveTo(-14, -42);
                    bow.curveTo(-10, -34, -2, -38, 8, -26);
                    bow.curveTo(20, -12, 20, 12, 8, 26);
                    bow.curveTo(-2, 38, -10, 34, -14, 42);
                    ink(b, line(-14, -42, -14, 42), 1.6f, new Color(0xE8E0CC));
                    rod(b, bow, 6.5f, WOOD);
                    shaded(b, new RoundRectangle2D.Double(11, -11, 11, 22, 5, 5), LEATHER);
                    shaded(b, circle(-14, -42, 3.6), trim);
                    shaded(b, circle(-14, 42, 3.6), trim);
                    rod(b, line(-30, 0, 28, 0), 2.6f, PAPER);
                    shaded(b, poly(42, 0, 26, -8, 30, 0, 26, 8), STEEL);
                    shaded(b, poly(-30, 0, -40, -9, -32, -9, -23, 0), jewel);
                    shaded(b, poly(-30, 0, -40, 9, -32, 9, -23, 0), jewel);
                });
                break;
            case "쇠뇌":
                rotated(g, Math.PI / 4, b ->
                {
                    ink(b, line(-34, -12, 0, 6), 1.8f, new Color(0xE8E0CC));
                    ink(b, line(34, -12, 0, 6), 1.8f, new Color(0xE8E0CC));
                    shaded(b, poly(-6, -26, 6, -26, 7, 16, 12, 40, -3, 42, -7, 14), WOOD);
                    Path2D limb = new Path2D.Double();
                    limb.moveTo(-34, -12);
                    limb.curveTo(-24, -32, -8, -30, 0, -28);
                    limb.curveTo(8, -30, 24, -32, 34, -12);
                    rod(b, limb, 6f, DARKSTEEL);
                    rod(b, line(0, -34, 0, 4), 2.6f, PAPER);
                    shaded(b, poly(0, -48, -6, -34, 0, -37, 6, -34), STEEL);
                    shaded(b, new RoundRectangle2D.Double(-7, -30, 14, 8, 3, 3), trim);
                    ink(b, new java.awt.geom.Arc2D.Double(2, 12, 12, 14, -90, 180, java.awt.geom.Arc2D.OPEN), 2.4f, trim[1]);
                });
                break;
            case "판금 갑옷":
                cuirass(g, STEEL, trim);
                for (int side = -1; side <= 1; side += 2)
                {
                    shaded(g, poly(side * 14, -34, side * 36, -30, side * 40, -14, side * 28, -8, side * 18, -18), DARKSTEEL);
                    ink(g, line(side * 20, -24, side * 36, -20), 1.4f, trim[1]);
                    shaded(g, circle(side * 30, -24, 2.6), trim);
                }
                ink(g, line(0, -22, 0, 14), 2.2f, new Color(255, 255, 255, 150));
                for (int i = 0; i < 2; i++)
                {
                    shaded(g, poly(-19, 18 + i * 9, 19, 18 + i * 9, 21, 28 + i * 9, -21, 28 + i * 9), DARKSTEEL);
                }
                gem(g, 0, -10, 7, jewel);
                break;
            case "사슬 갑옷":
            {
                Shape shirt = poly(-18, -34, -7, -37, 0, -28, 7, -37, 18, -34, 38, -18, 30, -4, 22, -10, 23, 38, -23, 38, -22, -10, -30, -4, -38, -18);
                shaded(g, shirt, DARKSTEEL);
                Graphics2D rings = (Graphics2D) g.create();
                rings.clip(shirt);
                for (int row = 0; row < 18; row++)
                {
                    for (int col = -8; col <= 8; col++)
                    {
                        double x = col * 6.2 + (row % 2) * 3.1;
                        double y = -38 + row * 4.6;
                        ink(rings, circle(x, y, 3), 1.5f, new Color(0x232A34));
                        ink(rings, new java.awt.geom.Arc2D.Double(x - 3, y - 3, 6, 6, 40, 150, java.awt.geom.Arc2D.OPEN), 1.2f, new Color(0xE2EAF2));
                    }
                }
                rings.dispose();
                ink(g, shirt, 2f, new Color(0x14100E));
                rod(g, line(-21, 16, 21, 16), 5f, LEATHER);
                shaded(g, new RoundRectangle2D.Double(-6, 11, 12, 11, 3, 3), trim);
                break;
            }
            case "강철 흉갑":
                cuirass(g, DARKSTEEL, trim);
                shaded(g, poly(0, -22, 17, -14, 13, 8, 0, 18, -13, 8, -17, -14), STEEL);
                ink(g, poly(0, -17, 12, -11, 9, 6, 0, 13, -9, 6, -12, -11), 1.8f, trim[1]);
                gem(g, 0, -4, 8, jewel);
                for (int side = -1; side <= 1; side += 2)
                {
                    for (int i = 0; i < 3; i++)
                    {
                        shaded(g, circle(side * 21, -18 + i * 17, 2.4), trim);
                    }
                }
                break;
            case "견습 로브":
                robe(g, new Color[] { new Color(0xC8B896), new Color(0x8A7656), new Color(0x44341E) }, LEATHER);
                rod(g, line(-15, 5, 15, 5), 4.5f, LEATHER);
                ink(g, line(3, 7, 9, 22), 3f, LEATHER[1]);
                shaded(g, poly(10, 16, 21, 18, 18, 29, 8, 27), LEATHER);        // 덧댄 천
                break;
            case "마법사 로브":
                robe(g, VIOLET, GOLD);
                rod(g, line(-15, 5, 15, 5), 5f, GOLD);
                gem(g, 0, 5, 6.5, jewel);
                sparkle(g, -12, 20, 5);
                sparkle(g, 13, 26, 4);
                sparkle(g, -6, 32, 3);
                break;
            case "학자의 로브":
                robe(g, BLUE, trim);
                rod(g, line(-15, 5, 15, 5), 4.5f, LEATHER);
                shaded(g, new RoundRectangle2D.Double(8, 6, 14, 17, 2, 2), RED);   // 허리에 찬 책
                ink(g, line(12, 8, 12, 21), 1.2f, GOLD[1]);
                shaded(g, poly(-8, -32, 8, -32, 12, -8, 3, -12, 0, 22, -3, -12, -12, -8), PAPER);
                gem(g, 0, -18, 5, jewel);
                break;
            case "가죽 갑옷":
                cuirass(g, LEATHER, trim);
                for (int i = 0; i < 4; i++)
                {
                    ink(g, line(-5, -18 + i * 8, 5, -12 + i * 8), 1.8f, PAPER[1]);
                    ink(g, line(5, -18 + i * 8, -5, -12 + i * 8), 1.8f, PAPER[1]);
                }
                rod(g, line(-20, 20, 20, 20), 6f, WOOD);
                shaded(g, new RoundRectangle2D.Double(-7, 15, 14, 11, 3, 3), trim);
                break;
            case "경갑":
                cuirass(g, LEATHER, trim);
                shaded(g, poly(-17, -20, 17, -20, 13, 2, 0, 9, -13, 2), DARKSTEEL);
                ink(g, line(0, -18, 0, 7), 1.8f, new Color(255, 255, 255, 140));
                shaded(g, poly(14, -34, 34, -28, 38, -12, 24, -10), STEEL);
                rod(g, line(-18, -30, 18, 14), 4.5f, WOOD);
                gem(g, 0, -8, 5.5, jewel);
                for (int i = -1; i <= 1; i++)
                {
                    shaded(g, poly(i * 14 - 6, 20, i * 14 + 6, 20, i * 14 + 4, 36, i * 14 - 4, 36), LEATHER);
                }
                break;
            case "사냥꾼 외투":
                robe(g, GREEN, LEATHER);
                Shape hood = poly(0, -45, 17, -34, 12, -20, 0, -24, -12, -20, -17, -34);
                shaded(g, hood, GREEN);
                g.setColor(new Color(0x0E1A12));
                g.fill(poly(0, -38, 9, -31, 6, -24, -6, -24, -9, -31));
                rod(g, line(-17, -22, 15, 12), 4.5f, LEATHER);
                rod(g, line(-15, 8, 15, 8), 4.5f, LEATHER);
                shaded(g, circle(-2, -6, 4.2), trim);
                shaded(g, poly(19, -30, 31, -42, 30, -28, 24, -20), RED);          // 어깨의 깃
                break;
            case "반지":
            {
                Area band = new Area(circle(0, 10, 27));
                band.subtract(new Area(circle(0, 12, 17.5)));
                shaded(g, band, tier >= 2 ? GOLD : DARKSTEEL);
                ink(g, new java.awt.geom.Arc2D.Double(-22, -12, 44, 44, 130, 80, java.awt.geom.Arc2D.OPEN), 2.4f, new Color(255, 255, 255, 170));
                shaded(g, poly(-14, -14, -9, -22, 9, -22, 14, -14, 8, -8, -8, -8), GOLD);
                gem(g, 0, -23, 15, jewel);
                break;
            }
            case "목걸이":
            {
                for (int i = 0; i <= 18; i++)
                {
                    double a = Math.PI * i / 18;
                    double x = -32 * Math.cos(a);
                    double y = -34 + 46 * Math.sin(a);
                    ink(g, circle(x, y, 3.2), 3.4f, new Color(0x2A1C08));
                    ink(g, circle(x, y, 3.2), 1.8f, i % 2 == 0 ? GOLD[0] : GOLD[1]);
                }
                shaded(g, circle(0, 20, 17), GOLD);
                shaded(g, poly(0, 2, 4, 8, -4, 8), GOLD);
                gem(g, 0, 20, 12, jewel);
                break;
            }
            case "부적":
                rotated(g, 0.12, b ->
                {
                    ink(b, circle(0, -37, 5), 2.6f, GOLD[1]);
                    shaded(b, new RoundRectangle2D.Double(-18, -32, 36, 62, 5, 5), PAPER);
                    ink(b, new Rectangle2D.Double(-13, -27, 26, 52), 1.6f, RED[1]);
                    ink(b, line(0, -21, 0, 19), 3.4f, RED[1]);
                    ink(b, line(-8, -15, 8, -15), 3f, RED[1]);
                    Path2D rune = new Path2D.Double();
                    rune.moveTo(-9, -4);
                    rune.curveTo(8, -9, 10, 4, -6, 6);
                    rune.curveTo(-14, 10, 4, 18, 9, 10);
                    ink(b, rune, 3f, RED[1]);
                    shaded(b, circle(0, -26, 6), RED);
                    rod(b, line(-4, 31, -7, 42), 3f, RED);
                    rod(b, line(4, 31, 8, 41), 3f, RED);
                });
                break;
            case "팔찌":
            {
                Area band = new Area(new Ellipse2D.Double(-36, -22, 72, 52));
                band.subtract(new Area(new Ellipse2D.Double(-27, -18, 54, 32)));
                shaded(g, band, tier >= 2 ? GOLD : DARKSTEEL);
                for (int i = -2; i <= 2; i++)
                {
                    double x = i * 14;
                    double y = 22 - i * i * 2.6;
                    if (i == 0)
                    {
                        shaded(g, circle(0, 22, 11), GOLD);
                        gem(g, 0, 22, 8, jewel);
                    }
                    else
                    {
                        orb(g, x, y, 3.6, jewel);
                    }
                }
                break;
            }
            default:                                  // 귀걸이
                for (int side = -1; side <= 1; side += 2)
                {
                    double x = side * 18;
                    ink(g, new java.awt.geom.Arc2D.Double(x - 9, -38, 18, 22, -50, 280, java.awt.geom.Arc2D.OPEN), 4.6f, GOLD[2]);
                    ink(g, new java.awt.geom.Arc2D.Double(x - 9, -38, 18, 22, -50, 280, java.awt.geom.Arc2D.OPEN), 2.6f, GOLD[0]);
                    shaded(g, circle(x, -13, 5), GOLD);
                    rod(g, line(x, -8, x, 2), 2.2f, GOLD);
                    shaded(g, poly(x, 0, x + 8, 8, x - 8, 8), GOLD);
                    gem(g, x, 20, 12, jewel);
                }
                break;
        }
    }

    private interface Art
    {
        void draw(Graphics2D g);
    }

    private static void rotated(Graphics2D g, double angle, Art art)
    {
        Graphics2D r = (Graphics2D) g.create();
        r.rotate(angle);
        art.draw(r);
        r.dispose();
    }

    /* 칼끝이 위를 향하는 검. length는 날의 길이, half는 날의 반폭 */
    private static void sword(Graphics2D g, double length, double half, Color[] trim, Color[] jewel)
    {
        double base = 12;
        shaded(g, poly(-half, base, -half * 0.85, base - length - 4, 0, base - length - 16, half * 0.85, base - length - 4, half, base), STEEL);
        ink(g, line(0, base - 3, 0, base - length - 6), (float) (half * 0.36), new Color(70, 84, 100, 190));
        ink(g, line(-half * 0.55, base - 4, -half * 0.5, base - length), 1.1f, new Color(255, 255, 255, 190));
        rod(g, line(0, base + 6, 0, base + 22), (float) (half * 0.95), LEATHER);
        for (int i = 0; i < 3; i++)
        {
            ink(g, line(-half * 0.4, base + 10 + i * 5, half * 0.4, base + 7 + i * 5), 1.6f, LEATHER[2]);
        }
        Path2D guard = new Path2D.Double();
        guard.moveTo(-half - 10, base - 2);
        guard.curveTo(-half - 4, base + 8, -half, base + 4, 0, base + 3);
        guard.curveTo(half, base + 4, half + 4, base + 8, half + 10, base - 2);
        rod(g, guard, 5.5f, trim);
        gem(g, 0, base + 3, 4.8, jewel);
        shaded(g, circle(0, base + 28, half * 0.75), trim);
    }

    private static void cuirass(Graphics2D g, Color[] body, Color[] trim)
    {
        Path2D torso = new Path2D.Double();
        torso.moveTo(-17, -36);
        torso.curveTo(-8, -26, 8, -26, 17, -36);
        torso.lineTo(30, -28);
        torso.curveTo(24, -14, 26, -4, 28, 2);
        torso.curveTo(24, 16, 21, 26, 22, 38);
        torso.curveTo(8, 44, -8, 44, -22, 38);
        torso.curveTo(-21, 26, -24, 16, -28, 2);
        torso.curveTo(-26, -4, -24, -14, -30, -28);
        torso.closePath();
        shaded(g, torso, body);
        Path2D collar = new Path2D.Double();
        collar.moveTo(-17, -36);
        collar.curveTo(-8, -26, 8, -26, 17, -36);
        rod(g, collar, 3.6f, trim);
    }

    private static void robe(Graphics2D g, Color[] cloth, Color[] trim)
    {
        for (int side = -1; side <= 1; side += 2)       // 넓은 소매
        {
            shaded(g, poly(side * 12, -30, side * 28, -18, side * 40, 14, side * 24, 18, side * 17, -6), cloth);
            rod(g, line(side * 38, 13, side * 25, 17), 3.4f, trim);
        }
        Path2D body = new Path2D.Double();
        body.moveTo(-13, -34);
        body.lineTo(13, -34);
        body.curveTo(18, -4, 20, 16, 28, 40);
        body.curveTo(12, 46, -12, 46, -28, 40);
        body.curveTo(-20, 16, -18, -4, -13, -34);
        body.closePath();
        shaded(g, body, cloth);
        ink(g, line(-9, 12, -15, 39), 2f, new Color(0, 0, 0, 80));     // 주름
        ink(g, line(9, 12, 15, 39), 2f, new Color(0, 0, 0, 80));
        Path2D lapel = new Path2D.Double();
        lapel.moveTo(-13, -34);
        lapel.lineTo(0, -14);
        lapel.lineTo(13, -34);
        rod(g, lapel, 3.6f, trim);
        rod(g, line(0, -14, 0, 42), 3f, trim);
        Path2D hem = new Path2D.Double();
        hem.moveTo(28, 40);
        hem.curveTo(12, 46, -12, 46, -28, 40);
        rod(g, hem, 3.4f, trim);
    }
}
