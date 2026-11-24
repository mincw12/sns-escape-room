package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.StageAnswerResponse;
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
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AdminStageServiceTest {

    @Mock StageRepository stageRepository;
    @Mock StageAnswerRepository stageAnswerRepository;
    @InjectMocks AdminStageService adminStageService;

    private static Stage stage() {
        Stage stage = BeanUtils.instantiateClass(Stage.class);
        ReflectionTestUtils.setField(stage, "id", 1L);
        return stage;
    }

    @Test
    void 정규화한_값으로_저장한다() {
        given(stageRepository.findById(1L)).willReturn(Optional.of(stage()));
        given(stageAnswerRepository.save(any())).willAnswer(invocation -> {
            StageAnswer saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 5L);
            return saved;
        });

        StageAnswerResponse response = adminStageService.addAnswer(1L, " Moon Light ");

        ArgumentCaptor<StageAnswer> saved = ArgumentCaptor.forClass(StageAnswer.class);
        verify(stageAnswerRepository).save(saved.capture());
        assertThat(saved.getValue().getAnswer()).isEqualTo("moonlight");
        assertThat(response.getAnswer()).isEqualTo("moonlight");
        assertThat(response.getId()).isEqualTo(5L);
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
