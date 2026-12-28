# 프로젝트 구조 — 열세 시 (SNS 방탈출)

> 2026-12-23 기준. 채팅방 테마별 분리(V24~V26)와 콘텐츠 관리 개편(V27) 뒤의 구조입니다.
> 기능 설명은 [PROJECT_OVERVIEW.md](PROJECT_OVERVIEW.md), 표 정의는 [SCHEMA.md](SCHEMA.md), 계획과 결정은 [PLAN.md](PLAN.md)를 보세요.
> 이 문서는 "어디에 무엇이 있고, 무엇이 무엇을 부르는가"만 다룹니다.

---

## 1. 큰 그림

```
브라우저 (Thymeleaf 화면 + 바닐라 JS)
   │  화면 요청: PageController → templates/*.html
   │  데이터 요청: fetch → /api/**  (JWT 쿠키, api.js가 재발급까지 처리)
   ▼
Spring Security 필터 (JwtAuthenticationFilter → 권한: 공개 / 회원 / 관리자)
   │  관리자 API는 AdminReauthInterceptor가 한 번 더 막음 (재인증)
   ▼
Controller (패키지별, 얇게)  →  Service (규칙 · 트랜잭션)  →  Repository (JPA)
   │                                │
   │                                └─ ApplicationEvent → AchievementEventListener (업적)
   ▼
DTO (Kotlin data class, 패키지/dto)       MySQL 8 (Flyway V1~V27, ddl validate)
```

| 층 | 위치 | 규칙 |
|---|---|---|
| 화면 | `resources/templates`, `resources/static/js·css` | 화면은 껍데기만, 데이터는 JS가 API로 받아 그린다 |
| 컨트롤러 | `*/…Controller.java` | 입력 받기 · 로그인 회원 꺼내기 · 서비스 호출만 |
| 서비스 | `*/…Service.java` | 권한 판단, 규칙, 트랜잭션 경계 |
| 엔티티 · 리포지토리 | `*/…java`, `*/…Repository.java` | 엔티티는 setter 대신 의미 있는 메서드(`release()`, `rename()` …) |
| DTO | `src/main/kotlin/**/dto/*.kt` | 요청 · 응답은 Kotlin, 검증은 Bean Validation |
| 오류 | `global/error` | `BusinessException(ErrorCode)` 하나로 던지고 `GlobalExceptionHandler`가 JSON으로 |
| DB | `resources/db/migration` | 스키마 변경은 반드시 새 Flyway 파일 (기존 파일은 고치지 않음) |

---

## 2. 패키지 지도 (`com.single.snsanimal`)

```
snsanimal
├── global        공통: 설정 · 보안 · 오류 · 기본 엔티티
├── member        회원 · 가입 규칙 · 제재 · 탈퇴 · 테스트 계정
├── auth          로그인 · 토큰 재발급 · 이메일 인증 · 계정 찾기
├── escape        테마 목록 · 테마 공개/숨김 · 표지 · ThemeAccess
├── stage         테마 1 "방탈출": 단계 · 정답 · 힌트 · 대화 · 바다거북 · 이미지 · 인벤토리
├── mystery       테마 2 "머더 미스터리" 엔진: 사건 · 인물 · 단서 · 질문 · 세션 · 엔딩
├── puzzle        테마 3 "문양 퍼즐" 엔진: 퍼즐 세트 · 단계 판정 · 식 맞히기 라운드
├── board         채팅방 · 전체 게시판 · 글 · 댓글 · 좋아요 · 스포일러 차단
├── achievement   업적 · 칭호 (이벤트로만 연결)
├── admin         관리자: 테마 · 콘텐츠 · 채팅방 · 체험 · 회원 · 감사 기록
├── devtools      로컬 전용: 테스트 계정을 원하는 단계로 옮기기
└── web           PageController (화면 라우팅)
```

### 2-1. global
| 하위 | 주요 클래스 | 하는 일 |
|---|---|---|
| `config` | `SecurityConfig`, `JpaConfig`, `ClockConfig`, `OpenApiConfig` | 공개/회원/관리자 경로 구분(`PUBLIC_API`), JPA auditing, 테스트용 `Clock`, Swagger |
| `security` | `JwtProvider`, `JwtAuthenticationFilter`, `RefreshTokenCookie`, `ActiveAdminAuthorizationManager`, `AuthMember` | 쿠키 JWT 인증, 정지된 관리자 차단 |
| `error` | `ErrorCode`, `BusinessException`, `GlobalExceptionHandler`, `ErrorResponse.kt` | 오류 코드 한 곳 관리 (`MEMBER_xxx`, `ADMIN_xxx` …) |
| `entity` | `BaseTimeEntity`, `BaseCreatedEntity` | 생성 · 수정 시각 |

### 2-2. member · auth
- `member`: `Member`(역할 · 상태), `SignupPolicy`, `SanctionPolicy` + `MemberSanction`, `WithdrawalService` + `WithdrawnMember`(탈퇴 보관), `TestAccounts`(관리자 체험용 그림자 계정 구분).
- `auth`: `AuthService`(로그인 · 재발급 · 로그아웃), `RefreshToken`, `LoginAttemptLimiter`, `EmailVerificationService` + `VerificationCodeSender`(SMTP / 데모 구현 두 개), `AccountRecoveryService` + `RecoveryQuestion`.

### 2-3. escape — 테마의 공통 껍데기
- `EscapeTheme`(kind = `ESCAPE` / `MYSTERY` / `PUZZLE`, `hidden`), `ThemePart`(방탈출의 부).
- `ThemeCover`: 표지 이미지 (V27). 공개 주소 `GET /api/escape/themes/{id}/cover`.
- `ThemeAccess`: "이 회원이 이 테마를 볼 수 있나"를 한 곳에서 판단. 숨긴 테마는 관리자 · 체험 계정 말고는 목록, 플레이, 채팅방 어디에도 안 보인다.
  - `RoomGate`(방탈출), `MysteryService.assertCanPlay`, `PuzzleService`, `BoardAccessPolicy`, `ChatRoomService`가 모두 이것을 쓴다.

### 2-4. stage — 테마 1 방탈출
```
Stage ─┬─ StageAnswer (정답 · 필터 단어)       StageProgress (회원별 진행: 상태 · 시도)
       ├─ StageHint                            AnswerAttempt (시도 기록)
       ├─ StageDialogueLine (대본)             StageReward → 인벤토리 이미지
       ├─ StageImage (+ StageImageStorage)     ExpectedQuestion / TurtleSoupQuestion
       └─ StageWord (키워드)
```
- 화면 하나(`/room`)가 `StageType`(TUTORIAL / TURTLE_SOUP / PUZZLE / FINALE)에 따라 바뀐다.
- `RoomService`: 정답 제출 · 힌트 · 이미지. `RoomGate`: 지금 단계에 들어갈 수 있는지. `StageProgressMover`: 다음 단계로 옮기고 `StageEscapedEvent` 발행.
- `TurtleSoupService` + `TurtleSoupJudge` / `ExpectedQuestionJudge`: 예/아니오 질문 판정.
- `DialogueService` + `DialogueScript`: 대본 대화. `AnswerNormalizer`, `AnswerTemplate`, `Keywords`, `Inscription`, `ClockHand`: 입력 정규화와 특수 입력.
- `ImageProcessor` + `ImageFormat`: 업로드 이미지 검사 · 변환 (단계 이미지와 테마 표지가 같이 쓴다).

### 2-5. mystery — 테마 2 머더 미스터리 엔진
```
MysteryCase ─┬─ MysteryStage ── MysteryStageEvidence
             ├─ MysteryNpc ── MysteryDialogue          ← content_key 로 식별 (V27)
             ├─ MysteryClue                             ← content_key
             ├─ MysteryQuestion ── MysteryOption        ← content_key
             └─ MysteryEnding
PlaySession (회원 한 번의 플레이) ── SessionEvent (질문 · 증거 · 메모 · 추리 기록)
```
- `MysteryService`: 세션 시작 → 보고 · 질문 · 증거 · 메모 · 추리 → 최종 판정 → 엔딩. 끝나면 `MysteryFinishedEvent`.
- `MysteryPlay`, `PlaceState`, `EndingCollection`: 세션 상태 계산 (순수 로직, DB 없이 테스트).
- `CaseContent` + `CaseContentLoader`: 사건 전체를 JSON 하나로 읽고 쓰는 모양.

### 2-6. puzzle — 테마 3 문양 퍼즐 엔진
- `PuzzleSet`(내용 JSON + 공개 여부), `PuzzlePlay`(회원 진행), `EquationRound` / `EquationGuess`(식 맞히기 라운드).
- `PuzzleRules`: 단계별 판정 (순수 로직). `ProblemPicker`: 라운드 문제 고르기.
- `PuzzleContentReader` / `PuzzleContentValidator` + `PuzzleContent.kt`: 내용 JSON 읽기와 검사.
- `PuzzleService`: 시작 · 단계 제출 · 라운드 · 엔딩.

### 2-7. board — 채팅방과 게시판
```
ChatRoom (theme, kind, access, partNo/stageNo, name, hidden)
   └─ Post (room_id 또는 전체 게시판) ─┬─ Comment (답글 1단)
                                       ├─ PostLike
                                       └─ PostView
```
| 클래스 | 역할 |
|---|---|
| `ChatRoomKind` | `STAGE`(방탈출 단계 방) · `PLAYING`(함께 푸는 방) · `CUSTOM`(관리자 방) · `REVIEW`(후기 방) |
| `ChatRoomAccess` | `STARTED`(시작한 사람) · `FINISHED`(끝낸 사람) · `ANYONE` |
| `ChatRoomService` | 내가 볼 수 있는 방 목록을 **테마별로** 만든다 (`GET /api/chat-rooms`). 테마가 생기면 방도 자동 생성 (`ensureThemeRooms`, `ensureReviewRoom`) |
| `BoardAccessPolicy` | 판단 다섯 가지: `canEnter`, `hasStarted`, `hasFinished`, `knowsAnswer`, `writesSpoiler` |
| `BoardService` / `CommentService` | 글 · 댓글 쓰기. 쓴 사람이 이미 끝냈으면 스포글로 표시 |
| `BoardViewAssembler` | 읽는 사람 기준으로 가림(`masked`) · 숨김(`hiddenFromOthers`) 결정 |
| `SpoilerMatcher` / `SpoilerRuleFilter` | 정답 단어가 들어간 글 걸러 내기 (단어는 DB에서 읽음) |
| `BoardRef` | 방 id ↔ 화면 주소 연결 |

### 2-8. achievement
- `AchievementEventListener`가 `StageEscapedEvent`, `PostWrittenEvent`, `PostLikedEvent`, `CommentWrittenEvent`, `QuestionAskedEvent`, `MysteryFinishedEvent`를 받는다.
- 알린 쪽 트랜잭션 안에서 실행되므로, 탈출이나 글쓰기가 취소되면 업적도 같이 취소된다.
- `Achievement`(enum 목록), `MemberAchievement`, `MemberTitle` + `TitleLookup`(닉네임 옆 칭호).

### 2-9. admin — 관리자
기능별로 묶으면 다음과 같습니다.

| 묶음 | 클래스 | 주소 |
|---|---|---|
| **테마** | `AdminThemeService/Controller` | `/api/admin/themes` — 정보 수정, 부 이름, 숨김(`/hidden`), 표지(`/cover`) |
| **콘텐츠 (V27)** | `AdminContentService/Controller`, `ContentHandler`, `ContentTarget`, `ContentJson`, `ContentVersion` | `/api/admin/content/{stage\|mystery\|puzzle}/{id}` — 저장 · `/check` · `/export` · `/versions` · `/versions/{n}/restore` |
| 콘텐츠 처리기 | `AdminStageService`, `AdminMysteryService`, `AdminPuzzleService` (모두 `ContentHandler` 구현) | 단계 이미지만 `/api/admin/stages/{id}/images`에 따로 있음 |
| **공개** | `AdminStageStatusController`, `AdminMysteryController`, `AdminPuzzleController` | 준비 중 ↔ 공개 |
| **채팅방** | `AdminChatRoomService/Controller` | `/api/admin/chat-rooms` — 관리자 방 만들기 · 이름 · 입장 조건 · 숨김 · 삭제 |
| **체험** | `AdminPreviewService`, `AdminPreviewController`(방탈출), `AdminMysteryPreviewController`, `AdminPuzzlePreviewController` | `/api/admin/preview/**` — 관리자 그림자 계정으로 실제처럼 플레이 |
| 회원 · 글 | `AdminMemberService`, `AdminPostService`, `AdminWithdrawnMemberService`, `AdminStatsService` | `/api/admin/members`, `/sanctions`, `/posts`, `/stats`, `/withdrawn-members` |
| 보안 · 기록 | `AdminReauth` + `AdminReauthInterceptor` + `AdminWebConfig`, `AdminAuditService` + `AdminActionLog` | 재인증, 모든 변경을 감사 기록에 남김 |

### 2-10. devtools · web
- `devtools`: `DevRoomService` — 테스트 계정(이메일 도메인이 `TestAccounts.DOMAINS`인 회원)만 원하는 단계로 옮기거나 초기화. `@Profile("!prod")`라 운영에는 없음.
- `web/PageController`: 화면 주소 → 템플릿. 옛 주소(`/admin/rooms`, `/mystery/{id}/review`, `/puzzle/{id}/review`)는 새 화면으로 보낸다.

---

## 3. 핵심 흐름

### 3-1. 콘텐츠 관리 (V27 개편 뒤)
```
관리자 화면 (/admin/themes, 테마 하나 고르기)
  탭: 정보 │ 콘텐츠 │ 공개 │ 채팅방 │ 체험
           │
           ▼  JSON 통째로
  AdminContentController ──► AdminContentService
                                │ 1) ContentJson.read  : JSON 모양 검사 (오류는 사람이 읽는 경로로)
                                │ 2) ContentHandler    : 대상별 처리기 (STAGE / MYSTERY / PUZZLE)
                                │      apply()  → 검증 후 저장 (저장하면 '준비 중'으로 돌아감)
                                │      export() → 지금 내용을 JSON으로
                                │ 3) ContentVersion    : 저장할 때마다 버전 기록 (복원 가능)
                                │ 4) AdminAuditService : UPDATE / RESTORE / EXPORT_CONTENT
                                ▼
  check   = 같은 저장을 REQUIRES_NEW 트랜잭션에서 돌리고 무조건 롤백 → "저장해도 되는지"만 확인
  export  = 매번 관리자 비밀번호 확인 + 감사 기록
```
- 머더 미스터리는 `content_key`로 기존 행과 맞춰서 고치므로 회원 플레이 기록이 유지된다. 지워진 행을 참조하던 세션만 초기화(`resetSessions`).
- 퍼즐은 저장해도 진행은 유지하고, 진행 중인 라운드만 정리한다.

### 3-2. 채팅방 입장과 스포일러
```
GET /api/chat-rooms
  ChatRoomService.myRooms
    └ 공개된 테마마다 방 목록 (숨긴 테마 · 숨긴 방은 관리자/체험 계정만)
         └ 방마다 BoardAccessPolicy.canEnter
               STAGE    : 그 단계에 도달했나
               PLAYING  : 테마를 시작했나
               REVIEW   : 테마(또는 부)를 끝냈나
               CUSTOM   : 관리자가 고른 access 규칙
GET  /api/chat-rooms/{id}/posts  → BoardViewAssembler 가 읽는 사람 기준으로 가림 · 숨김
POST /api/chat-rooms/{id}/posts  → writesSpoiler 면 스포글 표시
```

### 3-3. 플레이 → 업적
```
RoomService / MysteryService / BoardService …
   └ publishEvent(StageEscapedEvent 등) ─► AchievementEventListener ─► AchievementService
                                              (같은 트랜잭션, 실패하면 같이 롤백)
```

---

## 4. 화면 (`resources/templates` + `static/js`)

| 화면 | 템플릿 | 스크립트 |
|---|---|---|
| 공통 틀 · 메뉴 | `fragments/layout.html` | `api.js`(fetch + 토큰 재발급), `nav.js`, `theme.js`(다크 모드), `toast.js` |
| 홈 · 로그인 · 가입 · 계정 | `home`, `login`, `signup`, `find-account`, `withdraw` | 같은 이름의 js |
| 테마 목록 | `escape.html` | `escape.js` (표지 이미지 · 숨김 반영) |
| 방탈출 | `room.html` | `room.js` + `room-api.js`, `room-dialogue.js`, `room-soup.js`, `inventory.js`, `inscription.js`, `keywords.js`, `meta-clock.js`, `image-viewer.js` |
| 머더 미스터리 | `mystery.html` | `mystery.js` |
| 퍼즐 | `puzzle.html` | `puzzle.js` (API 주소를 `data-puzzle-api`로 받아 체험 화면과 공유) |
| 채팅방 | `chat.html` + `fragments/community.html`, `fragments/feed.html` | `chat.js`(테마 탭 · 방 고르기), `community.js`, `feed.js`(글 목록 그리기) |
| 전체 게시판 · 글 | `board.html`, `board-post.html` | `board.js`, `board-post.js`, `board-format.js`, `comment-thread.js` |
| 업적 | (홈 안) | `achievements.js` |
| 관리자 (회원 · 글 · 통계 · 기록) | `admin.html` | `admin.js`, `admin-reauth.js` |
| 관리자 테마 관리 | `admin-themes.html` | `admin-themes.js`(탭 5개 · JSON 편집기 · 내보내기 비밀번호 창), `admin-images.js` |

- 관리자 메뉴는 이제 **테마 관리** 하나로 모였다. 따로 있던 채팅방 관리, 미스터리 후기 화면은 지웠다.
- 체험 화면은 일반 화면(`room` / `mystery` / `puzzle`)을 그대로 쓰고 API 주소만 `/api/admin/preview/**`로 바꾼다.

---

## 5. DB (Flyway V1~V27)

| 묶음 | 버전 | 주요 표 |
|---|---|---|
| 회원 · 인증 · 관리 기록 | V1 | `member`, `refresh_token`, `email_verification`, `member_recovery`, `member_sanction`, `withdrawn_member`, `admin_action_log` |
| 방탈출 | V2, V4~V8, V10, V14, V16, V17 | `stage`, `stage_answer`, `stage_hint`, `stage_progress`, `answer_attempt`, `stage_reward`, `stage_image` … |
| 게시판 | V3, V9, V15 | `post`, `comment`, `post_like` (V3) · 제목과 `post_view` (V9) · 답글 (V15) |
| 업적 | V11, V12 | `member_achievement`, `member_title` |
| 테마 | V13 | `theme`, `theme_part` |
| 머더 미스터리 | V18~V21 | `mystery_case`, `mystery_stage`, `mystery_npc`, `mystery_clue`, `mystery_question`, `mystery_option`, `mystery_ending`, `play_session`, `session_event` |
| 퍼즐 | V22, V23 | `puzzle_set`, `puzzle_play`, `equation_round`, `equation_guess` |
| 채팅방 | V24~V26 | `chat_room`(kind · access · hidden · slot 유니크), `post.room_id` |
| 콘텐츠 관리 | V27 | `theme.hidden`, `theme_cover`, `content_version`, 미스터리 표들의 `content_key` |

주의: MySQL DDL은 트랜잭션이 안 된다. 마이그레이션이 중간에 실패하면 이미 바뀐 부분을 손으로 되돌린 뒤 `flyway_schema_history` 행을 지우고 다시 돌려야 한다. V26에서 실제로 겪었다.

---

## 6. 테스트 (`src/test`, 약 490개)

| 종류 | 예 | 방식 |
|---|---|---|
| 순수 로직 | `PuzzleRulesTest`, `MysteryPlayTest`, `EndingCollectionTest`, `AnswerNormalizerTest`, `SpoilerMatcherTest`, `KeywordsTest` | DB 없이 |
| 서비스 단위 | `BoardServiceTest`, `ChatRoomServiceTest`, `RoomServiceTest`, `MysteryServiceTest`, `PuzzleServiceTest`, `AdminThemeServiceTest` … | Mockito |
| DB 통합 | `AdminContentServiceDbTest`, `AdminMysteryServiceDbTest`, `PuzzleDbTest`, `EscapeThemeQueryTest`, `AdminStageServiceQueryTest` | Docker Compose MySQL (Docker가 꺼져 있으면 건너뜀), `@Transactional`로 롤백 |
| 보안 · 화면 | `JwtProviderTest`, `AdminReauthInterceptorTest`, `CommunityTemplateTest` | |
| 공용 준비물 | `ChatRooms`, `PuzzleFixtures` | 가짜 예시 데이터만 (실제 정답 금지) |

---

## 7. 바뀐 것 요약 (최근 순)

| 시기 | 바뀐 것 | 구조상 의미 |
|---|---|---|
| V27 | 콘텐츠 관리 개편 | `ContentHandler` 하나로 세 테마 저장 · 검사 · 내보내기 · 버전을 통일. 관리자 화면을 테마 중심 한 화면으로 |
| V27 | 테마 숨김 · 표지 | `ThemeAccess`가 생겨 숨김 판단이 한 곳으로 |
| V26 | 함께 푸는 방 · 관리자 방 | `ChatRoomKind` 4개 + `ChatRoomAccess` 3개로 방 규칙을 데이터로 |
| V25 | 튜토리얼 글 정리 | 방이 없는 옛 글을 숨겨 전체 게시판 500 오류 해결 |
| V24 | 채팅방을 표로 | "1부 채팅방" 고정에서 테마가 늘면 방도 자동으로 늘어나는 구조로 |
| V22~V23 | 퍼즐 엔진 | 세 번째 테마 종류 `PUZZLE` |
| V18~V21 | 머더 미스터리 엔진 | 두 번째 테마 종류 `MYSTERY` |

---

## 8. 새 기능을 넣을 때 어디를 건드리나

| 하고 싶은 것 | 건드릴 곳 |
|---|---|
| 새 테마 종류 추가 | `ThemeKind` → 새 패키지(엔진) → `ContentHandler` 구현 + `ContentTarget` 값 → `ChatRoomService.ensureThemeRooms` → `BoardAccessPolicy`의 시작 · 끝 판단 → 체험 컨트롤러 → `admin-themes.js` 탭 |
| 새 채팅방 규칙 | `ChatRoomAccess` 또는 `ChatRoomKind` + `BoardAccessPolicy` + 마이그레이션의 check 제약 |
| 새 오류 | `ErrorCode`에 코드 추가 (`ADMIN_030`부터) |
| 새 업적 | `Achievement` enum + 필요한 이벤트를 `AchievementEventListener`에 |
| 표 변경 | 새 `V28__….sql` + 엔티티 + `docs/SCHEMA.md` |
