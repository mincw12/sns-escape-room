package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminChatRoomCreateRequest;
import com.single.snsanimal.admin.dto.AdminChatRoomResponse;
import com.single.snsanimal.admin.dto.AdminChatRoomUpdateRequest;
import com.single.snsanimal.board.ChatRoom;
import com.single.snsanimal.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 관리자 채팅방 관리 (V26, PLAN.md 6-2). 바꾸는 요청은 관리자 비밀번호 재확인(10분)이 필요하다 (AdminReauthInterceptor)
 */
@Tag(name = "Admin - Chat room", description = "관리자: 채팅방 목록 · 관리자 방 만들기 · 바꾸기 · 숨기기 · 지우기")
@RestController
@RequestMapping("/api/admin/chat-rooms")
@RequiredArgsConstructor
public class AdminChatRoomController {

    private final AdminChatRoomService chatRoomService;
    private final AdminAuditService audit;

    @Operation(summary = "모든 채팅방", description = "테마 · 부 · 종류 순. 숨긴 방 포함, 방마다 지우지 않은 글 수")
    @GetMapping
    public List<AdminChatRoomResponse> rooms() {
        return chatRoomService.rooms();
    }

    @Operation(summary = "관리자 방 만들기", description = """
            테마 하나에 이름(30자) + 입장 조건: STARTED (테마를 시작한 사람) / FINISHED (끝낸 사람) / ANYONE (튜토리얼을 깬 누구나).
            시작한 사람 · 누구나 방에 테마를 끝낸 사람이 쓴 글은 스포글이 되어 답을 모르는 사람에게 가려진다. ADMIN_017 테마 없음""")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminChatRoomResponse create(@AuthenticationPrincipal AuthMember me,
                                        @Valid @RequestBody AdminChatRoomCreateRequest request) {
        AdminChatRoomResponse room = chatRoomService.create(request);
        audit.record(me.memberId(), AdminActionLog.Action.CREATE_CHAT_ROOM, AdminActionLog.TargetType.CHAT_ROOM, room.getId(),
                "%s · %s (%s)".formatted(room.getThemeTitle(), room.getName(), room.getAccess()));
        return room;
    }

    @Operation(summary = "채팅방 바꾸기", description = """
            보낸 것만 바꾼다. name · access 는 관리자 방만 (ADMIN_025), hidden 은 모든 방 — 숨긴 방은 목록에 없고 들어갈 수 없다 (글은 남는다).
            ADMIN_024 방 없음""")
    @PatchMapping("/{roomId}")
    public AdminChatRoomResponse update(@AuthenticationPrincipal AuthMember me, @PathVariable Long roomId,
                                        @Valid @RequestBody AdminChatRoomUpdateRequest request) {
        AdminChatRoomResponse room = chatRoomService.update(roomId, request);
        audit.record(me.memberId(), AdminActionLog.Action.UPDATE_CHAT_ROOM, AdminActionLog.TargetType.CHAT_ROOM, roomId,
                "%s · %s (%s)%s".formatted(room.getThemeTitle(), room.getName(), room.getAccess(), room.getHidden() ? " 숨김" : ""));
        return room;
    }

    @Operation(summary = "관리자 방 지우기", description = "글이 하나도 없는 관리자 방만 (ADMIN_025 관리자 방이 아님 · ADMIN_026 글이 있음 → 숨기기를 쓴다)")
    @DeleteMapping("/{roomId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthMember me, @PathVariable Long roomId) {
        ChatRoom room = chatRoomService.delete(roomId);
        audit.record(me.memberId(), AdminActionLog.Action.DELETE_CHAT_ROOM, AdminActionLog.TargetType.CHAT_ROOM, roomId,
                room.getTheme().getTitle() + " · " + room.getName());
    }
}
