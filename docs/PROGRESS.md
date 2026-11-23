# snsAnimal 개발 진행 정리

> 기준일: 2026-11-20 · 브랜치 `feature/signup` · 기준 설계: `PHASE1_DESIGN.md` + 추가 결정 사항(아래 7장)

성향 테스트로 닮은 동물을 배정받고 같은 동물끼리 소통하는 SNS. 지금까지 **회원가입 → 로그인 → 성향 테스트 → 탈퇴**까지 백엔드 API와 화면을 만들었다.

---

## 1. 기술 스택

| 구분 | 사용 |
|---|---|
| 언어 | Java 21 (엔티티·서비스·설정), Kotlin 2.3 (DTO만) |
| 프레임워크 | Spring Boot 4.1.2 (Web MVC, Data JPA, Security, Validation, Actuator) |
| DB | MySQL 8.4 (Docker Compose, `spring-boot-docker-compose`), Flyway 마이그레이션 |
| 인증 | JWT (Nimbus JOSE+JWT 10.9.1, HS256) + Refresh 토큰 HttpOnly 쿠키 |
| 화면 | Thymeleaf + 순수 JavaScript (fetch), CSS (다크 모드·모바일 대응) |
| API 문서 | springdoc-openapi 3.2.0 (Swagger UI, Bearer 인증 버튼) |
| 테스트 | JUnit 5 + Mockito + AssertJ (단위 테스트 59개) |

## 2. 커밋 기록

| 커밋 | 내용 |
|---|---|
| `31bf287` | 프로젝트 초기 상태 (이메일 기반 회원가입 초안) |
| `ab3ab69` | PHASE1 스키마와 아이디 기반 회원가입 (이메일 인증 + 비밀 질문) |
| `fb94fac` | 회원가입 화면과 로그인 화면 틀 (Thymeleaf) |
| `2a305f6` | JWT 로그인 · 토큰 재발급 · 로그아웃 |
| `b293ed3` | 로그인 화면 연결과 임시 홈 화면 |
| `b13fe9a` | 성향 테스트 API (출제 → 답변 → 동물 선택) |
| `9a74925` | 성향 테스트 화면과 홈의 나의 동물 표시 |
| `37edb58` | 회원 탈퇴와 관리자 탈퇴 보관 관리 |
| `ef2625e` | 회원 탈퇴 화면 |

기능마다 백엔드 커밋과 화면 커밋을 나눴다 (리뷰·되돌리기를 따로 할 수 있게).

## 3. 사용자 흐름

```
[회원가입] 이메일 인증(화면 표시) + 비밀 질문 등록 → status = ONBOARDING
     ↓
[로그인] Access 토큰(메모리) + Refresh 토큰(HttpOnly 쿠키)
     ↓ ONBOARDING 이면
[성향 테스트] 모드 선택 → 문항 → 후보 2마리 → 선택 → status = ACTIVE + 새 Access 토큰
     ↓
[홈] 나의 동물 표시 · 재미로 다시 해보기 · 로그아웃 · 탈퇴
```

## 4. 기능별 정리

### 4.1 회원가입
- **입력**: 아이디(4~20자, 영문 시작, 소문자 저장), 이메일, 비밀번호(8~20자, 영문·숫자·특수문자, 아이디 포함 불가), 닉네임(2~10자), 비밀 질문 + 답
- **검사 순서**: DTO 형식 검사 → 비밀번호 확인 → 예약어 아이디 → 비밀번호에 아이디 포함 → 닉네임 금칙어 → 중복(사용 중 + 탈퇴 보관 중) → 이메일 인증 여부 → 저장
- **중복 이중 방어**: 조회로 1차 차단 + DB UNIQUE 로 동시 가입 차단 (`DataIntegrityViolationException` → 중복 에러로 변환)
- **이메일 인증 (가입 전용)**: 메일 대신 인증번호를 응답으로 화면에 표시. 10분 만료, 5회 틀리면 무효, 인증 후 30분 안에 가입
  - 틀린 횟수는 예외가 나도 롤백되지 않게 저장 (`noRollbackFor`) → 무제한 대입 방지
- **비밀 질문**: 목록(enum 6개)에서 선택, 답은 공백 제거 + 소문자로 정규화 후 BCrypt 해시
- bio(자기소개)는 가입 폼에서 받지 않음

### 4.2 로그인 · 토큰
| 토큰 | 형태 | 보관 | 유효 |
|---|---|---|---|
| Access | JWT HS256 (sub=회원 id, role, status) | 브라우저 메모리, `Authorization: Bearer` | 30분 |
| Refresh | 무작위 32바이트 문자열 | HttpOnly · Secure · SameSite=Strict 쿠키 (Path=/api/auth) | 14일 |

- Refresh 는 DB에 SHA-256 해시만 저장, 기기별 여러 개 허용, 재발급마다 교체(rotation)
- 같은 Refresh 로 동시 재발급하면 DB 삭제에 성공한 요청 하나만 통과
- 로그인 실패는 이유와 상관없이 같은 에러(AUTH_001). 없는 아이디도 비밀번호 비교를 한 번 해서 응답 시간 차이 제거
- 토큰 알고리즘 HS256 고정 (`alg: none` 위조 차단)
- 화면: 페이지가 열릴 때 Refresh 쿠키로 Access 를 다시 받고, AUTH_002(만료)면 한 번 재발급 후 재시도

### 4.3 권한
| 대상 | 규칙 |
|---|---|
| 회원가입·로그인·재발급·로그아웃·이메일 인증·중복 확인 | 누구나 |
| `/api/members/me`, `/api/members/me/withdraw`, `/api/onboarding/**` | 로그인 (ONBOARDING 포함) |
| 그 밖의 `/api/**` | ACTIVE 만 (ONBOARDING 은 403 ANIMAL_001) |
| `/api/admin/**`, `/actuator/**` | ADMIN (health 제외) |
| 화면·정적 파일·Swagger | 누구나 (데이터는 API 규칙으로 보호) |

### 4.4 성향 테스트
- **모드**: FAST 6문항(직진 +50%) / NORMAL 18문항 / SLOW 54문항(신중 +25%). 보너스는 비공개
- **출제**: 조건 1·2·3개 문항을 모드별 개수만큼 무작위 추출 후 섞음. `test_answer` 에 `agree = NULL` 로 미리 저장 → 출제 목록
- **답변**: 출제된 문항에 정확히 한 번씩 답해야 함 (빠짐·중복·출제 안 된 문항 모두 거절)
- **점수 (`TestScorer`, 순수 로직)**: 테마별 +쪽·−쪽 따로 합산 → SPEED 한쪽에만 모드 보너스 → 테마 점수 → 동물 점수 → 내림차순, 동점은 인원 적은 동물 → id 순
- **선택**: 후보 2마리 중 하나. 가입 응시면 `member_animal(step 0)` → `member_profile` → ACTIVE → 새 Access 토큰. 재미로 다시 해보기는 기록만
- 판단 기준(조건·점수)은 응답에 넣지 않음. 남의 응시는 404. 응시 행 잠금(FOR UPDATE)으로 중복 제출 방지
- **분포 시뮬레이션** (V2 시드로 무작위 응답 2만 회, 테스트로 남김)

| 모드 | 결과 | 설계서 기대 |
|---|---|---|
| NORMAL | 동물별 11.0~14.7% | 약 12.5% |
| FAST | 직진 13.2~19.5% / 신중 7.5~10.9% | 약 15% / 10% |
| SLOW | 신중 17.3~19.1% / 직진 6.5~7.5% | 약 18% / 7% |

### 4.5 탈퇴 · 관리자
- **탈퇴** (비밀번호 재확인): 원래 아이디·이메일·닉네임을 `withdrawn_member` 에 보관 → member 는 지우지 않고 `deleted_{id}` / `deleted_{id}@withdrawn.local` / `탈퇴회원{id}`, 비밀번호 NULL, WITHDRAWN → 모든 기기 Refresh 삭제, 비밀 질문·이메일 인증 기록 삭제
- 보관 중(최소 30일) 같은 아이디·이메일·닉네임으로 재가입 불가
- **관리자**: 30일 지난 목록 조회(원래 이메일은 제외), 선택 삭제(30일 미만이 섞이면 전체 거절). 자동 삭제 배치 없음

## 5. API 목록

| 메서드 | URL | 설명 |
|---|---|---|
| POST | `/api/auth/email-verifications` | 인증번호 발급 (응답에 번호 포함) |
| POST | `/api/auth/email-verifications/verify` | 인증번호 확인 |
| GET | `/api/auth/recovery-questions` | 비밀 질문 목록 |
| POST | `/api/auth/signup` | 회원가입 |
| POST | `/api/auth/login` | 로그인 |
| POST | `/api/auth/reissue` | Access 재발급 + Refresh 교체 |
| POST | `/api/auth/logout` | 이 기기 로그아웃 |
| GET | `/api/members/check-login-id` · `check-email` · `check-nickname` | 중복 확인 |
| GET | `/api/members/me` | 내 정보 (메인 동물 포함) |
| POST | `/api/members/me/withdraw` | 탈퇴 |
| POST | `/api/onboarding/tests` | 테스트 시작 (출제) |
| POST | `/api/onboarding/tests/{id}/answers` | 답변 제출 → 후보 2마리 |
| POST | `/api/onboarding/tests/{id}/choice` | 동물 선택 |
| GET | `/api/admin/withdrawn-members` | 탈퇴 보관 목록 (관리자) |
| DELETE | `/api/admin/withdrawn-members` | 탈퇴 보관 삭제 (관리자) |

에러 응답은 항상 `{ "code": "...", "message": "..." }`. Security 단계의 401·403 도 같은 형식.

| 코드 | 의미 |
|---|---|
| COMMON_001 | 입력값 오류 |
| MEMBER_001~008 | 아이디·닉네임·이메일 중복, 비밀번호 확인, 예약어, 비밀번호에 아이디, 금칙어, 비밀번호 불일치 |
| EMAIL_001~005 | 인증번호 없음·만료·불일치·시도 초과, 미인증 가입 |
| AUTH_001~006 | 로그인 실패, 토큰 만료·위조, 로그인 필요, Refresh 무효, 권한 없음 |
| ANIMAL_001~007 | 테스트 필요, 이미 제출·선택, 잘못된 답변, 응시 없음, 미제출, 후보 아님 |
| ADMIN_001 | 보관 30일 미경과 |

## 6. DB

| 마이그레이션 | 내용 |
|---|---|
| `V1__init_schema.sql` | 1단계 테이블 전체 (회원·동물·테스트·경험치·출석·해금) |
| `V2__seed_master_data.sql` | 동물 8, 테마 3, 문항 500, 문항 조건 1,056, 해금 기준 3 |
| `V3__create_refresh_token.sql` | Refresh 토큰 (해시 저장) |

주요 테이블: `member`, `withdrawn_member`, `email_verification`, `member_recovery`, `member_animal`, `member_profile`, `refresh_token`, `animal`, `test_theme`, `animal_theme`, `test_question`, `test_question_theme`, `test_attempt`, `test_answer`, `exp_history`, `attendance`, `unlock_rule`

- 메인 동물 일관성: `member_profile(member_id, main_animal_id)` → `member_animal(member_id, animal_id)` 복합 FK
- 경험치 합계(`member_profile.exp`)는 엔티티로 쓰지 않고 원자적 UPDATE 로만 증감 (다른 수정 때 덮어쓰기 방지)
- 시간대는 `Asia/Seoul` 고정 (JVM + Hibernate)

## 7. PHASE1 설계서 대비 추가·변경 결정

| # | 결정 |
|---|---|
| 1 | `test_attempt` 후보 동물 NULL 허용 (답변 제출 후 채움), `updated_at` 추가 |
| 2 | 출제 문항은 `test_answer` 에 `agree = NULL` 로 미리 저장 |
| 3 | 가입 폼에서 bio 제외 |
| 4 | BOOLEAN 컬럼 매핑: 실제 실행으로 문제없음 확인 |
| 5 | 동물 선택 후 새 Access 토큰 발급 |
| 6 | 금칙어에 `탈퇴회원` 추가 |
| 7 | 메인 동물 복합 FK |
| 8 | `BaseCreatedEntity`(created_at) / `BaseTimeEntity`(+updated_at) 분리 |
| 9 | 시간대 Asia/Seoul 고정 |
| 10 | `member.email` 추가 (중복 불가), 인증번호는 화면 표시, 가입 전용 |
| 11 | 아이디·비밀번호 찾기는 비밀 질문 방식 (`member_recovery`), 5회 실패 시 30분 잠금 — **API 미구현** |
| - | 토큰: Refresh 는 쿠키, Access 는 메모리 / 가입 후 로그인 화면으로 이동 / Refresh 기기별 여러 개 |
| - | 화면은 Thymeleaf |

## 8. 화면

| 주소 | 내용 |
|---|---|
| `/signup` | 회원가입 (실시간 중복 확인, 인증번호 타이머) |
| `/login` | 로그인 (상태에 따라 테스트 화면 또는 홈으로) |
| `/onboarding/test` | 성향 테스트 |
| `/home` | 임시 홈 (나의 동물, 다시 해보기, 로그아웃, 탈퇴 링크) |
| `/account/withdraw` | 회원 탈퇴 |
| `/swagger-ui/index.html` | API 문서 |

동물 이미지는 에셋 준비 전까지 이모지로 표시.

## 9. 알려진 한계 · 메모

- ONBOARDING 회원은 동물을 고르기 전까지 테스트를 새로 시작해 원하는 결과가 나올 때까지 다시 뽑을 수 있음 (설계서 범위 안)
- FAST 시뮬레이션에서 호랑이 19.5%: 인원이 모두 0이라 동점이 id 순으로 정해진 영향. 실제로는 인원 기준 동점 처리로 분산될 것
- 회원 id 가 1,000,000 이상이면 탈퇴 닉네임이 10자를 넘음 (넘으면 에러로 막음)
- 관리자 계정 생성 기능 없음 → `UPDATE member SET role = 'ADMIN' WHERE login_id = '...'` 후 재로그인
- 랭킹 구현 시 WITHDRAWN 회원 제외 필요
- 로그인 실패 횟수 제한, 만료된 Refresh 행 정리 없음
- JWT 서명 키: 배포 시 환경변수 `JWT_SECRET` 필수 (`application.properties` 값은 로컬 전용)
- 화면 JavaScript 는 브라우저에서 직접 확인 필요 (서버 동작은 실제 요청으로 확인함)
- GitHub 원격 저장소 미연결

## 10. 보류한 작업

- 닉네임 변경 (30일 1회), 자기소개 수정
- 아이디·비밀번호 찾기 (비밀 질문)
- 출석, 경험치 지급, 서브 동물 해금
- 미정 사항: IP당 가입 횟수 제한, 보상 수치·레벨 곡선

## 11. 실행 방법

1. Docker Desktop 실행
2. IntelliJ 에서 Gradle 다시 불러오기 (`build.gradle.kts` 가 바뀐 경우)
3. `SnsanimalApplication` 실행 → MySQL 컨테이너 자동 실행, Flyway 마이그레이션 자동 적용
4. http://localhost:8080/signup 또는 http://localhost:8080/swagger-ui/index.html

기존 DB가 예전 마이그레이션 상태라 Flyway 오류가 나면: 앱 정지 → `docker compose down -v` (DB 데이터 삭제) → 다시 실행
