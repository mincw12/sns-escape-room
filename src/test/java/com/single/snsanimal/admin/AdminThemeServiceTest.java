package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminThemePartRequest;
import com.single.snsanimal.admin.dto.AdminThemePartResponse;
import com.single.snsanimal.admin.dto.AdminThemeRequest;
import com.single.snsanimal.admin.dto.AdminThemeResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 테마 관리를 실제 MySQL 로 (V13 시드의 테마 1). 끝나면 되돌린다 (@Transactional).
 * 예시 값은 가짜 (실제 테마 소개 · 부 이름표가 아니다)
 */
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@EnabledIf(value = "com.single.snsanimal.SnsanimalApplicationTests#dockerRunning",
        disabledReason = "Docker 가 꺼져 있어 DB 를 띄울 수 없음")
@Transactional
class AdminThemeServiceTest {

    @Autowired AdminThemeService themeService;
    @Autowired JdbcTemplate jdbc;

    private AdminThemeResponse first() {
        return themeService.themes().stream().filter(t -> t.getId() == 1L).findFirst().orElseThrow();
    }

    private static AdminThemeRequest request(int plannedParts, boolean featured) {
        return new AdminThemeRequest("  예시 테마 ", "추리", 2, "예시 소개", plannedParts, featured, 5);
    }

    @Test
    void 테마는_몇_부작만큼_부가_있고_1부에_단계별_준비_정도가_붙는다() {
        AdminThemeResponse theme = first();

        assertThat(theme.getParts()).hasSize(theme.getPlannedParts());
        AdminThemePartResponse part1 = theme.getParts().get(0);
        assertThat(part1.getPartNo()).isEqualTo(1);
        int stages = jdbc.queryForObject("SELECT COUNT(*) FROM stage WHERE part_no = 1", Integer.class);
        assertThat(part1.getStages()).hasSize(stages);
        assertThat(part1.getStages().get(0).getStageNo()).isEqualTo(1);
        int answers = jdbc.queryForObject("SELECT COUNT(*) FROM stage_answer a JOIN stage s ON s.id = a.stage_id "
                + "WHERE s.part_no = 1 AND s.stage_no = 1", Integer.class);
        assertThat(part1.getStages().get(0).getAnswers()).isEqualTo(answers);
    }

    @Test
    void 테마_정보를_바꾸면_목록에_보이는_값이_바뀌고_대표는_하나만() {
        jdbc.update("INSERT INTO theme (slug, title, genre, difficulty, description, planned_parts, featured, display_order, created_at, updated_at) "
                + "VALUES ('sample-theme', '예시 둘', '퍼즐', 1, '소개', 1, TRUE, 9, NOW(6), NOW(6))");

        AdminThemeResponse updated = themeService.update(1L, request(4, true));

        assertThat(updated.getTitle()).isEqualTo("예시 테마"); // 앞뒤 공백 제거
        assertThat(updated.getDifficulty()).isEqualTo(2);
        assertThat(updated.getParts()).hasSize(4);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM theme WHERE featured = TRUE", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT featured FROM theme WHERE id = 1", Boolean.class)).isTrue();
    }

    @Test
    void 방이_있는_부보다_몇_부작을_작게_할_수_없다() {
        // 1부에는 방이 있다 → 0 부작은 안 된다 (요청 DTO 는 1 이상만 받지만 서비스도 막는다)
        assertThatThrownBy(() -> themeService.update(1L, request(0, true)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_THEME);
    }

    @Test
    void 부_정보는_없으면_만들고_있으면_바꾼다() {
        themeService.update(1L, request(3, true));

        AdminThemeResponse created = themeService.updatePart(1L, 3, new AdminThemePartRequest("예시 이름표", "  ", true));
        AdminThemePartResponse part3 = created.getParts().get(2);
        assertThat(part3.getSubtitle()).isEqualTo("예시 이름표");
        assertThat(part3.getDescription()).isNull(); // 빈 값은 지운다
        assertThat(part3.getReleased()).isTrue();

        AdminThemeResponse changed = themeService.updatePart(1L, 3, new AdminThemePartRequest(null, "예시 소개", false));
        assertThat(changed.getParts().get(2).getSubtitle()).isNull();
        assertThat(changed.getParts().get(2).getReleased()).isFalse();
    }

    @Test
    void 없는_테마와_범위_밖의_부는_거절() {
        assertThatThrownBy(() -> themeService.update(-1L, request(3, false)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.THEME_NOT_FOUND);
        int planned = first().getPlannedParts();
        assertThatThrownBy(() -> themeService.updatePart(1L, planned + 1, new AdminThemePartRequest(null, null, false)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_THEME);
        assertThatThrownBy(() -> themeService.updatePart(1L, 0, new AdminThemePartRequest(null, null, false)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_THEME);
    }
}
