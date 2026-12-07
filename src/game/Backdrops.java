package game;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import javax.imageio.ImageIO;

/* assets/backgrounds의 배경 그림. 전투, 지도, 상점, 시작 화면이 함께 쓴다. */
final class Backdrops
{
    private static final Map<String, BufferedImage> LOADED = new HashMap<>();

    private Backdrops()
    {
    }

    /* 층에 맞는 배경 이름: 1~5, 6~10, 11~14, 15층 */
    static String nameFor(int level)
    {
        return level >= StageMap.LAST_LEVEL ? "stage_throne" : "stage" + (1 + (level - 1) / 5);
    }

    /* 파일이 없거나 읽지 못하면 null. 부르는 쪽은 직접 그린 배경을 쓴다. */
    static BufferedImage get(String name)
    {
        return LOADED.computeIfAbsent(name, n ->
        {
            File file = new File("assets/backgrounds", n + ".jpg");
            try
            {
                return file.isFile() ? ImageIO.read(file) : null;
            }
            catch (IOException e)
            {
                System.err.println("배경 그림을 읽지 못했습니다: " + file);
                return null;
            }
        });
    }

    /* 비율을 지킨 채 (x, y, w, h)를 꽉 채운다. 그림 높이의 anchor 지점(0~1)이 화면의 anchorY에 오도록 위아래를 맞춘다. */
    static void cover(Graphics2D g, BufferedImage image, int x, int y, int w, int h, double anchor, int anchorY)
    {
        double k = Math.max(w / (double) image.getWidth(), h / (double) image.getHeight());
        int iw = (int) Math.ceil(image.getWidth() * k);
        int ih = (int) Math.ceil(image.getHeight() * k);
        int top = Math.max(y + h - ih, Math.min(y, anchorY - (int) (ih * anchor)));
        Graphics2D g2 = (Graphics2D) g.create();
        g2.clipRect(x, y, w, h);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.drawImage(image, x + (w - iw) / 2, top, iw, ih, null);
        g2.dispose();
    }
}
