# B안 스키마

> 2026-11-24 작성, 2026-12-31 갱신 (V35 까지). 파일은 `src/main/resources/db/migration` 에 있다.
> 배포 전이라 V1~V4 는 그 자리에서 고쳐 왔다. 2026-12-01 부터는 로컬 테스트 계정을 살리려고 새 표 · 칸은 V5 부터 새 파일로 더한다 (이미 적용한 파일은 고치지 않는다).
> 로컬 DB 를 맞추는 방법은 [LOCAL_DB_UPDATE.md](LOCAL_DB_UPDATE.md).

## 파일

| 파일 | 내용 |
|---|---|
| `V1__create_member.sql` | 회원·인증 (A안 그대로, `status` 에서 ONBOARDING 만 제거) + 마지막 로그인(`member.last_login_at`), 관리자 제재(`member_sanction`), 관리자 작업 기록(`admin_action_log`) |
| `V2__create_stage.sql` | 방(`stage`: 부·단계·종류, 문제 글, 맞혀야 할 것, 뮤즈의 말, 바다거북 스프 진상, 질문 자동완성 여부), 정답(`stage_answer`: 정답 표기 + 스포 필터 전용 단어 `filter_only`), 힌트(`stage_hint`), 방 이미지(`stage_image`: 3장까지, MEDIUMBLOB), 예상 질문표(`stage_expected_question`: 연쇄 해금용 부모 질문 `parent_seq`), 뮤즈 대화 대본(`stage_dialogue`), 진행 상태(`stage_progress`: 시도 구간·대화 위치·연 힌트 수), 정답 제출 기록(`answer_attempt`), 바다거북 스프 질문 기록(`turtle_soup_question`) |
| `V3__create_board.sql` | 게시판: 전체 게시판(`stage_id`·`review_part_no` 모두 NULL), 단계별 채팅방(`post.stage_id`), 후기 채팅방(`post.review_part_no`). `post.spoiler`·`comment.spoiler` = 깬 뒤에 쓴 글 |
| `V4__seed_stage.sql` | 1부 방 7개 (1 튜토리얼, 2·4·6 바다거북 스프, 3·5 퍼즐, 7 마무리), 퍼즐은 자리표시 |
| `V5__create_stage_reward.sql` | 방 보상(`stage_reward`: 방마다 하나, CARD 바늘 카드 `hand` / PICTURE 그 방 1번 이미지 + 시계 시각 `clock_time`). 회원별 보관함은 저장하지 않고 탈출 기록(`stage_progress` ESCAPED)으로 계산. 내용은 7단계 풀이 재료라 시드에 넣지 않고 관리자 API 로 |
| `V6__add_answer_blanks.sql` | 빈칸 정답: `stage.answer_template`(화면에 보일 문장, 빈칸 자리 `{1}` `{2}` …, 정답 값 없음), `stage_answer.blank_no`(몇 번째 빈칸의 허용 표현인지, 0 = 문장 전체 정답·필터 전용 단어). UNIQUE 를 `(stage_id, blank_no, filter_only, answer)` 로. 빈칸 표현은 흔한 말이 많아 스포 필터에 쓰지 않는다 |
| `V7__add_keywords.sql` | 열쇠 낱말 자동완성: `stage_expected_question.keywords`, `stage_dialogue.keywords`(REPLY 만). 쉼표로 이은 낱말(하나에 20자, 다섯 개까지). 친 말에 이 낱말이 들어 있어야 그 문장이 자동완성에 뜬다 (→ V10 에서 낱말 하나 = 행 하나로 나눔) |
| `V8__add_meta_puzzle.sql` | 7단계 메타 퍼즐: `stage_reward.clock_x · clock_y · clock_radius`(그림 속 시계 중심·반지름, 그림 크기 대비 0~1. 2026-12-02 부터 화면에서 쓰지 않음 — 보관함은 그림 전체 확대), `stage_word`(7단계 방의 돌리는 시계 둘레 단어: 각도 12시 0° 시계방향. 거리는 2026-12-02 부터 화면에서 쓰지 않음 — 한 고리에 방사형). 정답·오답·가짜 구분은 저장하지 않는다. 시드 없이 관리자 API 로 |
| `V9__add_post_title_and_view.sql` | 전체 게시판 글 게시판 형식: `post.title`(전체 게시판 글만, 필수 50자는 서비스에서 확인, 1부 채팅방 글은 NULL. 이미 있던 글은 본문 첫 줄 30자로 채움), `post_view`(조회 기록, UNIQUE(post_id, member_id) → 한 사람당 한 번, 조회수 = 행 수, 작성자 본인은 남기지 않음) |
| `V10__normalize_keywords_and_cleanup.sql` | **정규화·정리** (2026-12-02): ① 쉼표로 이은 열쇠 낱말(1정규형 위반)을 `stage_expected_question_keyword` · `stage_dialogue_keyword`(문장 id, 순서 seq, 낱말 — PK(문장, seq), UNIQUE(문장, 낱말), 문장이 지워지면 같이 지움 ON DELETE CASCADE)로 나누고 기존 값을 옮김 ③ 쓰지 않는 칸 삭제: `stage_reward.clock_time · clock_x · clock_y · clock_radius`, `stage_word.distance` ④ CHECK: `ck_stage_reward_hand`(CARD ↔ hand 있음, PICTURE ↔ hand 없음), `ck_stage_word_angle`(0 이상 360 미만) |
| `V11__create_member_achievement.sql` | 업적: `member_achievement`(회원, 업적 코드 = Achievement enum 이름, 얻은 시각, 화면에 알린 시각 `notified_at` — NULL 이면 다음에 화면을 열 때 토스트). UNIQUE(회원, 업적). 업적 종류·이름·조건은 코드(enum)에 두고 표에는 누가 언제 얻었는지만. 이미 있던 계정은 탈출·글·댓글·좋아요·질문 기록으로 한 번 채움(알린 것으로 둠) |
| `V12__create_member_title.sql` | 작성자 칭호: `member_title`(회원 id 가 기본키 = 한 사람에 하나, 고른 업적, 바꾼 시각). 외래키 (member_id, achievement) → `member_achievement` (얻지 않은 업적은 DB 도 막는다). 칭호를 끄면 행을 지운다 |
| `V13__create_theme.sql` | 방탈출 목록 화면: `theme`(목록에 보이는 테마, 대표 · 순서 · 몇 부작, 난이도 1~4 CHECK) + `theme_part`(테마의 부마다 이름표 · 소개 · 공개 여부, PK(테마, 부 번호)). 방(단계)은 `stage` 에 그대로, 부 번호(`stage.part_no`)로 잇는다. 시드: 테마 '열세 시' · 1부 공개, 2 · 3부 비공개(이름표 비움) |
| `V14__add_stage_inscription.sql` | 3·5단계 해독할 글: `stage.inscription`(TEXT, 그림 토큰 `id` · `id:past|future|ban`, 한 줄 = 한 문장, 빈 줄 = 묶음). 해독문은 기존 `stage.truth` 를 같이 쓴다 (맞힌 응답에만). 글 · 해독문 · 정답은 넣지 않는다 (관리자 API) |
| `V15__add_comment_reply.sql` | 답글: `comment.parent_id`(맨 위 댓글 FK, NULL = 맨 위 댓글). 한 단계만 (서비스가 답글의 답글을 맨 위 댓글로 붙인다). 답글은 부모보다 id 가 커서 오래된 순 목록에서 부모가 먼저 나온다 |
| `V16__add_stage_preparing.sql` | 단계 준비 중: `stage.preparing`(관리자가 콘텐츠를 바꾸면 TRUE, 방탈출 관리 화면에서 공개하면 FALSE) · `preparing_since`. 콘텐츠가 자리표시 글 그대로인 방은 처음부터 준비 중 |
| `V17__stage_image_reward.sql` | 퍼즐은 `seq=1..3`, 독립 보상은 `seq=0`. 기존 PICTURE 보상의 퍼즐 1번을 복사한다. 신규 보상은 긴 변 최대 320px 썸네일을 함께 저장한다 (투명한 픽셀이 있으면 PNG, 없으면 JPEG. 원본보다 작지 않으면 저장하지 않고 원본을 쓴다). 썸네일 형식은 따로 저장하지 않고 데이터 앞부분으로 판별한다. |
| `V18__create_mystery.sql` | 머더 미스터리 (PLAN.md 6-5): `theme.kind`(ESCAPE / MYSTERY). 사건 내용 — `mystery_case`(테마 하나에 하나, 시작 글 · 보고하는 사람 · 볼 게 없을 때의 말 · 공개 여부), `mystery_stage`(추리 단계: 묻는 말 · 여럿 고르는지 · 함께 낼 증거 수 · 맞혔을 때의 말), `mystery_option`(고를 것 + 정답 여부), `mystery_stage_evidence`(단계가 인정하는 단서), `mystery_npc`(인물 + 기본 말), `mystery_clue`(처음부터 · 현장에서 찾는 곳 · 수첩에 적어야 생김, 열리는 단계), `mystery_question` + `mystery_question_keyword`(직접 묻기 열쇠 낱말), `mystery_dialogue`(인물이 질문 또는 증거에 하는 말 — CHECK 로 둘 중 하나, 열리는 단계, 적으면 생기는 단서 `note_clue_id`), `mystery_ending`(종류 TRUE · INSUFFICIENT · WRONGFUL + 지목한 사람 전용 `option_id`). 플레이 기록 — `play_session`(회원의 한 판: 상태 · 지금 단계 · 걸린 시간 · 엔딩 종류 · 엔딩), `session_event`(행동 하나: 보고 · 질문 · 증거 · 적기 · 추리. 가진 단서 · 대화 · 수첩은 이 기록으로 되살리고 따로 저장하지 않는다). 사건 내용은 시드에 넣지 않는다 (관리자 입력 · 로컬 DB) |
| `V19__mystery_retry.sql` | 머더 미스터리 재도전 (PLAN.md 6-5): `play_session.first_ending_kind` · `first_finished_at`. 증거 부족 엔딩이면 같은 판에서 마지막 추리를 한 번 더 할 수 있고, 첫 결과를 여기 남긴다 (NULL = 재도전 안 한 판). 지금 결과(`ending_kind` 등)는 재도전 뒤의 결과 |
| `V20__mystery_review_room.sql` | 머더 미스터리 사건 후기 방 (PLAN.md 6-5): `post.review_case_id` (FK mystery_case, 인덱스 (review_case_id, id)). 전체 게시판 = stage_id · review_part_no · review_case_id 모두 NULL. 후기 방 글 · 댓글은 늘 spoiler = TRUE |
| `V21__mystery_start_stage.sql` | 머더 미스터리 '마지막 단계부터 다시' (PLAN.md 6-5): `play_session.start_stage` (몇 단계부터 시작한 판, 기본 1). 진실을 본 판의 수사 기록을 새 판으로 옮겨 마지막 단계에서 시작한 판이면 마지막 단계 번호 |
| `V22__create_puzzle.sql` | 퍼즐 테마 (PLAN.md 6-6): `theme.kind` 에 PUZZLE. `puzzle_set`(테마 하나에 하나, content = 문양 · 판 · 정답 · 수식 JSON — 서버만 읽음, 공개 여부), `puzzle_play`(회원 · 묶음마다 지금 단계 · 다 깬 때), `puzzle_equation_round`(4단계 문제 한 판: 문제 번호 · 남은 기회 · PLAYING/CLEARED/FAILED), `puzzle_equation_guess`(추측 한 줄: 칸마다 문양 키 · 기호, 신호 G/Y/X). 실제 내용은 시드에 넣지 않는다 |
| `V23__puzzle_hidden_ending.sql` | 퍼즐 히든 엔딩: `puzzle_play` 에 시도 날짜(서울) · 그날 시도 횟수 · 연 때 (`ending_day` · `ending_attempts` · `ending_opened_at`). 기존 클리어 기록은 그대로 |
| `V24__create_chat_room.sql` | 채팅방 테마별로 (PLAN.md 6-2): `chat_room`(테마 · STAGE/REVIEW · 단계 · 부, UNIQUE(stage_id) · UNIQUE(테마, 후기 부 — 생성 칸 `review_part_no`)), 지금 있는 방을 채움 (방탈출 단계 · 부 후기, 사건 · 퍼즐 묶음 후기). `post.room_id`(NULL = 전체 게시판)로 옮기고 `stage_id` · `review_part_no` · `review_case_id` 와 그 FK · CHECK · 인덱스를 지움 (작성자 진행 복합 FK 도 없어짐 — 숨김 계산은 조인으로 그대로). 새 방탈출 단계를 넣는 마이그레이션은 단계 방 행도 넣는다 |
| `V25__hide_tutorial_chat_posts.sql` | V24 뒷정리: 튜토리얼 단계에 남아 있던 채팅 글(튜토리얼엔 방이 없어 room_id = NULL 로 남음 → 제목 없는 전체 게시판 글이 되어 목록이 500)을 삭제 표시. 방도 제목도 없는 글 = 갈 곳 없는 채팅 글 |
| `V26__chat_room_playing_custom.sql` | 채팅방 종류 더하기: `kind` 에 PLAYING(함께 푸는 방 — 머더 미스터리 · 퍼즐 테마에 하나, 시작한 사람) · CUSTOM(관리자 방), `name`(관리자 방 이름 30자) · `access`(관리자 방 입장 조건 STARTED / FINISHED / ANYONE) · `hidden`(숨긴 방). 후기 · 함께 푸는 방은 테마(부)에 하나 — 생성 칸 `slot` 에 UNIQUE(theme_id, slot) (전 `review_part_no` 대신, 테마 FK 용 `idx_chat_room_theme` 를 먼저 둔다). CHECK 로 종류마다 칸 조합을 막는다. 지금 있는 사건 · 퍼즐 묶음에 함께 푸는 방을 넣는다 |
| `V27__content_management.sql` | 콘텐츠 관리 정리 (PLAN.md 6-7): `theme.hidden`(숨긴 테마 — 목록 · 채팅방에서 빠지고 플레이 · 입장이 막힘, 관리자 · 테스트 계정은 보임), `theme_cover`(테마 표지 그림, 테마에 하나 — PK = theme_id, MEDIUMBLOB), `content_version`(콘텐츠를 넣을 때마다 그 JSON: 테마 · 대상 STAGE(단계 id) / MYSTERY · PUZZLE(테마 id) · 넣은 관리자 · 메모 '넣기 · 되돌리기 (#n) · 처음 기록', 인덱스 (target, target_id, id). **정답이 들어 있어서 관리자 API 로만 읽는다**). 머더 미스터리 `mystery_npc` · `mystery_clue` · `mystery_question` · `mystery_option` 에 `content_key`(다시 넣어도 같은 key 의 행을 고쳐서 판 기록을 살림) — 이미 있던 행은 순번으로 채우고(`npc1` · `clue1` · `q1` · `opt{단계}_{순번}`), UNIQUE 를 seq 에서 key 로 옮긴다 (seq 는 바뀔 수 있음) |
| `V28__mystery_chat_case.sql` | 머더 미스터리 엔진 넓히기 (PLAN.md 6-8, 열세 시 2부). 모두 내용에 있을 때만 켜져 이미 있는 사건은 그대로: `mystery_case.chat_mode`(1대1 대화 방식) · `memo_clue_id`(의심 메모를 여는 단서, 외래 키 없음 — 단서를 다시 넣을 때 순서 문제를 피하려고) · `hidden_question` + `mystery_hidden_answer`(히든 문제와 허용 답), `mystery_clue.hidden`(히든 문제를 열면 더해지는 자료), `mystery_question.broadcast_clue_id`(이 단서를 얻으면 모두에게 보내지는 질문), `mystery_dialogue.gives_clue_id`(들으면 바로 수첩에) + `mystery_dialogue_requirement`(말이 열리는 조건: 단서 묶음, 묶음 안은 모두 · 묶음끼리는 하나만, 말이 지워지면 같이), `mystery_combination`(맞대 보기 짝 → 새 단서, CHECK clue_a_id < clue_b_id), `mystery_stage.slot`(같은 단계 번호의 칸들 = 칸 나눈 지목, UNIQUE (사건, 단계, 칸) — 새 UNIQUE 를 먼저 만들고 옛 것을 지움) · `open_clue_id` · `daily_attempts`(서울 날짜로 하루 횟수, NULL = 옛 방식), `session_event.score`(맞은 칸 수) · `play_day`(지목한 날). 새 행동 COMPARE · MEMO · HIDDEN · SOLVE, 새 엔딩 HIDDEN (엔딩 모음에는 안 넣음) |
| `V29__part_mystery_case.sql` | 방탈출 테마의 부에 사건 잇기 (PLAN.md 6-8 ②): `mystery_case.part_no`(머더 미스터리 테마의 사건은 NULL) + 생성 칸 `part_key = IFNULL(part_no, 0)` 에 UNIQUE(theme_id, part_key) (옛 UNIQUE(theme_id) 는 새 것을 만든 뒤 지움), `chat_room.slot` 을 함께 푸는 방 = -part_no 로 바꿔 부마다 하나 (이미 있는 함께 푸는 방은 -1), `content_version.target` 에 CASE(부에 붙은 사건 id) |
| `V30__mystery_image.sql` | 사건 그림 (PLAN.md 6-8 ③): `mystery_image`(사건 · key UNIQUE, 보이는 때 `reveal` ALWAYS / CLUE / ENDING / HIDDEN / SOLVED, CLUE 면 단서 `clue_key` — 외래 키 대신 content_key 라 내용을 다시 넣어도 남음, CHECK 로 CLUE ↔ clue_key, 설명 `alt`, 그림 위 글자 · 누르는 자리 `overlays` JSON, MEDIUMBLOB). 다시 올리면 지우고 새 행 (id 가 주소의 ?v= 역할) |
| `V31__mystery_case_icons.sql` | 사건의 뮤즈어 그림 (PLAN.md 6-8): `mystery_case.icons` JSON [{id, svg}] — 저장소 `/img/muse-icons.svg` 에 없는 그림(1부 반전이라 공개 저장소에 둘 수 없는 것). svg 는 64×64 선화 도형만 (path · circle · ellipse · line · polyline · polygon · rect 와 숫자 속성, 넣을 때 · 화면에서 거른다). 그림 위 뮤즈어 겹치기(overlays 의 MUSE)가 여기 그림을 먼저 쓴다 |
| `V32__mystery_image_cover_avatar.sql` | 사건 그림의 보이는 때에 `COVER`(사건 표지) · `AVATAR`(인물 그림, `clue_key` = 인물 content_key 또는 `muse`) 추가 — CHECK 둘을 다시 만든다 (`reveal` 목록, `reveal IN (CLUE, AVATAR)` ↔ `clue_key`). 겹치기 JSON 에 CLOCK · 글자 상자(TEXT + w · h)는 표 바꿈 없이 (PLAN.md 6-8) |
| `V33__mystery_hint_combination.sql` | 맞대 보기 짝의 `result_clue_id` NULL 허용 — 새 단서 없이 짧은 추리 문구만 (PLAN.md 6-8 플레이 리뷰 반영). 지목 칸마다 여는 단서는 표를 바꾸지 않고 둘째 칸부터 `mystery_stage.open_clue_id` 로 |
| `V34__mystery_npc_default_lines.sql` | 인물의 기본 말 여러 줄 — `mystery_npc.default_line` 을 TEXT 로 (줄바꿈으로 이은 여러 줄, 보여 준 단서 · 물은 질문마다 한 줄을 고른다. 내용 JSON 은 `defaultLine` + `defaultLines`) |
| `V35__create_spoiler_word.sql` | 스포 필터 낱말 — `spoiler_word` (테마, 부, 낱말). 사건 · 퍼즐 내용 JSON 의 `spoilerWords` 를 넣을 때 (테마, 부)째로 바꾼다. 전체 게시판 · 함께 푸는 방 · 관리자 방의 스포 규칙 필터가 단계 정답과 함께 쓴다 (PLAN.md 6-2) |

> 2026-11-25: 1부 7단계 구성으로 V2~V4 를 직접 고쳤다 (동물 코드·이름, 방 제목 컬럼 삭제). 로컬 DB 는 다시 초기화한다.
> 2026-11-25 (1부 채팅방): V3 에 `post.review_part_no`, `comment.spoiler` 추가. 로컬 DB 는 테스트 계정을 살리려고 초기화 대신
> 같은 ALTER 를 직접 적용하고 `flyway_schema_history` 의 V3 checksum 을 새 값으로 바꿨다. 새로 만드는 DB 는 V3 그대로 적용된다.

## A안에서 없어지는 테이블

성향 테스트(`test_theme`, `animal_theme`, `test_question`, `test_question_theme`, `test_attempt`, `test_answer`, 문항 500개),
`animal` → `stage` 로 대체, `member_animal` · `member_profile` → `stage_progress` 로 대체,
`exp_history` · `attendance` · `unlock_rule` → MVP 에서 쓰지 않아 제외 (필요해지면 그때 추가).

## 설계 포인트

- **진행 중인 단계는 회원당 하나:** MySQL 에는 부분 UNIQUE 인덱스가 없어서, 진행 중일 때만 값을 갖는 생성 컬럼
  `in_progress_member_id` 에 UNIQUE 를 걸었다.
- **들어간 적 없는 단계에는 제출 불가:** `answer_attempt` 는 `(member_id, stage_id)` → `stage_progress` 복합 FK. 채팅방 글은 V24 부터 `post.room_id` 라 이 FK 가 없고, 서비스(`BoardAccessPolicy`)가 막는다.
- **시도 구간:** `stage_progress.window_started_at` (첫 시도 시각) 만 저장하고, 구간 안 시도 횟수는 `answer_attempt` 를 센다.
  동시 제출은 `stage_progress` 행 잠금으로 막는다.
- **방 순서:** 부 안에서 `stage_no` 순서 (UNIQUE `(part_no, stage_no)`). 부의 마지막 방을 탈출하면 다음 방이 없다.
- **탈출 후 글 숨김 (PLAN 5-5):** 숨김 컬럼을 두지 않고 계산한다 — `spoiler = FALSE` 이고 작성자의 그 단계 진행 상태가 ESCAPED 인 글
  (작성자 본인에게는 '숨김' 표시로 보인다). 깬 뒤에 쓴 글은 작성 순간에 정해지므로 `post.spoiler` 로 저장한다.
- **스포글 가림 (PLAN 6-2):** `spoiler = TRUE` 인 글·댓글은 그 단계를 아직 못 깬 사람에게 가려서 내려준다 (`masked`, 화면에서 눌러서 보기).
- **한 글은 게시판 하나:** `post.room_id` 하나 (NULL = 전체 게시판, V24). 전에는 `CHECK (stage_id IS NULL OR review_part_no IS NULL)`.

초안을 확인용 MySQL 8.4 에 적용해서 위 제약이 의도대로 막고 허용하는지 확인했다 (2026-11-24).

## 콘텐츠를 넣는 방법 — 관리자 콘텐츠 관리 (2026-12-19, PLAN.md 6-7)

원고(`story/`, git 제외)는 공개 저장소에 없다. V4 시드는 방의 틀(부·단계·종류)만 만든다.
배포 서버에서 관리자 화면 `/admin/themes`(콘텐츠 탭)나 Swagger 로 넣는다. 세 테마 모두 **JSON 통째로** 넣는다.
(2026-11-25 ~ 12-18 의 단계 조각 API — `/content` · `/answers` · `/turtle-soup` · `/dialogue` 등 — 와 테마별 넣기 API 는 없앴다)

| API (`/api/admin/content/{target}/{id}`) | 내용 |
|---|---|
| `PUT` | 넣기. `stage/{단계 id}` = `StageContent`(문제 · 맞혀야 할 것 · 안내자의 말 · 힌트 · 정답 `answers` · 필터 전용 낱말 `filterWords` · 빈칸 정답 · 바다거북 스프 · 대본 · 보상 · 7단계 단어 · 해독할 글), `mystery/{테마 id}` = 사건 하나 (가짜 예시 [mystery-content-example.json](mystery-content-example.json)), `puzzle/{테마 id}` = `PuzzleContent`. 보낸 내용이 전부가 되고 대상은 준비 중이 된다. 비밀번호 재확인(10분) |
| `POST /check` | 검사만 (넣어 본 뒤 되돌림). `ok` · 무엇이 틀렸는지 · 처음부터가 될 판 수 |
| `POST /export` | 지금 내용 JSON (정답 포함). 본문으로 비밀번호를 요청마다 다시, 작업 기록에 남김 |
| `GET /versions` · `POST /versions/{n}/restore` | 버전 목록(내용 값 없이) · 그 버전으로 되돌리기 (새 버전으로 남음) |
| `POST /api/admin/stages/{id}/images` | 방 이미지만 따로: multipart `files`(3장까지, PNG·JPEG·WebP, 한 장 2MB) + `alts`(같은 순서의 설명 글). 통째로 바꿈, 아무것도 안 보내면 모두 지움 (`?reward=true` 는 보상 그림) |

- 응답과 작업 기록에는 원고 내용을 다시 담지 않는다 (요약 · 개수만). 예외는 내려받기 하나.
- 바다거북 스프 정답은 **정답 문장 하나**(`answers`) + 핵심 낱말들(`filterWords`, 정답으로는 안 받고 스포 필터에만 씀). 예상 질문표 판정은 `YES`/`NO`/`IRRELEVANT`/`UNANSWERABLE`. 대본은 `[{muse: [...], replies: [...]}]`, 마지막 단계만 replies 가 비어 있고 `{nickname}` 을 바꿔 넣는다.

- **진상(`stage.truth`)** 은 판정관에게 넘기고, 방 조회·질문 응답에는 담지 않는다. 바다거북 스프를 **맞힌 정답 제출 응답에만** `truth` 로 담는다 (2026-12-02). 뮤즈의 '풀었을 때' 말도 탈출 응답에만 담는다.
- **대화 진행:** `stage_progress.dialogue_step` 만 저장한다. 서버는 지금 단계까지의 대사만 내려주므로 대본 뒷부분(튜토리얼은 정답 포함)이 미리 노출되지 않는다.
  플레이어가 고른 문장은 저장하지 않고 화면이 브라우저에 기억한다.
- **정답 비교:** 등록값과 제출값 모두 NFKC · 공백 제거 · 소문자 · **끝 문장부호 제거** 뒤 Java 에서 비교한다 (`AnswerNormalizer`). 정답 판정은 `filter_only = FALSE` 표기만, 스포 필터는 모든 표기를 쓴다.
- **판정관:** `TurtleSoupJudge` 인터페이스. 지금 구현은 `ExpectedQuestionJudge` (예상 질문표와 공백·문장부호 무시 비교). AI 판정관은 MVP 5-1.

## 정답을 넣는 방법 — [결정] 관리자 API

정답은 공개 저장소에 올리면 안 되므로 시드 파일에 넣지 않는다.
**관리자 콘텐츠 관리로 넣는다** (위 표, 단계 JSON 의 `answers` · `filterWords` · `answerBlanks`). 처음엔 정답 전용 API(`/api/admin/stages/{id}/answers`)와 Swagger 만 썼지만, 2026-12-19 부터 단계 JSON 통째로 넣기로 합쳤고 화면(`/admin/themes`)도 있다.
`/api/admin/**` 는 ADMIN 만 접근할 수 있다. 플레이어 응답 · 작업 기록에는 정답 값을 담지 않는다 (개수 · 요약만). 정답이 남는 곳은 DB 의 콘텐츠 표와 `content_version`(V27)뿐이고, 꺼내는 길은 비밀번호를 다시 묻는 내려받기 하나다.

(검토했던 다른 방법: git 에 올리지 않는 SQL 파일을 Flyway 가 읽게 하는 방식 — 서버마다 파일을 따로 옮겨야 해서 제외)

## 방 이미지 관리

테마 관리(`/admin/themes`)의 방탈출 **콘텐츠** 탭에서 단계를 고르면 이미지 칸이 보인다 (2026-12-19 전에는 `/admin` 의 '방 이미지' 탭). 퍼즐과 보상 그림은 별도로 저장한다.
보상 그림을 등록해도 보상 종류가 바뀌지는 않는다. 지급하려면 해당 방의 보상을 `PICTURE`로 설정한다.

- 기존 그림 보상이 있는 방은 V17에서 퍼즐 1번을 보상으로 복사한다. 원본이 없던 방은 별도로 등록해야 한다.
- `POST /api/admin/stages/{stageId}/images`는 퍼즐 전체를, `?reward=true`는 보상 그림만 교체한다.
  multipart 필드 `files`와 `alts`를 순서대로 짝지어 보낸다. 빈 목록은 선택한 종류의 전체 삭제다.
- 장당 2MiB, 한 변 8192px, 전체 1600만 픽셀까지 허용한다. PNG, JPEG, WebP를 디코딩해 검사한다.
- 보관함은 `GET /api/inventory/{stageId}/image?thumbnail=true`로 미리보기를 요청한다.
  V17에서 복사한 보상은 썸네일이 없어 원본을 사용한다. 보상 편집에서 설명을 수정하거나 그림을 교체해 저장하면 생성된다.
- 퍼즐과 보상 원본은 그대로 보존한다. 플레이어용 이미지 응답(방 · 보관함)은 `Cache-Control: private, max-age=3600` 이고, 주소에 `?v={행 id}` 를 붙인다. 그림을 다시 저장하면 새 행이 생겨 주소가 바뀌므로 바뀐 그림이 캐시에 가리지 않는다. 관리자 미리보기(`GET /api/admin/stages/{id}/images/{seq}`)는 `no-store`.
