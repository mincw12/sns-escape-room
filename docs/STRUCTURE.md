# 프로젝트 구조 — 열세 시 (SNS 방탈출)

> 2026-12-31 기준 (Flyway V35, 테스트 537개). 열세 시 2부(방탈출 부에 머더 미스터리 사건을 잇기, V28~V34)까지의 구조입니다.
> 기능 설명은 [PROJECT_OVERVIEW.md](PROJECT_OVERVIEW.md), 표 정의는 [SCHEMA.md](SCHEMA.md), 계획과 결정은 [PLAN.md](PLAN.md)를 보세요.
> 이 문서는 "어디에 무엇이 있고, 무엇이 무엇을 부르는가"만 다룹니다.

규모 (대략): Java 18,100줄 · Kotlin DTO 2,200줄 · 테스트 9,100줄 · JS 8,900줄 · CSS 5,600줄 · 템플릿 1,800줄

---

## 1. 큰 그림

```
브라우저 (Thymeleaf 화면 + 바닐라 JS)
   │  화면 요청: PageController → templates/*.html
   │  데이터 요청: fetch → /api/**  (Access 토큰은 메모리에서 Authorization 헤더로,
   │                                 Refresh 토큰은 HttpOnly 쿠키 — api.js 가 재발급까지 처리)
   ▼
Spring Security 필터 (JwtAuthenticationFilter → 권한: 공개 / 회원 / 관리자)
   │  바꾸는 관리자 API 는 AdminReauthInterceptor 가 한 번 더 막음 (10분 재확인)
   ▼
Controller (패키지별, 얇게)  →  Service (규칙 · 트랜잭션)  →  Repository (JPA)
   │                                │
   │                                └─ ApplicationEvent → AchievementEventListener (업적)
   ▼
DTO (Kotlin data class, 패키지/dto)       MySQL 8.4 (Flyway V1~V35, ddl validate)
```

| 층 | 위치 | 규칙 |
|---|---|---|
| 화면 | `resources/templates`, `resources/static/js·css` | 화면은 껍데기만, 데이터는 JS가 API로 받아 그린다. 서버 글은 `textContent` 로만 |
| 컨트롤러 | `*/…Controller.java` | 입력 받기 · 로그인 회원 꺼내기 · 서비스 호출만 |
| 서비스 | `*/…Service.java` | 권한 판단, 규칙, 트랜잭션 경계 |
| 규칙 클래스 | `MysteryPlay`, `PuzzleRules`, `BoardAccessPolicy` … | DB 를 모르는 판단은 따로 빼서 단위 테스트 |
| 엔티티 · 리포지토리 | `*/…java`, `*/…Repository.java` | 엔티티는 setter 대신 의미 있는 메서드(`release()`, `asSlot()` …) |
| DTO | `src/main/kotlin/**/dto/*.kt` | 요청 · 응답은 Kotlin, 검증은 Bean Validation. Java 에서 기본값을 빼고 부르려면 `@JvmOverloads` |
| 오류 | `global/error` | `BusinessException(ErrorCode)` 하나로 던지고 `GlobalExceptionHandler`가 JSON으로 |
| DB | `resources/db/migration` | 스키마 변경은 반드시 새 Flyway 파일 (이미 적용한 파일은 고치지 않음) |

---

## 2. 패키지 지도 (`com.single.snsanimal`)

```
snsanimal
├── global        공통: 설정 · 보안 · 오류 · 기본 엔티티
├── member        회원 · 가입 규칙 · 제재 · 탈퇴 · 테스트 계정
├── auth          로그인 · 토큰 재발급 · 이메일 인증 · 계정 찾기
├── escape        테마 목록 · 부 · 테마 공개/숨김 · 표지 · ThemeAccess · 부 진행(PartProgress)
├── stage         테마 종류 ESCAPE: 단계 · 정답 · 힌트 · 대화 · 바다거북 · 석판 · 이미지 · 보관함
├── mystery       테마 종류 MYSTERY 엔진 (+ 방탈출 부에 붙은 사건): 사건 · 인물 · 단서 · 질문 · 판 · 엔딩 · 그림
├── puzzle        테마 종류 PUZZLE 엔진: 묶음 · 단계 판정 · 수식 신호등
├── board         채팅방 · 전체 게시판 · 글 · 댓글 · 좋아요 · 스포일러 차단
├── achievement   업적 · 칭호 (이벤트로만 연결)
├── admin         관리자: 테마 · 콘텐츠 · 사건 그림 · 채팅방 · 체험 · 회원 · 작업 기록
├── devtools      로컬 전용: 테스트 계정을 원하는 단계로 옮기기
└── web           PageController (화면 라우팅)
```

### 2-1. global
| 하위 | 주요 클래스 | 하는 일 |
|---|---|---|
| `config` | `SecurityConfig`, `JpaConfig`, `ClockConfig`, `OpenApiConfig` | 공개/회원/관리자 경로 구분, JPA auditing(같은 `Clock`), Swagger |
| `security` | `JwtProvider` + `JwtProperties`, `JwtAuthenticationFilter`, `RefreshTokenCookie`, `ActiveAdminAuthorizationManager`, `SecurityErrorHandlers`, `AuthMember` | JWT 인증, 정지된 관리자 차단, 401 · 403 응답 모양 |
| `error` | `ErrorCode`, `BusinessException`, `GlobalExceptionHandler`, `ErrorResponse.kt` | 오류 코드 한 곳 관리 (`MEMBER_xxx`, `MYSTERY_xxx`, `ADMIN_xxx` …) |
| `entity` | `BaseTimeEntity`, `BaseCreatedEntity` | 생성 · 수정 시각 |

### 2-2. member · auth
- `member`: `Member`(`MemberRole` · `MemberStatus`), `MemberService`, `SignupPolicy`, `SanctionPolicy` + `MemberSanction`(`SanctionType`), `WithdrawalService` + `WithdrawnMember`(탈퇴 보관), `TestAccounts`(테스트 계정 = 이메일 도메인으로 구분 — 공개 전 콘텐츠를 볼 수 있다).
- `auth`: `AuthService`(로그인 · 재발급 · 로그아웃, `AuthTokens`), `RefreshToken`(DB 에는 해시만), `LoginAttemptLimiter`, `EmailVerificationService` + `VerificationCodeSender`(`SmtpVerificationCodeSender` / `DemoVerificationCodeSender`), `AccountRecoveryService` + `MemberRecovery` · `RecoveryQuestion`.

### 2-3. escape — 테마의 공통 껍데기
- `EscapeTheme`(`ThemeKind` = `ESCAPE` / `MYSTERY` / `PUZZLE`, `hidden`), `ThemePart`(방탈출의 부).
- `ThemeCover`: 표지 이미지 (V27). 공개 주소 `GET /api/escape/themes/{id}/cover`.
- `ThemeAccess`: "이 회원이 이 테마를 볼 수 있나"를 한 곳에서. 숨긴 테마는 관리자 · 테스트 계정 말고는 목록 · 플레이 · 채팅방 어디에도 안 보인다.
  - `RoomGate`(방탈출), `MysteryService`, `PuzzleService`, `BoardAccessPolicy`, `ChatRoomService`가 모두 이것을 쓴다.
- `PartProgress` (V29): "이 부를 깼나 · 들어갈 수 있나". 방 부 = 마지막 단계 탈출, 사건 부 = 진실 엔딩. 2부부터는 앞 부를 깨야 들어간다.
- `EscapeThemeService`: 목록 한 번에 (테마 → 부 → 내 진행). 사건이 붙은 부는 `mysteryCaseId` · `playing` 을 내려 화면이 사건으로 보낸다.

### 2-4. stage — 테마 종류 ESCAPE (방탈출 방)
```
Stage ─┬─ StageAnswer (정답 · 필터 단어)       StageProgress (회원별 진행: StageProgressStatus · 시도)
       ├─ StageHint                            AnswerAttempt (시도 기록)
       ├─ StageDialogueLine (대본)             StageReward → 보관함(Inventory)
       ├─ StageImage (+ StageImageStorage)     ExpectedQuestion / TurtleSoupQuestion (Verdict)
       └─ StageWord (열쇠 낱말)
```
- 화면 하나(`/room`)가 `StageType`(TUTORIAL / TURTLE_SOUP / PUZZLE / FINALE)에 따라 바뀐다.
- `RoomService`: 정답 제출 · 힌트 · 이미지. `RoomGate`: 지금 단계에 들어갈 수 있는지. `StageProgressMover`: 다음 단계로 옮기고 `StageEscapedEvent` 발행.
- `TurtleSoupService` + `TurtleSoupJudge` / `ExpectedQuestionJudge`: 예/아니오 질문 판정 (AI 판정관을 붙일 자리).
- `DialogueService` + `DialogueScript`: 대본 대화. `AnswerNormalizer`, `AnswerTemplate`, `Keywords`, `ClockHand`: 입력 정규화와 특수 입력.
- `Inscription`: 3 · 5단계 석판의 그림 글자. 1부에서 쓸 수 있는 기호는 `ICONS` 31개뿐 (= `static/img/inscription-icons.svg`, 1부 반전 그림은 빠져 있다).
- `ImageProcessor` + `ImageFormat`: 업로드 이미지 검사 (파일 앞부분으로 PNG · JPEG · WebP). 단계 이미지 · 테마 표지 · 사건 그림이 같이 쓴다.
- `InventoryService`, `StageStatRow`(관리자 통계).

### 2-5. mystery — 테마 종류 MYSTERY 엔진
```
MysteryCase ─┬─ MysteryStage ── MysteryStageEvidence     (지목: 같은 단계 번호에 칸(slot) 여러 줄, V28)
  (part_no:  ├─ MysteryNpc ── MysteryDialogue            ← content_key · 조건(OR 의 AND 묶음) · 주는 단서
   방탈출 부 ├─ MysteryClue                              ← content_key (숨은 자료 = 히든 문제를 연 뒤)
   에 붙으면 ├─ MysteryQuestion ── MysteryOption         ← content_key (모두에게 보내는 질문 = broadcast)
   V29)      ├─ MysteryCombination (맞대 보기 짝, 결과 단서 없으면 문구만 — V33)
             ├─ MysteryEnding (TRUE / INSUFFICIENT / WRONGFUL / HIDDEN)
             ├─ MysteryImage (그림, 데이터는 내려줄 때만 — MysteryImageMeta, V30 · V32)
             └─ 사건 칸: chat_mode · 의심 메모 · 히든 문제와 답 · 뮤즈어 그림(icons, V31)
PlaySession (회원 한 번의 판) ── SessionEvent (EventKind: 보고 · 질문 · 증거 · 메모 · 추리 · 맞대 보기 · 히든 …)
```
- `MysteryPlay`: 판 하나의 규칙 전부 (DB 없이 테스트). 질문 · 증거 · 맞대 보기 · 의심 메모 · 칸 나눈 지목(칸마다 여는 단서 · 서울 날짜로 하루 횟수) · 히든 문제 · 보이는 그림 · 답이 바뀐 질문 · 기본 말 고르기. 6-5 방식(현장 보고 · 단계 추리)과 1대1 대화 방식(`chatMode`)을 같이 안다 — 새 방식은 사건 내용에 있을 때만 켜진다.
- `MysteryService`: 판 시작 · 이어 하기 → 행동 → 엔딩, 사건 그림 · 표지 내려주기. 끝나면 `MysteryFinishedEvent`. 사건 부는 `PartProgress` 로 들어가는지 본다.
- `CaseContent` + `CaseContentLoader`: 사건 하나를 판에 필요한 모양으로 한 번에 읽는다 (그림은 메타만).
- `CaseImage` + `ImageReveal`(ALWAYS / CLUE / ENDING / HIDDEN / SOLVED / COVER / AVATAR), `MuseTokens`(그림 위 뮤즈어 토큰 · 사건 아이콘 SVG 검사).
- `EndingCollection`(엔딩 모음), `PlaceState`, `SessionStatus`, `EndingKind`.

### 2-6. puzzle — 테마 종류 PUZZLE 엔진
- `PuzzleSet`(내용 JSON + 공개 여부), `PuzzlePlay`(회원 진행), `EquationRound` / `EquationGuess`(수식 신호등 라운드).
- `PuzzleRules`: 단계별 판정 (순수 로직). `ProblemPicker`: 라운드 문제 고르기.
- `PuzzleContentReader` / `PuzzleContentValidator` + `PuzzleContent.kt`: 내용 JSON 읽기와 검사.
- `PuzzleService`: 시작 · 단계 제출 · 라운드 · 히든 엔딩.

### 2-7. board — 채팅방과 게시판
```
ChatRoom (theme, kind, access, partNo/stageNo, name, hidden)   ← 표의 생성 칸 slot 으로 자리마다 하나 (사건 부의 함께 푸는 방 = -부 번호)
   └─ Post (room_id 또는 전체 게시판) ─┬─ Comment (답글 1단)
                                       ├─ PostLike
                                       └─ PostView
```
| 클래스 | 역할 |
|---|---|
| `ChatRoomKind` | `STAGE`(방탈출 단계 방) · `PLAYING`(함께 푸는 방) · `CUSTOM`(관리자 방) · `REVIEW`(후기 방) |
| `ChatRoomAccess` | `STARTED`(시작한 사람) · `FINISHED`(끝낸 사람) · `ANYONE` |
| `ChatRoomService` | 내가 볼 수 있는 방 목록을 **테마별로** (`GET /api/chat-rooms`). 콘텐츠를 만들 때 방도 생긴다: `ensureThemeRooms`(머더 미스터리 · 퍼즐), `ensureReviewRoom`(방탈출 부), `ensurePartCaseRooms`(사건이 붙은 부 — 함께 푸는 방 · 후기 방, V29) |
| `BoardAccessPolicy` | `canEnter`, `hasStarted`, `hasFinished`, `knowsAnswer`, `writesSpoiler`. 사건이 붙은 부의 방은 그 사건 기준 |
| `BoardService` / `CommentService` | 글 · 댓글 쓰기. 쓴 사람이 이미 끝냈으면 스포글로 표시 |
| `BoardViewAssembler` | 읽는 사람 기준으로 가림(`masked`) · 숨김(`hiddenFromOthers`) 결정 |
| `SpoilerMatcher` / `SpoilerRuleFilter` | 정답 낱말이 들어간 글 걸러 내기 (낱말은 DB에서 읽음) |
| `BoardRef` | 글이 어느 판(전체 게시판 · 방)에 속하는지 |

### 2-8. achievement
- `AchievementEventListener`가 `StageEscapedEvent`, `PostWrittenEvent`, `PostLikedEvent`, `CommentWrittenEvent`, `QuestionAskedEvent`, `MysteryFinishedEvent`를 받는다.
- 알린 쪽 트랜잭션 안에서 실행되므로, 탈출이나 글쓰기가 취소되면 업적도 같이 취소된다.
- `Achievement`(enum 목록), `MemberAchievement`, `MemberTitle` + `TitleLookup`(닉네임 옆 칭호). '모든 결말'은 엔딩이 둘 이상인 사건에서만.

### 2-9. admin — 관리자
| 묶음 | 클래스 | 주소 |
|---|---|---|
| **테마** | `AdminThemeService/Controller` | `/api/admin/themes` — 새 테마 · 정보 · 부 · 숨김(`/hidden`) · 표지(`/cover`) |
| **콘텐츠** | `AdminContentService/Controller`, `ContentHandler`, `ContentTarget`, `ContentJson`, `ContentVersion` | `/api/admin/content/{stage\|mystery\|puzzle\|case}/{id}` — 넣기 · `/check` · `/export` · `/versions` · `/versions/{n}/restore` |
| 콘텐츠 처리기 | `AdminStageService`, `AdminMysteryService`, `AdminPartCaseContentHandler`(사건이 붙은 부, V29), `AdminPuzzleService` — 모두 `ContentHandler` | 단계 이미지는 `/api/admin/stages/{id}/images`(`AdminStageController`) |
| **사건** | `AdminMysteryController`, `AdminMysteryImageService` | 부를 사건으로 (`/api/admin/mystery/themes/{t}/parts/{p}/case`), 사건 공개, 사건 그림 올리기 · 목록 · 보기 · 지우기 (`/api/admin/mystery/cases/{id}/images`) |
| **공개** | `AdminStageStatusController`, `AdminMysteryController`, `AdminPuzzleController` | 준비 중 ↔ 공개 |
| **채팅방** | `AdminChatRoomService/Controller` | `/api/admin/chat-rooms` — 관리자 방 만들기 · 이름 · 입장 조건 · 숨김 · 삭제 |
| **체험** | `AdminPreviewService`, `AdminPreviewController`(방탈출), `AdminMysteryPreviewController`, `AdminPuzzlePreviewController` | `/api/admin/preview/**` — 관리자 그림자 계정으로 실제처럼 플레이 |
| 회원 · 글 | `AdminMemberService/Controller`, `AdminPostService`, `AdminWithdrawnMemberService/Controller`, `AdminStatsService` | `/api/admin/members`, `/sanctions`, `/posts`, `/stats`, `/withdrawn-members` |
| 보안 · 기록 | `AdminReauth` + `AdminReauthController` + `AdminReauthInterceptor` + `AdminWebConfig`, `AdminAuditService` + `AdminActionLog` | 재확인, 모든 변경을 작업 기록에 (정답 값은 남기지 않음) |

### 2-10. devtools · web
- `devtools`: `DevRoomService/Controller` — 테스트 계정만 원하는 단계로 옮기거나 초기화. `@Profile("!prod")`라 운영에는 없음.
- `web/PageController`: 화면 주소 → 템플릿. 사건 후기 · 퍼즐 후기 주소(`/mystery/{id}/review`, `/puzzle/{id}/review`)와 옛 관리 주소(`/admin/rooms`)는 지금 화면으로 보낸다.

---

## 3. 핵심 흐름

### 3-1. 콘텐츠 관리
```
관리자 화면 (/admin/themes, 테마 하나 고르기)
  탭: 정보 │ 콘텐츠 │ 공개 │ 채팅방 │ 체험
           │
           ▼  JSON 통째로
  AdminContentController ──► AdminContentService
                                │ 1) ContentJson.read  : JSON 모양 검사 (오류는 사람이 읽는 경로로)
                                │ 2) ContentHandler    : 대상별 처리기 (STAGE / MYSTERY / CASE / PUZZLE)
                                │      apply()  → 검증 후 저장 (저장하면 '준비 중'으로 돌아감)
                                │      export() → 지금 내용을 JSON으로
                                │ 3) ContentVersion    : 저장할 때마다 버전 기록 (되돌리기 가능)
                                │ 4) AdminAuditService : UPDATE / RESTORE / EXPORT_CONTENT
                                ▼
  check   = 같은 저장을 REQUIRES_NEW 트랜잭션에서 돌리고 무조건 롤백 → "저장해도 되는지"만 확인
  export  = 매번 관리자 비밀번호 확인 + 작업 기록
```
- 머더 미스터리는 `content_key`로 기존 행과 맞춰 고치므로 판 기록이 이어진다. 대사는 (인물 · 대상 · 단계) 같은 자리의 줄이 id 를 살린다. 사라진 key 를 가리키는 판만 처음부터 (`resetPlays`).
- 사건 그림은 내용 JSON 과 따로 (`AdminMysteryImageService`, 같은 key 로 올리면 새 행 → 주소가 바뀌어 캐시 갱신).
- 퍼즐은 저장해도 진행은 유지하고, 진행 중인 라운드만 정리한다.

### 3-2. 열세 시 2부 — 방탈출 부에 붙은 사건 (V28~V34)
```
방탈출 목록 (/escape)
  EscapeThemeService ── 부에 사건이 있으면 mysteryCaseId ──► /mystery/{caseId}
                         (PartProgress: 앞 부를 깼나)
사건 화면 (mystery.html)
  mystery.js ── 판의 chatMode 면 ──► mystery-chat.js (1대1 대화 화면)
       │                                 │ 질문 · 단서 보여 주기 · 맞대 보기 · 의심 메모 · 칸 나눈 지목 · 히든
       ▼                                 ▼
  /api/mystery/sessions/{id}/…      MysteryService → MysteryPlay (규칙) → SessionEvent 저장
                                     판 응답: 지금 얻은 것만 (못 연 칸의 보기 · 다음 말 · 정답 여부는 없음)
그림: /api/mystery/sessions/{id}/images/{imageId} — 지금 볼 수 있는 그림만 (Api.blob 으로 받아 겹치기를 화면이 그림)
채팅방: 그 사건을 시작하면 함께 푸는 방, 진실 엔딩을 보면 후기 방 (ChatRoom.slot 으로 부마다 하나)
```

### 3-3. 채팅방 입장과 스포일러
```
GET /api/chat-rooms
  ChatRoomService.myRooms
    └ 공개된 테마마다 방 목록 (숨긴 테마 · 숨긴 방은 관리자/테스트 계정만)
         └ 방마다 BoardAccessPolicy.canEnter
               STAGE    : 그 단계에 도달했나
               PLAYING  : 테마(또는 그 부의 사건)를 시작했나
               REVIEW   : 테마(또는 부)를 끝냈나
               CUSTOM   : 관리자가 고른 access 규칙
GET  /api/chat-rooms/{id}/posts  → BoardViewAssembler 가 읽는 사람 기준으로 가림 · 숨김
POST /api/chat-rooms/{id}/posts  → writesSpoiler 면 스포글 표시
```

### 3-4. 플레이 → 업적
```
RoomService / MysteryService / BoardService …
   └ publishEvent(StageEscapedEvent 등) ─► AchievementEventListener ─► AchievementService
                                              (같은 트랜잭션, 실패하면 같이 롤백)
```

---

## 4. 화면 (`resources/templates` + `static/js`)

| 화면 | 템플릿 | 스크립트 |
|---|---|---|
| 공통 틀 · 메뉴 | `fragments/layout.html` | `api.js`(fetch + 토큰 재발급 · `Api.blob`), `nav.js`, `theme.js`(다크 모드), `toast.js` |
| 홈 · 로그인 · 가입 · 계정 | `home`, `login`, `signup`, `find-account`, `withdraw` | 같은 이름의 js, `achievements.js`(홈의 업적 창) |
| 테마 목록 | `escape.html` | `escape.js` (표지 · 부 버튼 · 사건 부는 사건 표지와 '사건 시작하기'), `stages.js`(단계 종류 이름) |
| 방탈출 | `room.html` | `room.js` + `room-api.js`, `room-dialogue.js`, `room-soup.js`, `inventory.js`, `inscription.js`(석판), `keywords.js`, `meta-clock.js`, `image-viewer.js`, `stages.js` |
| 머더 미스터리 | `mystery.html` | `mystery.js`(6-5 방식) → 판이 chatMode 면 `mystery-chat.js`(1대1 대화 · 수첩 · 맞대 보기 · 지목 · 엔딩 · 히든 · 사진 넘겨 보기), `inscription.js`(그림 위 뮤즈어 타일) |
| 퍼즐 | `puzzle.html` | `puzzle.js` (API 주소를 `data-puzzle-api`로 받아 체험 화면과 공유) |
| 채팅방 | `chat.html` + `fragments/community.html`, `fragments/feed.html` | `chat.js`(테마 탭 · 방 고르기), `community.js`, `feed.js`(글 목록) |
| 전체 게시판 · 글 | `board.html`, `board-post.html` | `board.js`, `board-post.js`, `board-format.js`, `comment-thread.js` |
| 관리자 (회원 · 글 · 통계 · 기록) | `admin.html` | `admin.js`, `admin-reauth.js` |
| 관리자 테마 관리 | `admin-themes.html` | `admin-themes.js`(탭 5개 · JSON 편집기 · 사건 부 · 사건 그림 · 내보내기 비밀번호 창), `admin-images.js`, `stages.js` |

- 체험 화면은 일반 화면(`room` / `mystery` / `puzzle`)을 그대로 쓰고 API 주소만 `/api/admin/preview/**`로 바꾼다.
- 그림 글자: 1부 석판과 2부 그림 위 뮤즈어가 같은 색 그림(`static/img/inscription-icons.svg`)을 쓴다. 1부 반전 그림은 저장소가 아니라 사건 내용(DB)에.
- 브라우저에 기억하는 것: 다크 모드, 스포글 숨기기, 2부 도움 표시(`mc-hints`), 퍼즐 판 표시.

---

## 5. DB (Flyway V1~V35)

| 묶음 | 버전 | 주요 표 |
|---|---|---|
| 회원 · 인증 · 관리 기록 | V1 | `member`, `refresh_token`, `email_verification`, `member_recovery`, `member_sanction`, `withdrawn_member`, `admin_action_log` |
| 방탈출 | V2, V4~V8, V10, V14, V16, V17 | `stage`, `stage_answer`, `stage_hint`, `stage_progress`, `answer_attempt`, `stage_reward`, `stage_image` … |
| 게시판 | V3, V9, V15 | `post`, `comment`, `post_like` (V3) · 제목과 `post_view` (V9) · 답글 (V15) |
| 업적 | V11, V12 | `member_achievement`, `member_title` |
| 테마 | V13 | `theme`, `theme_part` |
| 머더 미스터리 | V18~V21 | `mystery_case`, `mystery_stage`, `mystery_npc`, `mystery_clue`, `mystery_question`, `mystery_option`, `mystery_ending`, `play_session`, `session_event` |
| 퍼즐 | V22, V23 | `puzzle_set`, `puzzle_play`, `puzzle_equation_round`, `puzzle_equation_guess` |
| 채팅방 | V24~V26 | `chat_room`(kind · access · hidden · slot 유니크), `post.room_id` |
| 콘텐츠 관리 | V27 | `theme.hidden`, `theme_cover`, `content_version`, 미스터리 표들의 `content_key` |
| 열세 시 2부 | V28~V34 | V28 1대1 대화 사건 (대사 조건 · 주는 단서 · 맞대 보기 · 칸 나눈 지목 · 히든 문제), V29 방탈출 부에 사건 (`mystery_case.part_no`), V30 사건 그림 `mystery_image`, V31 사건 뮤즈어 그림, V32 표지 · 인물 그림, V33 문구만 주는 맞대 보기, V34 기본 말 여러 줄 |
| 스포 필터 낱말 | V35 | `spoiler_word` (테마, 부, 낱말) — 사건 · 퍼즐 내용의 `spoilerWords`, 전체 게시판 · 함께 푸는 방 · 관리자 방 필터 |

- 빈 DB 에 V1~V34 를 처음부터 적용해 확인함 (2026-12-30).
- 주의: MySQL DDL은 트랜잭션이 안 된다. 마이그레이션이 중간에 실패하면 이미 바뀐 부분을 손으로 되돌린 뒤 `flyway_schema_history` 행을 지우고 다시 돌려야 한다 (V26 에서 겪음). 외래키가 쓰는 인덱스를 지울 때는 새 인덱스를 먼저 만든다.

---

## 6. 테스트 (`src/test`, 537개)

| 종류 | 예 | 방식 |
|---|---|---|
| 순수 로직 | `MysteryPlayTest`, `MysteryChatCaseTest`, `PuzzleRulesTest`, `EndingCollectionTest`, `AnswerNormalizerTest`, `SpoilerMatcherTest`, `KeywordsTest`, `InscriptionTest` | DB 없이 |
| 서비스 단위 | `BoardServiceTest`, `ChatRoomServiceTest`, `PartCaseRoomTest`, `RoomServiceTest`, `MysteryServiceTest`, `PuzzleServiceTest`, `AdminMysteryServiceTest`, `AchievementEventListenerTest` … | Mockito |
| DB 통합 | `AdminContentServiceDbTest`, `AdminMysteryServiceDbTest`, `PuzzleDbTest`, `EscapeThemeQueryTest`, `AdminStageServiceQueryTest`, `InsertIfAbsentQueryTest` | Docker Compose MySQL (Docker 가 꺼져 있으면 건너뜀), `@Transactional`로 롤백 — 로컬 개발 DB 를 같이 쓰므로 새 마이그레이션이 그때 적용된다 |
| 보안 · 화면 | `JwtProviderTest`, `ActiveAdminAuthorizationManagerTest`, `AdminReauthInterceptorTest`, `CommunityTemplateTest` | |
| 공용 준비물 | `ChatRooms`, `PuzzleFixtures`, `docs/*-content-example.json` | 가짜 예시 데이터만 (실제 정답 · 이야기 금지) |

- 화면 확인은 테스트와 따로: `docs/BROWSER_CHECK.md` (헤드리스 Chrome 도구는 git 밖 `story/tools/`).

---

## 7. 바뀐 것 요약 (최근 순)

| 시기 | 바뀐 것 | 구조상 의미 |
|---|---|---|
| V34 | 기본 말 여러 줄 | `MysteryNpc.defaultLineFor(seed)` — 보여 준 단서마다 정해진 한 줄 |
| V33 | 문구만 주는 맞대 보기 · 칸마다 여는 지목 | `MysteryCombination.resultClueId` NULL, 둘째 칸부터 `MysteryStage.openClueId` 가 칸을 연다 (표 변경 없이) |
| V30~V32 | 사건 그림 | `MysteryImage` + `ImageReveal`, 그림 위 겹치기(글자 · 누르는 자리 · 뮤즈어 · 시계 · 글자 상자)는 화면이 그림. 1부 석판과 같은 그림 파일 |
| V29 | 방탈출 부에 사건 | `mystery_case.part_no`, `PartProgress`, `ContentTarget.CASE`, 부마다 함께 푸는 방 · 후기 방 |
| V28 | 1대1 대화 사건 | `MysteryPlay` 에 새 방식을 **사건 내용에 있을 때만** 켜는 갈래로 (앞서 만든 사건은 그대로) |
| V27 | 콘텐츠 관리 개편 | `ContentHandler` 하나로 테마들의 넣기 · 검사 · 내보내기 · 버전을 통일. 관리자 화면을 테마 중심 한 화면으로 |
| V27 | 테마 숨김 · 표지 | `ThemeAccess`가 생겨 숨김 판단이 한 곳으로 |
| V26 | 함께 푸는 방 · 관리자 방 | `ChatRoomKind` 4개 + `ChatRoomAccess` 3개로 방 규칙을 데이터로 |
| V24~V25 | 채팅방을 표로 | "1부 채팅방" 고정에서 테마가 늘면 방도 늘어나는 구조로. 방이 없는 옛 글 정리 |
| V22~V23 | 퍼즐 엔진 | 세 번째 테마 종류 `PUZZLE` |
| V18~V21 | 머더 미스터리 엔진 | 두 번째 테마 종류 `MYSTERY` |

---

## 8. 새 기능을 넣을 때 어디를 건드리나

| 하고 싶은 것 | 건드릴 곳 |
|---|---|
| 새 테마 종류 추가 | `ThemeKind` → 새 패키지(엔진) → `ContentHandler` 구현 + `ContentTarget` 값 → `ChatRoomService.ensureThemeRooms` → `BoardAccessPolicy`의 시작 · 끝 판단 → 체험 컨트롤러 → `admin-themes.js` 탭 |
| 방탈출 부를 다른 종류로 | 2부처럼: 엔진에 `part_no` 잇기 → `PartProgress` 의 깼나 판단 → `EscapeThemeService` 목록 → `ensurePartCaseRooms` 같은 방 만들기 → `ContentTarget` |
| 머더 미스터리에 새 방식 | `CaseContent` 에 칸 → `MysteryPlay` 에 **있을 때만** 켜지는 갈래 → 판 응답 DTO(정답이 새지 않게) → `AdminMysteryService` 넣기 · 내보내기 · 검사 → `mystery-chat.js` → 가짜 예시 JSON |
| 새 채팅방 규칙 | `ChatRoomAccess` 또는 `ChatRoomKind` + `BoardAccessPolicy` + 마이그레이션의 check 제약 |
| 새 오류 | `ErrorCode`에 코드 추가 (`ADMIN_030`부터) |
| 새 업적 | `Achievement` enum + 필요한 이벤트를 `AchievementEventListener`에 |
| 표 변경 | 새 `V35__….sql` + 엔티티 + `docs/SCHEMA.md` |
