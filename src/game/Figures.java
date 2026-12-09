package game;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/* 캐릭터 그림. 아군과 몬스터 모두 이미지가 있으면 이미지를, 없으면 도형을 쓴다.
   좌표계: 발 중앙이 (0,0), 위쪽이 -y, 오른쪽을 바라본다. (적은 호출하는 쪽에서 좌우 반전) */
final class Figures
{
    private Figures()
    {
    }

    /* 그림의 대략적인 키 (좌표 단위) */
    static int heightOf(Combatant u)
    {
        if (u instanceof PartyMember && imageOf(u) != null)
        {
            return u instanceof PressureTank || u instanceof Berserker ? 205 : 190;
        }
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
        if (u instanceof NormalMob)
        {
            NormalMob mob = (NormalMob) u;
            if (imageOf(mob) != null)
            {
                return mob.getKind().figureHeight();
            }
            // 이미지가 없으면 역할군별로 기존 도형 그림을 쓴다
            switch (mob.getRole())
            {
                case TANK:  return 215;
                case MELEE: return 130;
                default:    return 170;
            }
        }
        if (u instanceof EliteMob && imageOf(u) != null)
        {
            return ((EliteMob) u).getKind().figureHeight();
        }
        if (u instanceof BossArt && imageOf(u) != null)
        {
            return ((BossArt) u).figureHeight();
        }
        return 170;
    }

    static void draw(Graphics2D g, Combatant u, long t)
    {
        g.setStroke(new BasicStroke(2f));
        if (u instanceof PartyMember && imageOf(u) != null)
        {
            picture(g, fileOf(u), imageOf(u), heightOf(u));
        }
        else if (u instanceof Paladin)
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
        else if (u instanceof NormalMob)
        {
            NormalMob mob = (NormalMob) u;
            BufferedImage image = imageOf(mob);
            if (image != null)
            {
                picture(g, fileOf(mob), image, mob.getKind().figureHeight());
                return;
            }
            switch (mob.getRole())
            {
                case TANK:    orc(g); break;
                case MELEE:   goblin(g); break;
                default:      generic(g);
            }
        }
        else if (u instanceof EliteMob)
        {
            EliteMob elite = (EliteMob) u;
            BufferedImage image = imageOf(elite);
            if (image != null)
            {
                picture(g, fileOf(elite), image, elite.getKind().figureHeight());
            }
            else
            {
                generic(g);
            }
        }
        else if (u instanceof BossArt && imageOf(u) != null)
        {
            picture(g, fileOf(u), imageOf(u), heightOf(u));
        }
        else
        {
            generic(g);
        }
    }

    /* ---- 이미지 몬스터: assets/monsters/<종류 이름>.png. 없으면 도형 그림을 쓴다 ---- */

    private static final File IMAGE_DIR = new File("assets/monsters");
    /* 직업별 그림 (assets/heroes). IMAGE_DIR을 기준으로 한 경로다. */
    private static final Map<Class<?>, String> HERO_FILES = Map.of(
            Paladin.class, "../heroes/paladin.png",
            Priest.class, "../heroes/guardian.png",
            LightKnight.class, "../heroes/valkyrie.png",
            Berserker.class, "../heroes/berserker.png",
            PotionMage.class, "../heroes/attic_doctor.png",
            TrapHunter.class, "../heroes/stalker.png",
            PressureTank.class, "../heroes/abyssal.png",
            Necromancer.class, "../heroes/cycle_lord.png",
            Executioner.class, "../heroes/void_maw.png");
    private static final Map<String, BufferedImage> IMAGES = new HashMap<>();   // 파일 이름 -> 원본 이미지
    private static final Map<String, BufferedImage> SCALED = new HashMap<>();   // 화면 크기에 맞게 미리 줄여 둔 그림
    private static final Map<BufferedImage, BufferedImage> FLIPPED = new java.util.WeakHashMap<>();   // 뒤집은 그림 (원본이 사라지면 같이 사라진다)
    private static final int SCALED_LIMIT = 120;                                // 창 크기를 계속 바꿔도 캐시가 무한히 늘지 않게

    static
    {
        // 첫 장면에서 파일을 읽느라 멈추지 않도록 시작할 때 한꺼번에 읽는다
        java.util.List<String> files = new java.util.ArrayList<>();
        for (NormalMob.Kind kind : NormalMob.Kind.values())
        {
            files.add(kind.imageFile());
        }
        for (EliteMob.Kind kind : EliteMob.Kind.values())
        {
            files.add(kind.imageFile());
        }
        for (BossArt boss : new BossArt[] { new CorpseRam(), new ZealotEnforcer(), new Inquisitor(), new FinalBoss() })
        {
            files.add(boss.imageFile());
        }
        files.add(FinalBoss.SECOND_IMAGE);
        files.addAll(HERO_FILES.values());
        for (String file : files)
        {
            try
            {
                BufferedImage image = ImageIO.read(new File(IMAGE_DIR, file));
                if (image != null)
                {
                    IMAGES.put(file, image);
                }
            }
            catch (IOException e)
            {
                // 파일이 없으면 도형 그림을 쓴다
            }
        }
    }

    /* 이 몬스터의 이미지. 없거나 이미지를 쓰지 않는 대상이면 null */
    private static BufferedImage imageOf(Combatant u)
    {
        String file = fileOf(u);
        return file == null ? null : IMAGES.get(file);
    }

    private static String fileOf(Combatant u)
    {
        if (u instanceof PartyMember)
        {
            return HERO_FILES.get(u.getClass());
        }
        if (u instanceof NormalMob)
        {
            return ((NormalMob) u).getKind().imageFile();
        }
        if (u instanceof EliteMob)
        {
            return ((EliteMob) u).getKind().imageFile();
        }
        if (u instanceof BossArt)
        {
            return ((BossArt) u).imageFile();
        }
        return null;
    }

    /* 발 중앙이 (0,0)이 되게 키가 height인 이미지를 그린다. 이미지는 오른쪽을 본다.
       원본을 매 프레임 줄이면 느리므로, 지금 화면에서 차지하는 크기로 한 번만 줄여 두고 그걸 쓴다. */
    private static void picture(Graphics2D g, String file, BufferedImage image, int height)
    {
        int width = Math.round(image.getWidth() * height / (float) image.getHeight());
        AffineTransform at = g.getTransform();
        // 확대와 이동, 좌우 뒤집기만 있으면(회전이 없으면) 화면 픽셀 크기로 미리 만든 그림을 변환 없이 그대로 복사한다.
        // 화면 배율이 1.75배처럼 소수일 때 확대·뒤집기 변환으로 그리면 몇 배나 느리다. 크기는 3픽셀 안팎의 단계로 묶어 캐시를 재사용한다.
        if (at.getShearX() == 0 && at.getShearY() == 0 && at.getScaleY() > 0 && at.getScaleX() != 0)
        {
            int dh = (int) Math.round(height * at.getScaleY());
            if (dh >= 1)
            {
                int step = Math.max(3, dh / 80);
                int pixels = Math.max(step, Math.round(dh / (float) step) * step);
                BufferedImage source = pixels == image.getHeight() ? image : scaled(file, image, pixels);
                if (at.getScaleX() < 0)
                {
                    source = flipped(source);
                }
                int left = (int) Math.round(at.getTranslateX() - source.getWidth() / 2.0);
                int top = (int) Math.round(at.getTranslateY() - source.getHeight());
                Graphics2D d = (Graphics2D) g.create();
                d.setTransform(new AffineTransform());
                d.drawImage(source, left, top, null);
                d.dispose();
                return;
            }
        }
        double scale = Math.sqrt(Math.abs(at.getDeterminant()));                   // 뒤집기·회전과 상관없는 확대 비율
        int pixels = (int) Math.ceil(height * scale / 8) * 8;                     // 8픽셀 단위로 묶어 캐시를 재사용
        BufferedImage source = pixels >= image.getHeight() ? image : scaled(file, image, pixels);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(source, -width / 2, -height, width, height, null);
    }

    /* 좌우를 뒤집은 그림 (적은 왼쪽을 본다). 한 번 만들어 두고 쓴다 */
    private static BufferedImage flipped(BufferedImage image)
    {
        BufferedImage out = FLIPPED.get(image);
        if (out == null)
        {
            out = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = out.createGraphics();
            g.drawImage(image, image.getWidth(), 0, -image.getWidth(), image.getHeight(), null);
            g.dispose();
            FLIPPED.put(image, out);
        }
        return out;
    }

    private static BufferedImage scaled(String file, BufferedImage image, int pixels)
    {
        String key = file + ":" + pixels;
        BufferedImage cached = SCALED.get(key);
        if (cached != null)
        {
            return cached;
        }
        if (SCALED.size() >= SCALED_LIMIT)
        {
            SCALED.clear();
        }
        // 한 번에 크게 줄이면 거칠어지므로 절반씩 줄이다가 마지막에 목표 크기로 맞춘다
        BufferedImage current = image;
        while (current.getHeight() / 2 >= pixels)
        {
            current = resize(current, current.getWidth() / 2, current.getHeight() / 2);
        }
        int width = Math.max(1, Math.round(image.getWidth() * pixels / (float) image.getHeight()));
        current = resize(current, width, pixels);
        SCALED.put(key, current);
        return current;
    }

    private static BufferedImage resize(BufferedImage image, int width, int height)
    {
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(image, 0, 0, width, height, null);
        g.dispose();
        return out;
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
