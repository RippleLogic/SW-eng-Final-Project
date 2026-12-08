package game;

import java.awt.Color;
import java.awt.Graphics;

import javax.swing.JComponent;
import javax.swing.Timer;

/* 창 위에 덮는 검은 막. 화면이 바뀔 때 어두운 상태에서 서서히 걷힌다. 마우스 입력은 가로채지 않는다. */
final class Fader extends JComponent
{
    private static final int LENGTH = 450;
    private long since = 0;
    private final Timer timer = new Timer(30, e ->
    {
        repaint();
        if (System.currentTimeMillis() - since >= LENGTH)
        {
            ((Timer) e.getSource()).stop();
            setVisible(false);
        }
    });

    void start()
    {
        since = System.currentTimeMillis();
        setVisible(true);
        timer.restart();
    }

    @Override
    protected void paintComponent(Graphics g)
    {
        double left = 1 - (System.currentTimeMillis() - since) / (double) LENGTH;
        if (left > 0)
        {
            g.setColor(new Color(0, 0, 0, (int) (255 * Math.min(1, left))));
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    }
}
