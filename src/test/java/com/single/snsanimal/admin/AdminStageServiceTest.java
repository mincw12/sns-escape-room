package com.single.snsanimal.admin;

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
import com.single.snsanimal.stage.StageType;
import java.util.List;
import static org.assertj.core.api.Assertions.tuple;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.Stage;
import com.single.snsanimal.stage.StageAnswer;
import com.single.snsanimal.stage.StageAnswerRepository;
import com.single.snsanimal.stage.StageRepository;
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
    @InjectMocks AdminStageService adminStageService;

    private static DialogueStepRequest step(List<String> muse, List<String> replies) {
        return new DialogueStepRequest(muse, replies);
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
        return new ExpectedQuestionRequest(question, verdict, parentNo);
    }

    @Test
    void 부모_질문은_앞_번호이고_답이_예여야_한다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(turtleSoup()));

        // 부모가 '아니오' → 영영 열리지 않는다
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

    @Test
    void 정규화한_값으로_저장하고_응답에는_개수만_담는다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));
        given(stageAnswerRepository.countByStageId(1L)).willReturn(2L);

        StageAnswerResponse response = adminStageService.addAnswer(1L, " Moon Light ");

        ArgumentCaptor<StageAnswer> saved = ArgumentCaptor.forClass(StageAnswer.class);
        verify(stageAnswerRepository).save(saved.capture());
        assertThat(saved.getValue().getAnswer()).isEqualTo("moonlight");
        assertThat(response.getStageId()).isEqualTo(1L);
        assertThat(response.getAnswerCount()).isEqualTo(2L);
    }

    @Test
    void 없는_방이면_거절한다() {
        given(stageRepository.findById(9L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> adminStageService.addAnswer(9L, "달빛"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.STAGE_NOT_FOUND);
    }

    @Test
    void 이미_있는_정답이면_거절한다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));
        given(stageAnswerRepository.existsByStageIdAndAnswer(1L, "달빛")).willReturn(true);

        assertThatThrownBy(() -> adminStageService.addAnswer(1L, "달 빛"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_STAGE_ANSWER);
        verify(stageAnswerRepository, never()).save(any());
    }
}
