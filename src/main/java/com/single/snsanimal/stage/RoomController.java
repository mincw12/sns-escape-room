package com.single.snsanimal.stage;

import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.stage.dto.AnswerResultResponse;
import com.single.snsanimal.stage.dto.AnswerSubmitRequest;
import com.single.snsanimal.stage.dto.RoomResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Room", description = "방탈출")
@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {

    private final RoomService roomService;

    @Operation(summary = "지금 있는 방", description = "방 정보, 퍼즐 본문, 남은 시도 횟수. 정답은 내려주지 않는다. 모든 방을 탈출했으면 stage = null")
    @GetMapping("/current")
    public RoomResponse currentRoom(@AuthenticationPrincipal AuthMember me) {
        return roomService.currentRoom(me.memberId());
    }

    @Operation(summary = "정답 제출", description = """
            공백 제거·소문자로 맞춰 비교한다. 첫 시도부터 1시간 동안 10번까지.
            맞히면 지금 방을 탈출하고 다음 방에 들어간다 (nextStage, 마지막 방이면 null).
            ROOM_001 진행 중인 방 없음 · ROOM_002 정답 미등록 · ROOM_003 횟수 초과 (기록되지 않음)""")
    @PostMapping("/current/answers")
    public AnswerResultResponse submit(@AuthenticationPrincipal AuthMember me,
                                       @Valid @RequestBody AnswerSubmitRequest request) {
        return roomService.submit(me.memberId(), request.getAnswer());
    }
}
