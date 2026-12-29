package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminMysteryContentRequest;
import com.single.snsanimal.escape.EscapeTheme;
import com.single.snsanimal.escape.EscapeThemeRepository;
import com.single.snsanimal.escape.ThemeKind;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.mystery.MysteryCase;
import com.single.snsanimal.mystery.MysteryCaseRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.module.kotlin.KotlinModule;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 머더 미스터리 사건 내용 넣기의 형식 검사 (DB 없이). 내용은 docs/mystery-content-example.json (가짜 예시) 을
 * 읽어 한 군데씩 망가뜨려 본다
 */
@ExtendWith(MockitoExtension.class)
class AdminMysteryServiceTest {

    private static final JsonMapper JSON = JsonMapper.builder().addModule(new KotlinModule.Builder().build()).build();

    @Mock EscapeThemeRepository themeRepository;
    @Mock MysteryCaseRepository caseRepository;
    @InjectMocks AdminMysteryService service;

    private static ObjectNode example() throws IOException {
        return (ObjectNode) JSON.readTree(Files.readString(Path.of("docs/mystery-content-example.json")));
    }

    private static AdminMysteryContentRequest request(ObjectNode node) {
        return JSON.treeToValue(node, AdminMysteryContentRequest.class);
    }

    /** 예시를 한 군데 고쳐서 검사하면 ADMIN_020 + 메시지에 그 이유 */
    private void assertInvalid(Consumer<ObjectNode> breakIt, String reason) throws IOException {
        ObjectNode node = example();
        breakIt.accept(node);
        assertThatThrownBy(() -> service.validate(request(node)))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException be = (BusinessException) e;
                    org.assertj.core.api.Assertions.assertThat(be.getErrorCode()).isEqualTo(ErrorCode.INVALID_MYSTERY);
                    org.assertj.core.api.Assertions.assertThat(be.getMessage()).contains(reason);
                });
    }

    private static ObjectNode at(ObjectNode root, String array, int index) {
        return (ObjectNode) root.get(array).get(index);
    }

    @Test
    void 예시_사건은_검사를_통과한다() throws IOException {
        AdminMysteryContentRequest r = request(example());
        assertThatCode(() -> service.validate(r)).doesNotThrowAnyException();
    }

    @Test
    void 같은_종류의_key_가_겹치면_안_된다() throws IOException {
        assertInvalid(n -> at(n, "npcs", 1).put("key", "gardener"), "인물 key 'gardener' 가 겹칩니다");
        assertInvalid(n -> at(n, "clues", 1).put("key", "case"), "단서 key 'case' 가 겹칩니다");
        // 고를 것은 단계를 넘어서도 겹치면 안 된다 (엔딩이 가리킨다)
        assertInvalid(n -> ((ObjectNode) n.get("stages").get(1).get("options").get(0)).put("key", "door-front"),
                "고를 것 key 'door-front' 가 겹칩니다");
    }

    @Test
    void 현장에서_찾는_단서만_장소가_있다() throws IOException {
        assertInvalid(n -> at(n, "clues", 1).remove("location"), "FOUND");
        assertInvalid(n -> at(n, "clues", 0).put("location", "거실"), "FOUND");
    }

    @Test
    void 하나만_고르는_단계는_정답이_정확히_하나() throws IOException {
        assertInvalid(n -> ((ObjectNode) n.get("stages").get(0).get("options").get(0)).put("correct", true), "정확히 하나");
        assertInvalid(n -> ((ObjectNode) n.get("stages").get(0).get("options").get(1)).put("correct", false), "정확히 하나");
    }

    @Test
    void 여럿_고르는_단계는_정답이_여럿이어도_된다() throws IOException {
        ObjectNode node = example();
        ObjectNode stage = at(node, "stages", 0);
        stage.put("multiple", true);
        ((ObjectNode) stage.get("options").get(0)).put("correct", true);
        assertThatCode(() -> service.validate(request(node))).doesNotThrowAnyException();
    }

    @Test
    void 증거로_인정하는_단서는_있어야_하고_함께_낼_수보다_적으면_안_된다() throws IOException {
        assertInvalid(n -> ((ArrayNode) at(n, "stages", 0).get("evidence")).add("nothing"), "증거 단서 'nothing' 가 없습니다");
        assertInvalid(n -> at(n, "stages", 1).put("evidenceCount", 3), "함께 낼 증거 수(3)보다 적습니다");
    }

    @Test
    void 대화는_질문과_증거_중_하나에만_하고_가리키는_것이_있어야_한다() throws IOException {
        assertInvalid(n -> at(n, "dialogues", 1).put("clue", "case"), "question 과 clue 중 하나만");
        assertInvalid(n -> at(n, "dialogues", 1).remove("question"), "question 과 clue 중 하나만");
        assertInvalid(n -> at(n, "dialogues", 1).put("npc", "nobody"), "인물 'nobody' 가 없습니다");
        assertInvalid(n -> at(n, "dialogues", 1).put("question", "nothing"), "질문 'nothing' 가 없습니다");
    }

    @Test
    void 수첩에_적어_생기는_단서는_질문에_하는_말에만_STATEMENT_단서로() throws IOException {
        assertInvalid(n -> at(n, "dialogues", 0).put("noteClue", "mud"), "STATEMENT 단서여야");
        assertInvalid(n -> at(n, "dialogues", 3).put("noteClue", "alibi"), "질문에 하는 말에만");
    }

    @Test
    void 열리는_단계는_단계_수를_넘지_않는다() throws IOException {
        assertInvalid(n -> at(n, "questions", 2).put("opensAtStage", 3), "1 ~ 2");
        assertInvalid(n -> at(n, "clues", 2).put("opensAtStage", 3), "1 ~ 2");
    }

    @Test
    void 열쇠_낱말은_하나에_20자까지() throws IOException {
        assertInvalid(n -> ((ArrayNode) at(n, "questions", 0).get("keywords")).add("가".repeat(21)), "20자");
    }

    @Test
    void 엔딩이_가리키는_사람은_마지막_단계의_고를_것() throws IOException {
        assertInvalid(n -> at(n, "endings", 2).put("option", "door-shed"), "마지막 단계의 고를 것");
    }

    @Test
    void 방탈출_테마에는_사건을_넣을_수_없다() throws IOException {
        EscapeTheme escape = mock(EscapeTheme.class);
        given(escape.getKind()).willReturn(ThemeKind.ESCAPE);
        given(themeRepository.findById(1L)).willReturn(Optional.of(escape));

        AdminMysteryContentRequest r = request(example());
        assertThatThrownBy(() -> service.replace(1L, r))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_THEME);
        verifyNoInteractions(caseRepository);
    }


    // ---------------------------------------------------------------- 1대1 대화 방식 (V28)

    private static ObjectNode chatExample() throws IOException {
        return (ObjectNode) JSON.readTree(Files.readString(Path.of("docs/mystery-chat-content-example.json")));
    }

    private void assertChatInvalid(Consumer<ObjectNode> breakIt, String reason) throws IOException {
        ObjectNode node = chatExample();
        breakIt.accept(node);
        assertThatThrownBy(() -> service.validate(request(node)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining(reason)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_MYSTERY);
    }

    private static ObjectNode slot(ObjectNode root, int index) {
        return (ObjectNode) root.get("stages").get(0).get("slots").get(index);
    }

    @Test
    void 대화_방식_예시는_검사를_통과한다() throws IOException {
        assertThatCode(() -> service.validate(request(chatExample()))).doesNotThrowAnyException();
    }

    @Test
    void 대화_방식이_아니면_질문에_열쇠_낱말이_필요하다() throws IOException {
        assertChatInvalid(n -> n.put("chatMode", false), "열쇠 낱말(keywords)이 필요합니다");
    }

    @Test
    void 말이_주는_단서와_맞대_보기의_결과는_GIVEN_단서() throws IOException {
        assertChatInvalid(n -> at(n, "dialogues", 0).put("gives", "photo"), "GIVEN 단서여야");
        assertChatInvalid(n -> at(n, "combinations", 0).put("result", "photo"), "GIVEN 단서여야");
        assertChatInvalid(n -> at(n, "combinations", 0).put("b", "video"), "서로 다른 두 단서");
        assertChatInvalid(n -> ((tools.jackson.databind.node.ArrayNode) at(n, "dialogues", 0).get("requires")).addArray(),
                "묶음은 비울 수 없습니다");
        assertChatInvalid(n -> at(n, "dialogues", 0).putArray("requires").addArray().add("nope"), "단서 'nope' 가 없습니다");
    }

    @Test
    void 칸_나눈_지목은_하루_횟수가_있고_칸마다_묻는_것이_있다() throws IOException {
        assertChatInvalid(n -> ((ObjectNode) n.get("stages").get(0)).remove("dailyAttempts"), "dailyAttempts");
        assertChatInvalid(n -> ((ObjectNode) n.get("stages").get(0)).put("openClue", "nope"), "단서 'nope' 가 없습니다");
        assertChatInvalid(n -> slot(n, 1).put("evidenceCount", 0), "고를 것이나 함께 낼 증거 중 하나는");
        assertChatInvalid(n -> slot(n, 1).put("evidenceCount", 2), "함께 낼 증거 수(2)보다 적습니다");
    }

    @Test
    void 히든_단서와_히든_엔딩은_히든_문제가_있을_때만() throws IOException {
        assertChatInvalid(n -> n.remove("hidden"), "HIDDEN 단서는 히든 문제");
        assertChatInvalid(n -> {
            n.remove("hidden");
            at(n, "clues", 7).put("kind", "GIVEN");
        }, "HIDDEN 엔딩은 히든 문제");
        assertChatInvalid(n -> ((tools.jackson.databind.node.ArrayNode) n.get("endings")).add(at(n, "endings", 1).deepCopy()),
                "HIDDEN 엔딩은 히든 문제(hidden)가 있을 때 하나만");
    }

    @Test
    void 사건의_뮤즈어_그림은_허용한_도형만_id_는_겹치지_않게() throws IOException {
        assertChatInvalid(n -> ((ObjectNode) n.get("icons").get(0)).put("svg", "<script>alert(1)</script>"), "허용하지 않은 내용");
        assertChatInvalid(n -> ((ObjectNode) n.get("icons").get(0)).put("svg", "<path d=\"M0 0\" onload=\"x()\"/>"), "허용하지 않은 내용");
        assertChatInvalid(n -> ((ObjectNode) n.get("icons").get(0)).put("svg", "<image href=\"http://x\"/>"), "허용하지 않은 내용");
        assertChatInvalid(n -> ((tools.jackson.databind.node.ArrayNode) n.get("icons")).add(n.get("icons").get(0).deepCopy()), "겹칩니다");
    }

    @Test
    void 뮤즈어_토큰은_그림_id_와_시제_표시만() {
        org.assertj.core.api.Assertions.assertThat(com.single.snsanimal.mystery.MuseTokens.isTokens("cat sleep:past")).isTrue();
        org.assertj.core.api.Assertions.assertThat(com.single.snsanimal.mystery.MuseTokens.isTokens("person water gift:past")).isTrue();
        org.assertj.core.api.Assertions.assertThat(com.single.snsanimal.mystery.MuseTokens.isTokens("cat:soon")).isFalse();
        org.assertj.core.api.Assertions.assertThat(com.single.snsanimal.mystery.MuseTokens.isTokens("Cat")).isFalse();
        org.assertj.core.api.Assertions.assertThat(com.single.snsanimal.mystery.MuseTokens.isTokens("<b>")).isFalse();
    }

    @Test
    void 사건_아이콘은_도형과_색만() {
        var safe = (java.util.function.Predicate<String>) com.single.snsanimal.mystery.MuseTokens::isSafeSvg;
        org.assertj.core.api.Assertions.assertThat(safe.test("<circle cx=\"32\" cy=\"32\" r=\"9\"/>")).isTrue(); // 색 없음 = 금빛 선
        org.assertj.core.api.Assertions.assertThat(safe.test(
                "<path fill=\"#ffc978\" d=\"M12 30L14 8Z\"/><path d=\"M4 38L18 40\" stroke=\"#153c51\" stroke-width=\"2\" stroke-linecap=\"round\" fill=\"none\"/>")).isTrue();
        org.assertj.core.api.Assertions.assertThat(safe.test("<circle r=\"9\" fill=\"url(#x)\"/>")).isFalse();
        org.assertj.core.api.Assertions.assertThat(safe.test("<circle r=\"9\" style=\"fill:red\"/>")).isFalse();
        org.assertj.core.api.Assertions.assertThat(safe.test("<circle r=\"9\" onload=\"x\"/>")).isFalse();
        org.assertj.core.api.Assertions.assertThat(safe.test("<image href=\"x\"/>")).isFalse();
    }
}
