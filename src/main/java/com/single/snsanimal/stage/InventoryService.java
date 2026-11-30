package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.dto.ClockPositionResponse;
import com.single.snsanimal.stage.dto.InventoryImageResponse;
import com.single.snsanimal.stage.dto.InventoryItemResponse;
import com.single.snsanimal.stage.dto.InventoryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;

/**
 * 보관함 (1부 작업 명세 1-1). 회원별로 따로 저장하지 않고, 탈출한 방의 보상(stage_reward)을 보여 준다.
 * 깬 방에는 다시 들어갈 수 없으므로, 보상 그림은 방 이미지 API(진행 중인 방만) 대신 여기서 내려준다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryService {

    /** 보상 그림 = 그 방의 1번 이미지 */
    static final int PICTURE_IMAGE_SEQ = 1;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final StageRewardRepository stageRewardRepository;
    private final StageImageRepository stageImageRepository;
    private final StageProgressRepository stageProgressRepository;

    /** 내 보관함 (부, 단계 순) */
    public InventoryResponse inventory(Long memberId) {
        return new InventoryResponse(stageRewardRepository.findEarned(memberId).stream()
                .map(this::item)
                .toList());
    }

    /** 이 방의 보상 (정답을 맞혔을 때 알림용). 보상이 없는 방이면 null */
    public InventoryItemResponse rewardOf(Stage stage) {
        return stageRewardRepository.findById(stage.getId())
                .map(this::item)
                .orElse(null);
    }

    /** 보관함의 그림 파일. 탈출한 방의 그림 보상만 받을 수 있다 (아니면 있는지도 알려 주지 않는다) */
    public StageImageRepository.Content image(Long memberId, Long stageId) {
        boolean earned = stageProgressRepository.existsByMemberIdAndStageIdAndStatus(
                memberId, stageId, StageProgressStatus.ESCAPED);
        boolean picture = stageRewardRepository.findById(stageId)
                .map(r -> r.getKind() == StageReward.Kind.PICTURE)
                .orElse(false);
        if (!earned || !picture) {
            throw new BusinessException(ErrorCode.ITEM_IMAGE_NOT_FOUND);
        }
        return stageImageRepository.findContent(stageId, PICTURE_IMAGE_SEQ)
                .orElseThrow(() -> new BusinessException(ErrorCode.ITEM_IMAGE_NOT_FOUND));
    }

    private InventoryItemResponse item(StageReward reward) {
        Stage stage = reward.getStage();
        return new InventoryItemResponse(
                stage.getId(),
                stage.getPartNo(),
                stage.getStageNo(),
                reward.getKind(),
                reward.getName(),
                reward.getHand(),
                reward.getClockTime() == null ? null : reward.getClockTime().format(CLOCK),
                reward.getKind() == StageReward.Kind.PICTURE ? pictureImage(stage.getId()) : null,
                reward.hasClockPosition()
                        ? new ClockPositionResponse(reward.getClockX(), reward.getClockY(), reward.getClockRadius())
                        : null);
    }

    private InventoryImageResponse pictureImage(Long stageId) {
        return stageImageRepository.findInfos(stageId).stream()
                .filter(i -> i.getSeq() == PICTURE_IMAGE_SEQ)
                .findFirst()
                .map(i -> new InventoryImageResponse("/api/inventory/" + stageId + "/image", i.getAltText()))
                .orElse(null);
    }
}
