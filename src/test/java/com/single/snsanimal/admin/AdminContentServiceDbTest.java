package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.ContentCheckResponse;
import com.single.snsanimal.admin.dto.ContentSaveResponse;
import com.single.snsanimal.admin.dto.ContentVersionResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 콘텐츠 관리 공통 (PLAN.md 6-7) 을 실제 MySQL 로: 단계 JSON 왕복 · 버전 · 되돌리기 · 검사만. 끝나면 되돌린다.
 * 단계는 시드(V4)의 1부 단계를 쓰고, 내용 값은 확인하지 않는다 (개수 · 같음만)
 */
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@EnabledIf(value = "com.single.snsanimal.SnsanimalApplicationTests#dockerRunning",
        disabledReason = "Docker 가 꺼져 있어 DB 를 띄울 수 없음")
@Transactional
class AdminContentServiceDbTest {

    @Autowired AdminContentService contentService;
    @Autowired AdminStageService stageHandler;
    @Autowired MemberRepository memberRepository;
    @Autowired JdbcTemplate jdbc;

    private Long stageId(String type) {
        return jdbc.queryForObject("SELECT MIN(id) FROM stage WHERE part_no = 1 AND stage_type = ?", Long.class, type);
    }

    private Long admin() {
        return memberRepository.saveAndFlush(Member.signup("ctadmin", "ctadmin@example.com", "x", "ctadmin")).getId();
    }

    @Test
    void 단계를_내려받아_그대로_넣으면_같은_내용이고_준비_중이_된다() {
        Long stage = stageId("PUZZLE");
        Long admin = admin();
        String before = stageHandler.export(stage);

        ContentSaveResponse saved = contentService.save(ContentTarget.STAGE, stage, before, admin);

        assertThat(stageHandler.export(stage)).isEqualTo(before);
        assertThat(saved.getResetPlays()).isZero();
        assertThat(jdbc.queryForObject("SELECT preparing FROM stage WHERE id = ?", Boolean.class, stage)).isTrue();
    }

    @Test
    void 처음_넣으면_이전_내용을_처음_기록으로_남기고_되돌리기도_새_버전이다() {
        Long stage = stageId("TURTLE_SOUP");
        Long admin = admin();
        String original = stageHandler.export(stage);
        String fewer = original.replaceFirst("\"hints\" : \\[[^]]*]", "\"hints\" : [ \"가짜 힌트\" ]");

        contentService.save(ContentTarget.STAGE, stage, fewer, admin);
        List<ContentVersionResponse> versions = contentService.versions(ContentTarget.STAGE, stage);
        assertThat(versions).extracting(ContentVersionResponse::getNote).containsExactly("넣기", "처음 기록");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM stage_hint WHERE stage_id = ?", Integer.class, stage)).isEqualTo(1);

        Long first = versions.get(1).getId();
        contentService.restore(ContentTarget.STAGE, stage, first, admin);

        assertThat(stageHandler.export(stage)).isEqualTo(original);
        assertThat(contentService.versions(ContentTarget.STAGE, stage).get(0).getNote()).isEqualTo("되돌리기 (#" + first + ")");
    }

    @Test
    void 종류에_맞지_않는_칸은_무엇이_틀렸는지_알린다() {
        Long puzzleStage = stageId("PUZZLE");
        assertThatThrownBy(() -> contentService.save(ContentTarget.STAGE, puzzleStage,
                "{\"puzzle\":\"가짜\",\"turtleSoup\":{\"truth\":\"가짜\",\"questions\":[]}}", admin()))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_CONTENT)
                .hasMessageContaining("turtleSoup");
    }

    @Test
    void 검사만_하기는_틀린_곳을_알려_주고_아무것도_바꾸지_않는다() {
        Long soup = stageId("TURTLE_SOUP");
        Integer hints = jdbc.queryForObject("SELECT COUNT(*) FROM stage_hint WHERE stage_id = ?", Integer.class, soup);

        ContentCheckResponse bad = contentService.check(ContentTarget.STAGE, soup, "{\"puzzle\":\"가짜\"}");
        ContentCheckResponse broken = contentService.check(ContentTarget.STAGE, soup, "{ 깨진 JSON");
        ContentCheckResponse good = contentService.check(ContentTarget.STAGE, soup,
                "{\"puzzle\":\"가짜\",\"hints\":[],\"turtleSoup\":{\"truth\":\"가짜 진상\",\"questions\":[]}}");

        assertThat(bad.getOk()).isFalse();
        assertThat(bad.getMessage()).contains("turtleSoup");
        assertThat(broken.getOk()).isFalse();
        assertThat(good.getOk()).isTrue();
        assertThat(good.getSummary()).contains("힌트 0");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM stage_hint WHERE stage_id = ?", Integer.class, soup)).isEqualTo(hints);
    }
}
