# 프로젝트 전체 정리 — 열세 시 (SNS 방탈출)

> 2026-12-19 기준, 코드 · 문서 전체를 읽고 정리한 지도. 결정의 원본은 `PLAN.md`(기획) · `SCHEMA.md`(DB) 이고, 이 문서는 "어디에 무엇이 있는지" 를 한눈에 보려는 요약이다.
> 정답 · 진상 · 퍼즐 내용은 저장소에 없다 (`story/` 는 gitignore, 실제 내용은 DB). 이 문서에도 넣지 않는다.

---

## 1. 한 줄 요약

추리 · 퍼즐 테마를 직접 풀고, **같은 진행 단계의 사람들과 채팅방에서 이야기하는 SNS**.
서버가 정답 · 진행 · 접근을 모두 쥐고, 진행이 다른 사람 사이의 **스포일러를 서버에서 막는 것**이 핵심 설계 포인트다.

| 항목 | 내용 |
|---|---|
| 형태 | 1인 개발 포트폴리오 (2026-11 ~), 배포 전 (AWS 배포는 마지막) |
| 브랜치 | `feature/escape-room` (main 으로 아직 합치지 않음) |
| 패키지 / DB 이름 | `com.single.snsanimal` / `snsanimal` — 처음 주제(동물 성향 SNS)의 흔적, 바꾸지 않기로 함 |
| 규모 (대략) | Java 15,100줄 · Kotlin DTO 1,900줄 · 테스트 8,100줄(483개) · JS 7,600줄 · CSS 4,900줄 · 템플릿 1,800줄 · 마이그레이션 V1~V26 · 커밋 95개 |

---

## 2. 기술 스택

| 분야 | 사용 |
|---|---|
| 언어 | Java 21 (엔티티 · 서비스 · 설정), Kotlin 2.3 (DTO 만) |
| 프레임워크 | Spring Boot 4.1, Spring Security 7, Spring Data JPA (Hibernate 7), Bean Validation, Jackson 3 |
| DB | MySQL 8.4 (Docker Compose, 볼륨 `snsanimal-mysql-data`), Flyway, `ddl-auto=validate` |
| 인증 | JWT (Nimbus) Access 30분 + Refresh 14일 (HttpOnly · SameSite=Strict 쿠키, DB 에는 SHA-256 해시) |
| 화면 | Thymeleaf 템플릿 + 순수 JavaScript (데이터는 모두 REST API), 인라인 스크립트 없음 (CSP `script-src 'self'`) |
| 기타 | springdoc (Swagger UI, prod 에서 끔), TwelveMonkeys WebP, Spring Mail (prod 가입 인증 메일) |
| 테스트 | JUnit 5 · Mockito · AssertJ. 대부분 단위 테스트, `*DbTest` · `*QueryTest` · `contextLoads` 는 Docker MySQL 필요 |

실행: `./gradlew bootRun` → <http://localhost:8080> (MySQL 컨테이너는 `spring-boot-docker-compose` 가 같이 띄움). 테스트: `./gradlew test`.

---

## 3. 서비스 구성 — 테마 3개 + 소통

### 3-1. 테마 (방탈출 목록 `/escape`)
`theme` 표 하나에 종류(`theme.kind`)별로 **엔진이 따로** 있다.

| 테마 | 종류 | 엔진 패키지 | 구조 | 화면 |
|---|---|---|---|---|
| 열세 시 | ESCAPE | `stage` | 부(部) → 단계. 1부 7단계 (튜토리얼 · 바다거북 스프 · 방탈출 퍼즐 · 마무리), 3부작 계획 | `/room` |
| 꺼진 등대 | MYSTERY | `mystery` | 사건 하나. 현장 보고 · 심문 · 수첩 · 단계별 추리 · 엔딩 여러 개 | `/mystery/{caseId}` |
| 이름 없는 숫자 | PUZZLE | `puzzle` | 묶음 하나. 문양 퍼즐 4단계 | `/puzzle/{setId}` |

- **방탈출 목록** (`EscapeThemeService`, `GET /api/escape/themes`): 대표 테마 큰 자리 + 부 상세(깬 방 ✓ · 지금 방 · 잠긴 방 🔒) + 전체 테마 가로 목록. 공개 전 부 · 사건 · 퍼즐은 '준비 중'.
- 공개 전 콘텐츠는 관리자 · 테스트 계정만 플레이할 수 있다.

### 3-2. 소통
| 곳 | 누가 | 형식 |
|---|---|---|
| 전체 게시판 `/` | 방탈출 1단계(튜토리얼)를 깬 사람 | 목록 → 상세 (제목 필수, 조회수, 번호 페이지). 모든 방 정답으로 스포 필터 |
| 채팅방 `/chat` | 테마 · 방마다 입장 조건 (아래 4-2) | 피드 (본문만, 커서 페이지). 테마 탭 + 방 탭 |

실시간 채팅(WebSocket)은 만들지 않는다 — 글 · 댓글 방식.

---

## 4. 핵심 설계

### 4-1. 정답 보호와 시도 제한 (`stage`)
- 정답은 **DB 에만**. 시드에도 없고 관리자 API 로 넣는다. 응답 · 작업 기록에도 정답 값을 담지 않는다 (개수만).
- 비교는 정규화 후 Java 에서 (`AnswerNormalizer`: NFKC · 공백 · 소문자 · 끝 문장부호). MySQL 정렬 규칙이 악센트를 무시하기 때문.
- 시도 제한: 단계당 10번, 첫 시도부터 1시간 구간. 진행 행 `SELECT … FOR UPDATE` 로 동시 제출을 막는다.
- 회원당 진행 중 단계 하나: 진행 중일 때만 값이 있는 **생성 컬럼 + UNIQUE** (MySQL 에 부분 인덱스가 없어서).
- 방 화면은 **지금 방 하나만** API 로 열린다 (`/api/rooms/current`). 다른 방 이미지 · 내용은 번호를 알아도 못 받는다.

### 4-2. 채팅방과 스포일러 차단 (`board`, V24 · V26)
- **채팅방 표** `chat_room` (테마 · 종류 · 단계 · 부 · 이름 · 입장 조건 · 숨김). 글은 `post.room_id` (NULL = 전체 게시판). 테마가 늘어도 글 테이블은 그대로, 방 행만 더한다.

| 방 종류 | 생기는 때 | 입장 조건 |
|---|---|---|
| STAGE 단계 방 | 방탈출 단계를 넣는 마이그레이션 | 튜토리얼을 깼고 그 단계에 들어간 적 있는 사람 |
| PLAYING 함께 푸는 방 | 사건 · 퍼즐 묶음을 만들 때 자동 | 테마를 **시작한** 사람 |
| REVIEW 후기 방 | 방탈출 부 · 사건 · 퍼즐 묶음을 만들 때 자동 | 테마(부)를 **끝낸** 사람 |
| CUSTOM 관리자 방 | 관리자가 만듦 | 고름: 시작한 사람 / 끝낸 사람 / 튜토리얼을 깬 누구나 |

- **입장 · 스포 규칙은 한 곳** — `BoardAccessPolicy`: `canEnter` · `hasStarted` · `hasFinished` · `knowsAnswer` · `writesSpoiler`. 방탈출 방과 '누구나' 방은 튜토리얼 전이면 막고, 머더 미스터리 · 퍼즐 방은 튜토리얼과 상관없다. 숨긴 방은 아무도 못 들어간다.
- **스포글**: 쓰는 순간 정해 `post.spoiler` · `comment.spoiler` 에 저장.
  - 단계 방 = 그 단계를 깬 뒤에 쓴 글 / 시작한 사람 · 누구나 방 = 테마를 끝낸 사람의 글 / 끝낸 사람만 있는 방 = 머더 미스터리만 늘 스포.
  - 답을 아는 사람(머더 미스터리 = 진실 엔딩을 봄, 그 밖 = 끝냄)과 쓴 사람에게는 가리지 않고, 나머지에게는 `masked` (눌러서 보기). '스포글 숨기기' 버튼으로 아예 뺄 수 있다.
- **진행 중 글 숨김** (단계 방): 진행 중에 쓴 글은 작성자가 그 단계를 깨면 다른 사람에게 숨긴다. 숨김은 저장하지 않고 작성자 진행과 **조인해서 계산** (`PostRepository.findStageFeed`, `CommentRepository`).
- **규칙 필터** (`SpoilerRuleFilter` · `SpoilerMatcher`): 정답과 변형(띄어쓰기 · 특수문자 · 초성 · 전각 · 영어 표기)을 쓰기 · 고치기에서 막는다. 전체 게시판 = 방탈출 모든 방 정답, 단계 방 = 진행 중인 사람의 글에만 그 방 정답. 후기 · 함께 푸는 방 · 머더 미스터리 · 퍼즐에는 걸지 않는다. 어느 단어에 걸렸는지는 알리지 않는다.
- **응답 조립** (`BoardViewAssembler`): 한 페이지 글의 작성자 진행 · 좋아요 · 댓글 수 · 칭호를 몇 번의 쿼리로 모아 붙인다 (N+1 방지).

### 4-3. 머더 미스터리 엔진 (`mystery`, V18~V21)
- 규칙은 DB 를 모르는 순수 클래스 `MysteryPlay`. 판(`play_session`)과 행동 기록(`session_event`)만 저장하고 단서 · 대화 · 수첩은 기록으로 되살린다.
- 서버는 정답을 먼저 보내지 않는다 — 행동마다 결과 한 줄 + 지금까지 얻은 것만.
- 엔딩: 진실 / 증거 부족(같은 판에서 한 번 재도전) / 누명, 지목한 사람 전용 엔딩. 엔딩 모음 · 결과 공유 · '마지막 단계부터 다시'(진실을 본 사람만).
- 사건 내용은 관리자가 JSON 으로 통째로 넣는다 (`CaseContentLoader`, 예시: `docs/mystery-content-example.json` — 가짜 내용).

### 4-4. 퍼즐 엔진 (`puzzle`, V22 · V23)
- 묶음 내용(문양 SVG · 판 · 정답 · 수식)은 `puzzle_set.content` JSON 하나. 서버만 읽고, 화면에는 지금 단계의 판만 내려 준다. 숫자는 화면에 나오지 않는다.
- 판정 `PuzzleRules`, 넣을 때 검증 `PuzzleContentValidator` (문양 SVG 는 허용한 도형 요소 · 숫자 속성만). 4단계 문제 · 남은 기회는 회원별로 DB.
- 화면 원칙: 단계 이름 · 안내가 **풀이 방식을 드러내지 않는다** ('N단계'만), 방식은 3분 뒤 힌트로. 1~3단계 '처음부터' 버튼(확인 한 번).

### 4-5. 회원 · 인증 · 보안 (`member` · `auth` · `global/security`)
- 가입: 이메일 인증번호(로컬은 화면에 표시, prod 는 메일), 비밀 질문 등록. 로그인 실패 잠금(같은 아이디 5번 · 같은 IP 20번 / 15분), 없는 아이디도 같은 응답 · 시간.
- 아이디 · 비밀번호 찾기: 비밀 질문 (5번 틀리면 30분 잠금), 비밀번호를 바꾸면 모든 기기 로그아웃.
- 탈퇴: 식별 정보는 보관 표로 옮기고 계정은 익명화 (`WithdrawalService`).
- 관리자: `/api/admin/**` 는 ADMIN **그리고** ACTIVE. 바꾸는 요청은 **비밀번호 재확인 10분** (`AdminReauthInterceptor`), 정지 · 영구 제재 · 강제 탈퇴는 요청마다 비밀번호. 모든 관리자 작업은 `admin_action_log`.
- 제재: 글쓰기 금지(요청마다 DB 확인) · 계정 정지(Refresh 토큰 모두 삭제).
- 이미지: 파일 앞부분 시그니처로 PNG · JPEG · WebP 만, SVG 거절.

### 4-6. 업적 · 칭호 (`achievement`, V11 · V12)
- 글 · 좋아요 · 탈출 · 질문 · 사건 완료 같은 이벤트를 `AchievementEventListener` 가 받아 업적을 준다 (숨은 업적 포함).
- 얻은 업적 하나를 **칭호**로 골라 닉네임 옆 배지로 쓴다 (`member_title`).

---

## 5. 패키지 지도 (`src/main/java/com/single/snsanimal`)

| 패키지 | 파일 | 하는 일 |
|---|---|---|
| `global` | config · entity · error · security | Security · JWT 필터 · CSP, 공통 시각 엔티티, `ErrorCode`(도메인_번호) · 전역 예외 처리, `Clock` 주입(서울 시간) |
| `member` | 15 | 회원 · 가입 · 내 정보 · 탈퇴 · 제재 정책 · 테스트 계정 판별 |
| `auth` | 16 | 로그인 · 재발급 · 로그아웃 · 이메일 인증 · 계정 찾기 · 로그인 시도 제한 |
| `stage` | 47 | 열세 시 엔진: 방 · 정답 · 힌트 · 이미지 · 바다거북 스프(`TurtleSoupJudge` 인터페이스) · 대본 대화 · 보관함 · 7단계 시계 · 진행 이동 |
| `escape` | 7 | 테마 · 부 · 방탈출 목록 |
| `mystery` | 33 | 머더 미스터리 엔진 |
| `puzzle` | 14 | 퍼즐 엔진 |
| `board` | 25 | 전체 게시판 · 채팅방 · 글 · 댓글(한 단계 답글) · 좋아요 · 조회수 · 스포 필터 · 접근 정책 |
| `achievement` | 9 | 업적 · 칭호 |
| `admin` | 29 | 통계 · 회원 · 제재 · 글 관리 · 방 콘텐츠 · 테마 · 사건 · 퍼즐 · 채팅방 관리 · 체험(그림자 계정) · 재확인 · 작업 기록 |
| `devtools` | 2 | 로컬 전용: 테스트 계정을 원하는 단계로 옮기기 |
| `web` | 1 | `PageController` — 화면 템플릿만 돌려줌 |

DTO 는 같은 이름의 Kotlin 패키지(`src/main/kotlin/.../dto`)에 data class 로 있다 (Java 에서 기본값 생성자를 부르면 `@JvmOverloads`).

---

## 6. 화면 (`templates` + `static/js`)

| 주소 | 템플릿 | 스크립트 | 내용 |
|---|---|---|---|
| `/login` · `/signup` · `/account/find-*` · `/account/withdraw` | login · signup · find-account · withdraw | 같은 이름 | 회원 |
| `/` · `/board/{id}` | board · board-post | board.js · board-post.js · comment-thread.js | 전체 게시판 |
| `/home` | home | home.js · achievements.js | 내 정보 · 업적 · 칭호 |
| `/escape` | escape | escape.js · theme.js | 방탈출 목록 |
| `/room` | room | room*.js · inventory.js · keywords.js · meta-clock.js · inscription.js · image-viewer.js | 열세 시 방 (스프 · 대화 · 보관함 · 시계) |
| `/mystery/{id}` | mystery | mystery.js | 머더 미스터리 |
| `/puzzle/{id}` | puzzle | puzzle.js | 퍼즐 |
| `/chat` | chat (+ fragments/feed) | chat.js · feed.js | 채팅방 (테마 탭 · 방 탭, 잠긴 테마는 🔒 + 여는 방법) |
| `/admin` · `/admin/rooms` · `/admin/themes` | admin · admin-rooms · admin-themes | admin*.js | 관리자 (회원 · 글 · 기록 / 방 공개 · 콘텐츠 / 테마 · 사건 · 퍼즐 · 채팅방 관리 · 체험) |

- 공통: `fragments/layout.html`(머리 · 상단 메뉴 — 방탈출 | 게시판(튜토리얼 뒤) · 채팅방 | 계정), `api.js`(Access 토큰은 메모리에만, 401 이면 재발급), `nav.js`, `toast.js`.
- 서버 값은 모두 `textContent` 로만 넣는다. 방탈출 화면만 검정 + 주홍 색, 들어올 때마다 어둡게 시작.
- `/mystery/{id}/review` · `/puzzle/{id}/review` 는 `/chat?theme=` 으로 넘긴다.

---

## 7. API 한눈에

| 묶음 | 경로 |
|---|---|
| 인증 | `POST /api/auth/{signup, login, logout, reissue, email-verifications(/verify), recovery/*}` · `GET /api/auth/recovery-questions` |
| 회원 | `GET /api/members/me` · `check-{login-id,email,nickname}` · `POST /api/members/me/withdraw` |
| 방탈출 | `GET /api/escape/themes` · `/api/rooms/current` (+ `answers` · `hints` · `questions` · `dialogue` · `images/{seq}`) · `/api/inventory` |
| 머더 미스터리 | `/api/mystery/cases/{id}/{sessions, sessions/final, endings}` · `/api/mystery/sessions/{id}/{reports, questions, evidence, notes, deductions, retry, elapsed}` |
| 퍼즐 | `POST /api/puzzles/{id}/{play, stages/1~3, equation/guesses, equation/next, ending}` |
| 게시판 · 채팅방 | `/api/boards/all/posts` · `GET /api/chat-rooms` · `/api/chat-rooms/{id}/posts` · `/api/posts/{id}` (+ `like` · `comments`) · `DELETE /api/comments/{id}` |
| 업적 | `GET /api/achievements` · `POST /api/achievements/new` · `PUT/DELETE /api/achievements/title` |
| 관리자 | `stats` · `members` · `sanctions` · `posts` · `logs` · `withdrawn-members` · `stages/*`(콘텐츠 · 정답 · 스프 · 대본 · 이미지 · 보상 · 공개) · `themes/*` · `mystery/*` · `puzzle/*` · `chat-rooms` · `preview/*` · `reauth` |
| 개발용 | `/api/dev/rooms/*` (로컬만) |

오류 응답은 `{code, message}` — 코드는 `COMMON_` · `AUTH_` · `MEMBER_` · `ROOM_` · `BOARD_` · `ADMIN_` · `MYSTERY_` · `PUZZLE_` 등 (`ErrorCode`). 전체 명세는 Swagger UI.

---

## 8. DB 마이그레이션 흐름 (V1~V26)

| 범위 | 내용 |
|---|---|
| V1~V4 | 회원 · 인증 · 관리자 기록, 단계 · 진행 · 정답 · 시도, 게시판, 1부 7단계 시드 (배포 전이라 제자리에서 고쳐 옴) |
| V5~V10 | 단계 보상 · 빈칸 정답 · 열쇠 낱말 · 7단계 메타 퍼즐 · 게시판 제목/조회수 · 정규화 |
| V11~V17 | 업적 · 칭호 · 테마 표 · 새김글 · 답글 · 방 준비 중 · 보상 이미지 |
| V18~V21 | 머더 미스터리 (사건 · 판 · 행동 기록, 재도전, 후기 방, 시작 단계) |
| V22~V23 | 퍼즐 (묶음 · 판 · 4단계 기록, 히든 엔딩 시도 칸) |
| V24~V26 | 채팅방 표 · `post.room_id` 로 이전, 갈 곳 없는 튜토리얼 글 정리, 함께 푸는 방 · 관리자 방 · 숨김 |

표마다 자세한 설명은 `SCHEMA.md`. 로컬 DB 를 맞추는 방법은 `LOCAL_DB_UPDATE.md`.

---

## 9. 콘텐츠 넣는 방법

- **원칙**: 정답 · 진상 · 대본 · 퍼즐 판은 저장소에 없다. 시드는 틀(부 · 단계 · 종류)만. 원고는 `story/`(gitignore), 실제 값은 DB.
- 열세 시: 관리자 API `PUT /api/admin/stages/{id}/content` → `answers` → `images` → `turtle-soup` → `dialogue` … (README '방 콘텐츠 등록' 표), 공개는 `/admin/rooms`.
- 머더 미스터리 · 퍼즐: `/admin/themes` 에서 JSON 통째로 넣기 → 검증 → 공개 토글. 공개 중에는 못 바꾸고, 바꾸면 그 테마의 판 기록이 지워진다.
- 관리자 '체험': 관리자의 그림자 계정으로 실제와 똑같이 풀어 본다 (내 진행과 분리).

---

## 10. 개발 · 작업 규칙 (요약)

- 커밋 · 문서 · 테스트에는 **가짜 예시만**. 커밋 전에 실제 정답이 없는지 확인 (2026-12-03 에 히스토리를 다시 써서 정답을 지운 적 있음).
- 단계 이름 · 안내 문구는 풀이 방식을 드러내지 않는다 — 방식은 시간이 지나면 나오는 힌트로.
- 로컬 테스트 계정: `aa1`~`aa8` (aaN = N단계에 있는 계정), `aa9` (2부까지 깬 계정), 관리자 `ad123`. 스키마를 바꿔도 남긴다.
- 기능 끝에만 실제 앱 · DB 로 확인하고, 평소에는 단위 테스트로 검증.
- 줄바꿈은 CRLF.

---

## 11. 지금 상태와 남은 일 (2026-12-19)

**완료**: 회원 · 인증 · 관리자 · 1부 7단계 틀과 화면 · 전체 게시판 · 업적/칭호 · 방탈출 목록 · 머더 미스터리 엔진/화면 · 퍼즐 엔진/화면 · 테마별 채팅방(함께 푸는 방 · 관리자 방 포함).

**작업 폴더에만 있는 것** (커밋 전): V25 · V26 과 채팅방 테마 탭 · 함께 푸는 방 · 관리자 채팅방 관리, 퍼즐 히든 엔딩 화면 · 서비스 작업.

**남은 일 / 미정**
- 문서 맞추기: `README.md` 가 아직 '1부 채팅방' · '테스트 약 200개' 기준.
- 두 번째 방탈출 테마를 만들 때 `stage.theme_id` 추가 (지금은 부 번호로 테마를 잇는다).
- 바다거북 스프 AI 판정관(로컬 LLM, `TurtleSoupJudge` 구현체), AI 스포 검수 · 단계적 제재 · 이의 신청 (PLAN 7장) — 보류.
- 1부 나머지 콘텐츠, 2부 · 3부, 테마 표지 그림 업로드.
- AWS 배포 (prod 프로필: JWT 키 환경변수, Swagger 끔, 메일 발송).

---

## 12. 문서 목록

| 문서 | 내용 |
|---|---|
| `README.md` | 서비스 소개 · 핵심 구현 · 보안 · 실행 방법 |
| `docs/PLAN.md` | 기획의 기준 문서 (결정 · 제안 · 진행 표) |
| `docs/SCHEMA.md` | 마이그레이션별 표 설명 · 제약 |
| `docs/BROWSER_CHECK.md` | 브라우저 확인 체크리스트 |
| `docs/LOCAL_DB_UPDATE.md` | 로컬 DB 를 맞추는 방법 |
| `docs/RESUME_NOTES.md` | 이력서용 정리 |
| `docs/mystery-content-example.json` | 사건 JSON 형식 예시 (가짜) |
| `docs/archive/` | 주제 전환 전(A안) 기록 |
