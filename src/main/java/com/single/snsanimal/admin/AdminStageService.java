package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.StageAnswerResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.AnswerNormalizer;
import com.single.snsanimal.stage.Stage;
import com.single.snsanimal.stage.StageAnswer;
import com.single.snsanimal.stage.StageAnswerRepository;
import com.single.snsanimal.stage.StageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자: 방 정답 등록 (PLAN.md 5-2).
 * 정답은 공개 저장소(시드)에 넣지 않고 배포 서버에서 이 API 로 넣는다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AdminStageService {

    private final StageRepository stageRepository;
    private final StageAnswerRepository stageAnswerRepository;

    /** 정규화해서 저장한다. 같은 방에 여러 표기(예: "달빛", "moonlight")를 따로 등록할 수 있다 */
    public StageAnswerResponse addAnswer(Long stageId, String rawAnswer) {
        Stage stage = stageRepository.findById(stageId)
                .orElseThrow(() -> new BusinessException(ErrorCode.STAGE_NOT_FOUND));

        String normalized = AnswerNormalizer.normalize(rawAnswer);
        // NFKC 는 글자를 늘릴 수 있다 (예: "㎒" → "mhz") → 컬럼 길이 100 을 다시 확인
        if (normalized.isEmpty() || normalized.length() > 100) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        if (stageAnswerRepository.existsByStageIdAndAnswer(stageId, normalized)) {
            throw new BusinessException(ErrorCode.DUPLICATE_STAGE_ANSWER);
        }

        stageAnswerRepository.save(StageAnswer.of(stage, normalized));
        return new StageAnswerResponse(stageId, stageAnswerRepository.countByStageId(stageId));
    }
}
