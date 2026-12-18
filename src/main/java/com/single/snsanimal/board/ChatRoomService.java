package com.single.snsanimal.board;

import com.single.snsanimal.board.dto.ChatRoomResponse;
import com.single.snsanimal.board.dto.ChatThemeResponse;
import com.single.snsanimal.escape.EscapeTheme;
import com.single.snsanimal.escape.EscapeThemeRepository;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.StageProgress;
import com.single.snsanimal.stage.StageProgressRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 채팅방 (V24 chat_room, PLAN.md 6-2): 내가 들어갈 수 있는 방 목록 · 방 찾기 · 내용을 만들 때 후기 방 만들기.
 * 들어갈 수 있는지는 BoardAccessPolicy 가 테마 종류로 정한다
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatRoomService {

    private final ChatRoomRepository chatRoomRepository;
    private final EscapeThemeRepository themeRepository;
    private final StageProgressRepository stageProgressRepository;
    private final BoardAccessPolicy accessPolicy;

    /**
     * 내가 들어갈 수 있는 채팅방을 테마별로 (방탈출 목록 순서). 들어갈 방이 없는 테마는 빼고, 아무 방도 없으면 빈 목록.
     * 방탈출 방은 진행 기록 한 번 + 다 깬 부마다 한 번, 다른 테마는 방마다 한두 번 묻는다 (방 수 = 테마 수 정도)
     */
    public List<ChatThemeResponse> myRooms(Long memberId) {
        boolean tutorial = stageProgressRepository.hasClearedTutorial(memberId);
        Map<Long, StageProgress> progressByStage = tutorial
                ? stageProgressRepository.findAllWithStageByMemberId(memberId).stream()
                        .collect(Collectors.toMap(sp -> sp.getStage().getId(), Function.identity()))
                : Map.of();
        Map<Integer, Boolean> clearedParts = new HashMap<>();

        Map<Long, List<ChatRoomResponse>> roomsByTheme = new LinkedHashMap<>();
        Map<Long, EscapeTheme> themes = new HashMap<>();
        for (ChatRoom room : chatRoomRepository.findAllWithTheme()) {
            ChatRoomResponse response = switch (room.themeKind()) {
                case ESCAPE -> !tutorial ? null : room.isStage()
                        ? stageRoom(room, progressByStage.get(room.getStageId()))
                        : clearedParts.computeIfAbsent(room.getPartNo(),
                                partNo -> stageProgressRepository.hasClearedPart(memberId, partNo))
                                ? review(room, room.getPartNo() + "부 후기", true) : null;
                case MYSTERY -> accessPolicy.canEnter(memberId, room)
                        ? review(room, "후기", accessPolicy.hasSeenTruth(memberId, room)) : null;
                case PUZZLE -> accessPolicy.canEnter(memberId, room) ? review(room, "후기", true) : null;
            };
            if (response != null) {
                themes.putIfAbsent(room.getThemeId(), room.getTheme());
                roomsByTheme.computeIfAbsent(room.getThemeId(), id -> new ArrayList<>()).add(response);
            }
        }
        return roomsByTheme.entrySet().stream().map(entry -> {
            EscapeTheme theme = themes.get(entry.getKey());
            return new ChatThemeResponse(theme.getId(), theme.getTitle(), theme.getKind().name(), entry.getValue());
        }).toList();
    }

    /** 단계 방: 그 단계에 들어간 적이 있어야 보인다 */
    private static ChatRoomResponse stageRoom(ChatRoom room, StageProgress progress) {
        if (progress == null) {
            return null;
        }
        int stageNo = progress.getStage().getStageNo();
        return new ChatRoomResponse(room.getId(), ChatRoomKind.STAGE.name(), stageNo, room.getPartNo(),
                stageNo + "단계", !progress.isInProgress(), true);
    }

    private static ChatRoomResponse review(ChatRoom room, String name, boolean revealed) {
        return new ChatRoomResponse(room.getId(), ChatRoomKind.REVIEW.name(), null, room.getPartNo(), name, true, revealed);
    }

    /** 방 (테마 함께). 없으면 BOARD_ACCESS_DENIED — 방 번호로 있는지 없는지를 알려 주지 않는다 */
    public ChatRoom getRoom(Long roomId) {
        return chatRoomRepository.findWithThemeById(roomId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BOARD_ACCESS_DENIED));
    }

    /**
     * 후기 방이 없으면 만든다 (관리자가 방탈출 부 · 사건 · 퍼즐 묶음을 만들 때). 방탈출은 부마다, 다른 테마는 partNo = 1.
     * 이미 있으면 아무것도 하지 않는다
     */
    @Transactional
    public void ensureReviewRoom(Long themeId, int partNo) {
        if (chatRoomRepository.findByThemeIdAndKindAndPartNo(themeId, ChatRoomKind.REVIEW, partNo).isEmpty()) {
            chatRoomRepository.save(ChatRoom.review(themeRepository.getReferenceById(themeId), partNo));
        }
    }

    /** 머더 미스터리 · 퍼즐 테마의 후기 방 (테마에 하나) */
    @Transactional
    public void ensureThemeReviewRoom(Long themeId) {
        ensureReviewRoom(themeId, 1);
    }
}
