# 로컬 DB 를 새 스키마로 맞추기 (2026-11-26)

> 테스트 계정(a1~a8, a123)과 진행 상태를 지키려고 **DB 초기화 없이 바뀐 부분만 ALTER** 한다.
> 마이그레이션 파일(V1·V2·V4)을 새 번호(V5)로 만들지 않고 그 자리에서 고쳤으므로, 마지막에 Flyway 체크섬도 맞춘다.

## 바뀐 것 (커밋 `46c32fe` 이후)

| 파일 | 바뀐 것 |
|---|---|
| V1 | `member.last_login_at` 열, `member_sanction` · `admin_action_log` 테이블 |
| V2 | `stage.question_autocomplete` 열, `stage_expected_question.parent_seq` 열, `stage_image` 테이블 (방 이미지), `stage_answer.filter_only` 열 (스포 필터 전용 단어) |
| V4 | 2단계만 `question_autocomplete = TRUE` |
| (V3) | MVP 5 의 `post.review_part_no` · `comment.spoiler` 등. 로컬 DB 가 MVP 5 커밋 직전에 만들어졌을 수 있어서 **1단계에서 확인** |

---

## 0. 백업

```powershell
docker exec snsanimal-mysql-1 mysqldump -umyuser -psecret snsanimal > D:\snsanimal_backup.sql
```

## 1. 지금 상태 확인

IntelliJ Database 창 등에서:

```sql
SELECT version, checksum, success FROM flyway_schema_history ORDER BY installed_rank;
SHOW COLUMNS FROM post LIKE 'review_part_no';
SHOW COLUMNS FROM comment LIKE 'spoiler';
SHOW COLUMNS FROM member LIKE 'last_login_at';
SHOW COLUMNS FROM stage_answer LIKE 'filter_only';
```

- `review_part_no` 나 `comment.spoiler` 가 없으면 → 2단계의 **(V3)** 부분도 실행
- `last_login_at` 이 이미 있으면 → 이미 반영된 것. 2단계 V1 부분은 건너뛴다

## 2. ALTER

```sql
-- V1
ALTER TABLE member ADD COLUMN last_login_at DATETIME(6) NULL AFTER nickname_changed_at;
-- member_sanction, admin_action_log: V1__create_member.sql 의 CREATE TABLE 두 개를 그대로 복사해서 실행

-- V2
ALTER TABLE stage ADD COLUMN question_autocomplete BOOLEAN NOT NULL DEFAULT FALSE AFTER truth;
ALTER TABLE stage_expected_question ADD COLUMN parent_seq INT NULL AFTER verdict;
ALTER TABLE stage_answer ADD COLUMN filter_only BOOLEAN NOT NULL DEFAULT FALSE AFTER answer;
-- stage_image: V2__create_stage.sql 의 CREATE TABLE stage_image 를 그대로 복사해서 실행

-- V4
UPDATE stage SET question_autocomplete = TRUE WHERE id = 2;

-- (V3) 1단계에서 없다고 나온 경우만
ALTER TABLE post ADD COLUMN review_part_no INT NULL AFTER stage_id,
                 ADD CONSTRAINT ck_post_board CHECK (stage_id IS NULL OR review_part_no IS NULL),
                 ADD INDEX idx_post_review_feed (review_part_no, id);
ALTER TABLE comment ADD COLUMN spoiler BOOLEAN NOT NULL DEFAULT FALSE;
```

## 3. Flyway 체크섬 맞추기

1. 앱을 한 번 켠다 → `Migration checksum mismatch for migration version 1` 오류로 멈춘다.
2. 오류 메시지의 `Resolved locally : 숫자` 가 새 체크섬. V1 · V2 · V4 (나오면 V3 도) 값을 적어 둔다.
3. 그 값으로 바꾼다:

   ```sql
   UPDATE flyway_schema_history SET checksum = <새 값> WHERE version = '1';
   -- 2, 4 (필요하면 3) 도 같은 방식
   ```

4. 앱을 다시 켠다 → Flyway 검증 통과.
   `spring.jpa.hibernate.ddl-auto=validate` 라서 빠진 열이 있으면 그 열 이름으로 오류가 난다 → 그 열만 추가.

## 4. 확인

- a2 로 로그인 → 2단계 방에 질문 자동완성 칸이 보인다 (예상 질문표는 아직 비어 있으니 Swagger 로 등록)
- 관리자 확인용 계정 지정 → `/admin` 이 열린다

  ```sql
  UPDATE member SET role = 'ADMIN' WHERE login_id = 'a123';
  ```

- 이어서 [BROWSER_CHECK.md](BROWSER_CHECK.md) 10-1 · 10-2

## 안 되면: 초기화

`docker compose down -v` 로 DB 를 지우면 Flyway 가 처음부터 다시 만든다.
테스트 계정은 0단계 백업에서 `member` · `stage_progress` 행만 골라 다시 넣는다.
