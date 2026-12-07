package game;

/* 전투에서 일어난 일 한 건. 백엔드(BattleSession)가 만들고 화면(GUI)이 읽는다.
   화면은 글자 로그를 해석하지 말고 이 객체의 type과 필드를 읽는다. 형식 설명: 전투 로그 형식.md

   필드는 type에 따라 쓰는 것만 채워진다. 쓰지 않는 문자열은 null, 숫자는 0이다. */
public final class BattleEvent
{
    public enum Type
    {
        BATTLE_START,     // 전투 시작
        ROUND_START,      // 라운드 시작. detail = "ALLY" 또는 "ENEMY"(선공 진영)
        ENEMY_INTENT,     // 라운드 시작 때 알리는 적의 다음 행동. actor = 적, detail = 행동 설명
        TURN_SKIPPED,     // 행동하지 못함. actor = 대상, detail = "STUN"(기절), "FEAR"(공포, 기절과 같은 효과) 또는 "TRAP"(덫에 걸려 공격이 취소됨)
        BASIC_ATTACK,     // 아군의 기본 공격. actor, target, value = 준 피해량(방어도 계산 전)
        SKILL_USED,       // 아군의 스킬 사용. actor, detail = 스킬 이름, target = 아군 대상(없으면 null)
        WAIT,             // 아군이 턴을 넘김. actor
        COMBINED_ATTACK,  // 합동공격. actor = 함께 공격한 민첩 아군, target = 공격받은 적, value = 준 피해량(방어도 계산 전)
        MONSTER_ACT,      // 적의 행동. actor, detail = 행동 설명(intent)
        PASSIVE_TRIGGERED, // 패시브 발동. actor = 패시브를 가진 아군, target = 영향받은 쪽(없으면 null), detail = 내용, value = 관련 수치
        HEALTH_CHANGED,   // 체력 변화. target, from -> to
        ARMOR_CHANGED,    // 방어도 변화. target, from -> to
        MANA_CHANGED,     // 마나 변화(아군만). target, from -> to
        TEMP_ARMOR_CHANGED, // 기간이 있는 임시 방어도 변화(아군만). target, from -> to
        EFFECTS_CHANGED,  // 상태 효과 변화. target, detail = 변화 후 효과 목록 문장
        UNIT_APPEARED,    // 전투 중 새로 나타남(소환). target
        UNIT_DIED,        // 쓰러짐. target
        BATTLE_END        // 전투 끝. detail = "VICTORY" 또는 "DEFEAT"
    }

    int seq;                  // 전투에서 몇 번째 이벤트인지 (0부터). BattleSession이 붙인다.
    private final Type type;
    private final int round;
    private final String actor;
    private final String target;
    private final String detail;
    private final int value;
    private final int from;
    private final int to;

    BattleEvent(Type type, int round, String actor, String target, String detail, int value, int from, int to)
    {
        this.type = type;
        this.round = round;
        this.actor = actor;
        this.target = target;
        this.detail = detail;
        this.value = value;
        this.from = from;
        this.to = to;
    }

    public int getSeq()
    {
        return seq;
    }

    public Type getType()
    {
        return type;
    }

    public int getRound()
    {
        return round;
    }

    /* 행동한 쪽의 이름 */
    public String getActor()
    {
        return actor;
    }

    /* 영향을 받은 쪽의 이름 */
    public String getTarget()
    {
        return target;
    }

    public String getDetail()
    {
        return detail;
    }

    public int getValue()
    {
        return value;
    }

    public int getFrom()
    {
        return from;
    }

    public int getTo()
    {
        return to;
    }

    /* 사람이 읽는 한 줄. 화면 아래 로그 창에 그대로 보여 줄 때 쓴다. */
    public String describe()
    {
        switch (type)
        {
            case BATTLE_START:
                return "전투 시작!";
            case ROUND_START:
                return "--- 라운드 " + round + " (" + ("ALLY".equals(detail) ? "아군" : "적") + " 선공) ---";
            case ENEMY_INTENT:
                return actor + "의 다음 행동: " + detail;
            case TURN_SKIPPED:
                return "TRAP".equals(detail) ? actor + "은(는) 덫에 걸려 공격이 취소된다."
                        : "FEAR".equals(detail) ? actor + "은(는) 공포에 질려 행동할 수 없다." : actor + "은(는) 기절해서 행동할 수 없다.";
            case BASIC_ATTACK:
                return actor + "의 공격 -> " + target + " (" + value + ")";
            case SKILL_USED:
                return actor + "이(가) [" + detail + "] 사용" + (target != null ? " -> " + target : "");
            case WAIT:
                return actor + "은(는) 턴을 넘겼다.";
            case COMBINED_ATTACK:
                return "합동 공격! " + actor + "의 공격 -> " + target + " (" + value + ")";
            case MONSTER_ACT:
                return actor + " [" + detail + "]";
            case PASSIVE_TRIGGERED:
                return "    " + actor + " 패시브: " + detail + (target != null ? " (" + target + ")" : "");
            case HEALTH_CHANGED:
                return "    " + target + ": 체력 " + from + "->" + to;
            case ARMOR_CHANGED:
                return "    " + target + ": 방어도 " + from + "->" + to;
            case TEMP_ARMOR_CHANGED:
                return "    " + target + ": 임시 방어도 " + from + "->" + to;
            case MANA_CHANGED:
                return "    " + target + ": 마나 " + from + "->" + to;
            case EFFECTS_CHANGED:
                return "    " + target + ": 상태 " + detail;
            case UNIT_APPEARED:
                return "    " + target + ": 등장";
            case UNIT_DIED:
                return "    " + target + ": 쓰러짐";
            default:
                return "VICTORY".equals(detail) ? "*** 승리! ***" : "*** 패배... ***";
        }
    }

    @Override
    public String toString()
    {
        return "#" + seq + " " + type + " " + describe().trim();
    }
}
