# 최준 담당 코드 설명: API 설계·구현의 타당성

> 발표 때 "왜 이렇게 설계했는지"를 답하기 위한 자료. 코드 그대로를 근거로 썼다.
> 각 항목은 **무엇 → 왜(타당성) → 대안과 한계** 순서. 한계를 먼저 아는 쪽이 질문에 강하다.
> 담당: 몬스터 로직(`Monster`, `NormalMob`, `EliteMob`, 보스들, `StageFactory`) + 화면(`GameWindow`, `ScenePanel`, 대화상자, 효과 클래스)

---

## 0. 한 장 요약

| 질문 | 한 줄 답 |
|------|----------|
| 전체 구조는? | 모델(Combatant/Monster/PartyMember) → 진행(Battle/BattleSession/Run) → 화면(GameWindow/ScenePanel). **화면은 `BattleEvent`만 읽고, 진행 코드는 화면을 모른다.** |
| 둘이 어떻게 협업했나? | `Combatant`, `Monster`, `BattleEvent` 세 가지만 약속. 서로의 내부 구현은 몰라도 된다. |
| 몬스터는 왜 클래스 하나 + enum인가? | 스탯·이미지·역할 같은 **데이터는 enum**에, **행동은 switch**에 모아 새 몬스터 추가 비용을 한 줄 + 한 case로 줄이려고. |
| 예고(intent)는 왜 enum인가? | 화면이 문자열을 파싱하지 않게, 그리고 **예고와 실제 행동이 한 값에서 파생**되게. |
| 왜 Java/Swing? | 수업 과제 `GameCharacter` 상속이 카테고리 조건이고, Swing은 표준 라이브러리라 외부 의존성이 없다. |

---

## 1. 전체 구조와 책임 분리

```
 GameWindow (컨트롤러: 입력, 타이머, 화면 전환)
    │  이벤트를 받아 연출을 지시          ▲ 플레이어 행동(스킬/대상)
    ▼                                    │
 ScenePanel (그리기만 한다)        BattleSession (전투 진행, BattleEvent 발행)
    │                                    │
 Figures / BattleFx / UnitFx / ...      Battle ── Combatant ──┬─ PartyMember (직업, 김경서)
 (효과·그림 클래스)                                            └─ Monster (몬스터, 최준)
```

- **왜 나눴나**: 처음에 둘이 같은 파일(스테이지)을 동시에 고쳐 병합 충돌이 났다. 그래서 *접점을 인터페이스 3개로 고정*하고 안쪽은 각자 자유롭게 했다.
- **타당성**: 직업 로직이 바뀌어도 화면 코드는 바뀌지 않았다. 몬스터를 추가할 때 화면이나 `BattleSession`을 고치지 않는다 (아래 3장).
- **한계**: `GameWindow`가 1,200줄, `ScenePanel`이 2,200줄로 크다. 연출이 많아 한 클래스에 몰렸다. 대신 효과 그리기는 `BattleFx`, `UnitFx`, `WeaponFx`, `TideFx`, `GroundFx`, `Figures`, `IntentIcon` 등으로 이미 분리했다.

---

## 2. `Combatant` 인터페이스 (공유 계약)

```java
String getName();  boolean isDead();
int takeDamage(int amount);        // 물리: 방어도 있으면 25% 경감
int takeMagicDamage(int amount);   // 마법: 경감 없음
Effects getEffects();
```

- **왜 인터페이스인가**: 스킬은 "대상"만 알면 된다. 대상이 아군이든 몬스터든 같은 코드로 피해를 준다. `ScenePanel`의 대상 선택(`unitAt`, `isValid`)도 `Combatant`로만 다룬다.
- **왜 메서드가 5개뿐인가**: 계약이 클수록 서로의 구현을 알아야 한다. 전투에 꼭 필요한 최소만 남겼다.
- **왜 물리/마법을 나눴나**: 방어도 25% 경감 규칙이 "맞는 쪽" 한 곳(`takeDamage`)에서만 계산되게 해서, 스킬 쪽에서 규칙을 반복 구현하지 않게 했다.
- **왜 `Effects`를 반환하나**: 상태 효과(기절, 독 등)를 아군·적이 같은 방식으로 받게 하려고.
- **한계**: 체력·방어도 조회는 인터페이스에 없다. 그건 `Monster`/`PartyMember`가 따로 제공한다.

---

## 3. `Monster` (추상 클래스) — 가장 중요한 설계

### 3.1 Template Method: `act()`는 final, `performAction()`만 재정의

```java
public final void act(Battle battle) {      // 모든 몬스터 공통
    기절/공포면 return
    덫(TRAP) 처리 → 공격하려 하면 취소 + 피해 + 기절
    미끼(BAIT) 확인
    performAction(battle);                   // ← 종류마다 다른 부분
    미끼 정리, 미끼를 물었으면 공포
}
protected abstract void performAction(Battle battle);
```

- **왜 final인가**: 기절·덫·미끼는 *모든* 몬스터에 똑같이 적용돼야 하는 규칙이다. 서브클래스가 `act`를 덮어쓰면 규칙을 빼먹는 몬스터가 생길 수 있다. 서브클래스는 "내 행동"만 쓰면 되고, 공통 규칙은 구조가 보장한다.
- **대안**: 각 몬스터가 `act`를 직접 구현 → 기절 체크를 7+7+보스마다 복붙해야 한다.

### 3.2 `strike()` / `strikeAll()` 보호 메서드

- 공격 한 번에 필요한 일(공격 무효 소모, 피해 배율, **미끼가 있으면 대상 변경 + 피해 40%**, **감시탑 표적 집중**)을 `strike` 한 곳에 모았다.
- **왜**: 서브클래스는 `strike(frontAlly(battle), 1.0)`만 부르면 된다. 새 상태 효과로 대상이 바뀌는 규칙이 생겨도 `Monster` 한 곳만 고친다.
- `frontAlly`, `weakestAlly`는 "지정 불가(UNTARGETABLE)" 아군을 제외하는 규칙을 `targetable()`에 모아 중복을 막았다.

### 3.3 예고(`intentType()`) — 화면과의 약속

```java
enum Intent { ATTACK, ATTACK_WEAKEST, ATTACK_ALL, HEAVY_ATTACK, CHARGE, SUMMON, HEAL, AIM, SNIPE, BUFF, DEBUFF, UNKNOWN }
public Intent intentType()      // 서브클래스가 재정의
public String intent()          // intentType()에서 문장을 만든다
public int intentDamage()       // intentType()에서 예상 피해를 계산 (damageOf 적용)
public PartyMember intentTarget(List<PartyMember>)  // 노리는 대상
```

- **왜 enum인가**: 화면(`IntentIcon`)이 "공격 12"라는 *문자열을 해석*하면 문구를 바꿀 때 화면이 깨진다. enum으로 받으면 색/아이콘을 고르는 데 문자열이 필요 없다.
- **핵심 타당성**: 문장·예상 피해·노리는 대상이 전부 `intentType()` 한 값에서 **파생**된다. 그래서 화면에 보이는 예고가 곧 계약이고, 플레이어가 예고를 믿고 전략을 짤 수 있다.
- **한계(인정할 것)**: 예고(`intentType`)와 실제 행동(`performAction`)을 서브클래스가 각각 switch로 쓰므로 둘이 어긋날 위험이 있다. 이를 `NormalMobTest`, `BattleSessionTest`로 종류별 행동을 하나씩 확인했다 (예: 석궁병은 조준 후 저격, 기절하면 조준이 끊김).
- `intentHits()`, `intentNote()`는 기본값을 두어 *필요한 몬스터만* 재정의하게 했다 (기본 구현을 가진 훅).

### 3.4 피해 처리: `takeDamage` → `receive` + 훅(`onHit`, `onDeath`)

- 방어도 흡수, 25% 경감, 체력 감소를 `receive` 한 곳에서 계산. 피격에 반응하는 몬스터(거머리 숙주 등)는 `onHit`, 죽을 때 효과를 거두는 몬스터는 `onDeath`만 재정의한다.
- **수호기사 대신 맞기**: `protector`가 살아 있으면 `takeDamage`가 protector에게 위임된다. `NormalMob.guardAllies`가 `setProtector`를 걸고, 피해 계산 코드는 이 사실을 모른다 (위임으로 해결).
- `setBanner`, `setProtector`는 **패키지 전용**(접근 제한), `gainArmor`는 public — 몬스터끼리의 상호작용은 같은 패키지에서만 허용하고 밖으로는 열지 않았다.

### 3.5 난이도 조절: `scale(health, damage)`

- 몬스터 클래스는 기본 스탯만 가지고, **층별 배율은 `StageFactory`가 `scale`로 덧입힌다**. 보스의 2페이즈 체력도 `scaledHealth`로 같은 배율을 따른다.
- **왜**: 난이도 숫자를 몬스터 코드에서 분리하면 균형 조정이 한 파일(상수 `NORMAL_HP`, `HP_PER_FLOOR` 등)에서 끝난다. 자동 플레이 250판으로 맞춘 값이라고 주석에 남겼다.

---

## 4. `NormalMob` / `EliteMob`: enum + switch 선택

```java
enum Kind { GHOST_KNIGHT("철갑 수호기사", Role.TANK, 90, 25, 8), ... }   // 데이터
intentType() { switch (kind) {...} }  performAction() { switch (kind) {...} } // 행동
```

- **왜 클래스 14개가 아닌 enum인가**
  1. 새 몬스터 추가 = `Kind`에 한 줄 + switch에 case (주석에 방법을 적어 둠).
  2. 스탯, 역할(`Role`), 이미지 파일명(`imageFile()`), 화면 키(`figureHeight()`)가 한 곳에 있어 빠뜨리기 어렵다.
  3. `StageFactory`가 `Kind.values()`로 목록을 얻어 **자동으로 풀에 들어간다** (코드 수정 없이 출현).
  4. 일반 몬스터는 상태가 `step` 하나 정도로 단순해서 클래스 분리 이득이 작다.
- **한계(인정할 것)**: 정예는 행동이 복잡해서 `EliteMob`이 462줄의 switch 덩어리다. 객체지향적으로는 종류별 클래스(Strategy)가 더 깔끔하다. 기간과 2인 팀 규모에서 *추가가 빠르고 한눈에 보이는 쪽*을 택했고, 몬스터가 수십 종이 되면 클래스 분리가 맞다.
- **화면 정보가 모델에 섞인 점**: `figureHeight()`, `imageFile()`이 몬스터 쪽에 있다. 단점은 모델이 그림을 안다는 것, 장점은 화면이 몬스터 종류를 몰라도 되고(`instanceof` 없이 조회) 몬스터와 이미지가 같이 관리된다는 것. 보스는 `BossArt` 인터페이스(`imageFile`, `figureHeight`)로 같은 규칙을 따르되, 최종 보스는 **2페이즈에서 이미지가 바뀌도록** 값을 상태에 따라 돌려준다.

### 4.1 `Role`과 진형 자동 구성

- `Role`(탱커, 근접, 원거리, 서포터) 순서로 정렬하면 탱커가 맨 앞, 서포터가 맨 뒤에 선다 (`StageFactory`의 `sort`).
- 서포터만 남으면 `fightsAlone()`이 참이 되어 직접 약하게 공격한다 → "전열이 죽었는데 버프만 거는 무한 전투"를 막는 규칙. `NormalMobTest`에 케이스가 있다.

---

## 5. `StageFactory`

- **정적 팩토리** `create(node, random)`: 지도 노드(`Kind`, `level`)를 받아 몬스터 목록을 돌려준다. 상태가 없어서 인스턴스를 만들지 않는다(private 생성자).
- `Random`을 인자로 받는다 → 시드를 주면 같은 전투를 재현할 수 있어 테스트가 쉽다.
- 일반 몬스터는 종류가 **겹치지 않게** 뽑는다. 이유: 전투 기록(`BattleEvent`)이 `actor`/`target`을 **이름 문자열**로 구분하기 때문이다. (한계: 이름 문자열 식별은 취약한 설계. 이름 중복을 팩토리에서 막아 보완했다.)
- 정예는 전열이면 맨 앞(`front++`), 후열이면 맨 뒤에 넣는다.

---

## 6. 보스 (`CorpseRam`, `ZealotEnforcer` + `Inquisitor`, `FinalBoss`)

- `FinalBoss`는 **페이즈 상태 기계**: 1페이즈(피의 검 → 의식 → 선혈 폭발) → 체력 0에서 `revive(SECOND_HEALTH)`로 부활 → 전열 정예를 **소환**(`Battle.addEnemy`) → 2페이즈.
- 중간 보스들의 기믹을 합쳐 쓴다는 제안서 요구를 최종 보스가 반영한다 (저지 목표, 흡혈, 소환).
- 소환이 가능한 이유: `Battle.addEnemy`가 전투 중 적을 추가할 수 있게 열려 있고, 화면은 `UNIT_APPEARED` 이벤트로 나타남을 연출한다 (`ScenePanel.appeared`).

---

## 7. 화면 설계

### 7.1 데이터 흐름: 이벤트 구독

```
BattleSession.emit(BattleEvent) → listener → GameWindow.onEvent(e)
      switch (e.getType()) { BASIC_ATTACK → scene.attack(...), MONSTER_ACT → scene.skill/shoot/..., ... }
```

- **왜 이벤트인가**: 화면이 `BattleSession` 내부 상태를 직접 건드리거나 로그 문장을 해석하지 않게. `BattleEvent`는 불변 객체(`final` 필드, getter만)이고 `type`으로 필드 의미가 정해진다.
- **한계**: 한 클래스에 모든 종류를 담아 `value/from/to`의 의미가 type마다 다르다. 형식 문서(`전투 로그 형식.md`)로 보완했다.
- 로그 창에는 `e.describe()`를 그대로 쓰고, 연출은 type으로 한다 → 문장과 연출이 분리된다.

### 7.2 타이머 두 개와 연출 대기

- `animTimer`(33ms): 화면을 계속 다시 그린다 (애니메이션).
- `enemyTimer`: 적 차례를 **한 행동씩** `session.enemyStep()`로 진행한다. `enemyStep()`이 "더 남았나"를 돌려주므로 화면이 한 번에 한 동작씩 보여 줄 수 있다.
- `scene.busyFor()`가 "지금 연출이 끝나기까지 남은 시간"을 돌려주고, 다음 적 행동은 그 뒤에 예약된다 (`Math.max(850, scene.busyFor() + 400)`). → 연출이 겹치지 않는다.

### 7.3 입력: 행동 선택 → 대상 선택

- `aim(Skill.Target, name, Consumer<Combatant>)`: 스킬 종류(`Skill.Target`)에 따라 유효한 대상만 강조(`isValid`)하고, 클릭하면 **람다(`Consumer`)가 실행**된다. 스킬마다 `if`를 쓰지 않고 *대상 종류*로 일반화했다.
- 모든 행동은 `perform(Runnable)`를 거친다: **행동 전후 스냅샷(`snapshot`)을 비교**해 체력/방어도 변화를 숫자로 띄우고(`spawnChanges`), `refreshHud`, `proceed`를 부른다. 화면 갱신 로직이 한 곳이다.
- 단축키/우클릭 취소는 `InputMap/ActionMap`으로 등록(`installKeys`).

### 7.4 화면 구성 클래스

| 클래스 | 역할 |
|--------|------|
| `GameWindow` | 컨트롤러. 화면 전환(CardLayout), 입력, 타이머 |
| `ScenePanel` | 전투 장면 그리기. 배치(`unitX`), 그리기(`paintUnit`), 연출 호출용 메서드들 |
| `BattleFx`, `UnitFx`, `WeaponFx`, `TideFx`, `GroundFx` | 짧은 효과 / 유닛에 붙는 그림 / 무기 동작 / 직업별 연출 |
| `Figures` | 캐릭터 그림. 이미지가 있으면 이미지, 없으면 도형으로 대체 (자산이 없어도 실행됨) |
| `IntentIcon` | 몬스터 머리 위 예고. `Monster.intentType()`만 읽는다 |
| `GameDialog`, `PartySelectDialog`, `MapDialog`, `EquipmentDialog`, `ShopDialog` | 모달 대화상자들. 닫히면 결과를 돌려주는 `static show(...)` 형태 |
| `TitlePanel`, `EndPanel` | 시작 / 종료 화면 |

- **화면 크기 대응**: 좌표를 고정 크기로 두고 `scale()`로 배율을 곱한다. 배율이 소수(1.75배 등)일 때 `drawImage`가 느려서 `cached`로 미리 크기에 맞춰 그려 두는 방식으로 최적화했다 ("Speed up rendering on scaled displays" 커밋).

### 7.5 `Run` 상태 기계와 화면

- `Run.State { MAP, BATTLE, EVENT, CLEARED, GAME_OVER }`가 진행 단계를 하나로 표현한다. 잘못된 순서의 호출(전투 중 장비 변경, 이벤트에서 상점+여관 둘 다 선택 등)은 `IllegalStateException`으로 막는다 → 화면 버그가 규칙을 깨지 못한다.
- `GameWindow.pickStage`는 지도 → 이벤트/전투 → `chooseNext`(장비 창) → 다시 지도의 흐름을 그대로 따른다.

---

## 8. 시연 모드 (오늘 추가한 부분) — 설계 설명

- F12로 토글하는 **숨은 모드**. 평소에는 `demo=false`라서 모든 시연 메서드가 `return false`로 막힌다 (`Run.demoJumpTo`의 첫 줄 가드).
- 규칙은 바꾸지 않고 *진행만 건너뛴다*: `BattleSession.demoWin()`은 몬스터에게 피해를 주고 **기존 `checkEnd()`를 그대로 호출**한다 → 승리 처리, 보상, 이벤트 흐름이 실제 전투와 동일한 경로를 탄다.
- 한계: `Run.java`는 스테이지 구조(김경서 담당) 파일이라 시연 메서드를 거기에 넣은 점은 협의가 필요하다.

---

## 9. 예상 질문과 답 (그대로 외우지 말고 이유를 이해하고 말할 것)

**Q1. `Monster.act`를 왜 final로 했나?**
기절, 덫, 미끼는 모든 몬스터에 똑같이 적용돼야 하는 규칙이라서. 서브클래스가 덮어쓰면 규칙을 빠뜨릴 수 있으므로 공통 흐름은 부모가 고정하고 `performAction`만 재정의하게 했다.

**Q2. 몬스터를 왜 클래스가 아니라 enum으로 나눴나? 객체지향적이지 않다.**
맞다, 트레이드오프다. 이번 범위에서는 추가가 한 줄이고 스탯·이미지·역할이 한곳에 모여 빠뜨릴 일이 적은 쪽을 택했다. 정예처럼 행동이 복잡한 쪽은 switch가 길어졌고, 종류가 더 늘면 Strategy로 분리하는 게 맞다.

**Q3. 화면이 몬스터를 어떻게 아나?**
`Monster`가 제공하는 `intentType()`, `intentDamage()`, `intentTarget()`, `getKind()` 같은 조회용 메서드만 쓴다. 로그 문자열은 해석하지 않고 `BattleEvent`의 type과 필드를 읽는다.

**Q4. 예고와 실제 행동이 어긋날 수 있지 않나?**
구조상 가능성이 있어서(둘이 각각의 switch) 테스트로 확인했다. 개선한다면 예고를 먼저 정하고 행동이 그 값을 읽도록 단일화하면 된다.

**Q5. 이름 문자열로 대상을 구분하는 건 위험하지 않나?**
맞다. `BattleEvent`가 이름 문자열을 쓰기 때문에 `StageFactory`가 일반 몬스터가 겹치지 않게 뽑는다. 완전한 해결은 ID 필드를 두는 것이다.

**Q6. 왜 `Random`을 주입하나?**
시드를 고정하면 전투를 재현할 수 있어서 테스트와 밸런스 시뮬레이션(자동 플레이 250판)이 가능하다.

**Q7. 두 사람이 어떻게 충돌 없이 개발했나?**
접점을 `Combatant`, `Monster`, `BattleEvent` 세 가지로 고정했다. 같은 파일을 동시에 고쳐 충돌했던 경험 이후 브랜치를 `map`/`ui`로 나누고 `main`에 통합했다.

**Q8. AI 도구는 어디에 썼고, 책임은 누가 지나?**
(본인이 실제로 쓴 범위를 사실대로 답할 것.) 코드의 구조와 설계 결정은 위 표처럼 설명할 수 있어야 하고, 설명하지 못하는 부분이 있다면 그 부분을 먼저 이해하고 오는 것이 안전하다.

---

## 10. 발표 전 자가 점검 (이 중 설명 못 하는 게 있으면 코드를 직접 열어 볼 것)

1. `Monster.act()`의 흐름을 그림 없이 말할 수 있는가? → `Monster.java`
2. `intentType()`이 화면에 어떻게 전달되는가? → `IntentIcon.java`, `GameWindow.onEvent`의 `MONSTER_ACT`
3. `NormalMob`에 몬스터 하나를 추가하려면 무엇을 고치는가? (Kind 한 줄, 두 switch, 이미지 파일)
4. `StageFactory.create`가 정예 수와 배치를 정하는 규칙은?
5. `enemyTimer`와 `busyFor()`가 왜 필요한가?
6. `perform()`이 행동 전후 스냅샷을 비교하는 이유는?
7. 한계를 스스로 말할 수 있는가? (enum+switch, 이름 문자열 식별, 큰 클래스)
