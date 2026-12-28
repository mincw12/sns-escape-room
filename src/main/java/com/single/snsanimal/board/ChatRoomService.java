package com.single.snsanimal.board;

import com.single.snsanimal.board.dto.ChatRoomResponse;
import com.single.snsanimal.board.dto.ChatThemeResponse;
import com.single.snsanimal.escape.EscapeTheme;
import com.single.snsanimal.escape.EscapeThemeRepository;
import com.single.snsanimal.escape.ThemeCoverRepository;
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
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 채팅방 (V24 · V26 chat_room, PLAN.md 6-2): 내 채팅방 목록 · 방 찾기 · 내용을 만들 때 테마 방 만들기.
 * 들어갈 수 있는지 · 스포글인지는 BoardAccessPolicy 가 방의 입장 조건과 테마 종류로 정한다.
 * 관리자 방 만들기 · 바꾸기는 AdminChatRoomService
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatRoomService {

    private final ChatRoomRepository chatRoomRepository;
    private final EscapeThemeRepository themeRepository;
    private final ThemeCoverRepository coverRepository;
    private final StageProgressRepository stageProgressRepository;
    private final BoardAccessPolicy accessPolicy;
    private final com.single.snsanimal.escape.ThemeAccess themeAccess;

    /**
     * 채팅방 화면의 테마 탭 (방탈출 목록 순서): 채팅방이 있는 테마 전부 + 그 안에서 내가 들어갈 수 있는 방 (숨긴 방 제외).
     * 아직 들어갈 방이 없는 테마는 rooms 가 빈 목록 (잠금 탭), 공개 전 테마는 released = false (준비 중 안내).
     * 테마 이름은 방탈출 목록에도 '준비 중' 으로 보이므로 숨기지 않는다.
     * 단계 방은 진행 기록 한 번으로, 다른 방은 방마다 몇 번 묻는다 (방 수 = 테마 수 정도)
     */
    public List<ChatThemeResponse> myRooms(Long memberId) {
        Set<Long> released = chatRoomRepository.findReleasedThemeIds();
        boolean tutorial = stageProgressRepository.hasClearedTutorial(memberId);
        boolean tester = themeAccess.isTester(memberId);
        Map<Long, StageProgress> progressByStage = tutorial
                ? stageProgressRepository.findAllWithStageByMemberId(memberId).stream()
                        .collect(Collectors.toMap(sp -> sp.getStage().getId(), Function.identity()))
                : Map.of();

        Map<Long, List<ChatRoomResponse>> roomsByTheme = new LinkedHashMap<>();
        Map<Long, EscapeTheme> themes = new HashMap<>();
        for (ChatRoom room : chatRoomRepository.findAllWithTheme()) {
            if (room.isHidden() || (room.getTheme().isHidden() && !tester)) {
                continue; // 숨긴 방 · 숨긴 테마 (V27)
            }
            themes.putIfAbsent(room.getThemeId(), room.getTheme());
            List<ChatRoomResponse> rooms = roomsByTheme.computeIfAbsent(room.getThemeId(), id -> new ArrayList<>());
            ChatRoomResponse response = room.isStage()
                    ? (tutorial ? stageRoom(room, progressByStage.get(room.getStageId())) : null)
                    : otherRoom(memberId, room);
            if (response != null) {
                rooms.add(response);
            }
        }
        Map<Long, String> covers = coverRepository.coverUrls();
        return roomsByTheme.entrySet().stream().map(entry -> {
            EscapeTheme theme = themes.get(entry.getKey());
            return new ChatThemeResponse(theme.getId(), theme.getTitle(), theme.getKind().name(),
                    released.contains(theme.getId()), entry.getValue(), theme.getSlug(), covers.get(theme.getId()));
        }).toList();
    }

    /** 단계 방: 그 단계에 들어간 적이 있어야 보인다 */
    private static ChatRoomResponse stageRoom(ChatRoom room, StageProgress progress) {
        if (progress == null) {
            return null;
        }
        int stageNo = progress.getStage().getStageNo();
        return new ChatRoomResponse(room.getId(), ChatRoomKind.STAGE.name(), null, stageNo, room.getPartNo(),
                stageNo + "단계", !progress.isInProgress(), true);
    }

    /**
     * 단계 방이 아닌 방 (함께 푸는 방 · 관리자 방 · 후기 방). 들어갈 수 없으면 null.
     * cleared = 내가 테마를 끝냈는지 (끝낸 사람만 있는 방은 늘 true), revealed = 답을 알아서 가린 글이 없는지
     */
    private ChatRoomResponse otherRoom(Long memberId, ChatRoom room) {
        if (!accessPolicy.canEnter(memberId, room)) {
            return null;
        }
        ChatRoomAccess access = room.access();
        boolean cleared = access == ChatRoomAccess.FINISHED || accessPolicy.hasFinished(memberId, room);
        return new ChatRoomResponse(room.getId(), room.getKind().name(), access.name(), null, room.getPartNo(),
                room.displayName(), cleared, accessPolicy.knowsAnswer(memberId, room));
    }

    /** 방 (테마 함께). 없으면 BOARD_ACCESS_DENIED — 방 번호로 있는지 없는지를 알려 주지 않는다 */
    public ChatRoom getRoom(Long roomId) {
        return chatRoomRepository.findWithThemeById(roomId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BOARD_ACCESS_DENIED));
    }

    /**
     * 방탈출 부의 후기 방이 없으면 만든다 (관리자가 부를 저장할 때). 이미 있으면 아무것도 하지 않는다
     */
    @Transactional
    public void ensureReviewRoom(Long themeId, int partNo) {
        if (chatRoomRepository.findByThemeIdAndKindAndPartNo(themeId, ChatRoomKind.REVIEW, partNo).isEmpty()) {
            chatRoomRepository.save(ChatRoom.review(themeRepository.getReferenceById(themeId), partNo));
        }
    }

    /** 방탈출 테마의 사건이 붙은 부(V29)의 함께 푸는 방 · 후기 방 (사건을 만들 때) */
    @Transactional
    public void ensurePartCaseRooms(Long themeId, int partNo) {
        if (chatRoomRepository.findByThemeIdAndKindAndPartNo(themeId, ChatRoomKind.PLAYING, partNo).isEmpty()) {
            chatRoomRepository.save(ChatRoom.playing(themeRepository.getReferenceById(themeId), partNo));
        }
        ensureReviewRoom(themeId, partNo);
    }

    /** 머더 미스터리 · 퍼즐 테마의 함께 푸는 방 · 후기 방 (테마에 하나씩, 사건 · 퍼즐 묶음을 만들 때) */
    @Transactional
    public void ensureThemeRooms(Long themeId) {
        if (chatRoomRepository.findByThemeIdAndKindAndPartNo(themeId, ChatRoomKind.PLAYING, 1).isEmpty()) {
            chatRoomRepository.save(ChatRoom.playing(themeRepository.getReferenceById(themeId)));
        }
        ensureReviewRoom(themeId, 1);
    }
}
