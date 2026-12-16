package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.DialogueReplyRequest;
import com.single.snsanimal.admin.dto.DialogueStepRequest;
import com.single.snsanimal.admin.dto.ExpectedQuestionRequest;
import com.single.snsanimal.admin.dto.StageAnswerResponse;
import com.single.snsanimal.admin.dto.StageContentResultResponse;
import com.single.snsanimal.stage.ExpectedQuestion;
import com.single.snsanimal.stage.ExpectedQuestionRepository;
import com.single.snsanimal.stage.Verdict;
import com.single.snsanimal.stage.StageDialogueLine;
import com.single.snsanimal.stage.StageDialogueLineRepository;
import com.single.snsanimal.stage.StageHintRepository;
import com.single.snsanimal.stage.StageImage;
import com.single.snsanimal.stage.StageImageRepository;
import com.single.snsanimal.stage.StageType;
import java.util.List;
import static org.assertj.core.api.Assertions.tuple;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.Stage;
import com.single.snsanimal.stage.StageAnswer;
import com.single.snsanimal.stage.StageAnswerRepository;
import com.single.snsanimal.stage.StageRepository;
import com.single.snsanimal.stage.ClockHand;
import com.single.snsanimal.stage.StageReward;
import com.single.snsanimal.stage.StageRewardRepository;
import com.single.snsanimal.stage.StageWord;
import com.single.snsanimal.stage.StageWordRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AdminStageServiceTest {

    @Mock StageRepository stageRepository;
    @Mock StageAnswerRepository stageAnswerRepository;
    @Mock StageHintRepository stageHintRepository;
    @Mock ExpectedQuestionRepository expectedQuestionRepository;
    @Mock StageDialogueLineRepository stageDialogueLineRepository;
    @Mock StageImageRepository stageImageRepository;
    @Mock StageRewardRepository stageRewardRepository;
    @Mock StageWordRepository stageWordRepository;
    @InjectMocks AdminStageService adminStageService;

    /** 고를 문장마다 열쇠 낱말 하나("키")를 붙인다 */
    private static DialogueStepRequest step(List<String> muse, List<String> replies) {
        return new DialogueStepRequest(muse, replies == null ? null
                : replies.stream().map(r -> new DialogueReplyRequest(r, List.of("키"))).toList());
    }

    @Test
    void 대본은_마지막_단계만_선택지가_없어야_한다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));

        // 중간 단계에 선택지가 없음 → 뒤 단계에 갈 수 없다
        assertThatThrownBy(() -> adminStageService.updateDialogue(1L, List.of(
                step(List.of("안녕"), List.of()), step(List.of("끝"), List.of()))))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_DIALOGUE);
        // 마지막 단계에 선택지가 있음 → 끝나지 않는다
        assertThatThrownBy(() -> adminStageService.updateDialogue(1L, List.of(
                step(List.of("안녕"), List.of("응")))))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_DIALOGUE);
        // 빈 대본 → 튜토리얼을 대화 없이 깰 수 있게 되므로 거절
        assertThatThrownBy(() -> adminStageService.updateDialogue(1L, List.of()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_DIALOGUE);
        verify(stageDialogueLineRepository, never()).deleteByStage(any());
    }

    @Test
    void 대본을_단계와_순서대로_저장한다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));

        StageContentResultResponse result = adminStageService.updateDialogue(1L, List.of(
                step(List.of("안녕", "저는 뮤즈"), List.of("반가워요")), step(List.of("정답은 시작"), null)));

        assertThat(result.getCount()).isEqualTo(2);
        verify(stageDialogueLineRepository).deleteByStage(1L);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<StageDialogueLine>> saved = ArgumentCaptor.forClass(List.class);
        verify(stageDialogueLineRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).extracting(StageDialogueLine::getStepNo, StageDialogueLine::getKind, StageDialogueLine::getText)
                .containsExactly(
                        tuple(0, StageDialogueLine.Kind.MUSE, "안녕"),
                        tuple(0, StageDialogueLine.Kind.MUSE, "저는 뮤즈"),
                        tuple(0, StageDialogueLine.Kind.REPLY, "반가워요"),
                        tuple(1, StageDialogueLine.Kind.MUSE, "정답은 시작"));
    }

    @Test
    void 바다거북_스프가_아닌_방에는_진상을_넣을_수_없다() {
        Stage puzzle = stage();
        ReflectionTestUtils.setField(puzzle, "stageType", StageType.PUZZLE);
        given(stageRepository.findById(1L)).willReturn(Optional.of(puzzle));

        assertThatThrownBy(() -> adminStageService.updateTurtleSoup(1L, "진상", List.of(), false))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_TURTLE_SOUP);
    }

    // ---------- 질문 연쇄 해금 (PLAN.md 5-6) ----------

    private static Stage turtleSoup() {
        Stage stage = stage();
        ReflectionTestUtils.setField(stage, "stageType", StageType.TURTLE_SOUP);
        return stage;
    }

    private static ExpectedQuestionRequest q(String question, Verdict verdict, Integer parentNo) {
        return new ExpectedQuestionRequest(question, verdict, parentNo, List.of("여행객"));
    }

    @Test
    void 부모_질문은_앞_번호이고_답이_예여야_한다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(turtleSoup()));

        // 부모가 '아니요' → 영영 열리지 않는다
        assertThatThrownBy(() -> adminStageService.updateTurtleSoup(1L, "진상", List.of(
                q("여행객이 있었나요?", Verdict.NO, null), q("여행객이 늦었나요?", Verdict.NO, 1)), true))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_QUESTION_TREE);
        // 부모가 자기 뒤 번호
        assertThatThrownBy(() -> adminStageService.updateTurtleSoup(1L, "진상", List.of(
                q("문자였나요?", Verdict.YES, 2), q("연락을 받았나요?", Verdict.YES, null)), true))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_QUESTION_TREE);
        verify(expectedQuestionRepository, never()).deleteByStage(any());
    }

    @Test
    void 부모_번호와_자동완성_여부를_저장한다() {
        Stage stage = turtleSoup();
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage));

        adminStageService.updateTurtleSoup(1L, "진상", List.of(
                q("연락을 받았나요?", Verdict.YES, null), q("문자였나요?", Verdict.YES, 1)), true);

        assertThat(stage.isQuestionAutocomplete()).isTrue();
        ArgumentCaptor<ExpectedQuestion> saved = ArgumentCaptor.forClass(ExpectedQuestion.class);
        verify(expectedQuestionRepository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(ExpectedQuestion::getSeq, ExpectedQuestion::getParentSeq)
                .containsExactly(tuple(1, null), tuple(2, 1));
    }

    private static Stage stage() {
        Stage stage = BeanUtils.instantiateClass(Stage.class);
        ReflectionTestUtils.setField(stage, "id", 1L);
        return stage;
    }

    // ---------- 열쇠 낱말 ----------

    private static ExpectedQuestionRequest q(String question, List<String> keywords) {
        return new ExpectedQuestionRequest(question, Verdict.YES, null, keywords);
    }

    @Test
    void 질문의_열쇠_낱말을_정리해서_저장한다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(turtleSoup()));

        adminStageService.updateTurtleSoup(1L, "진상", List.of(q("표지판이 길을 알려 줬나요?", List.of(" 숫자 ", "주소", "숫자", " "))), true);

        ArgumentCaptor<ExpectedQuestion> saved = ArgumentCaptor.forClass(ExpectedQuestion.class);
        verify(expectedQuestionRepository).save(saved.capture());
        assertThat(saved.getValue().keywordList()).containsExactly("숫자", "주소");
    }

    @Test
    void 자동완성_방의_질문에는_열쇠_낱말이_꼭_있어야_한다_보통_방은_없어도_된다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(turtleSoup()));

        assertThatThrownBy(() -> adminStageService.updateTurtleSoup(1L, "진상", List.of(q("숫자였나요?", null)), true))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_KEYWORDS);
        verify(expectedQuestionRepository, never()).deleteByStage(any());

        adminStageService.updateTurtleSoup(1L, "진상", List.of(q("숫자였나요?", null)), false);
        verify(expectedQuestionRepository).save(any());
    }

    @Test
    void 열쇠_낱말은_다섯_개_20자까지() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(turtleSoup()));

        for (List<String> bad : List.of(List.of("가", "나", "다", "라", "마", "바"), List.of("가".repeat(21)))) {
            assertThatThrownBy(() -> adminStageService.updateTurtleSoup(1L, "진상", List.of(q("숫자였나요?", bad)), false))
                    .extracting("errorCode").isEqualTo(ErrorCode.INVALID_KEYWORDS);
        }
    }

    @Test
    void 대화의_고를_문장에는_열쇠_낱말이_꼭_있어야_한다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));

        assertThatThrownBy(() -> adminStageService.updateDialogue(1L, List.of(
                new DialogueStepRequest(List.of("안녕"), List.of(new DialogueReplyRequest("응", List.of()))),
                step(List.of("끝"), List.of()))))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_KEYWORDS);
        verify(stageDialogueLineRepository, never()).saveAll(any());

        adminStageService.updateDialogue(1L, List.of(
                new DialogueStepRequest(List.of("안녕"), List.of(new DialogueReplyRequest(" 응, 반가워 ", List.of("반가", "응")))),
                step(List.of("끝"), List.of())));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<StageDialogueLine>> saved = ArgumentCaptor.forClass(List.class);
        verify(stageDialogueLineRepository).saveAll(saved.capture());
        StageDialogueLine reply = saved.getValue().stream()
                .filter(l -> l.getKind() == StageDialogueLine.Kind.REPLY).findFirst().orElseThrow();
        assertThat(reply.getText()).isEqualTo("응, 반가워");
        assertThat(reply.keywordList()).containsExactly("반가", "응");
    }

    // ---------- 빈칸 정답 ----------

    @Test
    void 빈칸_정답은_문장과_정규화한_허용_표현을_통째로_바꾼다() {
        Stage stage = stage();
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage));

        StageContentResultResponse result = adminStageService.updateAnswerBlanks(1L, " {1}은 {2} 중이었다 ",
                List.of(List.of("여행객", " 관광객 ", "여행 객"), List.of("캠핑", "캠핑 대회")));

        assertThat(result.getCount()).isEqualTo(2);
        assertThat(stage.getAnswerTemplate()).isEqualTo("{1}은 {2} 중이었다");
        verify(stageAnswerRepository).deleteBlankAnswers(1L);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<StageAnswer>> saved = ArgumentCaptor.forClass(List.class);
        verify(stageAnswerRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).extracting(StageAnswer::getBlankNo, StageAnswer::getAnswer)
                .containsExactly(tuple(1, "여행객"), tuple(1, "관광객"), tuple(2, "캠핑"), tuple(2, "캠핑대회"));
    }

    @Test
    void 빈칸_번호가_빠지거나_겹치거나_표현이_없으면_거절한다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));
        List<List<String>> two = List.of(List.of("여행객"), List.of("캠핑"));

        for (String template : List.of("{1}은 캠핑 중이었다", "{1}은 {3} 중이었다", "{1}은 {1} 중이었다", "빈칸 없음")) {
            assertThatThrownBy(() -> adminStageService.updateAnswerBlanks(1L, template, two))
                    .extracting("errorCode").isEqualTo(ErrorCode.INVALID_ANSWER_BLANKS);
        }
        assertThatThrownBy(() -> adminStageService.updateAnswerBlanks(1L, "{1}은 {2} 중이었다",
                List.of(List.of("여행객"), List.of(" "))))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_ANSWER_BLANKS);
        verify(stageAnswerRepository, never()).saveAll(any());
    }

    @Test
    void 문장을_비우면_빈칸_정답을_지운다() {
        Stage stage = stage();
        ReflectionTestUtils.setField(stage, "answerTemplate", "{1}");
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage));

        adminStageService.updateAnswerBlanks(1L, " ", null);

        assertThat(stage.getAnswerTemplate()).isNull();
        verify(stageAnswerRepository).deleteBlankAnswers(1L);
        verify(stageAnswerRepository, never()).saveAll(any());
    }

    // ---------- 7단계: 단어 ----------

    @Test
    void 단어를_순서대로_통째로_바꾼다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));

        StageContentResultResponse result = adminStageService.updateWords(1L, List.of(
                new AdminStageService.WordInput(" ALPHA ", 4.0),
                new AdminStageService.WordInput("BRAVO", 22.0)));

        assertThat(result.getCount()).isEqualTo(2);
        verify(stageWordRepository).deleteByStage(1L);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<StageWord>> saved = ArgumentCaptor.forClass(List.class);
        verify(stageWordRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).extracting(StageWord::getSeq, StageWord::getWord, StageWord::getAngle)
                .containsExactly(tuple(1, "ALPHA", 4.0), tuple(2, "BRAVO", 22.0));
    }

    @Test
    void 단어_각도는_0이상_360미만() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));

        for (AdminStageService.WordInput bad : List.of(
                new AdminStageService.WordInput("A", 360.0),
                new AdminStageService.WordInput("A", -1.0),
                new AdminStageService.WordInput(" ", 10.0),
                new AdminStageService.WordInput("A", null))) {
            assertThatThrownBy(() -> adminStageService.updateWords(1L, List.of(bad)))
                    .extracting("errorCode").isEqualTo(ErrorCode.INVALID_WORDS);
        }
        verify(stageWordRepository, never()).deleteByStage(any());
    }

    // ---------- 보상 ----------

    @Test
    void 보상이_없으면_새로_만든다_카드는_바늘_그림은_바늘_없음() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));
        given(stageRewardRepository.findById(1L)).willReturn(Optional.empty());

        adminStageService.updateReward(1L, StageReward.Kind.CARD, " 1단계 힌트 ", ClockHand.HOUR);
        adminStageService.updateReward(1L, StageReward.Kind.PICTURE, "2단계 그림", null);

        ArgumentCaptor<StageReward> saved = ArgumentCaptor.forClass(StageReward.class);
        verify(stageRewardRepository, times(2)).save(saved.capture());
        StageReward card = saved.getAllValues().get(0);
        assertThat(card.getName()).isEqualTo("1단계 힌트");
        assertThat(card.getHand()).isEqualTo(ClockHand.HOUR);
        StageReward picture = saved.getAllValues().get(1);
        assertThat(picture.getKind()).isEqualTo(StageReward.Kind.PICTURE);
        assertThat(picture.getHand()).isNull();
    }

    @Test
    void 보상이_있으면_바꾼다() {
        Stage stage = stage();
        StageReward reward = StageReward.card(stage, "1단계 힌트", ClockHand.HOUR);
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage));
        given(stageRewardRepository.findById(1L)).willReturn(Optional.of(reward));

        adminStageService.updateReward(1L, StageReward.Kind.PICTURE, "그림", null);

        assertThat(reward.getKind()).isEqualTo(StageReward.Kind.PICTURE);
        assertThat(reward.getHand()).isNull();
        verify(stageRewardRepository, never()).save(any());
    }

    @Test
    void 카드에는_바늘이_꼭_있고_그림에는_바늘이_없다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));

        assertThatThrownBy(() -> adminStageService.updateReward(1L, StageReward.Kind.CARD, "1단계 힌트", null))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_REWARD);
        assertThatThrownBy(() -> adminStageService.updateReward(1L, StageReward.Kind.PICTURE, "그림", ClockHand.HOUR))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_REWARD);
        assertThatThrownBy(() -> adminStageService.updateReward(1L, StageReward.Kind.PICTURE, "  ", null))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_REWARD);
        verify(stageRewardRepository, never()).save(any());
    }

    @Test
    void 정규화한_값으로_저장하고_응답에는_개수만_담는다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));
        given(stageAnswerRepository.countAnswers(1L, false)).willReturn(2L);
        given(stageAnswerRepository.countAnswers(1L, true)).willReturn(0L);

        StageAnswerResponse response = adminStageService.addAnswer(1L, " Moon Light ", false);

        ArgumentCaptor<StageAnswer> saved = ArgumentCaptor.forClass(StageAnswer.class);
        verify(stageAnswerRepository).save(saved.capture());
        assertThat(saved.getValue().getAnswer()).isEqualTo("moonlight");
        assertThat(response.getStageId()).isEqualTo(1L);
        assertThat(response.getAnswerCount()).isEqualTo(2L);
    }

    @Test
    void 필터_전용_단어는_따로_표시해서_저장하고_개수도_따로_센다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));
        given(stageAnswerRepository.countAnswers(1L, false)).willReturn(1L);
        given(stageAnswerRepository.countAnswers(1L, true)).willReturn(3L);

        StageAnswerResponse response = adminStageService.addAnswer(1L, "등 불", true);

        ArgumentCaptor<StageAnswer> saved = ArgumentCaptor.forClass(StageAnswer.class);
        verify(stageAnswerRepository).save(saved.capture());
        assertThat(saved.getValue().getAnswer()).isEqualTo("등불");
        assertThat(saved.getValue().isFilterOnly()).isTrue();
        assertThat(response.getAnswerCount()).isEqualTo(1L);
        assertThat(response.getFilterWordCount()).isEqualTo(3L);
    }

    @Test
    void 정답_끝의_문장부호는_지우고_저장한다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));

        adminStageService.addAnswer(1L, "섬지기는 등불을 켰다.", false);

        ArgumentCaptor<StageAnswer> saved = ArgumentCaptor.forClass(StageAnswer.class);
        verify(stageAnswerRepository).save(saved.capture());
        assertThat(saved.getValue().getAnswer()).isEqualTo("섬지기는등불을켰다");
    }

    @Test
    void 없는_방이면_거절한다() {
        given(stageRepository.findById(9L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> adminStageService.addAnswer(9L, "달빛", false))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.STAGE_NOT_FOUND);
    }

    @Test
    void 이미_있는_정답이면_거절한다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));
        given(stageAnswerRepository.existsAnswer(1L, false, "달빛")).willReturn(true);

        assertThatThrownBy(() -> adminStageService.addAnswer(1L, "달 빛", false))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_STAGE_ANSWER);
        verify(stageAnswerRepository, never()).save(any());
    }

    // ---------- 방 이미지 ----------

    private static byte[] sample(String format) {
        var out = new java.io.ByteArrayOutputStream();
        try {
            javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(4, 3,
                    java.awt.image.BufferedImage.TYPE_INT_RGB), format, out);
            return out.toByteArray();
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    private static final byte[] PNG = sample("png");
    private static final byte[] JPEG = sample("jpeg");
    private static final byte[] WEBP = java.util.Base64.getDecoder()
            .decode("UklGRhoAAABXRUJQVlA4TA0AAAAvAAAAEAcQERGIiP4HAA==");

    private static AdminStageService.ImageUpload upload(byte[] data, String alt) {
        return new AdminStageService.ImageUpload(data, alt);
    }

    private void assertImageRejected(List<AdminStageService.ImageUpload> uploads) {
        assertThatThrownBy(() -> adminStageService.replaceImages(1L, uploads))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_IMAGE);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 이미지는_파일_앞부분으로_형식을_정하고_보낸_순서대로_통째로_바꾼다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));

        StageContentResultResponse result = adminStageService.replaceImages(1L,
                List.of(upload(PNG, " 가게 안 "), upload(JPEG, "카운터"), upload(WEBP, "가게 밖")));

        assertThat(result.getCount()).isEqualTo(3);
        var order = org.mockito.Mockito.inOrder(stageImageRepository);
        order.verify(stageImageRepository).deleteByStage(1L);
        ArgumentCaptor<List<StageImage>> saved = ArgumentCaptor.forClass(List.class);
        order.verify(stageImageRepository).saveAll(saved.capture());
        assertThat(saved.getValue())
                .extracting(StageImage::getSeq, StageImage::getAltText, StageImage::getContentType)
                .containsExactly(tuple(1, "가게 안", "image/png"), tuple(2, "카운터", "image/jpeg"),
                        tuple(3, "가게 밖", "image/webp"));
    }

    @Test
    void 빈_목록이면_이미지를_모두_지운다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));

        assertThat(adminStageService.replaceImages(1L, List.of()).getCount()).isZero();
        verify(stageImageRepository).deleteByStage(1L);
    }

    @Test
    void 확장자를_바꾼_SVG_GIF_같은_파일은_거절한다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));

        assertImageRejected(List.of(upload("<svg onload=alert(1)>".getBytes(), "그림")));
        assertImageRejected(List.of(upload("GIF89a....".getBytes(), "그림")));
        assertImageRejected(List.of(upload(java.util.Arrays.copyOf(PNG, 12), "손상")));
        assertImageRejected(List.of(upload(new byte[0], "그림")));
        verify(stageImageRepository, never()).deleteByStage(any());
    }

    @Test
    void 장수_크기_설명_글을_지켜야_한다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));
        byte[] tooBig = new byte[StageImage.MAX_BYTES + 1];
        System.arraycopy(PNG, 0, tooBig, 0, PNG.length);

        assertImageRejected(List.of(upload(PNG, "1"), upload(PNG, "2"), upload(PNG, "3"), upload(PNG, "4")));
        assertImageRejected(List.of(upload(tooBig, "큰 그림")));
        assertImageRejected(List.of(upload(PNG, " ")));
        assertImageRejected(List.of(upload(PNG, "가".repeat(StageImage.MAX_ALT_LENGTH + 1))));
        verify(stageImageRepository, never()).saveAll(any());
    }

    // ---------- 해독할 글 (3·5단계) ----------

    @Test
    void 퍼즐_방에_해독할_글과_해독문을_넣는다() {
        Stage puzzle = stage();
        ReflectionTestUtils.setField(puzzle, "stageType", StageType.PUZZLE);
        given(stageRepository.findById(1L)).willReturn(Optional.of(puzzle));

        StageContentResultResponse result = adminStageService.updateInscription(1L, " me water eye\nday sleep:past\n\nfire light ", " 해독문 ");

        assertThat(result.getCount()).isEqualTo(3);
        assertThat(puzzle.getInscription()).isEqualTo("me water eye\nday sleep:past\n\nfire light");
        assertThat(puzzle.getTruth()).isEqualTo("해독문");
    }

    @Test
    void 해독할_글은_퍼즐_방에만_형식이_틀리면_어디가_틀렸는지_알려준다() {
        Stage soup = turtleSoup();
        given(stageRepository.findById(1L)).willReturn(Optional.of(soup));
        assertThatThrownBy(() -> adminStageService.updateInscription(1L, "me eye", null))
                .isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(ErrorCode.NOT_PUZZLE_STAGE);

        Stage puzzle = stage();
        ReflectionTestUtils.setField(puzzle, "stageType", StageType.PUZZLE);
        given(stageRepository.findById(2L)).willReturn(Optional.of(puzzle));
        assertThatThrownBy(() -> adminStageService.updateInscription(2L, "me eye\nperson mouse eye", null))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    assertThat(((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.INVALID_INSCRIPTION);
                    assertThat(e.getMessage()).contains("2째 줄");
                });
        assertThat(puzzle.getInscription()).isNull();
    }

    // ---------- 준비 중 · 공개 (V16) ----------

    @Test
    void 콘텐츠를_바꾸면_그_방은_저절로_준비_중이_된다() {
        Stage puzzle = stage();
        ReflectionTestUtils.setField(puzzle, "stageType", StageType.PUZZLE);
        given(stageRepository.findById(1L)).willReturn(Optional.of(puzzle));

        adminStageService.updateInscription(1L, "me water eye", null);

        assertThat(puzzle.isPreparing()).isTrue();
        assertThat(puzzle.getPreparingSince()).isNotNull();
    }

    @Test
    void 공개하면_풀리고_다시_준비_중으로_돌릴_수_있다() {
        Stage puzzle = stage();
        ReflectionTestUtils.setField(puzzle, "stageType", StageType.PUZZLE);
        puzzle.markPreparing(java.time.LocalDateTime.of(2026, 12, 16, 1, 0));
        given(stageRepository.findById(1L)).willReturn(Optional.of(puzzle));

        assertThat(adminStageService.setPublished(1L, true).getPreparing()).isFalse();
        assertThat(puzzle.getPreparingSince()).isNull();
        assertThat(adminStageService.setPublished(1L, false).getPreparing()).isTrue();
    }
}
