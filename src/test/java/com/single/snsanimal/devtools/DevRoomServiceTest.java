package com.single.snsanimal.devtools;

import com.single.snsanimal.devtools.dto.DevAccountResponse;
import com.single.snsanimal.global.error.BusinessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 개발용 단계 이동을 실제 MySQL 로 (진행 표 · 바다거북 스프 질문 FK · 진행 중 하나 UNIQUE).
 * 새 테스트 회원을 만들어 쓰고, 끝나면 되돌린다 (@Transactional) — 로컬의 aa · demo 계정은 건드리지 않는다
 */
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@EnabledIf(value = "com.single.snsanimal.SnsanimalApplicationTests#dockerRunning",
        disabledReason = "Docker 가 꺼져 있어 DB 를 띄울 수 없음")
@Transactional
class DevRoomServiceTest {

    @Autowired DevRoomService devRoomService;
    @Autowired JdbcTemplate jdbc;
    Long tester;

    private Long member(String loginId, String email) {
        jdbc.update("INSERT INTO member (login_id, email, password, nickname, role, status, created_at, updated_at) "
                + "VALUES (?, ?, 'x', ?, 'USER', 'ACTIVE', NOW(6), NOW(6))", loginId, email, loginId);
        return jdbc.queryForObject("SELECT id FROM member WHERE login_id = ?", Long.class, loginId);
    }

    /** stage_no → status */
    private Map<Integer, String> progress(Long memberId) {
        return jdbc.query("SELECT s.stage_no, sp.status FROM stage_progress sp JOIN stage s ON s.id = sp.stage_id "
                        + "WHERE sp.member_id = ? ORDER BY s.stage_no", (rs, i) -> Map.entry(rs.getInt(1), rs.getString(2)), memberId)
                .stream().collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    @BeforeEach
    void setUp() {
        tester = member("devtest01", "devtest01@test.local");
    }

    @Test
    void 단계로_보내면_앞은_탈출_고른_단계는_진행_중_뒤는_없다() {
        devRoomService.moveTo(tester, 4);
        assertThat(progress(tester)).containsExactlyInAnyOrderEntriesOf(Map.of(
                1, "ESCAPED", 2, "ESCAPED", 3, "ESCAPED", 4, "IN_PROGRESS"));

        // 뒤로 돌아가기: 2단계 처음부터, 3 · 4단계 기록은 지운다 (질문 기록이 있어도 FK 에 막히지 않는다)
        Long stage4 = jdbc.queryForObject("SELECT id FROM stage WHERE part_no = 1 AND stage_no = 4", Long.class);
        jdbc.update("INSERT INTO turtle_soup_question (member_id, stage_id, question, verdict, created_at) VALUES (?, ?, '질문', 'YES', NOW(6))",
                tester, stage4);
        // 정답 제출 기록도 FK 에 막히지 않는다 (예전엔 500)
        jdbc.update("INSERT INTO answer_attempt (member_id, stage_id, submitted, correct, created_at) VALUES (?, ?, '오답', FALSE, NOW(6))",
                tester, stage4);
        devRoomService.moveTo(tester, 2);
        assertThat(progress(tester)).containsExactlyInAnyOrderEntriesOf(Map.of(1, "ESCAPED", 2, "IN_PROGRESS"));
    }

    @Test
    void 클리어로_보내면_진행_중인_방이_없다() {
        devRoomService.moveTo(tester, DevRoomService.CLEARED);

        assertThat(progress(tester)).hasSize(7).allSatisfy((no, status) -> assertThat(status).isEqualTo("ESCAPED"));
        DevAccountResponse me = devRoomService.accounts().stream()
                .filter(a -> a.getMemberId() == tester.longValue()).findFirst().orElseThrow();
        assertThat(me.getStageNo()).isEqualTo(DevRoomService.CLEARED);
    }

    @Test
    void 처음부터는_시도_구간_힌트_대화를_되돌린다() {
        devRoomService.moveTo(tester, 3);
        jdbc.update("UPDATE stage_progress SET window_started_at = NOW(6), hints_opened = 2, dialogue_step = 3 "
                + "WHERE member_id = ? AND status = 'IN_PROGRESS'", tester);

        devRoomService.resetCurrent(tester);

        Map<String, Object> row = jdbc.queryForMap("SELECT window_started_at, hints_opened, dialogue_step FROM stage_progress "
                + "WHERE member_id = ? AND status = 'IN_PROGRESS'", tester);
        assertThat(row.get("window_started_at")).isNull();
        assertThat(((Number) row.get("hints_opened")).intValue()).isZero();
        assertThat(((Number) row.get("dialogue_step")).intValue()).isZero();
    }

    @Test
    void 실제_회원은_바꿀_수_없다() {
        Long real = member("realuser01", "realuser01@gmail.com");

        assertThatThrownBy(() -> devRoomService.moveTo(real, 3)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> devRoomService.resetCurrent(real)).isInstanceOf(BusinessException.class);
        List<Long> listed = devRoomService.accounts().stream().map(DevAccountResponse::getMemberId).toList();
        assertThat(listed).contains(tester).doesNotContain(real);
    }

    @Test
    void 없는_단계는_거절() {
        assertThatThrownBy(() -> devRoomService.moveTo(tester, 0)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> devRoomService.moveTo(tester, 9)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 테스트_계정은_이메일_도메인으로_가린다() {
        assertThat(com.single.snsanimal.member.TestAccounts.isTestEmail("aa1@test.local")).isTrue();
        assertThat(com.single.snsanimal.member.TestAccounts.isTestEmail("demo01@demo.local")).isTrue();
        assertThat(com.single.snsanimal.member.TestAccounts.isTestEmail("someone@test.local.evil.com")).isFalse();
        assertThat(com.single.snsanimal.member.TestAccounts.isTestEmail("me@gmail.com")).isFalse();
    }

    @Test
    void 뒤_단계_채팅방에_쓴_글이_있으면_되돌리지_않고_알아볼_수_있는_오류() {
        devRoomService.moveTo(tester, 3);
        Long stage3 = jdbc.queryForObject("SELECT id FROM stage WHERE part_no = 1 AND stage_no = 3", Long.class);
        jdbc.update("INSERT INTO post (room_id, member_id, content, created_at, updated_at) "
                + "SELECT id, ?, '글', NOW(6), NOW(6) FROM chat_room WHERE stage_id = ?", tester, stage3);

        assertThatThrownBy(() -> devRoomService.moveTo(tester, 2))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("되돌릴 수 없어요");
        assertThat(progress(tester)).containsEntry(3, "IN_PROGRESS"); // 그대로
    }
}
