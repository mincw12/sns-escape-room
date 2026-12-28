package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminMysteryCaseResponse;
import com.single.snsanimal.admin.dto.AdminMysteryContentRequest;
import com.single.snsanimal.admin.dto.AdminMysteryContentResponse;
import com.single.snsanimal.admin.dto.AdminThemeCreateRequest;
import com.single.snsanimal.admin.dto.AdminThemeResponse;
import com.single.snsanimal.escape.ThemeKind;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.mystery.MysteryService;
import com.single.snsanimal.mystery.dto.MysteryActionResponse;
import com.single.snsanimal.mystery.dto.MysterySessionResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.module.kotlin.KotlinModule;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 머더 미스터리 사건 넣기 · 공개 · 체험을 실제 MySQL 로 (가짜 예시 docs/mystery-content-example.json). 끝나면 되돌린다.
 * 넣은 내용을 엔진이 그대로 읽어 플레이할 수 있는지, 바꾸면 판이 지워지는지까지 본다
 */
@SpringBootTest(properties = "spring.docker.compose.skip.in-tests=false")
@EnabledIf(value = "com.single.snsanimal.SnsanimalApplicationTests#dockerRunning",
        disabledReason = "Docker 가 꺼져 있어 DB 를 띄울 수 없음")
@Transactional
class AdminMysteryServiceDbTest {

    private static final JsonMapper JSON = JsonMapper.builder().addModule(new KotlinModule.Builder().build()).build();

    @Autowired AdminThemeService themeService;
    @Autowired AdminMysteryService mysteryAdmin;
    @Autowired AdminPreviewService previewService;
    @Autowired MysteryService mysteryService;
    @Autowired MemberRepository memberRepository;
    @Autowired JdbcTemplate jdbc;

    private static AdminMysteryContentRequest example() throws IOException {
        return JSON.readValue(Files.readString(Path.of("docs/mystery-content-example.json")), AdminMysteryContentRequest.class);
    }

    private Long newMysteryTheme() {
        AdminThemeResponse theme = themeService.create(new AdminThemeCreateRequest("sample-mystery", ThemeKind.MYSTERY,
                "예시 미스터리", "추리", 2, "예시 소개"));
        assertThat(theme.getKind()).isEqualTo(ThemeKind.MYSTERY);
        assertThat(theme.getParts()).isEmpty(); // 방탈출의 1부 방이 붙지 않는다
        assertThat(theme.getMystery()).isNull();
        return theme.getId();
    }

    private Long member(String loginId) {
        return memberRepository.saveAndFlush(Member.signup(loginId, loginId + "@example.com", "x", loginId)).getId();
    }

    @Test
    void 넣은_사건을_엔진이_읽어_플레이하고_목록에는_개수만_보인다() throws IOException {
        Long themeId = newMysteryTheme();

        AdminMysteryContentResponse result = mysteryAdmin.replace(themeId, example());

        AdminMysteryCaseResponse m = result.getMystery();
        assertThat(result.getDeletedPlays()).isZero();
        assertThat(m.getReleased()).isFalse();
        assertThat(new int[]{m.getStages(), m.getNpcs(), m.getClues(), m.getQuestions(), m.getDialogues(), m.getEndings()})
                .containsExactly(2, 2, 4, 3, 4, 4);
        assertThat(themeService.themes().stream().filter(t -> t.getId() == themeId.longValue()).findFirst().orElseThrow()
                .getMystery().getCaseId()).isEqualTo(m.getCaseId());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mystery_question_keyword k JOIN mystery_question q ON q.id = k.question_id "
                + "WHERE q.case_id = ?", Integer.class, m.getCaseId())).isEqualTo(4);

        // 공개 전: 관리자의 그림자 계정(체험)은 된다
        Long sandbox = previewService.mysterySandbox(member("admsmp"));
        MysterySessionResponse session = mysteryService.start(sandbox, m.getCaseId(), false);
        assertThat(session.getLocations()).containsExactly("창고"); // 손님 방은 2단계부터
        assertThat(session.getClues()).extracting("name").containsExactly("빈 시계 상자");

        MysteryActionResponse report = mysteryService.report(sandbox, session.getSessionId(), "창고");
        assertThat(report.getEntry().getLine()).isEqualTo("창고 앞에 발자국이 있어요.");
        assertThat(report.getSession().getClues()).extracting("name").containsExactly("빈 시계 상자", "진흙 발자국");
    }

    @Test
    void 공개_중에도_넣을_수_있고_준비_중이_되며_같은_key_면_판이_이어진다() throws IOException {
        Long themeId = newMysteryTheme();
        Long caseId = mysteryAdmin.replace(themeId, example()).getMystery().getCaseId();

        assertThat(mysteryAdmin.release(caseId, true).getReleased()).isTrue();
        Long player = member("plysmp");
        mysteryService.start(player, caseId, false);
        Long sessionId = jdbc.queryForObject("SELECT id FROM play_session WHERE case_id = ?", Long.class, caseId);
        mysteryService.report(player, sessionId, "창고");
        Long mudId = jdbc.queryForObject("SELECT id FROM mystery_clue WHERE case_id = ? AND content_key = 'mud'", Long.class, caseId);

        AdminMysteryContentResponse again = mysteryAdmin.replace(themeId, example());

        assertThat(again.getDeletedPlays()).isZero();
        assertThat(again.getMystery().getReleased()).isFalse(); // 넣으면 준비 중
        assertThat(again.getMystery().getCaseId()).isEqualTo(caseId);
        assertThat(again.getMystery().getClues()).isEqualTo(4);
        // 같은 key 의 단서는 같은 행 → 판 기록이 가리키는 것이 그대로
        assertThat(jdbc.queryForObject("SELECT id FROM mystery_clue WHERE case_id = ? AND content_key = 'mud'", Long.class, caseId))
                .isEqualTo(mudId);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM session_event WHERE session_id = ?", Integer.class, sessionId)).isPositive();
        // 준비 중(비공개) 사건은 일반 회원에게 없는 사건
        assertThatThrownBy(() -> mysteryService.start(player, caseId, false))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.MYSTERY_CASE_NOT_FOUND);
    }

    @Test
    void 판이_가리키던_key_가_사라지면_그_판만_처음부터() throws IOException {
        Long themeId = newMysteryTheme();
        Long caseId = mysteryAdmin.replace(themeId, example()).getMystery().getCaseId();
        mysteryAdmin.release(caseId, true);
        Long found = member("plyfnd");
        Long idle = member("plyidl");
        mysteryService.start(found, caseId, false);
        mysteryService.start(idle, caseId, false);
        Long foundSession = jdbc.queryForObject("SELECT id FROM play_session WHERE case_id = ? AND member_id = ?", Long.class, caseId, found);
        mysteryService.report(found, foundSession, "창고"); // 'mud' 단서를 찾는다

        // 'mud' 단서의 key 를 바꾼다 (가리키던 곳도 같이) → 옛 'mud' 행은 사라진다
        String renamed = Files.readString(Path.of("docs/mystery-content-example.json")).replace("\"mud\"", "\"mud2\"");
        AdminMysteryContentResponse again = mysteryAdmin.replace(themeId, JSON.readValue(renamed, AdminMysteryContentRequest.class));

        assertThat(again.getDeletedPlays()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM play_session WHERE id = ?", Integer.class, foundSession)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM play_session WHERE case_id = ? AND member_id = ?", Integer.class,
                caseId, idle)).isEqualTo(1); // 아무것도 안 한 판은 그대로
    }

    @Test
    void 머더_미스터리_테마에는_부가_없다() {
        Long themeId = newMysteryTheme();

        assertThatThrownBy(() -> themeService.updatePart(themeId, 1,
                new com.single.snsanimal.admin.dto.AdminThemePartRequest("이름", null, true)))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_THEME);
        assertThatThrownBy(() -> themeService.create(new AdminThemeCreateRequest("sample-mystery", ThemeKind.MYSTERY,
                "또", "추리", 1, "소개")))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_THEME);
    }
}
