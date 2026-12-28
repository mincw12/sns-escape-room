package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminChatRoomCreateRequest;
import com.single.snsanimal.admin.dto.AdminChatRoomResponse;
import com.single.snsanimal.admin.dto.AdminChatRoomUpdateRequest;
import com.single.snsanimal.board.ChatRoom;
import com.single.snsanimal.board.ChatRoomAccess;
import com.single.snsanimal.board.ChatRoomRepository;
import com.single.snsanimal.escape.EscapeTheme;
import com.single.snsanimal.escape.EscapeThemeRepository;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 관리자 채팅방 관리 (V26, PLAN.md 6-2): 모든 방 목록 · 관리자 방 만들기 · 이름 · 입장 조건 바꾸기 · 숨기기 · 지우기.
 * 단계 방 · 함께 푸는 방 · 후기 방은 내용을 만들 때 자동으로 생기므로 숨기기만 된다.
 * 지우기는 글이 하나도 없는 관리자 방만 (글이 있으면 숨기기)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminChatRoomService {

    private final ChatRoomRepository chatRoomRepository;
    private final EscapeThemeRepository themeRepository;

    /** 모든 방 (테마 · 부 · 종류 순, 숨긴 방 포함) */
    public List<AdminChatRoomResponse> rooms() {
        Map<Long, Long> posts = chatRoomRepository.countPostsByRoom().stream()
                .collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));
        return chatRoomRepository.findAllWithTheme().stream()
                .map(room -> response(room, posts.getOrDefault(room.getId(), 0L)))
                .toList();
    }

    @Transactional
    public AdminChatRoomResponse create(AdminChatRoomCreateRequest request) {
        EscapeTheme theme = themeRepository.findById(request.getThemeId())
                .orElseThrow(() -> new BusinessException(ErrorCode.THEME_NOT_FOUND));
        ChatRoom room = chatRoomRepository.save(
                ChatRoom.custom(theme, request.getName().strip(), ChatRoomAccess.valueOf(request.getAccess())));
        return response(room, 0);
    }

    /** 보낸 것만 바꾼다. 이름 · 입장 조건은 관리자 방만 */
    @Transactional
    public AdminChatRoomResponse update(Long roomId, AdminChatRoomUpdateRequest request) {
        ChatRoom room = find(roomId);
        if (request.getName() != null || request.getAccess() != null) {
            if (!room.isCustom()) {
                throw new BusinessException(ErrorCode.CHAT_ROOM_NOT_CUSTOM);
            }
            String name = request.getName() == null ? room.getName() : request.getName().strip();
            if (name.isEmpty()) {
                throw new BusinessException(ErrorCode.INVALID_INPUT, "방 이름을 입력해 주세요.");
            }
            ChatRoomAccess access = request.getAccess() == null ? room.getAccess() : ChatRoomAccess.valueOf(request.getAccess());
            room.rename(name, access);
        }
        if (request.getHidden() != null) {
            room.setHidden(request.getHidden());
        }
        return response(room, chatRoomRepository.countAllPosts(roomId));
    }

    /** 관리자 방만, 글이 하나도 없을 때만 (지운 글도 방을 가리키므로 셈) */
    @Transactional
    public ChatRoom delete(Long roomId) {
        ChatRoom room = find(roomId);
        if (!room.isCustom()) {
            throw new BusinessException(ErrorCode.CHAT_ROOM_NOT_CUSTOM);
        }
        if (chatRoomRepository.countAllPosts(roomId) > 0) {
            throw new BusinessException(ErrorCode.CHAT_ROOM_HAS_POSTS);
        }
        chatRoomRepository.delete(room);
        return room;
    }

    private ChatRoom find(Long roomId) {
        return chatRoomRepository.findWithThemeById(roomId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CHAT_ROOM_NOT_FOUND));
    }

    private static AdminChatRoomResponse response(ChatRoom room, long posts) {
        ChatRoomAccess access = room.access();
        return new AdminChatRoomResponse(room.getId(), room.getThemeId(), room.getTheme().getTitle(), room.getKind().name(),
                room.displayName(), access == null ? null : access.name(), room.isHidden(), posts);
    }
}
