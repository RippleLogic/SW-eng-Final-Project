package game;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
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
    private static final Font DAMAGE = Fonts.title(24);
    private static final Font LABEL = Fonts.ui(Font.BOLD, 15);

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

    /* (cx, cy)는 위쪽 칸(그림 + 피해)의 가운데. 그 아래에 행동 이름과 대상을 두 줄로 쓴다. */
    static void draw(Graphics2D g0, Monster m, List<PartyMember> allies, int cx, int cy)
    {
        Graphics2D g = (Graphics2D) g0.create();
        Monster.Intent type = m.isStunned() ? null : m.intentType();
        boolean attack = type != null && type.isAttack();
        boolean nullified = attack && isNullified(m);
        int hits = attack ? m.intentHits() : 1;
        Color color = color(type);
        String number = !attack ? "" : nullified ? "0"
                : hits > 1 ? m.intentDamage() / hits + "×" + hits : String.valueOf(m.intentDamage());

        g.setFont(DAMAGE);
        FontMetrics fm = g.getFontMetrics();
        int numberWidth = attack ? fm.stringWidth(number) + 6 : 0;
        int width = 32 + numberWidth;
        int left = cx - width / 2;

        g.setColor(new Color(10, 7, 6, 225));
        g.fillRoundRect(left - 9, cy - 21, width + 18, 42, 14, 14);
        g.setColor(color);
        g.setStroke(new BasicStroke(type == Monster.Intent.HEAVY_ATTACK || type == Monster.Intent.SNIPE ? 3.5f : 2f));
        g.drawRoundRect(left - 9, cy - 21, width + 18, 42, 14, 14);

        symbol(g, type, color, left + 16, cy);
        if (attack)
        {
            g.setFont(DAMAGE);
            text(g, number, left + 38, cy + 9, nullified ? IDLE : Color.WHITE);
        }

        String title = hits > 1 ? "연속 공격" : title(type);
        String detail = nullified ? "공격 무효" : detail(type, attack ? m.intentTarget(allies) : null);
        String note = type == null ? null : m.intentNote();
        int lines = note == null ? 2 : 3;

        g.setFont(LABEL);
        FontMetrics lm = g.getFontMetrics();
        int lw = Math.max(lm.stringWidth(title), lm.stringWidth(detail));
        if (note != null)
        {
            lw = Math.max(lw, lm.stringWidth(note));
        }
        // 배경 그림에 묻히지 않도록 어두운 받침을 깔고, 첫 줄(행동)은 의도 색, 둘째 줄(대상)은 흰색으로 쓴다
        g.setColor(new Color(10, 7, 6, 225));
        g.fillRoundRect(cx - lw / 2 - 8, cy + 24, lw + 16, lines * 18 + 5, 10, 10);
        text(g, title, cx - lm.stringWidth(title) / 2, cy + 40, lighten(color));
        text(g, detail, cx - lm.stringWidth(detail) / 2, cy + 58, Color.WHITE);
        if (note != null)
        {
            text(g, note, cx - lm.stringWidth(note) / 2, cy + 76, new Color(0xC8BCA0));
        }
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

    /* 무엇을 하려는가 */
    private static String title(Monster.Intent type)
    {
        if (type == null)
        {
            return "행동 불가";
        }
        switch (type)
        {
            case ATTACK:            return "공격";
            case ATTACK_WEAKEST:    return "약한 아군 공격";
            case ATTACK_ALL:        return "전체 공격";
            case HEAVY_ATTACK:      return "강타";
            case CHARGE:            return "힘 모으기";
            case SUMMON:            return "소환";
            case HEAL:              return "회복";
            case AIM:               return "저격 조준";
            case SNIPE:             return "저격";
            case BUFF:              return "강화";
            case DEBUFF:            return "방해";
            default:                return "알 수 없음";
        }
    }

    /* 누구에게, 또는 어떤 결과가 되는가 */
    private static String detail(Monster.Intent type, PartyMember target)
    {
        if (type == null)
        {
            return "이번 턴 쉼";
        }
        if (target != null && type != Monster.Intent.ATTACK_ALL)
        {
            return "→ " + target.getName();
        }
        switch (type)
        {
            case ATTACK_ALL:        return "→ 아군 모두";
            case CHARGE:            return "공격 없음";
            case AIM:               return "기절시키면 취소";
            case SUMMON:            return "적이 늘어남";
            case HEAL:              return "적 체력 회복";
            case BUFF:              return "적이 강해짐";
            case DEBUFF:            return "아군에게 불리";
            default:                return "대상 없음";
        }
    }

    private static void symbol(Graphics2D g, Monster.Intent type, Color color, int x, int y)
    {
        if (type == null)
        {
            g.setFont(DAMAGE);
            text(g, "Z", x - 8, y + 9, color);
            return;
        }
        String icon;
        switch (type)
        {
            case ATTACK:
            case ATTACK_ALL:        icon = "의도:공격"; break;
            case HEAVY_ATTACK:      icon = "의도:강타"; break;
            case CHARGE:            icon = "의도:모으기"; break;
            case SUMMON:            icon = "의도:소환"; break;
            case HEAL:              icon = "의도:회복"; break;
            case BUFF:              icon = "의도:강화"; break;
            case DEBUFF:            icon = "의도:약화"; break;
            default:                icon = null; break;
        }
        if (icon != null && SkillIcons.draw(g, icon, x - 15, y - 15, 30, color))
        {
            return;
        }
        g.setColor(color);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawOval(x - 10, y - 10, 20, 20);          // 조준점 (저격, 약한 아군 공격)
        g.drawLine(x, y - 15, x, y - 5);
        g.drawLine(x, y + 5, x, y + 15);
        g.drawLine(x - 15, y, x - 5, y);
        g.drawLine(x + 5, y, x + 15, y);
    }

    private static void text(Graphics2D g, String s, int x, int baseline, Color color)
    {
        g.setColor(Color.BLACK);
        g.drawString(s, x + 1, baseline + 1);
        g.setColor(color);
        g.drawString(s, x, baseline);
    }
}
