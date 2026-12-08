package game;

import java.awt.Color;
import java.awt.Insets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/* 화면 오른쪽의 전투 기록. 줄의 종류에 따라 색과 크기를 달리하고, 수치 변화는 늘고 준 양을 함께 적는다.
   받는 글은 BattleEvent.describe()와 GameWindow가 남기는 문장이다. */
final class BattleLog extends JTextPane
{
    private static final Color TEXT = new Color(0xE8DDC0);
    private static final Color GOLD = new Color(0xE3B74D);
    private static final Color DIM = new Color(0x9C9078);
    private static final Color LOSS = new Color(0xFF7A66);
    private static final Color GAIN = new Color(0x83E08E);
    private static final Color MANA = new Color(0x86B8F0);

    private static final Pattern CHANGE = Pattern.compile("(.+): (체력|방어도|임시 방어도|마나) (\\d+)->(\\d+)");

    BattleLog()
    {
        setEditable(false);
        setBackground(new Color(0x0E0A08));
        setMargin(new Insets(4, 8, 4, 8));
    }

    void add(String message)
    {
        String line = message.trim();
        if (line.contains("의 다음 행동: "))
        {
            return;     // 적의 다음 행동은 머리 위에 늘 보이므로 기록에는 남기지 않는다
        }
        boolean detail = message.startsWith("    ");
        Matcher change = CHANGE.matcher(line);
        if (change.matches())
        {
            int from = Integer.parseInt(change.group(3));
            int to = Integer.parseInt(change.group(4));
            Color color = change.group(2).equals("마나") ? MANA : to < from ? LOSS : GAIN;
            write("   " + change.group(1) + "  " + change.group(2) + (to < from ? " -" : " +") + Math.abs(to - from)
                    + "  (" + to + ")", color, 14, false, 0);
        }
        else if (line.startsWith("===") || line.startsWith("***"))
        {
            write(line.replace("=", "").replace("*", "").trim(), GOLD, 17, true, 10);
        }
        else if (line.startsWith("---"))
        {
            write(line.replace("-", "").trim(), GOLD, 15, true, 10);
        }
        else if (detail)
        {
            write("   " + line, DIM, 14, false, 0);
        }
        else
        {
            write(line.replace("->", "→"), TEXT, 15, true, 5);
        }
    }

    private void write(String text, Color color, int size, boolean bold, int above)
    {
        StyledDocument doc = getStyledDocument();
        SimpleAttributeSet style = new SimpleAttributeSet();
        StyleConstants.setFontFamily(style, Fonts.ui(0, size).getFamily());
        StyleConstants.setFontSize(style, size);
        StyleConstants.setBold(style, bold);
        StyleConstants.setForeground(style, color);
        SimpleAttributeSet paragraph = new SimpleAttributeSet();
        StyleConstants.setSpaceAbove(paragraph, above);
        try
        {
            if (doc.getLength() > 0)
            {
                doc.insertString(doc.getLength(), "\n", style);
            }
            int start = doc.getLength();
            doc.insertString(start, text, style);
            doc.setParagraphAttributes(start, text.length(), paragraph, false);
        }
        catch (BadLocationException e)
        {
            throw new IllegalStateException(e);
        }
        setCaretPosition(doc.getLength());
    }
}
