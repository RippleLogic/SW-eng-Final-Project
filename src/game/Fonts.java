package game;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;

/* 게임에서 쓰는 글꼴 (assets/fonts). 큰 제목은 나눔명조 ExtraBold, 나머지는 Pretendard.
   파일이 없으면 윈도우 기본 글꼴을 쓴다. */
final class Fonts
{
    private static final Font TITLE = load("NanumMyeongjo-ExtraBold.ttf");
    private static final String UI = load("Pretendard-Regular.otf") != null && load("Pretendard-Bold.otf") != null
            ? "Pretendard" : "Malgun Gothic";

    private Fonts()
    {
    }

    /* 게임 제목, 라운드, 창 제목, 피해 숫자처럼 크게 보여 주는 글자 */
    static Font title(int size)
    {
        return TITLE != null ? TITLE.deriveFont((float) size) : new Font("Batang", Font.BOLD, size);
    }

    /* 이름, 버튼, 설명 등. style은 Font.PLAIN 또는 Font.BOLD */
    static Font ui(int style, int size)
    {
        return new Font(UI, style, size);
    }

    /* 이름으로 글꼴을 찾는 곳(HTML 라벨, 말풍선)에서도 쓸 수 있게 등록해 둔다 */
    private static Font load(String file)
    {
        try
        {
            Font font = Font.createFont(Font.TRUETYPE_FONT, new File("assets/fonts", file));
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
            return font;
        }
        catch (IOException | FontFormatException e)
        {
            System.err.println("글꼴을 읽지 못했습니다: " + file);
            return null;
        }
    }
}
