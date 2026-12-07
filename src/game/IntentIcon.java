package game;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.util.List;

/* 몬스터 머리 위의 다음 행동 표시. 그림 + 예상 피해, 그 아래에 행동 이름이나 노리는 대상을 쓴다.
   빨강 = 공격, 주황 = 힘 모으기·조준, 보라 = 소환, 초록 = 회복, 파랑 = 아군 강화, 분홍 = 파티 약화, 회색 = 행동 불가 */
final class IntentIcon
{
    private static final Color ATTACK = new Color(0xE0503F);
    private static final Color CHARGE = new Color(0xF0A030);
    private static final Color SUMMON = new Color(0xB07CE8);
    private static final Color HEAL = new Color(0x6FE07C);
    private static final Color BUFF = new Color(0x5AA8E8);
    private static final Color DEBUFF = new Color(0xD060A8);
    private static final Color IDLE =new Color(0x9A9A9A);
    private static final Font DAMAGE = new Font("Batang", Font.BOLD, 24);
    private static final Font LABEL = new Font("Malgun Gothic", Font.BOLD, 13);

    private IntentIcon()
    {
    }

    /* 마우스를 올렸을 때 보여 주는 설명 */
    static String describe(Monster m, List<PartyMember> allies)
    {
        if (m.isStunned())
        {
            return "기절 (이번 턴은 행동하지 못함)";
        }
        PartyMember target = m.intentTarget(allies);
        String to = target == null ? "" : " → " + target.getName();
        if (isNullified(m))
        {
            return m.intent() + to + " (공격 무효)";
        }
        return m.intent() + to;
    }

    /* (cx, cy)를 가운데로 그린다 */
    static void draw(Graphics2D g0, Monster m, List<PartyMember> allies, int cx, int cy)
    {
        Graphics2D g = (Graphics2D) g0.create();
        Monster.Intent type = m.isStunned() ? null : m.intentType();
        boolean attack = type != null && type.isAttack();
        boolean nullified = attack && isNullified(m);
        Color color = color(type);
        String number = attack ? String.valueOf(nullified ? 0 : m.intentDamage()) : "";

        g.setFont(DAMAGE);
        FontMetrics fm = g.getFontMetrics();
        int numberWidth = attack ? fm.stringWidth(number) + 4 : 0;
        int width = 34 + numberWidth;
        int left = cx - width / 2;

        g.setColor(new Color(10, 7, 6, 190));
        g.fillRoundRect(left - 7, cy - 20, width + 14, 40, 16, 16);
        g.setColor(color);
        g.setStroke(new BasicStroke(type == Monster.Intent.HEAVY_ATTACK || type == Monster.Intent.SNIPE ? 3f : 1.5f));
        g.drawRoundRect(left - 7, cy - 20, width + 14, 40, 16, 16);

        symbol(g, type, color, left + 17, cy);
        if (attack)
        {
            g.setFont(DAMAGE);
            text(g, number, left + 36, cy + 9, nullified ? IDLE : Color.WHITE);
        }

        g.setFont(LABEL);
        String label = label(type, attack ? m.intentTarget(allies) : null);
        if (type != null && m.intentNote() != null)
        {
            label += "  " + m.intentNote();
        }
        // 배경 그림에 묻히지 않도록 어두운 받침을 깔고, 글자는 의도 색을 밝게 해서 쓴다
        int lw = g.getFontMetrics().stringWidth(label);
        g.setColor(new Color(10, 7, 6, 220));
        g.fillRoundRect(cx - lw / 2 - 7, cy + 23, lw + 14, 20, 8, 8);
        text(g, label, cx - lw / 2, cy + 38, lighten(color));
        g.dispose();
    }

    private static Color lighten(Color c)
    {
        return new Color((c.getRed() + 255) / 2, (c.getGreen() + 255) / 2, (c.getBlue() + 255) / 2);
    }

    private static boolean isNullified(Monster m)
    {
        return m.getEffects().has(StatusEffect.Type.ATTACK_NULLIFY);
    }

    private static Color color(Monster.Intent type)
    {
        if (type == null)
        {
            return IDLE;
        }
        switch (type)
        {
            case ATTACK:
            case ATTACK_WEAKEST:
            case ATTACK_ALL:
            case HEAVY_ATTACK:
            case SNIPE:
                return ATTACK;
            case CHARGE:
            case AIM:
                return CHARGE;
            case BUFF:
                return BUFF;
            case DEBUFF:
                return DEBUFF;
            case SUMMON:
                return SUMMON;
            case HEAL:
                return HEAL;
            default:
                return IDLE;
        }
    }

    private static String label(Monster.Intent type, PartyMember target)
    {
        if (type == null)
        {
            return "기절";
        }
        String to = target == null ? "" : " → " + target.getName();
        switch (type)
        {
            case ATTACK:
                return "공격" + to;
            case ATTACK_WEAKEST:
                return "약점 노림" + to;
            case ATTACK_ALL:
                return "전체 공격";
            case HEAVY_ATTACK:
                return "강타" + to;
            case CHARGE:
                return "힘 모으기";
            case SUMMON:
                return "소환";
            case HEAL:
                return "회복";
            case AIM:
                return "저격 조준";
            case SNIPE:
                return "저격" + to;
            case BUFF:
                return "강화";
            case DEBUFF:
                return "약화";
            default:
                return "알 수 없음";
        }
    }

    private static void symbol(Graphics2D g, Monster.Intent type, Color color, int x, int y)
    {
        g.setColor(color);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (type == null)
        {
            g.setFont(DAMAGE);
            text(g, "Z", x - 8, y + 9, color);
            return;
        }
        switch (type)
        {
            case ATTACK:
                sword(g, color, x, y);
                break;
            case ATTACK_ALL:
            case HEAVY_ATTACK:      // 칼 두 자루를 엇갈려 그린다
                sword(g, color, x, y);
                Graphics2D mirror = (Graphics2D) g.create();
                mirror.translate(2 * x, 0);
                mirror.scale(-1, 1);
                sword(mirror, color, x, y);
                mirror.dispose();
                break;
            case AIM:
            case SNIPE:
            case ATTACK_WEAKEST:    // 조준점
                g.drawOval(x - 10, y - 10, 20, 20);
                g.drawLine(x, y - 15, x, y - 5);
                g.drawLine(x, y + 5, x, y + 15);
                g.drawLine(x - 15, y, x - 5, y);
                g.drawLine(x + 5, y, x + 15, y);
                break;
            case CHARGE:            // 위로 향한 겹화살표
                g.drawPolyline(new int[] { x - 10, x, x + 10 }, new int[] { y, y - 10, y }, 3);
                g.drawPolyline(new int[] { x - 10, x, x + 10 }, new int[] { y + 11, y + 1, y + 11 }, 3);
                break;
            case SUMMON:            // 소환진
                g.drawOval(x - 13, y - 13, 26, 26);
                g.drawPolygon(new Polygon(new int[] { x, x - 11, x + 11 }, new int[] { y - 13, y + 7, y + 7 }, 3));
                break;
            case BUFF:              // 위 화살표
                g.drawLine(x, y + 12, x, y - 10);
                g.drawPolyline(new int[] { x - 9, x, x + 9 }, new int[] { y - 2, y - 12, y - 2 }, 3);
                break;
            case DEBUFF:            // 아래 화살표
                g.drawLine(x, y - 12, x, y + 10);
                g.drawPolyline(new int[] { x - 9, x, x + 9 }, new int[] { y + 2, y + 12, y + 2 }, 3);
                break;
            case HEAL:              // 십자
                g.fillRect(x - 4, y - 13, 9, 27);
                g.fillRect(x - 13, y - 4, 27, 9);
                break;
            default:
                g.setFont(DAMAGE);
                text(g, "?", x - 6, y + 9, color);
                break;
        }
    }

    private static void sword(Graphics2D g, Color color, int x, int y)
    {
        g.setColor(color);
        g.fillPolygon(new int[] { x + 13, x + 11, x - 4, x - 8, x + 7 },
                      new int[] { y - 13, y - 5, y + 9, y + 5, y - 11 }, 5);
        g.drawLine(x - 11, y + 1, x - 1, y + 11);      // 손막이
        g.drawLine(x - 7, y + 7, x - 12, y + 12);      // 손잡이
    }

    private static void text(Graphics2D g, String s, int x, int baseline, Color color)
    {
        g.setColor(Color.BLACK);
        g.drawString(s, x + 1, baseline + 1);
        g.setColor(color);
        g.drawString(s, x, baseline);
    }
}
