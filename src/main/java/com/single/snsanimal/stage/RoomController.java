package com.single.snsanimal.stage;

import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.stage.dto.RoomResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Room", description = "방탈출")
@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {

    private final RoomService roomService;

    @Operation(summary = "지금 있는 방", description = "방 정보와 퍼즐 본문. 정답은 내려주지 않는다. 모든 방을 탈출했으면 stage = null")
    @GetMapping("/current")
    public RoomResponse currentRoom(@AuthenticationPrincipal AuthMember me) {
        return roomService.currentRoom(me.memberId());
    }
}
