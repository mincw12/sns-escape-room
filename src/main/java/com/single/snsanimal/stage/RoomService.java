package com.single.snsanimal.stage;

import com.single.snsanimal.stage.dto.RoomResponse;
import com.single.snsanimal.stage.dto.StageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 방탈출: 지금 있는 방 조회. 정답 제출·시도 제한은 MVP 2번에서 여기에 추가한다 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoomService {

    private final StageProgressRepository stageProgressRepository;

    /** 지금 진행 중인 방과 퍼즐. 모든 방을 탈출했으면 빈 응답 */
    public RoomResponse currentRoom(Long memberId) {
        return stageProgressRepository.findInProgressWithStage(memberId)
                .map(progress -> new RoomResponse(
                        StageResponse.of(progress.getStage()), progress.getStage().getPuzzle()))
                .orElseGet(() -> new RoomResponse(null, null));
    }
}
