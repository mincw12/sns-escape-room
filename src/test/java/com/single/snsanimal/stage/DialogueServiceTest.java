package com.single.snsanimal.stage;

import com.single.snsanimal.stage.dto.SuggestionResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.stage.dto.DialogueResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.single.snsanimal.stage.StageDialogueLine.Kind.MUSE;
import static com.single.snsanimal.stage.StageDialogueLine.Kind.REPLY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class DialogueServiceTest {

    @Mock StageProgressRepository stageProgressRepository;
    @Mock StageDialogueLineRepository stageDialogueLineRepository;
    @InjectMocks DialogueService dialogueService;

    Stage stage;
    StageProgress progress;

    @BeforeEach
    void setUp() {
        stage = BeanUtils.instantiateClass(Stage.class);
        ReflectionTestUtils.setField(stage, "id", 1L);
        Member member = Member.signup("user1", "user1@test.com", "hash", "도우미");
        progress = StageProgress.start(member, stage, LocalDateTime.of(2026, 11, 25, 10, 0));
    }

    /** 0단계: 인사 + 선택지 2개 → 1단계: 설명 + 선택지 1개 → 2단계: 끝 */
    private void givenScript() {
        given(stageDialogueLineRepository.findByStage(1L)).willReturn(List.of(
                StageDialogueLine.of(stage, 0, MUSE, 0, "반가워요, {nickname}님."),
                StageDialogueLine.of(stage, 0, MUSE, 1, "저는 뮤즈예요."),
                StageDialogueLine.reply(stage, 0, 0, "여기는 어디죠?", List.of("어디", "여기")),
                StageDialogueLine.of(stage, 0, REPLY, 1, "당신은 누구예요?"),
                StageDialogueLine.of(stage, 1, MUSE, 0, "신서울이에요."),
                StageDialogueLine.of(stage, 1, REPLY, 0, "알겠어요."),
                StageDialogueLine.of(stage, 2, MUSE, 0, "정답칸에 '시작'이라고 적어 주세요.")));
    }

    @Test
    void 지금_단계까지의_대사와_지금_고를_문장만_준다() {
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress));
        givenScript();

        DialogueResponse view = dialogueService.current(1L);

        assertThat(view.getTotalSteps()).isEqualTo(3);
        assertThat(view.getStep()).isZero();
        assertThat(view.getMuseLines()).containsExactly(List.of("반가워요, 도우미님.", "저는 뮤즈예요.")); // {nickname} 치환
        assertThat(view.getReplies()).extracting(SuggestionResponse::getText).containsExactly("여기는 어디죠?", "당신은 누구예요?");
        assertThat(view.getReplies().get(0).getKeywords()).containsExactly("어디", "여기");
        assertThat(view.getFinished()).isFalse();
        assertThat(view.toString()).doesNotContain("시작"); // 뒷부분 대본(정답)은 미리 보내지 않는다
    }

    @Test
    void 문장을_고르면_다음_단계로_가고_마지막_단계에서_끝난다() {
        given(stageProgressRepository.findInProgressForUpdate(1L)).willReturn(Optional.of(progress));
        givenScript();

        dialogueService.reply(1L, 1);
        DialogueResponse end = dialogueService.reply(1L, 0);

        assertThat(progress.getDialogueStep()).isEqualTo(2);
        assertThat(end.getFinished()).isTrue();
        assertThat(end.getReplies()).isEmpty();
        assertThat(end.getMuseLines()).hasSize(3);
        assertThatThrownBy(() -> dialogueService.reply(1L, 0))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.DIALOGUE_FINISHED);
    }

    @Test
    void 없는_선택지_번호는_거절한다() {
        given(stageProgressRepository.findInProgressForUpdate(1L)).willReturn(Optional.of(progress));
        givenScript();

        assertThatThrownBy(() -> dialogueService.reply(1L, 5))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        assertThat(progress.getDialogueStep()).isZero();
    }

    @Test
    void 대본이_없는_방은_끝난_대화로_본다() {
        given(stageProgressRepository.findInProgressWithStage(1L)).willReturn(Optional.of(progress));
        given(stageDialogueLineRepository.findByStage(1L)).willReturn(List.of());

        DialogueResponse view = dialogueService.current(1L);

        assertThat(view.getTotalSteps()).isZero();
        assertThat(view.getFinished()).isTrue();
    }
}
