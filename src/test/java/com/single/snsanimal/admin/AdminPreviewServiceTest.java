package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminStatsResponse;
import com.single.snsanimal.admin.dto.StageStats;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.RoomService;
import com.single.snsanimal.stage.StageProgressMover;
import com.single.snsanimal.stage.dto.RoomResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 관리자 체험을 실제 MySQL 로: 그림자 계정이 고른 방에 있고, 관리자 본인의 진행은 그대로이고, 통계 · 회원 목록에 안 보이는지.
 * 새 관리자를 만들어 쓰고, 끝나면 되돌린다 (@Transactional)
 */
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@EnabledIf(value = "com.single.snsanimal.SnsanimalApplicationTests#dockerRunning",
        disabledReason = "Docker 가 꺼져 있어 DB 를 띄울 수 없음")
@Transactional
class AdminPreviewServiceTest {

    @Autowired AdminPreviewService preview;
    @Autowired RoomService roomService;
    @Autowired StageProgressMover mover;
    @Autowired AdminStatsService statsService;
    @Autowired AdminMemberService memberService;
    @Autowired JdbcTemplate jdbc;
    Long admin;
    Long otherAdmin;

    private Long member(String loginId, String role) {
        jdbc.update("INSERT INTO member (login_id, email, password, nickname, role, status, created_at, updated_at) "
                + "VALUES (?, ?, 'x', ?, ?, 'ACTIVE', NOW(6), NOW(6))", loginId, loginId + "@test.local", loginId, role);
        return jdbc.queryForObject("SELECT id FROM member WHERE login_id = ?", Long.class, loginId);
    }

    private Long stage(int no) {
        return jdbc.queryForObject("SELECT id FROM stage WHERE part_no = 1 AND stage_no = ?", Long.class, no);
    }

    /** stage_no → status */
    private Map<Integer, String> progress(Long memberId) {
        return jdbc.query("SELECT s.stage_no, sp.status FROM stage_progress sp JOIN stage s ON s.id = sp.stage_id "
                        + "WHERE sp.member_id = ?", (rs, i) -> Map.entry(rs.getInt(1), rs.getString(2)), memberId)
                .stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private StageStats stats(int stageNo) {
        AdminStatsResponse stats = statsService.stats();
        return stats.getStages().stream().filter(s -> s.getPartNo() == 1 && s.getStageNo() == stageNo).findFirst().orElseThrow();
    }

    @BeforeEach
    void setUp() {
        admin = member("pvadmin01", "ADMIN");
        otherAdmin = member("pvadmin02", "ADMIN");
    }

    @Test
    void 체험을_시작하면_그림자_계정이_고른_방에_있고_관리자_진행은_그대로() {
        mover.moveTo(admin, 1, 2); // 관리자 본인은 2단계

        preview.start(admin, stage(4));

        Long sandbox = preview.sandbox(admin);
        assertThat(sandbox).isNotEqualTo(admin);
        assertThat(progress(sandbox)).containsExactlyInAnyOrderEntriesOf(Map.of(
                1, "ESCAPED", 2, "ESCAPED", 3, "ESCAPED", 4, "IN_PROGRESS"));
        assertThat(progress(admin)).containsExactlyInAnyOrderEntriesOf(Map.of(1, "ESCAPED", 2, "IN_PROGRESS"));
        Map<String, Object> account = jdbc.queryForMap("SELECT login_id, email, role FROM member WHERE id = ?", sandbox);
        assertThat(account.get("login_id")).isEqualTo("preview_" + admin);
        assertThat((String) account.get("email")).endsWith("@preview.local");
        assertThat(account.get("role")).isEqualTo("USER");
        assertThat(roomService.currentRoom(sandbox).getStage().getStageNo()).isEqualTo(4);
    }

    @Test
    void 관리자마다_그림자_계정이_따로_있고_다시_시작하면_같은_계정으로_고른_방부터() {
        preview.start(admin, stage(5));
        preview.start(otherAdmin, stage(3));
        Long mine = preview.sandbox(admin);

        assertThat(preview.sandbox(otherAdmin)).isNotEqualTo(mine);
        assertThat(progress(preview.sandbox(otherAdmin))).containsEntry(3, "IN_PROGRESS");

        preview.start(admin, stage(2)); // 뒤로 다시
        assertThat(preview.sandbox(admin)).isEqualTo(mine);
        assertThat(progress(mine)).containsExactlyInAnyOrderEntriesOf(Map.of(1, "ESCAPED", 2, "IN_PROGRESS"));
    }

    @Test
    void 시작하기_전에는_체험_API를_쓸_수_없다() {
        assertThatThrownBy(() -> preview.sandbox(admin))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PREVIEW_NOT_STARTED);
        assertThatThrownBy(() -> preview.reset(admin))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PREVIEW_NOT_STARTED);
        assertThatThrownBy(() -> preview.start(admin, -1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.STAGE_NOT_FOUND);
    }

    @Test
    void 준비_중인_방도_체험할_수_있다() {
        jdbc.update("UPDATE stage SET preparing = TRUE, preparing_since = NOW(6) WHERE id = ?", stage(3));

        preview.start(admin, stage(3));

        RoomResponse room = roomService.currentRoom(preview.sandbox(admin));
        assertThat(room.getPreparing()).isTrue();
        assertThat(room.getAttempts()).isNotNull(); // 일반 회원에게 주는 '준비 중' 안내가 아니라 방 전체
    }

    @Test
    void 처음부터는_힌트_대화를_되돌린다() {
        preview.start(admin, stage(3));
        Long sandbox = preview.sandbox(admin);
        jdbc.update("UPDATE stage_progress SET hints_opened = 2, dialogue_step = 3 WHERE member_id = ? AND status = 'IN_PROGRESS'", sandbox);

        preview.reset(admin);

        Map<String, Object> row = jdbc.queryForMap(
                "SELECT hints_opened, dialogue_step FROM stage_progress WHERE member_id = ? AND status = 'IN_PROGRESS'", sandbox);
        assertThat(((Number) row.get("hints_opened")).intValue()).isZero();
        assertThat(((Number) row.get("dialogue_step")).intValue()).isZero();
    }

    @Test
    void 그림자_계정은_통계와_회원_목록에_보이지_않는다() {
        long inProgress = stats(4).getInProgress();
        long escaped = stats(1).getEscaped();
        long active = statsService.stats().getMembers().getActive();

        preview.start(admin, stage(4));

        assertThat(stats(4).getInProgress()).isEqualTo(inProgress);
        assertThat(stats(1).getEscaped()).isEqualTo(escaped);
        assertThat(statsService.stats().getMembers().getActive()).isEqualTo(active);
        assertThat(memberService.search("preview", PageRequest.of(0, 20)).getContent()).isEmpty();
    }
}
