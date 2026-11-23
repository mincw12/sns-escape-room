# B안 스키마 초안

> 2026-11-24 작성. **아직 `src/main/resources/db/migration` 에 넣지 않은 초안이다.**
> 지금 넣으면 다음 앱 실행 때 적용되고, 아직 바뀌지 않은 엔티티와 맞지 않아 앱이 뜨지 않는다.
> 엔티티를 이 스키마에 맞게 바꿀 때 기존 V1~V4 를 지우고 이 파일들로 교체한 뒤 로컬 DB 를 초기화한다 (`docker compose down -v`).

## 파일

| 파일 | 내용 |
|---|---|
| `V1__create_member.sql` | 회원·인증 (A안 그대로, `status` 에서 ONBOARDING 만 제거) |
| `V2__create_stage.sql` | 방(`stage`), 정답(`stage_answer`), 진행 상태(`stage_progress`), 정답 제출 기록(`answer_attempt`) |
| `V3__create_board.sql` | 게시판 (`post.stage_id`, NULL = 전체 게시판) |
| `V4__seed_stage.sql` | 방 4개 (쥐·소·호랑이·토끼), 퍼즐은 자리표시 |

## A안에서 없어지는 테이블

성향 테스트(`test_theme`, `animal_theme`, `test_question`, `test_question_theme`, `test_attempt`, `test_answer`, 문항 500개),
`animal` → `stage` 로 대체, `member_animal` · `member_profile` → `stage_progress` 로 대체,
`exp_history` · `attendance` · `unlock_rule` → MVP 에서 쓰지 않아 제외 (필요해지면 그때 추가).

## 설계 포인트

- **진행 중인 단계는 회원당 하나:** MySQL 에는 부분 UNIQUE 인덱스가 없어서, 진행 중일 때만 값을 갖는 생성 컬럼
  `in_progress_member_id` 에 UNIQUE 를 걸었다.
- **들어간 적 없는 단계에는 제출·글쓰기 불가:** `answer_attempt`, `post` 모두 `(member_id, stage_id)` → `stage_progress` 복합 FK.
- **시도 구간:** `stage_progress.window_started_at` (첫 시도 시각) 만 저장하고, 구간 안 시도 횟수는 `answer_attempt` 를 센다.
  동시 제출은 `stage_progress` 행 잠금으로 막는다.
- **탈출 후 글 숨김:** 숨김 컬럼을 두지 않고, 작성자의 그 단계 진행 상태(IN_PROGRESS / ESCAPED)로 계산한다.

초안을 확인용 MySQL 8.4 에 적용해서 위 제약이 의도대로 막고 허용하는지 확인했다 (2026-11-24).

## 정답을 넣는 방법 — [결정] 관리자 API

정답은 공개 저장소에 올리면 안 되므로 시드 파일에 넣지 않는다.
**관리자 API(`/api/admin/stages/{id}/answers`)로 등록한다.** 배포 서버에서 관리자 계정으로 Swagger 를 열어 넣는다 (화면은 만들지 않는다).
`/api/admin/**` 는 이미 ADMIN 만 접근할 수 있다. 응답에도 정답 값은 담지 않는다 (등록 결과는 개수 정도만).

(검토했던 다른 방법: git 에 올리지 않는 SQL 파일을 Flyway 가 읽게 하는 방식 — 서버마다 파일을 따로 옮겨야 해서 제외)
