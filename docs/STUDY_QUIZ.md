# 코드 공부 문제 100 — 열세 시 (SNS 방탈출)

> 2026-12-23 기준 코드로 만든 4지선다. 정답은 문제마다 **정답 보기**를 펼친다. 해설 끝의 괄호는 볼 파일이다.
> 정답 · 퍼즐 내용은 다루지 않는다.

| 장 | 범위 | 문제 |
|---|---|---|
| 1 | 프로젝트 구조 · Spring 기본 | 1–10 |
| 2 | 인증 · 보안 | 11–22 |
| 3 | JPA · DB · Flyway | 23–37 |
| 4 | 방탈출 엔진 (열세 시) | 38–49 |
| 5 | 게시판 · 채팅방 · 스포일러 | 50–64 |
| 6 | 머더 미스터리 엔진 | 65–72 |
| 7 | 퍼즐 엔진 | 73–80 |
| 8 | 관리자 · 콘텐츠 관리 | 81–90 |
| 9 | 테스트 | 91–95 |
| 10 | 화면 (JavaScript · Thymeleaf) | 96–100 |

---

## 1장. 프로젝트 구조 · Spring 기본

**1. 이 프로젝트에서 Kotlin 은 주로 어디에 쓰이나?**
1) 엔티티
2) 서비스
3) 요청 · 응답 DTO
4) 설정 클래스
<details><summary>정답 보기</summary>

**3)** 엔티티 · 서비스 · 설정은 Java 21, DTO 만 Kotlin data class 다. (`src/main/kotlin/**/dto`)
</details>

**2. Java 코드에서 기본값이 있는 Kotlin data class 생성자를 인자 일부만으로 부르려면 Kotlin 쪽에 무엇이 필요한가?**
1) `@JvmStatic`
2) `@JvmOverloads`
3) `@JvmField`
4) `@JvmName`
<details><summary>정답 보기</summary>

**2)** `@JvmOverloads` 가 기본값을 뺀 생성자들을 만들어 준다. 예: `AdminThemeResponse @JvmOverloads constructor(...)`. `@JvmStatic` 은 companion 함수를 static 으로 부를 때(`BoardResponse.allBoard()` 였던 것). (`AdminThemeDtos.kt`)
</details>

**3. `PageController` 는 `@RestController` 가 아니라 `@Controller` 다. 그 결과로 맞는 것은?**
1) 메서드가 돌려주는 문자열이 템플릿 이름(templates/{이름}.html)이 된다
2) 메서드가 돌려주는 문자열이 JSON 으로 내려간다
3) Thymeleaf 를 쓸 수 없다
4) `redirect:` 를 쓸 수 없다
<details><summary>정답 보기</summary>

**1)** `@Controller` 는 뷰 이름을 돌려준다. `"redirect:/chat?theme=" + id` 처럼 리다이렉트도 된다. 데이터는 화면의 JS 가 `/api/**` 로 받는다. (`web/PageController.java`)
</details>

**4. 서비스 클래스들이 생성자를 직접 쓰지 않고 `private final` 필드만 두는 이유는?**
1) Spring 이 필드에 직접 주입해서
2) Lombok `@RequiredArgsConstructor` 가 final 필드로 생성자를 만들고 Spring 이 그 생성자로 주입해서
3) `@Autowired` 가 필드에 붙어 있어서
4) static 필드라서
<details><summary>정답 보기</summary>

**2)** 생성자 주입이다. 그래서 테스트에서 `new BoardService(...)` 처럼 목을 직접 넣을 수 있다. 생성자 인자가 바뀌면 그런 테스트가 컴파일 오류가 난다(채팅방 작업 때 실제로 겪음).
</details>

**5. `AdminContentService` 는 `List<ContentHandler>` 를 생성자로 받는다. Spring 이 넣어 주는 것은?**
1) 빈 목록
2) `ContentHandler` 를 구현한 모든 빈 (단계 · 머더 미스터리 · 퍼즐 처리기)
3) 첫 번째 구현 하나
4) 오류 — 같은 타입 빈이 여럿이면 주입할 수 없다
<details><summary>정답 보기</summary>

**2)** 컬렉션 주입이다. 서비스는 받은 목록을 `target()` 으로 `EnumMap` 에 나눠 둔다 → 새 테마 종류는 처리기만 하나 더 만들면 된다. (`admin/AdminContentService.java`)
</details>

**6. 서버의 '지금 시각' 을 `LocalDateTime.now()` 대신 주입받은 `Clock` 으로 얻는 가장 큰 이유는?**
1) 더 빨라서
2) 테스트에서 `Clock.fixed(...)` 로 시각을 고정해 시간 의존 로직을 검증하려고
3) 서울 시간대를 쓸 수 없어서
4) JPA 가 요구해서
<details><summary>정답 보기</summary>

**2)** 시도 구간(1시간) · 하루 질문 수 · 제재 기간 같은 로직을 고정 시각으로 테스트한다. JPA Auditing 도 같은 `Clock` 을 쓰게 해 시간대 어긋남을 막았다. (`global/config/ClockConfig.java`)
</details>

**7. 오류 응답 `{code, message}` 의 code(예: `BOARD_001`, `ADMIN_027`)는 어디서 정하나?**
1) 컨트롤러마다 문자열로
2) `ErrorCode` enum (HTTP 상태 · 코드 · 기본 메시지)
3) messages.properties
4) DB 표
<details><summary>정답 보기</summary>

**2)** 서비스는 `throw new BusinessException(ErrorCode.X, "자세한 메시지")` 를 던지고 `GlobalExceptionHandler` 가 응답으로 바꾼다. (`global/error`)
</details>

**8. `application.properties` 의 `spring.jpa.open-in-view=false` 가 뜻하는 것은?**
1) 화면 렌더링 중에도 DB 연결을 열어 둔다
2) 트랜잭션이 끝나면 지연 로딩을 할 수 없다 — 필요한 연관은 서비스 안에서 미리 읽어야 한다
3) JPA 를 끈다
4) 쿼리를 로그에 찍지 않는다
<details><summary>정답 보기</summary>

**2)** 그래서 응답 조립(`BoardViewAssembler`)이나 피드 쿼리에서 `join fetch` 로 필요한 것을 한 번에 읽는다.
</details>

**9. `spring.jpa.hibernate.ddl-auto=validate` 일 때 테이블은 누가 만드나?**
1) Hibernate 가 엔티티를 보고
2) Flyway 마이그레이션(`db/migration/V*.sql`)이, Hibernate 는 엔티티와 테이블이 맞는지만 검사
3) 앱을 켤 때마다 지우고 새로
4) 관리자가 손으로
<details><summary>정답 보기</summary>

**2)** 엔티티에 칸을 더했는데 마이그레이션이 없으면 앱이 켜질 때 검증에서 실패한다. 반대로 엔티티에 없는 생성 컬럼(`slot` 등)은 있어도 괜찮다.
</details>

**10. 로컬 MySQL 을 따로 설치하지 않아도 되는 이유는?**
1) H2 메모리 DB 를 써서
2) `spring-boot-docker-compose` 가 앱을 켤 때 `compose.yaml` 의 MySQL 컨테이너를 띄우고 접속 정보를 채워서
3) 클라우드 DB 를 써서
4) SQLite 를 써서
<details><summary>정답 보기</summary>

**2)** 테스트에서도 쓰려면 `testRuntimeOnly` 로도 넣어야 했다(`developmentOnly` 만이면 `bootRun` 에만 들어감). (`build.gradle.kts`, `compose.yaml`)
</details>

---

## 2장. 인증 · 보안

**11. Access 토큰을 브라우저 어디에 두나?**
1) localStorage
2) sessionStorage
3) JS 변수(메모리)
4) 쿠키
<details><summary>정답 보기</summary>

**3)** `api.js` 의 변수에만 둔다. XSS 가 생겨도 오래 보관된 토큰을 훔쳐 가기 어렵다. 새로고침하면 Refresh 쿠키로 다시 받는다. (`static/js/api.js`)
</details>

**12. Refresh 토큰에 대한 설명으로 틀린 것은?**
1) HttpOnly · SameSite=Strict 쿠키로 보낸다
2) DB 에는 SHA-256 해시만 저장한다
3) 재발급할 때마다 새 토큰으로 바꾼다
4) 만료가 Access 토큰과 같은 30분이다
<details><summary>정답 보기</summary>

**4)** Access 30분, Refresh 14일. 계정 정지 때는 그 회원의 Refresh 토큰을 모두 지워 재발급을 막는다. (`auth/AuthService.java`, `application.properties`)
</details>

**13. `/api/admin/**` 에 들어가려면 무엇이 필요한가?**
1) ADMIN 역할만
2) ACTIVE 상태만
3) ADMIN 역할 **그리고** 지금 DB 에서도 ACTIVE 인 관리자
4) 관리자 비밀번호만
<details><summary>정답 보기</summary>

**3)** 토큰만 믿으면 관리자 해제 · 탈퇴 뒤에도 남은 Access 토큰(최대 30분)으로 들어올 수 있어서 DB 상태도 본다(`ActiveAdminAuthorizationManager`). (`global/config/SecurityConfig.java`)
</details>

**14. 관리자의 '바꾸는 요청' 에 비밀번호 재확인을 거는 곳은?**
1) 각 컨트롤러 메서드 첫 줄
2) `AdminReauthInterceptor` (`/api/admin/**` 에 걸고 몇 경로만 뺀다)
3) Spring Security 필터
4) 프론트 JS 에서만
<details><summary>정답 보기</summary>

**2)** 최근 10분 안에 `POST /api/admin/reauth` 로 확인했어야 한다(아니면 ADMIN_014). 빠지는 경로: 재확인 자체, 비밀번호를 본문으로 받는 제재 · 강제 탈퇴 · 콘텐츠 내려받기, 아무것도 안 바꾸는 '검사만', 그림자 계정 체험. (`admin/AdminWebConfig.java`)
</details>

**15. 콘텐츠 '내려받기' 가 10분 재확인이 아니라 요청마다 비밀번호를 받는 이유는?**
1) 응답이 커서
2) 정답이 들어 있는 유일한 응답이라 더 강하게 보호하고 작업 기록에 남기려고
3) GET 요청이라서
4) 재확인 기능이 없어서
<details><summary>정답 보기</summary>

**2)** '플레이어 응답에 정답 없음' 원칙의 유일한 예외라 매번 `AdminReauth.confirm(adminId, password)` 하고 `EXPORT_CONTENT` 를 남긴다. (`AdminContentController.export`)
</details>

**16. 로그인 시도 제한에서 '없는 아이디' 도 실패 횟수를 세고 가짜 해시와 BCrypt 비교까지 하는 이유는?**
1) 서버 부하를 일정하게
2) 응답 내용 · 시간으로 아이디가 있는지 알아내는 계정 열거를 막으려고
3) DB 오류를 피하려고
4) 관리자 계정을 보호하려고
<details><summary>정답 보기</summary>

**2)** 같은 아이디 5번 / 같은 IP 20번(15분) 실패면 잠금. 횟수는 서버 메모리라 여러 대로 늘리면 Redis 가 필요하다. (`auth/LoginAttemptLimiter.java`)
</details>

**17. CSP 에 `script-src 'self'` 를 넣으면서 함께 지킨 규칙은?**
1) 외부 CDN 스크립트만 쓴다
2) HTML 에 인라인 `<script>` · `onclick` 을 두지 않는다
3) 모든 스크립트를 한 파일로
4) jQuery 만 쓴다
<details><summary>정답 보기</summary>

**2)** 인라인 스크립트가 막히므로 모두 `static/js/*.js` 파일이다. 헤드리스 확인용 스크립트도 인라인이면 안 돌아서 외부 파일로 만들었다(CSP 가 제대로 동작한다는 확인이기도).
</details>

**18. 서버에서 받은 글 · 닉네임을 화면에 넣을 때 쓰는 방법은?**
1) `innerHTML`
2) `textContent` (또는 input 의 `value`)
3) `document.write`
4) `outerHTML`
<details><summary>정답 보기</summary>

**2)** 사용자 입력이 HTML 로 해석되지 않는다. `innerHTML` 은 서버 값이 아닌 고정 그림(SVG 기본 그림)에만 쓴다.
</details>

**19. 테마 표지 그림 `GET /api/escape/themes/{id}/cover` 를 `PUBLIC_API` 에 넣은 이유는?**
1) 표지는 비밀이 아니고, `<img src>` 는 Authorization 헤더를 붙일 수 없어서
2) 관리자만 보게
3) 캐시를 끄려고
4) 숨긴 테마도 보이게
<details><summary>정답 보기</summary>

**1)** 숨긴 테마의 표지는 404 로 돌려준다. 반대로 방 이미지는 '지금 방 사람만' 이라서 토큰이 필요하고, 화면이 fetch 로 받아 blob URL 로 보여 준다. (`SecurityConfig`, `EscapeThemeController.cover`)
</details>

**20. 방 이미지 · 표지 파일 형식을 판별하는 기준은?**
1) 파일 이름 확장자
2) 요청의 Content-Type
3) 파일 앞부분 바이트(시그니처)
4) 파일 크기
<details><summary>정답 보기</summary>

**3)** `ImageFormat.detect(byte[])` 가 PNG · JPEG · WebP 만 인정하고 SVG 는 거절한다. 이름 · Content-Type 은 바꿔치기할 수 있어서 믿지 않는다. (`stage/ImageFormat.java`)
</details>

**21. 관리자 작업 기록(`admin_action_log`)에 대한 설명으로 맞는 것은?**
1) 관리자가 지울 수 있다
2) 정답 값을 그대로 남긴다
3) 지우는 API 가 없고, 콘텐츠는 값 대신 개수 · 요약만 남긴다
4) 콘텐츠 작업은 남기지 않는다
<details><summary>정답 보기</summary>

**3)** 기록을 보는 사람에게도 정답이 드러나지 않게. (`admin/AdminAuditService.java`, `AdminActionLog`)
</details>

**22. 글쓰기 금지 제재가 '즉시' 적용되는 방식은?**
1) 토큰을 새로 발급해서
2) 글 · 댓글을 쓸 때마다 `SanctionPolicy` 가 DB 의 걸려 있는 제재를 확인해서
3) 다음 로그인 때
4) 프론트가 버튼을 숨겨서
<details><summary>정답 보기</summary>

**2)** 걸려 있는 제재 = 해제 안 됨 · 시작 ≤ 지금 · (끝 없음 또는 끝 > 지금). (`member/SanctionPolicy.java`)
</details>

---

## 3장. JPA · DB · Flyway

**23. MySQL 에 부분 UNIQUE 인덱스가 없는데 '회원당 진행 중 단계 하나' 를 어떻게 보장했나?**
1) 서비스에서 먼저 조회
2) 진행 중일 때만 값이 있는 생성 컬럼에 UNIQUE
3) 트리거
4) 비관적 잠금만
<details><summary>정답 보기</summary>

**2)** 진행 중이 아니면 생성 컬럼이 NULL 이고, NULL 은 UNIQUE 에 걸리지 않는다. 같은 기법을 `chat_room.slot`('테마(부)당 후기 방 · 함께 푸는 방 하나')에도 썼다. (`V2`, `V26`)
</details>

**24. 정답 제출 때 진행 행을 `SELECT … FOR UPDATE` 로 읽는 이유는?**
1) 읽기 속도
2) 동시에 여러 번 제출해도 시도 횟수 10번을 넘지 못하게 (비관적 잠금)
3) 캐시
4) 데드락 방지
<details><summary>정답 보기</summary>

**2)** 두 요청이 동시에 '9번 썼다' 를 읽고 둘 다 통과하는 경쟁을 막는다.
</details>

**25. 탈출 처리에서 UNIQUE 위반이 났던 원인은?**
1) 정규화 오류
2) Hibernate 가 flush 때 INSERT 를 UPDATE 보다 먼저 보내서 '다음 방 진행 중'(INSERT)이 '지금 방 탈출'(UPDATE)보다 먼저 들어감
3) 인덱스가 없어서
4) 트랜잭션이 없어서
<details><summary>정답 보기</summary>

**2)** 탈출을 먼저 flush 한 뒤 다음 방을 저장해 해결. Hibernate 의 flush 순서(INSERT → UPDATE → DELETE)를 알아야 하는 문제.
</details>

**26. 정답 비교를 SQL 이 아니라 Java 에서 하는 이유는?**
1) SQL 이 느려서
2) MySQL 기본 정렬 규칙(`utf8mb4_0900_ai_ci`)이 악센트를 무시해 다른 글자를 같게 봐서
3) 대소문자를 구분해서
4) 정답이 암호화돼 있어서
<details><summary>정답 보기</summary>

**2)** 그래서 `AnswerNormalizer`(NFKC · 공백 제거 · 소문자 · 끝 문장부호 제거)로 같은 규칙을 적용한 뒤 Java 에서 비교한다. 단, 중복 등록 검사는 DB UNIQUE 와 같은 기준이어야 해서 DB 쿼리(`existsAnswer`)로 한다.
</details>

**27. `@Modifying(flushAutomatically = true, clearAutomatically = true)` 삭제 쿼리 뒤에 앞서 꺼낸 엔티티를 고치면 생기는 문제는?**
1) 아무 문제 없다
2) 영속성 컨텍스트가 비워져 엔티티가 분리(detached)되어 그 뒤 변경이 저장되지 않는다
3) 삭제가 취소된다
4) 예외가 난다
<details><summary>정답 보기</summary>

**2)** 그래서 단계 콘텐츠 넣기는 '단계를 먼저 고치고 → 자기 표를 지우는' 순서를 지키는 기존 메서드를 차례로 부르고, 메서드마다 단계를 새로 읽는다. (`AdminStageService.updateAnswerBlanks` 주석)
</details>

**28. 단계 방에서 '진행 중에 쓰고 작성자가 깬 글' 을 숨기는 방식은?**
1) `post.hidden` 칸을 바꾼다
2) 저장하지 않고 작성자의 진행 상태와 JPQL 조인으로 매번 계산한다
3) 배치 작업
4) 프론트에서 거른다
<details><summary>정답 보기</summary>

**2)** `findStageFeed` 가 `join StageProgress sp on sp.member = p.member and sp.stage.id = :stageId` 로 '스포글 · 작성자 진행 중 · 내 글' 만 남긴다. 상태 불일치가 생길 수 없다. (`board/PostRepository.java`)
</details>

**29. 피드를 OFFSET 이 아니라 커서(`id < :cursor`)로 읽는 장점이 아닌 것은?**
1) 뒤 페이지도 앞을 다시 세지 않는다
2) 새 글이 올라와도 중복 · 누락이 없다
3) 전체 쪽수를 알 수 있다
4) `(room_id, id)` 인덱스를 그대로 탄다
<details><summary>정답 보기</summary>

**3)** 커서 방식은 전체 쪽수를 모른다. 그래서 '전체 게시판 목록' 은 번호 페이지(COUNT 쿼리 하나 더), 채팅방 피드는 커서. size + 1 개를 읽어 다음 묶음이 있는지 판단한다.
</details>

**30. V24 에서 채팅방을 `post` 의 칸들에서 `chat_room` 테이블로 옮긴 이유는?**
1) 성능
2) 테마 · 게시판 종류마다 `post` 에 칸 · CHECK · 경로 · 쿼리를 같이 늘려야 해서, 방 행만 더하면 되는 구조로
3) MySQL 제한
4) 보안
<details><summary>정답 보기</summary>

**2)** 글은 `post.room_id` 하나만 가리키고(NULL = 전체 게시판), 옛 `stage_id` · `review_part_no` · `review_case_id` 는 옮긴 뒤 지웠다. 배포 전이라 데이터 이전 비용이 작았다. (`V24`)
</details>

**31. V26 이 처음에 중간에서 멈춘 이유는?**
1) 문법 오류
2) 지우려던 UNIQUE 인덱스를 외래키가 인덱스로 쓰고 있었다
3) 디스크 부족
4) 권한
<details><summary>정답 보기</summary>

**2)** InnoDB 는 외래키 칸에 인덱스가 있어야 한다. 해결: 테마 FK 용 인덱스를 **먼저 만들고** 옛 UNIQUE 를 지우게 고쳤다. V27 도 '새 UNIQUE 추가 → 옛 UNIQUE 삭제' 순서.
</details>

**32. MySQL 마이그레이션이 중간에 실패했을 때 특히 주의할 점은?**
1) 자동으로 전부 되돌아간다
2) DDL 은 트랜잭션으로 되돌아가지 않아 앞 문장만 적용된 채 남고, Flyway 기록은 실패로 남는다
3) 아무것도 적용되지 않는다
4) 앱이 자동으로 고친다
<details><summary>정답 보기</summary>

**2)** 실제로 로컬 DB 를 손으로 V25 상태로 되돌리고 `flyway_schema_history` 의 실패 행을 지운 뒤 고친 마이그레이션을 다시 적용했다.
</details>

**33. 이미 적용된 마이그레이션 파일을 고치면 어떻게 되나?**
1) 다시 실행된다
2) 체크섬이 달라져 Flyway 검증에서 앱이 안 켜진다
3) 무시된다
4) 다음 버전으로 바뀐다
<details><summary>정답 보기</summary>

**2)** 그래서 적용된 V24 를 고치지 않고 V25 · V26 처럼 뒷정리 마이그레이션을 더했다. (배포 전 초기에는 V1~V4 를 고치고 로컬 체크섬을 맞춘 적도 있다.)
</details>

**34. 튜토리얼 채팅 글 때문에 전체 게시판 목록이 500 오류가 난 흐름으로 맞는 것은?**
1) 튜토리얼 글이 지워져서
2) 튜토리얼에는 채팅방이 없어 V24 가 방을 못 찾고 `room_id = NULL`(= 전체 게시판)로 남김 → 제목이 없는 글이 목록에 섞여 Kotlin non-null 제목에서 터짐
3) 인덱스 오류
4) 권한 오류
<details><summary>정답 보기</summary>

**2)** V25 에서 '방도 제목도 없는 글 = 갈 곳 없는 채팅 글' 로 보고 삭제 표시. 데이터 이전 때는 '갈 곳 없는 행' 을 꼭 확인해야 한다는 교훈.
</details>

**35. `Stage.themeHidden` 은 어떤 칸인가?**
1) DB 의 실제 칸
2) Hibernate `@Formula` — 읽을 때 부 번호로 방탈출 테마의 숨김 여부를 서브쿼리로 계산하는 읽기 전용 칸
3) transient 칸
4) Kotlin 속성
<details><summary>정답 보기</summary>

**2)** 덕분에 방 검사가 흩어진 네 서비스를 고치지 않고 `RoomGate.isClosedFor` 한 곳에서 '준비 중 또는 테마 숨김' 을 막는다. `ddl-auto=validate` 는 `@Formula` 를 검사하지 않는다. (`stage/Stage.java`)
</details>

**36. `chat_room.slot` 생성 컬럼과 UNIQUE(theme_id, slot) 가 막는 것은?**
1) 단계 방 중복
2) 한 테마(부)에 후기 방 · 함께 푸는 방이 둘 생기는 것 (단계 방 · 관리자 방은 slot 이 NULL 이라 걸리지 않음)
3) 관리자 방 이름 중복
4) 글 중복
<details><summary>정답 보기</summary>

**2)** `CASE kind WHEN 'REVIEW' THEN part_no WHEN 'PLAYING' THEN 0 END`. 단계 방은 `UNIQUE(stage_id)` 로 따로 막는다. (`V26`)
</details>

**37. 머더 미스터리 행에 `content_key` 를 더하면서 기존 행의 key 는 어떻게 채웠나?**
1) 비워 뒀다
2) 무작위 UUID
3) 순번으로 (`npc1` · `clue1` · `q1` · `opt{단계}_{순번}`)
4) 이름으로
<details><summary>정답 보기</summary>

**3)** NOT NULL 로 바꾸기 전에 UPDATE 로 채웠다. 내려받기 JSON 에 그 key 가 나오므로, 받은 그대로 다시 넣으면 같은 행이 이어진다. (`V27`)
</details>

---

## 4장. 방탈출 엔진 (열세 시)

**38. 방 화면 API 가 `/api/rooms/current` 하나뿐인 이유는?**
1) 구현이 덜 돼서
2) 지금 진행 중인 방만 열 수 있게 — 다른 방 번호를 알아도 열 길이 없게
3) 캐시 때문에
4) 단계가 하나라서
<details><summary>정답 보기</summary>

**2)** 이미지도 `/api/rooms/current/images/{seq}` 로 지금 방 것만(아니면 ROOM_012). (`stage/RoomController.java`)
</details>

**39. 시도 횟수 제한 방식은?**
1) 최근 1시간 슬라이딩 창
2) 첫 시도 시각부터 1시간이 한 구간, 그 안에 10번
3) 하루 10번
4) 무제한
<details><summary>정답 보기</summary>

**2)** `stage_progress.window_started_at` 만 저장하고 구간 안 시도 수는 `answer_attempt` 를 센다.
</details>

**40. `RoomGate.isClosedFor(stage, member)` 가 true 인 경우는?**
1) 단계가 공개됨
2) (준비 중이거나 테마가 숨겨짐) 이고 일반 회원
3) 관리자
4) 테스트 계정
<details><summary>정답 보기</summary>

**2)** 관리자 · 테스트 계정(`TestAccounts` 이메일 도메인, 그림자 계정 포함)은 공개 전 확인을 위해 통과한다. (`stage/RoomGate.java`)
</details>

**41. 관리자가 방탈출 단계 콘텐츠를 넣으면 그 단계는?**
1) 바로 공개
2) 저절로 준비 중 (`markPreparing`) → 확인 후 '공개'
3) 지워진다
4) 숨겨진다
<details><summary>정답 보기</summary>

**2)** `AdminStageService.stage(id)` 가 꺼내는 순간 준비 중으로 만든다. 콘텐츠 관리 통합 뒤 머더 미스터리 · 퍼즐도 같은 규칙(넣으면 released = false).
</details>

**42. 바다거북 스프 2단계의 '열린 질문' 은 어떻게 정하나?**
1) DB 의 열린 질문 표
2) 이미 물은 질문(정규화한 문장)에서 매번 계산 — 부모 질문을 물어야 자식이 열린다
3) 무작위
4) 관리자가 연다
<details><summary>정답 보기</summary>

**2)** 저장하지 않으니 상태가 어긋날 일이 없다. 열리지 않은 질문을 API 로 직접 보내면 거절(ROOM_011).
</details>

**43. 질문표 등록 때 '부모는 앞 번호이고 답이 YES' 를 강제하는 이유로 맞지 않는 것은?**
1) 순환이 구조적으로 생길 수 없다
2) 막다른(NO) 질문 아래 붙은 질문은 영영 열리지 않는다
3) 정답 문장을 짧게 하려고
4) 등록 순서만으로 트리가 성립한다
<details><summary>정답 보기</summary>

**3)** 어기면 ADMIN_005(`INVALID_QUESTION_TREE`). (`AdminStageService.updateTurtleSoup`)
</details>

**44. `TurtleSoupJudge` 를 인터페이스로 둔 이유는?**
1) 테스트를 못 해서
2) 지금은 예상 질문표로 판정하고, 나중에 로컬 LLM 구현체를 붙여도 AI 가 꺼지면 질문표로 대신하게
3) Spring 이 요구해서
4) 성능
<details><summary>정답 보기</summary>

**2)** AI 는 '꺼져도 서비스가 도는 보조' 라는 설계 원칙. 판정을 정해진 네 값으로만 받아 질문으로 정답을 캐낼 수 없게 할 계획.
</details>

**45. 대본(튜토리얼 대화)에 빈 대본을 넣지 못하게 막는 이유는?**
1) DB 제약 때문
2) 대본이 없으면 '대화를 끝낸 것' 으로 보아 대화 없이 정답을 낼 수 있게 돼서
3) 화면이 깨져서
4) 용량
<details><summary>정답 보기</summary>

**2)** 그래서 단계 JSON 에서도 튜토리얼에는 dialogue 가 꼭 있어야 한다(`ADMIN_027`). 마지막 단계만 선택지가 없어야 한다는 규칙도 있다. (`AdminStageService.updateDialogue`, `apply`)
</details>

**46. 단계 콘텐츠 JSON(`StageContent`)에서 `turtleSoup` 을 퍼즐 단계에 넣으면?**
1) 무시된다
2) ADMIN_027 '바다거북 스프 단계가 아니라 …' 로 거절
3) 단계 종류가 바뀐다
4) 저장되지만 안 쓰인다
<details><summary>정답 보기</summary>

**2)** 반대로 스프 단계에는 꼭 있어야 하고, inscription 은 퍼즐 단계에만. 칸 조합을 종류별로 검사한다. (`AdminStageService.apply`)
</details>

**47. 정답(`answers`)과 필터 단어(`filterWords`)의 차이는?**
1) 같은 것
2) 정답은 제출 판정에 쓰고, 필터 단어는 판정에는 안 쓰고 스포 필터에만 쓴다(문장 정답의 핵심 낱말 등)
3) 필터 단어가 더 우선
4) 정답만 저장된다
<details><summary>정답 보기</summary>

**2)** 같은 `stage_answer` 표에 `filter_only` 로 나눠 저장한다.
</details>

**48. 단계와 테마는 어떻게 이어지나?**
1) `stage.theme_id`
2) 부 번호 — `stage.part_no` 와 방탈출 테마의 `theme_part.part_no`
3) 이름
4) 잇지 않는다
<details><summary>정답 보기</summary>

**2)** 방탈출 테마가 하나라 `stage.theme_id` 는 두 번째 방탈출 테마를 만들 때 더하기로 미뤘다. `ThemePartRepository.findEscapeThemeIds(partNo)`.
</details>

**49. 관리자 '체험' 은 누구 계정으로 푸나?**
1) 관리자 본인
2) 관리자마다 하나 있는 그림자 계정 (로그인 불가, 테스트 계정 취급)
3) 무작위 테스트 계정
4) 익명
<details><summary>정답 보기</summary>

**2)** 아이디 `preview_{관리자 id}`, 메일은 받을 수 없는 도메인, 비밀번호는 아무도 모르는 무작위. 관리자 본인 진행이 섞이지 않는다. 퍼즐도 이제 그림자 계정으로. (`admin/AdminPreviewService.java`)
</details>

---

## 5장. 게시판 · 채팅방 · 스포일러

**50. 채팅방 입장 · 스포 규칙을 한 곳에서 정하는 클래스는?**
1) `BoardService`
2) `BoardAccessPolicy`
3) `ChatRoomService`
4) `SecurityConfig`
<details><summary>정답 보기</summary>

**2)** `canEnter` · `hasStarted` · `hasFinished` · `knowsAnswer` · `writesSpoiler` 가 방의 입장 조건 × 테마 종류로 판단한다. 새 테마 종류는 여기 case 를 더한다.
</details>

**51. 채팅방 종류와 입장 조건이 맞게 짝지어지지 않은 것은?**
1) STAGE — 그 단계에 들어간 적 있는 사람
2) PLAYING — 테마를 시작한 사람
3) REVIEW — 테마(부)를 끝낸 사람
4) CUSTOM — 늘 누구나
<details><summary>정답 보기</summary>

**4)** 관리자 방은 STARTED / FINISHED / ANYONE 중 관리자가 고른다. `ChatRoom.access()` 가 종류에 따라 조건을 돌려준다. (`board/ChatRoom.java`)
</details>

**52. 머더 미스터리 · 퍼즐 채팅방이 방탈출 튜토리얼과 상관없이 열리는 이유는?**
1) 실수
2) 퍼즐 · 머더 미스터리만 하러 온 사람도 그 테마 사람들과 이야기할 수 있게 (전체 게시판 · 방탈출 방 · '누구나' 방만 튜토리얼 필요)
3) 성능
4) 보안
<details><summary>정답 보기</summary>

**2)** 그래서 상단 메뉴의 '채팅방' 도 늘 보이고, 잠긴 테마는 🔒 탭 + 여는 방법 안내.
</details>

**53. 글이 '스포글' 이 되는 시점은?**
1) 관리자가 표시할 때
2) 쓰는 순간 — `writesSpoiler` 로 정해 `post.spoiler` 에 저장
3) 신고가 쌓이면
4) 매일 밤 배치
<details><summary>정답 보기</summary>

**2)** 단계 방 = 그 단계를 깼으면, 시작한 사람 · 누구나 방 = 테마를 끝냈으면, 끝낸 사람만 있는 방 = 머더 미스터리만 늘. 댓글도 같은 규칙.
</details>

**54. 스포글을 '가리는'(masked) 대상은?**
1) 모두
2) 쓴 사람 본인 빼고, 아직 답을 모르는 사람
3) 관리자
4) 아무도
<details><summary>정답 보기</summary>

**2)** 단계 방은 '그 단계를 못 깬 사람', 다른 방은 `knowsAnswer` 가 false 인 사람(머더 미스터리는 진실 엔딩을 못 본 사람). (`BoardViewAssembler.roomMasked`)
</details>

**55. `BoardViewAssembler` 가 방마다 '답을 아는지' 를 물을 때 쿼리를 줄이는 방법은?**
1) 글마다 묻는다
2) 스포글이 있는 방만 모아 방마다 한 번만 묻는다
3) 캐시 서버
4) 묻지 않는다
<details><summary>정답 보기</summary>

**2)** `answerKnown(posts.filter(isSpoiler).map(getRoom), viewer)` — 스포글이 없으면 쿼리 0. N+1 을 피하는 응답 조립.
</details>

**56. 숨긴 채팅방(`hidden`)에 대해 맞는 것은?**
1) 글도 지워진다
2) 목록에서 빠지고 아무도 들어갈 수 없지만 글은 남는다
3) 관리자 방만 숨길 수 있다
4) 다시 보이게 할 수 없다
<details><summary>정답 보기</summary>

**2)** 숨기기는 모든 방, 이름 · 조건 바꾸기와 지우기는 관리자 방만, 지우기는 글이 없을 때만(ADMIN_026).
</details>

**57. 관리자 방을 '지우기' 전에 글 수를 셀 때 지운 글(`deleted_at` 있음)도 세는 이유는?**
1) 실수
2) 지운 글도 `room_id` 로 방을 가리켜 외래키 때문에 방을 지울 수 없어서
3) 통계
4) 복구용
<details><summary>정답 보기</summary>

**2)** `countAllPosts` 는 지운 글 포함, 목록의 글 수(`countPostsByRoom`)는 지운 글 제외.
</details>

**58. 규칙 스포 필터가 걸리지 않는 곳은?**
1) 전체 게시판
2) 단계 방에서 진행 중인 사람의 글
3) 후기 방 · 함께 푸는 방 · 머더 미스터리 · 퍼즐 방
4) 전체 게시판 글의 제목
<details><summary>정답 보기</summary>

**3)** 전체 게시판 = 방탈출 모든 방 정답(제목 · 본문), 단계 방 = 진행 중인 사람 글에 그 방 정답. 나머지는 가림으로 다룬다. (`SpoilerRuleFilter`)
</details>

**59. 스포 필터에 걸렸을 때 '어느 단어에 걸렸는지' 알려 주지 않는 이유는?**
1) 귀찮아서
2) 알려 주면 다른 방의 정답이 드러나서
3) 메시지 길이
4) 다국어
<details><summary>정답 보기</summary>

**2)** 전체 게시판은 모든 방 정답으로 검사하므로, 걸린 낱말을 알려 주면 아직 못 간 방의 답을 알게 된다.
</details>

**60. `BoardRef` 는 무엇을 담나?**
1) 단계 id · 부 번호 · 사건 id
2) 채팅방 하나 (null = 전체 게시판)
3) 글 id
4) 회원 id
<details><summary>정답 보기</summary>

**2)** V24 뒤 `record BoardRef(ChatRoom room)` 로 줄었다. `isAll()` · `isStage()` · `stageId()`. (`board/BoardRef.java`)
</details>

**61. `/api/chat-rooms` 의 응답 모양은?**
1) 방 목록 하나
2) 테마별 묶음 — 채팅방이 있는 테마 전부 + 그 안에서 들어갈 수 있는 방 (못 들어가면 빈 목록 = 🔒)
3) 글 목록
4) 들어갈 수 있는 방만, 테마 구분 없이
<details><summary>정답 보기</summary>

**2)** `ChatThemeResponse(themeId, title, kind, released, rooms)`. 공개 전 테마는 `released=false` 라 화면이 '준비 중' 안내. 숨긴 테마는 일반 회원에게 아예 없다. (`ChatRoomService.myRooms`)
</details>

**62. 채팅방 API 경로를 `/api/rooms` 가 아니라 `/api/chat-rooms` 로 한 이유는?**
1) 규칙
2) `/api/rooms/current` 가 이미 방탈출 '방' API 라서 겹치지 않게
3) 보안
4) 길이
<details><summary>정답 보기</summary>

**2)** 이 프로젝트에서 '방' 은 방탈출 단계를 뜻한다.
</details>

**63. 글 상세에서 조회수를 남기는 대상은?**
1) 모든 글
2) 전체 게시판 글만, 작성자 본인은 빼고 한 사람당 한 번
3) 채팅방 글만
4) 관리자만
<details><summary>정답 보기</summary>

**2)** `post_view` UNIQUE(post_id, member_id) + `insertIfAbsent` — '조회 후 없으면 저장' 은 동시 요청 때 둘 다 저장하려 해서 DB 에서 한 번에. 좋아요도 같은 방식. (`PostViewRepository`, `PostLikeRepository`)
</details>

**64. 숨긴 테마의 채팅방은 누가 들어갈 수 있나?**
1) 아무도
2) 관리자 · 테스트 계정 (`ThemeAccess.isTester`)
3) 그 테마를 끝낸 사람
4) 모두
<details><summary>정답 보기</summary>

**2)** `canEnter` 가 `room.getTheme().isHidden() && !isTester` 면 false. 방탈출 목록 · 머더 미스터리 · 퍼즐 시작도 같은 기준. (`escape/ThemeAccess.java`)
</details>

---

## 6장. 머더 미스터리 엔진

**65. 머더 미스터리 규칙(`MysteryPlay`)을 DB 를 모르는 순수 클래스로 둔 장점은?**
1) DB 가 필요 없어서 빠름
2) 행동 기록만 넣으면 판을 되살릴 수 있고, 규칙 전체를 단위 테스트로 검증할 수 있다
3) Spring 이 필요 없어서
4) 동시성
<details><summary>정답 보기</summary>

**2)** 판(`play_session`)과 행동(`session_event`)만 저장하고 단서 · 대화 · 수첩은 기록으로 되살린다. (`mystery/MysteryPlay.java`)
</details>

**66. 서버가 머더 미스터리에서 먼저 보내지 않는 것이 아닌 것은?**
1) 다음 단계의 질문 · 고를 것
2) 못 찾은 단서 · 안 들은 대사
3) 고를 것의 정답 여부
4) 지금까지 얻은 단서
<details><summary>정답 보기</summary>

**4)** 행동마다 결과 한 줄 + 지금까지 얻은 것만 담은 판 전체를 돌려준다.
</details>

**67. 수첩에 적은 말이 증거가 되는 '숨은 단서'(`note_clue_id`)에 대해 맞는 것은?**
1) 단서 목록에 보인다
2) 화면에 알리지 않고, 메모를 증거로 내면 서버가 숨은 단서로 바꿔 채점한다
3) 관리자만 본다
4) 첫 단계에만
<details><summary>정답 보기</summary>

**2)** 어떤 말이 증거인지 화면이 알려 주면 추리가 사라진다.
</details>

**68. 마지막 지목 결과 종류가 아닌 것은?**
1) TRUE 진실
2) INSUFFICIENT 증거 부족
3) WRONGFUL 누명
4) TIMEOUT 시간 초과
<details><summary>정답 보기</summary>

**4)** 시간 제한 · 등급은 없다(걸린 시간만 표시). 증거 부족이면 같은 판에서 한 번 재도전.
</details>

**69. 콘텐츠를 다시 넣을 때 '같은 대화' 로 보는 기준은?**
1) 대화 문장
2) (인물, 질문 또는 증거, 열리는 단계)
3) 순번
4) key
<details><summary>정답 보기</summary>

**2)** 대화에는 key 가 없어서 자연 키로 맞춘다. 엔딩은 (종류, 지목한 사람). (`AdminMysteryService.dialogueKey`)
</details>

**70. 콘텐츠를 다시 넣은 뒤 '처음부터' 가 되는 판이 아닌 것은?**
1) 행동 기록이 사라진 인물 · 질문 · 단서 · 대화를 가리키는 판
2) 추리 답(`o:…|c:…`)이 사라진 고를 것 · 단서를 가리키는 판
3) 지금 단계가 새 단계 수보다 큰 판
4) 아무 행동도 안 한 판
<details><summary>정답 보기</summary>

**4)** 그대로 이어진다(DB 테스트 `판이_가리키던_key_가_사라지면_그_판만_처음부터`). 판이 끝나며 받은 엔딩이 사라진 경우도 처음부터. (`AdminMysteryService.resetSessions`)
</details>

**71. key 맞추기에서 지우는 순서를 '대화 → 엔딩 → 고를 것 → 단계 → 질문 → 단서 → 인물' 로 하는 이유는?**
1) 알파벳 순
2) 외래키 — 가리키는 쪽을 먼저 지워야 가리켜지는 쪽을 지울 수 있다
3) 속도
4) 아무 순서나 된다
<details><summary>정답 보기</summary>

**2)** 증거 인정 단서는 통째로 먼저 지웠다가 다시 넣는다. 사라진 엔딩을 가리키는 판(`play_session.ending_id` FK)은 엔딩보다 먼저 지운다.
</details>

**72. 미스터리 판에서 '걸린 시간' 을 다루는 방식은?**
1) 서버가 정확히 잰다
2) 화면이 재고(다른 탭을 보는 동안 멈춤), 서버는 줄어들지 않게 · 시작부터 지금까지를 넘지 않게만 막는다
3) 재지 않는다
4) 관리자가 입력
<details><summary>정답 보기</summary>

**2)** `PUT /api/mystery/sessions/{id}/elapsed`.
</details>

---

## 7장. 퍼즐 엔진

**73. 퍼즐 묶음 내용은 어떻게 저장되나?**
1) 표 여러 개
2) `puzzle_set.content` JSON 하나 (문양 · 판 · 정답 · 수식) — 서버만 읽는다
3) 파일
4) 프론트 JS
<details><summary>정답 보기</summary>

**2)** 화면에는 지금 단계의 판만 내려 준다. `PuzzleContentReader` 가 Jackson 으로 읽는다.
</details>

**74. 문양 SVG 를 서버가 내려 줄 때 XSS 를 막는 방법은?**
1) 막지 않는다
2) 넣을 때 허용한 도형 요소 · 숫자 속성만 통과시키고, 화면도 허용한 요소만 골라 그린다
3) Base64
4) 이미지로 변환
<details><summary>정답 보기</summary>

**2)** path · circle · ellipse · line · polyline · polygon · rect 와 숫자 속성만. `<script>` · 이벤트 속성은 들어올 수 없다. (`PuzzleContentValidator`)
</details>

**75. 수식 검증에서 `2^3^2` 는?**
1) 64 — 왼쪽부터
2) 512 — 거듭제곱은 오른쪽 결합
3) 오류
4) 36
<details><summary>정답 보기</summary>

**2)** 2^(3^2). 곱셈 · 나눗셈이 덧셈 · 뺄셈보다 먼저, 나눗셈은 나누어떨어져야, 0^0 · 앞자리 0 · 음수 결과는 거절. 큰 수를 위해 BigInteger.
</details>

**76. 4단계 수식 신호등 판정 순서는?**
1) 노랑 먼저
2) 초록(자리 · 값 일치) 먼저, 남은 개수만큼 왼쪽 칸부터 노랑, 나머지 회색
3) 무작위
4) 전부 회색
<details><summary>정답 보기</summary>

**2)** 결과는 칸마다 G · Y · X. 나온 문제와 남은 기회는 회원별로 DB(`puzzle_equation_round` · `puzzle_equation_guess`) — 쿠키로 두면 지워서 기회를 늘릴 수 있다.
</details>

**77. 퍼즐 콘텐츠를 다시 넣을 때 진행은?**
1) 전부 지운다
2) 진행 · 깬 단계는 그대로, 4단계에서 풀던 문제(PLAYING)만 지운다
3) 1단계로 돌린다
4) 아무것도 안 한다
<details><summary>정답 보기</summary>

**2)** 문제 목록이 바뀔 수 있어서 다음에 새 목록에서 다시 고른다. (`AdminPuzzleService.clearCurrentRounds`)
</details>

**78. 퍼즐 단계 이름을 '1단계' 처럼 두는 이유는?**
1) 짧아서
2) '문양 스도쿠' 같은 이름이 풀이 방식을 드러내서 — 방식은 3분 뒤 힌트로
3) 번역
4) 디자인
<details><summary>정답 보기</summary>

**2)** 이름 · 안내 · aria-label · 화면에 내려가는 HTML 주석까지 방식을 숨긴다. 프로젝트 전체 UX 원칙.
</details>

**79. 퍼즐 체험 화면이 그림자 계정 API 를 쓰게 하는 방법은?**
1) 화면을 따로 만든다
2) 같은 `puzzle.html` 에 `data-puzzle-api` 를 넣고, `puzzle.js` 가 있으면 그 주소를 쓴다
3) 쿠키
4) 주소 파라미터
<details><summary>정답 보기</summary>

**2)** `const API = document.body.dataset.puzzleApi || /api/puzzles/{id}`. 머더 미스터리(`data-mystery-api`) · 방탈출(`data-room-api`) 체험과 같은 방식. 화면 기억(localStorage)도 `preview-` 로 나눴다.
</details>

**80. 퍼즐 '처음부터'(체험)가 지우는 순서는?**
1) 진행 → 문제 → 추측
2) 추측 → 문제 → 진행
3) 순서 상관없음
4) 진행만
<details><summary>정답 보기</summary>

**2)** `puzzle_equation_guess` → `puzzle_equation_round` → `puzzle_play` (외래키 순서). (`AdminPreviewService.resetPuzzle`)
</details>

---

## 8장. 관리자 · 콘텐츠 관리

**81. 콘텐츠 관리 공통 API 의 대상 경로가 아닌 것은?**
1) `/api/admin/content/stage/{단계 id}`
2) `/api/admin/content/mystery/{테마 id}`
3) `/api/admin/content/puzzle/{테마 id}`
4) `/api/admin/content/chat/{방 id}`
<details><summary>정답 보기</summary>

**4)** 채팅방은 `/api/admin/chat-rooms`. 콘텐츠 대상은 `ContentTarget` STAGE · MYSTERY · PUZZLE.
</details>

**82. '검사만 하기' 의 구현으로 맞는 것은?**
1) 검증 코드를 따로 만든다
2) 실제로 넣어 본 뒤 트랜잭션을 되돌린다 (`REQUIRES_NEW` + `setRollbackOnly`)
3) 프론트에서 JSON 문법만 본다
4) 저장한 뒤 지운다
<details><summary>정답 보기</summary>

**2)** 넣기와 똑같은 규칙(DB 제약까지)으로 검사된다. 바깥 트랜잭션에 참여하면 되돌림이 바로 안 일어나서 새 트랜잭션으로 분리. (`AdminContentService.check`)
</details>

**83. 테스트(`@Transactional`) 안에서 `check()` 를 부를 때 주의할 점은?**
1) 없다
2) `REQUIRES_NEW` 라 바깥 테스트 트랜잭션이 아직 커밋하지 않은 데이터를 못 본다 → 시드에 있는 단계로 검사
3) 롤백이 안 된다
4) 예외가 난다
<details><summary>정답 보기</summary>

**2)** 그래서 `AdminContentServiceDbTest` 는 V4 시드의 1부 단계를 쓴다.
</details>

**84. 콘텐츠를 처음 넣을 때 '처음 기록' 버전이 생기는 조건은?**
1) 항상
2) 그 대상의 버전이 아직 없고 이미 내용이 있을 때 — 넣기 전 내용을 먼저 남긴다
3) 관리자가 고를 때
4) 공개 중일 때
<details><summary>정답 보기</summary>

**2)** 그 뒤 넣은 내용을 다시 꺼낸(export) JSON 으로 '넣기' 버전을 남긴다 — 들여쓰기 · 정규화가 같아 되돌리기가 늘 같은 결과.
</details>

**85. '되돌리기' 는 어떻게 동작하나?**
1) 이전 행을 복구
2) 그 버전의 JSON 을 다시 넣는다 (그것도 새 버전으로 남는다)
3) 버전을 지운다
4) DB 백업 복원
<details><summary>정답 보기</summary>

**2)** 메모는 `되돌리기 (#n)`. (`AdminContentService.restore`)
</details>

**86. JSON 읽기 오류 메시지에서 클래스 이름 같은 내부 정보를 빼고 알리는 곳은?**
1) 컨트롤러
2) `ContentJson.describe` — 오류 경로('glyphs' 칸) 또는 줄 · 칸만
3) 프론트
4) 로그
<details><summary>정답 보기</summary>

**2)** Bean Validation 오류도 '경로: 메시지' 한 줄. 컨트롤러의 `@Valid` 대신 여기서 하는 이유: 버전 되돌리기처럼 DB 에 남긴 JSON 도 같은 검사를 거쳐야 해서.
</details>

**87. 공개 규칙 통일 뒤, 공개 중인 머더 미스터리 사건에 내용을 넣으면?**
1) ADMIN_021 로 거절
2) 넣어지고 저절로 준비 중(released = false)이 된다
3) 공개 상태로 바로 바뀐다
4) 새 사건이 생긴다
<details><summary>정답 보기</summary>

**2)** 예전에는 '공개 중 잠금'(먼저 비공개로 돌려야 함)이었다.
</details>

**88. 콘텐츠 처리기(`ContentHandler`)의 메서드가 아닌 것은?**
1) `target()`
2) `themeId(id)`
3) `export(id)`
4) `publish(id)`
<details><summary>정답 보기</summary>

**4)** `apply(id, json)` 까지 네 개. 공개는 종류마다 기존 API(단계 publish/prepare, 사건 · 퍼즐 release).
</details>

**89. 테마 숨기기를 확인하는 곳이 아닌 것은?**
1) 방탈출 목록(`EscapeThemeService`)
2) 채팅방 목록 · 입장(`ChatRoomService` · `BoardAccessPolicy`)
3) 머더 미스터리 · 퍼즐 시작(`assertCanPlay`)
4) 로그인
<details><summary>정답 보기</summary>

**4)** 방탈출 방은 `Stage.themeHidden` 으로 `RoomGate` 가 막는다.
</details>

**90. 옛 `/admin/rooms` 주소로 들어가면?**
1) 404
2) `/admin/themes` 로 넘어간다 (단계 공개 · 테스트 계정은 테마 화면의 '공개' · '체험' 탭으로 옮김)
3) 옛 화면
4) 오류
<details><summary>정답 보기</summary>

**2)** `PageController.adminRooms` 가 `redirect:/admin/themes`.
</details>

---

## 9장. 테스트

**91. 실제 MySQL 이 필요한 테스트가 Docker 없이도 빌드를 깨지 않게 하는 방법은?**
1) `@Disabled`
2) `@EnabledIf("…SnsanimalApplicationTests#dockerRunning")` 로 Docker 가 켜져 있을 때만
3) try-catch
4) H2
<details><summary>정답 보기</summary>

**2)** `*DbTest` · `*QueryTest` · `contextLoads` 가 이렇게 돈다.
</details>

**92. `@SpringBootTest` + `@Transactional` 테스트 클래스의 효과는?**
1) 데이터가 남는다
2) 테스트마다 끝나면 롤백 — 개발 DB 에 흔적을 남기지 않는다
3) 병렬 실행
4) 빠르다
<details><summary>정답 보기</summary>

**2)** 단, 테스트를 처음 돌리면 Flyway 가 새 마이그레이션을 개발 DB 에 **적용**한다(되돌리지 않음) — 실제로 V24 가 테스트 실행 중 적용되어 IntelliJ 로 띄운 옛 앱과 어긋났다.
</details>

**93. 여러 테스트에서 같은 채팅방 객체를 쓰려고 만든 것은?**
1) 테스트 DB
2) `ChatRooms` — 같은 인자면 같은 객체를 돌려주는 테스트용 픽스처
3) 목 서버
4) JSON 파일
<details><summary>정답 보기</summary>

**2)** `BoardRef` 는 record 라 equals 가 방 객체의 동일성을 쓴다 → 같은 객체여야 비교가 맞다. 공유 객체를 바꾸는 테스트(숨김)는 finally 에서 되돌린다.
</details>

**94. Mockito 테스트에서 `lenient().when(...)` 을 쓰는 이유는?**
1) 더 빠르게
2) 일부 테스트에서 안 쓰이는 공통 스텁이 `UnnecessaryStubbingException` 으로 실패하지 않게
3) 예외를 던지게
4) 비동기
<details><summary>정답 보기</summary>

**2)** `@BeforeEach` 의 공통 준비에 쓴다(예: `themeAccess.canSee(...)` → true).
</details>

**95. 커밋하지 않은 남의 작업이 섞인 작업 폴더에서 '내 변경만' 커밋할 때 쓴 방법은?**
1) `git stash`
2) HEAD 판에 내 변경만 적용한 파일을 `git hash-object -w` 로 만들어 `git update-index --cacheinfo` 로 인덱스에 넣기
3) `git add -p`(대화형)
4) 파일 복사
<details><summary>정답 보기</summary>

**2)** 대화형 명령을 쓸 수 없는 환경이라 인덱스를 직접 만들었다. 커밋 뒤에는 깨끗한 worktree 에서 컴파일 · 테스트로 '이 커밋만으로 빌드되는지' 확인.
</details>

---

## 10장. 화면 (JavaScript · Thymeleaf)

**96. 화면 공통 API 클라이언트 `api.js` 가 FormData 를 받으면?**
1) JSON 으로 바꾼다
2) Content-Type 을 붙이지 않고 그대로 보낸다 (브라우저가 multipart 경계를 정함)
3) 거절
4) Base64
<details><summary>정답 보기</summary>

**2)** 표지 · 방 이미지 올리기에 쓴다. 204 응답은 null 을 돌려준다.
</details>

**97. 테마 관리 화면이 '고른 테마 · 탭' 을 기억하는 곳은?**
1) localStorage
2) 주소의 해시 `#{테마 id}/{탭}`
3) 쿠키
4) 서버
<details><summary>정답 보기</summary>

**2)** 새로고침 · 뒤로 가기에도 같은 탭. `hashchange` 로 다시 그린다. (`admin-themes.js`)
</details>

**98. 관리자 화면에서 '바꾸는 요청' 을 `AdminReauth.write(() => Api.request(...))` 로 감싸는 이유는?**
1) 로딩 표시
2) ADMIN_014 가 오면 비밀번호 창을 띄워 확인한 뒤 같은 요청을 다시 보내려고
3) 로그
4) 캐시
<details><summary>정답 보기</summary>

**2)** 확인은 10분 유지. (`admin-reauth.js`)
</details>

**99. 채팅방 화면에서 '스포글 숨기기' 설정을 어디에 두나?**
1) 서버
2) 브라우저 localStorage (`chat-hide-spoilers`), 못 쓰면 그냥 잊는다
3) 쿠키
4) 주소
<details><summary>정답 보기</summary>

**2)** 바꾸면 새로고침 없이 목록만 다시 받는다(쓰던 글이 사라지지 않게). 끝낸 사람만 있는 방에서는 숨기기 칸을 보이지 않는다. (`chat.js`)
</details>

**100. 체험 화면을 따로 만들지 않고 같은 템플릿을 쓰는 방식으로 맞는 것은?**
1) `PageController` 가 `preview=true` 를 모델에 넣고, 템플릿이 체험 API 주소를 data 속성으로 · 체험 띠를 `th:if` 로
2) iframe
3) 별도 SPA
4) 서버가 HTML 을 바꿔 치기
<details><summary>정답 보기</summary>

**1)** `/admin/themes/preview`(방탈출) · `mystery-preview/{caseId}` · `puzzle-preview/{setId}`. 같은 화면 코드가 주소만 바꿔 그림자 계정으로 부른다.
</details>
