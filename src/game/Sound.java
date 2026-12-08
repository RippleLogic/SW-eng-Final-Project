package game;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/* 효과음. assets/sounds/<이름>.wav가 있으면 그 파일을, 없으면 코드로 만든 소리를 낸다.
   여러 소리가 겹칠 수 있게 직접 섞어서 내보낸다. 소리 장치가 없으면 아무 일도 하지 않는다.
   이름: click, slash, hit, heavy, arrow, magic, potion, glass, holy, dark, heal, guard, shatter, death,
         coins, horn, win, lose, quake */
final class Sound
{
    private static final int RATE = 44100;
    private static final float VOLUME = 0.55f;

    private static class Voice
    {
        final float[] data;
        int at;         // 음수면 아직 시작 전

        Voice(float[] data, int at)
        {
            this.data = data;
            this.at = at;
        }
    }

    private static final Map<String, float[]> CLIPS = new HashMap<>();
    private static final Map<String, Long> LAST = new HashMap<>();
    private static final List<Voice> VOICES = new ArrayList<>();
    private static boolean started = false;
    private static volatile boolean muted = false;

    private Sound()
    {
    }

    static boolean isMuted()
    {
        return muted;
    }

    static void setMuted(boolean value)
    {
        muted = value;
    }

    static void play(String name)
    {
        play(name, 0);
    }

    /* delay 밀리초 뒤에 낸다. 같은 소리가 거의 동시에 겹치면(전체 공격 등) 한 번만 낸다. */
    static void play(String name, long delay)
    {
        if (muted)
        {
            return;
        }
        synchronized (VOICES)
        {
            long when = System.currentTimeMillis() + Math.max(0, delay);
            Long last = LAST.get(name);
            if (last != null && Math.abs(when - last) < 70)
            {
                return;
            }
            LAST.put(name, when);
            VOICES.add(new Voice(CLIPS.computeIfAbsent(name, Sound::load), -(int) (Math.max(0, delay) * RATE / 1000)));
            if (!started)
            {
                started = true;
                Thread mixer = new Thread(Sound::mix, "sound");
                mixer.setDaemon(true);
                mixer.start();
            }
            VOICES.notifyAll();
        }
    }

    private static void mix()
    {
        AudioFormat format = new AudioFormat(RATE, 16, 1, true, false);
        try (SourceDataLine line = AudioSystem.getSourceDataLine(format))
        {
            line.open(format, 4096);
            line.start();
            byte[] out = new byte[1024];
            while (true)
            {
                synchronized (VOICES)
                {
                    while (VOICES.isEmpty())
                    {
                        VOICES.wait();
                    }
                    for (int i = 0; i < out.length / 2; i++)
                    {
                        float sum = 0;
                        for (Voice v : VOICES)
                        {
                            if (v.at >= 0 && v.at < v.data.length)
                            {
                                sum += v.data[v.at];
                            }
                            v.at++;
                        }
                        int sample = (int) (Math.max(-1, Math.min(1, sum * VOLUME)) * 32767);
                        out[i * 2] = (byte) sample;
                        out[i * 2 + 1] = (byte) (sample >> 8);
                    }
                    VOICES.removeIf(v -> v.at >= v.data.length);
                }
                line.write(out, 0, out.length);
            }
        }
        catch (Exception e)
        {
            System.err.println("소리를 낼 수 없습니다: " + e.getMessage());
            muted = true;
        }
    }

    private static float[] load(String name)
    {
        File file = new File("assets/sounds", name + ".wav");
        if (file.isFile())
        {
            AudioFormat format = new AudioFormat(RATE, 16, 1, true, false);
            try (AudioInputStream in = AudioSystem.getAudioInputStream(format, AudioSystem.getAudioInputStream(file)))
            {
                byte[] bytes = in.readAllBytes();
                float[] data = new float[bytes.length / 2];
                for (int i = 0; i < data.length; i++)
                {
                    data[i] = (short) ((bytes[i * 2] & 0xFF) | (bytes[i * 2 + 1] << 8)) / 32768f;
                }
                return data;
            }
            catch (Exception e)
            {
                System.err.println("효과음을 읽지 못했습니다: " + file);
            }
        }
        return synth(name);
    }

    /* ---- 소리 만들기 ---- */

    static float[] synth(String name)
    {
        switch (name)
        {
            case "click":   return tone(0.05, 700, 500, 0.25);
            case "slash":   return noise(0.18, 3.2, 0.15, 0.3);
            case "hit":     return sum(tone(0.16, 160, 60, 0.7), noise(0.07, 0.25, 0.3, 0.1));
            case "heavy":   return sum(tone(0.4, 110, 35, 0.9), noise(0.2, 0.4, 0.15, 0.05));
            case "arrow":   return noise(0.22, 1.1, 0.6, 0.4);
            case "magic":   return sum(tone(0.35, 420, 900, 0.22), tone(0.35, 633, 1350, 0.12));
            case "potion":  return tone(0.28, 300, 650, 0.2);
            case "glass":   return sum(noise(0.2, 0.3, 0.9, 0.02), tone(0.18, 2400, 2100, 0.15), tone(0.12, 3300, 3000, 0.1));
            case "holy":    return sum(bell(0.7, 523, 0.18), bell(0.7, 659, 0.15), bell(0.7, 784, 0.13));
            case "dark":    return sum(tone(0.65, 180, 55, 0.4), tone(0.65, 187, 58, 0.3), noise(0.5, 0.12, 0.05, 0.5));
            case "heal":    return notes(0.09, 0.2, 523, 659, 784, 1047);
            case "guard":   return sum(bell(0.3, 880, 0.2), bell(0.3, 1320, 0.14));
            case "shatter": return sum(noise(0.3, 0.45, 0.8, 0.02), bell(0.25, 1760, 0.12));
            case "death":   return sum(tone(0.7, 220, 45, 0.45), noise(0.6, 0.18, 0.08, 0.2));
            case "coins":   return notes(0.055, 0.22, 1568, 2093, 1760, 2349, 1976, 2637);
            case "horn":    return sum(tone(0.8, 147, 147, 0.25), tone(0.8, 220, 220, 0.18), tone(0.8, 294, 290, 0.12));
            case "win":     return notes(0.14, 0.28, 523, 659, 784, 1047, 784, 1047);
            case "lose":    return notes(0.3, 0.28, 392, 330, 262, 196);
            case "quake":   return sum(noise(0.5, 0.6, 0.03, 0.1), tone(0.5, 80, 40, 0.5));
            default:        return new float[0];
        }
    }

    /* 높이가 from에서 to로 변하며 사그라드는 음 */
    private static float[] tone(double seconds, double from, double to, double volume)
    {
        float[] data = new float[(int) (seconds * RATE)];
        double phase = 0;
        for (int i = 0; i < data.length; i++)
        {
            double k = i / (double) data.length;
            phase += 2 * Math.PI * (from + (to - from) * k) / RATE;
            data[i] = (float) (Math.sin(phase) * volume * envelope(i, k, 0.005));
        }
        return data;
    }

    /* 높이가 일정하고 길게 울리는 종소리 */
    private static float[] bell(double seconds, double hz, double volume)
    {
        float[] data = new float[(int) (seconds * RATE)];
        for (int i = 0; i < data.length; i++)
        {
            double t = i / (double) RATE;
            double fade = Math.exp(-4 * t / seconds) * (1 - i / (double) data.length);
            data[i] = (float) ((Math.sin(2 * Math.PI * hz * t) + 0.3 * Math.sin(2 * Math.PI * hz * 2.76 * t)) * volume * fade);
        }
        return data;
    }

    /* 바람 소리나 부서지는 소리. bright가 클수록 날카롭고, attack은 소리가 커지는 구간의 비율 */
    private static float[] noise(double seconds, double volume, double bright, double attack)
    {
        Random random = new Random(7);
        float[] data = new float[(int) (seconds * RATE)];
        double smooth = 0;
        for (int i = 0; i < data.length; i++)
        {
            double k = i / (double) data.length;
            smooth += bright * (random.nextDouble() * 2 - 1 - smooth);
            data[i] = (float) (smooth * volume * envelope(i, k, attack));
        }
        return data;
    }

    private static double envelope(int i, double k, double attack)
    {
        double rise = Math.min(1, k / attack);
        return rise * (1 - k) * (1 - k);
    }

    /* 음을 step초 간격으로 이어서 낸다 */
    private static float[] notes(double step, double volume, double... hz)
    {
        float[] data = new float[(int) ((step * hz.length + 0.3) * RATE)];
        for (int n = 0; n < hz.length; n++)
        {
            float[] one = bell(0.3, hz[n], volume);
            int start = (int) (n * step * RATE);
            for (int i = 0; i < one.length && start + i < data.length; i++)
            {
                data[start + i] += one[i];
            }
        }
        return data;
    }

    private static float[] sum(float[]... parts)
    {
        int length = 0;
        for (float[] p : parts)
        {
            length = Math.max(length, p.length);
        }
        float[] data = new float[length];
        for (float[] p : parts)
        {
            for (int i = 0; i < p.length; i++)
            {
                data[i] += p[i];
            }
        }
        return data;
    }
}
