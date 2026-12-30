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

    // ---------------------------------------------------------------- 1대1 대화 방식 (V28, 가짜 예시 docs/mystery-chat-content-example.json)

    private static AdminMysteryContentRequest chatExample() throws IOException {
        return JSON.readValue(Files.readString(Path.of("docs/mystery-chat-content-example.json")), AdminMysteryContentRequest.class);
    }

    private static Long idOf(java.util.List<?> rows, String field, String value) {
        return rows.stream().filter(r -> value.equals(org.springframework.test.util.ReflectionTestUtils.getField(r, field)))
                .map(r -> (Long) org.springframework.test.util.ReflectionTestUtils.getField(r, "id")).findFirst().orElseThrow();
    }

    @Test
    void 대화_방식_사건을_넣고_끝까지_풀고_히든까지_열린다() throws IOException {
        Long themeId = newMysteryTheme();
        Long caseId = mysteryAdmin.replace(themeId, chatExample()).getMystery().getCaseId();
        Long sandbox = previewService.mysterySandbox(member("admchat"));

        MysterySessionResponse s = mysteryService.start(sandbox, caseId, false);
        Long sid = s.getSessionId();
        assertThat(s.getChatMode()).isTrue();
        Long keeper = idOf(s.getNpcs(), "name", "관리인");
        Long neighbor = idOf(s.getNpcs(), "name", "이웃");
        Long rider = idOf(s.getNpcs(), "name", "배달원");
        Long saw = idOf(s.getQuestions(), "text", "그날 뭘 봤어요?");

        assertThat(mysteryService.ask(sandbox, sid, rider, saw).getEntry().getGained()).isEqualTo("영상");
        s = mysteryService.show(sandbox, sid, neighbor, idOf(mysteryService.session(sandbox, sid).getClues(), "name", "영상"), null)
                .getSession();
        assertThat(s.getBroadcasts()).hasSize(1); // 녹음 → 모두에게 보낸 질문 → 출입 기록
        assertThat(s.getMemo().getOpen()).isTrue();
        MysteryActionResponse match = mysteryService.compare(sandbox, sid, idOf(s.getClues(), "name", "녹음"),
                idOf(s.getClues(), "name", "영상"));
        assertThat(match.getEntry().getGained()).isEqualTo("시각 대조");
        s = mysteryService.show(sandbox, sid, keeper, idOf(s.getClues(), "name", "현장 사진"), null).getSession();
        assertThat(s.getClues()).extracting("name").contains("끈 사진");

        var slots = s.getAccusation().getSlots();
        java.util.List<com.single.snsanimal.mystery.MysteryPlay.SlotAnswer> wrong = java.util.List.of(
                new com.single.snsanimal.mystery.MysteryPlay.SlotAnswer(java.util.List.of(idOf(slots.get(0).getOptions(), "label", "이웃")), null),
                new com.single.snsanimal.mystery.MysteryPlay.SlotAnswer(null, java.util.List.of(idOf(s.getClues(), "name", "끈 사진"))),
                new com.single.snsanimal.mystery.MysteryPlay.SlotAnswer(java.util.List.of(idOf(slots.get(2).getOptions(), "label", "팔려고")),
                        java.util.List.of(idOf(s.getClues(), "name", "출입 기록"))));
        MysteryActionResponse miss = mysteryService.accuse(sandbox, sid, wrong);
        assertThat(miss.getEntry().getScore()).isEqualTo(1);
        assertThat(miss.getSession().getAccusation().getRemainingToday()).isEqualTo(1);

        java.util.List<com.single.snsanimal.mystery.MysteryPlay.SlotAnswer> right = java.util.List.of(
                new com.single.snsanimal.mystery.MysteryPlay.SlotAnswer(java.util.List.of(idOf(slots.get(0).getOptions(), "label", "관리인")), null),
                wrong.get(1),
                new com.single.snsanimal.mystery.MysteryPlay.SlotAnswer(java.util.List.of(idOf(slots.get(2).getOptions(), "label", "들키지 않으려고")),
                        java.util.List.of(idOf(s.getClues(), "name", "시각 대조"))));
        assertThat(mysteryService.accuse(sandbox, sid, right).getSession().getEnding().getTitle()).isEqualTo("돌아온 화분");

        assertThat(mysteryService.openHidden(sandbox, sid).getSession().getHidden().getQuestion()).isEqualTo("화분의 이름은?");
        assertThat(mysteryService.solveHidden(sandbox, sid, "초록 이").getSession().getHidden().getEndingTitle()).isEqualTo("이름표");

        // 대화 방식은 엔딩 뒤 다시 열어도 그 판 (엔딩 · 히든을 이어서), 처음부터는 restart
        MysterySessionResponse again = mysteryService.start(sandbox, caseId, false);
        assertThat(again.getSessionId()).isEqualTo(sid);
        assertThat(again.getHidden().getSolved()).isTrue();
        assertThat(mysteryService.start(sandbox, caseId, true).getSessionId()).isNotEqualTo(sid);
    }

    @Test
    void 대화_방식_사건을_내려받아_그대로_다시_넣으면_판이_이어진다() throws IOException {
        Long themeId = newMysteryTheme();
        Long caseId = mysteryAdmin.replace(themeId, chatExample()).getMystery().getCaseId();
        Long sandbox = previewService.mysterySandbox(member("admchat2"));
        MysterySessionResponse s = mysteryService.start(sandbox, caseId, false);
        mysteryService.ask(sandbox, s.getSessionId(), idOf(s.getNpcs(), "name", "배달원"), idOf(s.getQuestions(), "text", "그날 뭘 봤어요?"));

        String exported = mysteryAdmin.export(themeId);
        AdminMysteryContentResponse again = mysteryAdmin.replace(themeId,
                JSON.readValue(exported, AdminMysteryContentRequest.class));

        assertThat(again.getDeletedPlays()).isZero();
        assertThat(mysteryAdmin.export(themeId)).isEqualTo(exported);
        assertThat(exported).contains("\"chatMode\"", "\"slots\"", "\"requires\"", "\"broadcastClue\"", "\"combinations\"",
                "\"GIVEN\"", "\"HIDDEN\"", "\"icons\"", "\"spoilerWords\"");
        assertThat(mysteryService.session(sandbox, s.getSessionId()).getIcons()).extracting("id").containsExactly("pot");
        assertThat(mysteryService.session(sandbox, s.getSessionId()).getClues()).extracting("name").contains("영상");
    }

    @Autowired com.single.snsanimal.board.SpoilerWordRepository spoilerWordRepository;
    @Autowired com.single.snsanimal.board.SpoilerRuleFilter spoilerRuleFilter;

    @Test
    void 스포_필터_낱말은_사건의_테마에_들어가_전체_게시판을_거르고_다시_넣으면_통째로_바뀐다() throws IOException {
        Long themeId = newMysteryTheme();
        mysteryAdmin.replace(themeId, chatExample());

        assertThat(spoilerWordRepository.findWords(themeId, 1)).containsExactly("초록이", "들키지 않으려고");
        assertThatThrownBy(() -> spoilerRuleFilter.assertNoAllBoardSpoiler("이름이 초 록 이 래요"))
                .isInstanceOf(com.single.snsanimal.global.error.BusinessException.class);

        mysteryAdmin.replace(themeId, example()); // 낱말이 없는 내용
        assertThat(spoilerWordRepository.findWords(themeId, 1)).isEmpty();
        assertThat(JSON.readValue(mysteryAdmin.export(themeId), AdminMysteryContentRequest.class).getSpoilerWords()).isNull();
    }

    // ---------------------------------------------------------------- 방탈출 테마의 부에 붙은 사건 (V29, 열세 시 2부)

    @Autowired com.single.snsanimal.stage.StageProgressMover progressMover;
    @Autowired AdminContentService contentService;
    @Autowired com.single.snsanimal.escape.EscapeThemeService escapeThemeService;
    @Autowired com.single.snsanimal.mystery.MysteryCaseRepository caseRepository;
    @Autowired jakarta.persistence.EntityManager em;

    @Test
    void 방탈출_테마의_부를_사건으로_만들고_앞_부를_깬_사람에게만_열린다() throws IOException {
        // 새 방탈출 테마 (개발 DB 의 열세 시에 이미 사건이 붙어 있어도 상관없게). 방은 부 번호로 붙으므로 1부 방을 같이 쓴다
        Long themeId = themeService.create(new AdminThemeCreateRequest("sample-escape", ThemeKind.ESCAPE,
                "예시 방탈출", "추리", 2, "예시 소개")).getId();
        int partNo = jdbc.queryForObject("SELECT MAX(part_no) + 1 FROM stage", Integer.class); // 방이 없는 다음 부 (보통 2부)
        jdbc.update("UPDATE theme SET planned_parts = GREATEST(planned_parts, ?) WHERE id = ?", partNo, themeId);
        em.flush();
        em.clear(); // JDBC 로 바꾼 몇 부작을 다시 읽게

        AdminMysteryCaseResponse created = mysteryAdmin.createPartCase(themeId, partNo);
        Long caseId = created.getCaseId();
        assertThat(created.getReleased()).isFalse();
        assertThatThrownBy(() -> mysteryAdmin.createPartCase(themeId, partNo))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_THEME); // 이미 사건이 있음
        assertThatThrownBy(() -> mysteryAdmin.createPartCase(themeId, partNo - 1))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_THEME); // 방이 있는 부
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM chat_room WHERE theme_id = ? AND part_no = ? AND kind IN ('PLAYING', 'REVIEW')",
                Integer.class, themeId, partNo)).isEqualTo(2);
        assertThat(caseRepository.findByThemeIdAndPartNoIsNull(themeId)).isEmpty(); // 테마의 사건 조회에 섞이지 않는다

        // 콘텐츠 관리: 대상 case = 사건 id
        Long admin = member("admprt");
        String json = Files.readString(Path.of("docs/mystery-chat-content-example.json"));
        assertThat(contentService.save(ContentTarget.CASE, caseId, json, admin).getSummary()).contains("인물 3");
        assertThat(mysteryAdmin.exportCase(caseId)).contains("\"chatMode\" : true");
        assertThat(mysteryAdmin.exportCase(caseId)).contains("\"defaultLines\" : [ \"처음 듣는 얘기예요.\", \"그건 관리인한테 물어보세요.\" ]") // V34
                .contains("\"openClue\" : \"strap\"").contains("\"result\" : null"); // V33
        assertThat(mysteryAdmin.release(caseId, true).getReleased()).isTrue();

        // 부가 공개 전이거나 앞 부를 안 깼으면 일반 회원에게는 없는 사건
        Long player = member("plyprt");
        assertThatThrownBy(() -> mysteryService.start(player, caseId, false))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.MYSTERY_CASE_NOT_FOUND);
        themeService.updatePart(themeId, partNo, new com.single.snsanimal.admin.dto.AdminThemePartRequest("사건", "소개", true));
        assertThatThrownBy(() -> mysteryService.start(player, caseId, false))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.MYSTERY_CASE_NOT_FOUND);
        var lockedPart = escapeThemeService.themes(player).getThemes().stream().filter(t -> t.getId() == themeId.longValue())
                .findFirst().orElseThrow().getParts().get(partNo - 1);
        assertThat(lockedPart.getStatus()).isEqualTo(com.single.snsanimal.escape.dto.PartStatus.NEED_PREVIOUS);

        progressMover.moveTo(player, partNo - 1, progressMover.stageIds(partNo - 1).lastKey() + 1); // 앞 부 클리어
        assertThat(mysteryService.start(player, caseId, false).getChatMode()).isTrue();
        var openPart = escapeThemeService.themes(player).getThemes().stream().filter(t -> t.getId() == themeId.longValue())
                .findFirst().orElseThrow().getParts().get(partNo - 1);
        assertThat(openPart.getStatus()).isEqualTo(com.single.snsanimal.escape.dto.PartStatus.OPEN);
        assertThat(openPart.getMysteryCaseId()).isEqualTo(caseId);
        assertThat(openPart.getPlaying()).isTrue();
        assertThat(openPart.getStages()).isEmpty();
    }

    // ---------------------------------------------------------------- 사건 그림 (V30)

    @Autowired AdminMysteryImageService imageService;

    private static byte[] png() throws IOException {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(4, 3, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private static com.single.snsanimal.admin.dto.AdminMysteryImageRequest meta(String key, com.single.snsanimal.mystery.ImageReveal reveal,
                                                                             String clue, java.util.List<com.single.snsanimal.mystery.dto.MysteryImageOverlay> overlays) {
        return new com.single.snsanimal.admin.dto.AdminMysteryImageRequest(key, reveal, clue, "설명", overlays);
    }

    @Test
    void 사건_그림을_올리면_단서를_얻은_판에만_보이고_바꾸면_주소가_바뀐다() throws IOException {
        Long themeId = newMysteryTheme();
        Long caseId = mysteryAdmin.replace(themeId, chatExample()).getMystery().getCaseId();
        var still = imageService.upload(caseId, meta("still", com.single.snsanimal.mystery.ImageReveal.CLUE, "video",
                java.util.List.of(new com.single.snsanimal.mystery.dto.MysteryImageOverlay("TEXT", 0.9, 0.1, null, null, "05:11", null))), png());
        imageService.upload(caseId, meta("map", com.single.snsanimal.mystery.ImageReveal.ALWAYS, null, null), png());
        assertThat(imageService.images(caseId)).extracting("key").containsExactly("map", "still");
        assertThat(imageService.images(caseId).get(1).getSize()).isPositive();

        Long sandbox = previewService.mysterySandbox(member("admimg"));
        MysterySessionResponse s = mysteryService.start(sandbox, caseId, false);
        assertThat(s.getImages()).extracting("key").containsExactly("map");
        assertThatThrownBy(() -> mysteryService.image(sandbox, s.getSessionId(), still.getId()))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);

        var asked = mysteryService.ask(sandbox, s.getSessionId(), idOf(s.getNpcs(), "name", "배달원"),
                idOf(s.getQuestions(), "text", "그날 뭘 봤어요?")).getSession();
        assertThat(asked.getImages()).extracting("key").containsExactly("map", "still");
        assertThat(asked.getImages().get(1).getOverlays()).extracting("text").containsExactly("05:11");
        assertThat(mysteryService.image(sandbox, s.getSessionId(), still.getId()).getContentType()).isEqualTo("image/png");

        var replaced = imageService.upload(caseId, meta("still", com.single.snsanimal.mystery.ImageReveal.CLUE, "video", null), png());
        assertThat(replaced.getId()).isNotEqualTo(still.getId());
        assertThat(imageService.delete(caseId, "map")).isEqualTo(1);

        assertThatThrownBy(() -> imageService.upload(caseId, meta("x", com.single.snsanimal.mystery.ImageReveal.CLUE, "nope", null), png()))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_MYSTERY);
        assertThatThrownBy(() -> imageService.upload(caseId, meta("x", com.single.snsanimal.mystery.ImageReveal.ALWAYS, null,
                java.util.List.of(new com.single.snsanimal.mystery.dto.MysteryImageOverlay("HOTSPOT", 0.1, 0.1, 0.2, 0.2, null, null))), png()))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_MYSTERY);
        assertThatThrownBy(() -> imageService.upload(caseId, meta("x", com.single.snsanimal.mystery.ImageReveal.ALWAYS, null, null),
                "not an image".getBytes()))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_IMAGE);

        // 뮤즈어 겹치기 (V31): 그림 id 와 시제 표시만
        var muse = imageService.upload(caseId, meta("slate", com.single.snsanimal.mystery.ImageReveal.ALWAYS, null,
                java.util.List.of(new com.single.snsanimal.mystery.dto.MysteryImageOverlay("MUSE", 0.5, 0.5, null, null, "pot water:past", 0.1))), png());
        assertThat(muse.getOverlays()).extracting("text").containsExactly("pot water:past");
        assertThatThrownBy(() -> imageService.upload(caseId, meta("x", com.single.snsanimal.mystery.ImageReveal.ALWAYS, null,
                java.util.List.of(new com.single.snsanimal.mystery.dto.MysteryImageOverlay("MUSE", 0.5, 0.5, null, null, "<b>고양이</b>", null))), png()))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_MYSTERY);
    }

    @Test
    void 표지와_인물_그림은_처음부터_보이고_인물_그림은_말하는_사람_이름이_붙는다() throws IOException {
        Long themeId = newMysteryTheme();
        Long caseId = mysteryAdmin.replace(themeId, chatExample()).getMystery().getCaseId();
        Long sandbox = previewService.mysterySandbox(member("admcov"));
        assertThatThrownBy(() -> mysteryService.cover(sandbox, caseId))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.MYSTERY_TARGET_NOT_AVAILABLE);

        var cover = imageService.upload(caseId, meta("cover", com.single.snsanimal.mystery.ImageReveal.COVER, null, null), png());
        imageService.upload(caseId, meta("ava-rider", com.single.snsanimal.mystery.ImageReveal.AVATAR, "rider", null), png());
        imageService.upload(caseId, meta("ava-muse", com.single.snsanimal.mystery.ImageReveal.AVATAR, "muse", null), png());
        // 바늘 시계 · 글자 상자 (V32)
        imageService.upload(caseId, meta("desk", com.single.snsanimal.mystery.ImageReveal.SOLVED, null, java.util.List.of(
                new com.single.snsanimal.mystery.dto.MysteryImageOverlay("CLOCK", 0.5, 0.2, null, null, "3:00 15", 0.08),
                new com.single.snsanimal.mystery.dto.MysteryImageOverlay("TEXT", 0.3, 0.4, 0.4, 0.3, "새 제안\n확인 대기", 0.02))), png());

        MysterySessionResponse s = mysteryService.start(sandbox, caseId, false);
        assertThat(s.getImages()).extracting("key").containsExactly("ava-muse", "ava-rider", "cover");
        assertThat(s.getImages()).extracting("speaker").containsExactly("뮤즈", "배달원", null);
        assertThat(s.getImages()).extracting("clueId").containsOnlyNulls();
        assertThat(mysteryService.cover(sandbox, caseId).getId()).isEqualTo(cover.getId());
        assertThat(mysteryService.image(sandbox, s.getSessionId(), cover.getId()).getContentType()).isEqualTo("image/png");

        assertThatThrownBy(() -> imageService.upload(caseId, meta("x", com.single.snsanimal.mystery.ImageReveal.AVATAR, "nobody", null), png()))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_MYSTERY);
        assertThatThrownBy(() -> imageService.upload(caseId, meta("x", com.single.snsanimal.mystery.ImageReveal.COVER, "rider", null), png()))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_MYSTERY);
        assertThatThrownBy(() -> imageService.upload(caseId, meta("x", com.single.snsanimal.mystery.ImageReveal.SOLVED, null, java.util.List.of(
                new com.single.snsanimal.mystery.dto.MysteryImageOverlay("CLOCK", 0.5, 0.2, null, null, "14:00", 0.08))), png()))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_MYSTERY);
        assertThatThrownBy(() -> imageService.upload(caseId, meta("x", com.single.snsanimal.mystery.ImageReveal.SOLVED, null, java.util.List.of(
                new com.single.snsanimal.mystery.dto.MysteryImageOverlay("TEXT", 0.8, 0.4, 0.4, 0.3, "넘침", null))), png()))
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_MYSTERY);
    }
}
