package game;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* 스킬 버튼의 아이콘 (assets/icons, game-icons.net의 단색 SVG). 버튼 이름으로 찾고, 속성 색을 입혀 그린다.
   Java는 SVG를 읽지 못해서 path의 d 값만 직접 해석한다. */
final class SkillIcons
{
    private static final Color HOLY = new Color(0xE3B74D);
    private static final Color HUMAN = new Color(0xE0734F);
    private static final Color DARK = new Color(0xAD90EA);
    private static final Color COMMON = new Color(0xE4D6B2);

    private static class Icon
    {
        final String file;
        final Color color;

        Icon(String file, Color color)
        {
            this.file = file;
            this.color = color;
        }
    }

    private static final Map<String, Icon> ALL = new HashMap<>();
    private static final Map<String, Path2D> SHAPES = new HashMap<>();

    private static void add(Color color, String... pairs)
    {
        for (int i = 0; i < pairs.length; i += 2)
        {
            ALL.put(pairs[i], new Icon(pairs[i + 1], color));
        }
    }

    static
    {
        add(HOLY, "심판", "hammer-drop", "지혜의 가호", "enlightenment", "신념의 파도", "echo-ripples",
                "치유의 기도", "healing", "마나의 기도", "water-drop", "축복의 기도", "sunbeams",
                "실명 일격", "sight-disabled", "성스러운 창", "barbed-spear", "전술 지휘", "hunting-horn");
        add(HUMAN, "광폭 일격", "axe-swing", "피의 방벽", "bleeding-wound", "포식의 일격", "fangs",
                "맛있는 물", "health-potion", "맛없는 물", "poison-bottle", "폭포수", "waterfall",
                "독화살 연사", "arrow-cluster", "추격의 덫", "wolf-trap", "전술적 후퇴", "run");
        add(DARK, "정신력 흡수", "magic-swirl", "정신력 압축", "brain", "공허 물결", "vortex",
                "생명력 전환", "heart-drop", "순환의 파도", "big-wave", "노화", "hourglass",
                "심연 속 미끼", "fishing-lure", "커져나가는 공포", "terror", "공허 포식", "gluttonous-smile");
        add(COMMON, "공격", "crossed-swords", "턴 넘기기", "sands-of-time", "물약", "round-bottom-flask",
                "다음 층", "stairs-goal");
        // 적의 다음 행동 표시에 쓰는 그림 (색은 그릴 때 정한다)
        add(COMMON, "의도:공격", "crossed-swords", "의도:강타", "hammer-drop", "의도:모으기", "sands-of-time",
                "의도:소환", "vortex", "의도:회복", "healing", "의도:강화", "sunbeams", "의도:약화", "terror");
    }

    private SkillIcons()
    {
    }

    /* (x, y)에서 size 크기로 그린다. tint가 null이면 아이콘의 속성 색. 아이콘이 없으면 false */
    static boolean draw(Graphics2D g, String name, int x, int y, int size, Color tint)
    {
        Icon icon = ALL.get(name);
        Path2D shape = icon == null ? null : SHAPES.computeIfAbsent(icon.file, SkillIcons::load);
        if (shape == null)
        {
            return false;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.translate(x, y);
        g2.scale(size / 512.0, size / 512.0);
        g2.setColor(tint != null ? tint : icon.color);
        g2.fill(shape);
        g2.dispose();
        return true;
    }

    private static Path2D load(String name)
    {
        try
        {
            String svg = Files.readString(new File("assets/icons", name + ".svg").toPath(), StandardCharsets.UTF_8);
            Matcher m = Pattern.compile("<path[^>]* d=\"([^\"]+)\"").matcher(svg);
            Path2D all = new Path2D.Double(Path2D.WIND_NON_ZERO);
            while (m.find())
            {
                if (!m.group(1).equals("M0 0h512v512H0z"))      // 배경 사각형은 뺀다
                {
                    all.append(new Parser(m.group(1)).parse(), false);
                }
            }
            return all;
        }
        catch (IOException | RuntimeException e)
        {
            System.err.println("아이콘을 읽지 못했습니다: " + name);
            return null;
        }
    }

    /* SVG path 문법 해석기 */
    private static class Parser
    {
        private final String d;
        private int p = 0;

        Parser(String d)
        {
            this.d = d;
        }

            private void skip() { while (p < d.length() && (d.charAt(p) == ' ' || d.charAt(p) == ',' || d.charAt(p) == '\n')) p++; }
            private double num() {
            skip(); int s = p; boolean dot = false;
            if (d.charAt(p) == '-' || d.charAt(p) == '+') p++;
            while (p < d.length()) { char c = d.charAt(p); if (Character.isDigit(c)) p++; else if (c == '.' && !dot) { dot = true; p++; } else if (c == 'e') { p += 2; } else break; }
            return Double.parseDouble(d.substring(s, p));
        }
            private boolean flag() { skip(); return d.charAt(p++) == '1'; }
            private Path2D parse() {
            var out = new Path2D.Double(Path2D.WIND_NON_ZERO);
            double x = 0, y = 0, sx = 0, sy = 0, cx = 0, cy = 0; char cmd = 0, last = 0;
            while (true) {
                skip(); if (p >= d.length()) break;
                if (Character.isLetter(d.charAt(p))) cmd = d.charAt(p++);
                char c = Character.toUpperCase(cmd); double ox = Character.isLowerCase(cmd) ? x : 0, oy = Character.isLowerCase(cmd) ? y : 0;
                if (c == 'Z') { out.closePath(); x = sx; y = sy; }
                else if (c == 'M') { x = ox + num(); y = oy + num(); out.moveTo(x, y); sx = x; sy = y; cmd = Character.isLowerCase(cmd) ? 'l' : 'L'; }
                else if (c == 'L') { x = ox + num(); y = oy + num(); out.lineTo(x, y); }
                else if (c == 'H') { x = ox + num(); out.lineTo(x, y); }
                else if (c == 'V') { y = oy + num(); out.lineTo(x, y); }
                else if (c == 'C' || c == 'S') {
                    double ax, ay;
                    if (c == 'C') { ax = ox + num(); ay = oy + num(); } else if (last == 'C' || last == 'S') { ax = 2 * x - cx; ay = 2 * y - cy; } else { ax = x; ay = y; }
                    cx = ox + num(); cy = oy + num(); x = ox + num(); y = oy + num(); out.curveTo(ax, ay, cx, cy, x, y);
                } else if (c == 'Q' || c == 'T') {
                    if (c == 'Q') { cx = ox + num(); cy = oy + num(); } else if (last == 'Q' || last == 'T') { cx = 2 * x - cx; cy = 2 * y - cy; } else { cx = x; cy = y; }
                    x = ox + num(); y = oy + num(); out.quadTo(cx, cy, x, y);
                } else if (c == 'A') {
                    double rx = Math.abs(num()), ry = Math.abs(num()), rot = Math.toRadians(num()); boolean large = flag(), sweep = flag();
                    double nx = ox + num(), ny = oy + num(); arc(out, x, y, nx, ny, rx, ry, rot, large, sweep); x = nx; y = ny;
                } else throw new IllegalArgumentException("cmd " + cmd);
                last = c;
            }
            return out;
        }
            private void arc(Path2D out, double x1, double y1, double x2, double y2, double rx, double ry, double phi, boolean large, boolean sweep) {
            if (rx == 0 || ry == 0) { out.lineTo(x2, y2); return; }
            double cos = Math.cos(phi), sin = Math.sin(phi), dx = (x1 - x2) / 2, dy = (y1 - y2) / 2;
            double px = cos * dx + sin * dy, py = -sin * dx + cos * dy;
            double l = px * px / (rx * rx) + py * py / (ry * ry); if (l > 1) { rx *= Math.sqrt(l); ry *= Math.sqrt(l); }
            double k = Math.sqrt(Math.max(0, (rx * rx * ry * ry - rx * rx * py * py - ry * ry * px * px) / (rx * rx * py * py + ry * ry * px * px)));
            if (large == sweep) k = -k;
            double ccx = k * rx * py / ry, ccy = -k * ry * px / rx;
            double cx = cos * ccx - sin * ccy + (x1 + x2) / 2, cy = sin * ccx + cos * ccy + (y1 + y2) / 2;
            double a1 = Math.atan2((py - ccy) / ry, (px - ccx) / rx), da = Math.atan2((-py - ccy) / ry, (-px - ccx) / rx) - a1;
            if (!sweep && da > 0) da -= 2 * Math.PI; if (sweep && da < 0) da += 2 * Math.PI;
            var a = new Arc2D.Double(-rx, -ry, rx * 2, ry * 2, -Math.toDegrees(a1), -Math.toDegrees(da), Arc2D.OPEN);
            var t = AffineTransform.getTranslateInstance(cx, cy); t.rotate(phi);
            out.append(a.getPathIterator(t), true);
        }
    }
}
