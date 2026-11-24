package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.stage.dto.TurtleSoupAnswerResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TurtleSoupServiceTest {

    @Mock StageProgressRepository stageProgressRepository;
    @Mock ExpectedQuestionRepository expectedQuestionRepository;
    @Mock TurtleSoupQuestionRepository turtleSoupQuestionRepository;

    TurtleSoupService service;
    Stage stage;

    @BeforeEach
    void setUp() {
        // 판정관은 실제 구현(예상 질문표)을 쓴다
        service = new TurtleSoupService(stageProgressRepository, expectedQuestionRepository,
                turtleSoupQuestionRepository, new ExpectedQuestionJudge());
        stage = BeanUtils.instantiateClass(Stage.class);
        ReflectionTestUtils.setField(stage, "id", 2L);
        ReflectionTestUtils.setField(stage, "stageType", StageType.TURTLE_SOUP);
        ReflectionTestUtils.setField(stage, "truth", "진상");
        Member member = Member.signup("user1", "user1@test.com", "hash", "user1");
        given(stageProgressRepository.findInProgressWithStage(1L))
                .willReturn(Optional.of(StageProgress.start(member, stage, LocalDateTime.of(2026, 11, 25, 10, 0))));
    }

    @Test
    void 예상_질문표의_질문은_공백과_문장부호를_무시하고_판정해_기록한다() {
        given(expectedQuestionRepository.findByStage(2L)).willReturn(List.of(
                ExpectedQuestion.of(stage, 1, "등대에 다른 사람이 있었나요?", Verdict.NO),
                ExpectedQuestion.of(stage, 2, "날씨와 관련이 있나요?", Verdict.YES)));
        given(turtleSoupQuestionRepository.save(any())).willAnswer(inv -> {
            TurtleSoupQuestion saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "createdAt", LocalDateTime.of(2026, 11, 25, 10, 5)); // JPA Auditing 대신
            return saved;
        });

        TurtleSoupAnswerResponse answer = service.ask(1L, "  날씨와 관련이 있나요 ");

        assertThat(answer.getVerdict()).isEqualTo(Verdict.YES);
        assertThat(answer.getVerdictText()).isEqualTo("예");
        assertThat(answer.toString()).doesNotContain("진상");
    }

    @Test
    void 판정하지_못한_질문은_기록하지_않는다() {
        given(expectedQuestionRepository.findByStage(2L)).willReturn(List.of(
                ExpectedQuestion.of(stage, 1, "등대에 다른 사람이 있었나요?", Verdict.NO)));

        assertThatThrownBy(() -> service.ask(1L, "범인은 누구인가요?"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.JUDGE_UNAVAILABLE);
        verify(turtleSoupQuestionRepository, never()).save(any());
    }

    @Test
    void 바다거북_스프_방이_아니면_질문할_수_없다() {
        ReflectionTestUtils.setField(stage, "stageType", StageType.PUZZLE);

        assertThatThrownBy(() -> service.ask(1L, "등대에 다른 사람이 있었나요?"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_TURTLE_SOUP);
    }
}
