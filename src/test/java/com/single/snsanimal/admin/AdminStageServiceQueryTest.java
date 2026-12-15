package com.single.snsanimal.admin;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 관리자 콘텐츠 저장을 실제 MySQL 로: delete 쿼리(clearAutomatically)가 영속성 컨텍스트를 비워도 방 설정이 저장되는지.
 * 가짜 저장소 단위 테스트로는 알 수 없다 (빈칸 정답 문장이 저장되지 않던 버그, 2026-12-16).
 * 4단계 방으로 시험하고, 끝나면 되돌린다 (@Transactional)
 */
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@EnabledIf(value = "com.single.snsanimal.SnsanimalApplicationTests#dockerRunning",
        disabledReason = "Docker 가 꺼져 있어 DB 를 띄울 수 없음")
@Transactional
class AdminStageServiceQueryTest {

    @Autowired AdminStageService adminStageService;
    @Autowired EntityManager em;
    @Autowired JdbcTemplate jdbc;

    private Long stage4() {
        return jdbc.queryForObject("SELECT id FROM stage WHERE part_no = 1 AND stage_no = 4", Long.class);
    }

    @Test
    void 빈칸_정답을_넣으면_문장과_허용_표현이_함께_저장되고_방은_준비_중이_된다() {
        Long stageId = stage4();

        adminStageService.updateAnswerBlanks(stageId, "{1}시 {2}분", List.of(List.of("7", "07"), List.of("30")));
        em.flush();
        em.clear();

        assertThat(jdbc.queryForObject("SELECT answer_template FROM stage WHERE id = ?", String.class, stageId))
                .isEqualTo("{1}시 {2}분");
        assertThat(jdbc.queryForObject("SELECT preparing FROM stage WHERE id = ?", Boolean.class, stageId)).isTrue();
        assertThat(jdbc.queryForList("SELECT answer FROM stage_answer WHERE stage_id = ? AND blank_no > 0 ORDER BY blank_no, answer",
                String.class, stageId)).containsExactly("07", "7", "30");
    }

    @Test
    void 빈칸_문장을_비우면_빈칸_정답도_지운다() {
        Long stageId = stage4();
        adminStageService.updateAnswerBlanks(stageId, "{1}시", List.of(List.of("7")));
        em.flush();

        adminStageService.updateAnswerBlanks(stageId, null, null);
        em.flush();
        em.clear();

        assertThat(jdbc.queryForObject("SELECT answer_template FROM stage WHERE id = ?", String.class, stageId)).isNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM stage_answer WHERE stage_id = ? AND blank_no > 0", Integer.class, stageId))
                .isZero();
    }
}
