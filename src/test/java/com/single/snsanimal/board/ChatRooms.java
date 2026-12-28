package com.single.snsanimal.board;

import com.single.snsanimal.escape.EscapeTheme;
import com.single.snsanimal.escape.ThemeKind;
import com.single.snsanimal.stage.Stage;
import com.single.snsanimal.stage.StageType;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * 테스트용 채팅방 (V24). 같은 인자로 부르면 같은 객체를 돌려준다 (BoardRef 비교 · 글의 방 비교용).
 * - 방탈출 테마 id = 1, 단계 방 id = 100 + 단계 id, 부 후기 방 id = 200 + 부
 * - 머더 미스터리 테마 id = MYSTERY_THEME (후기 방 id 300), 퍼즐 테마 id = PUZZLE_THEME (후기 방 id 400)
 */
final class ChatRooms {

    static final long ESCAPE_THEME = 1L;
    static final long MYSTERY_THEME = 2L;
    static final long PUZZLE_THEME = 3L;

    private static final Map<String, ChatRoom> ROOMS = new HashMap<>();
    private static final Map<Long, EscapeTheme> THEMES = new HashMap<>();

    private ChatRooms() {
    }

    static EscapeTheme theme(long id) {
        return THEMES.computeIfAbsent(id, key -> {
            EscapeTheme theme = BeanUtils.instantiateClass(EscapeTheme.class);
            ReflectionTestUtils.setField(theme, "id", key);
            ReflectionTestUtils.setField(theme, "slug", "theme-" + key);
            ReflectionTestUtils.setField(theme, "title", "테마 " + key);
            ReflectionTestUtils.setField(theme, "kind",
                    key == MYSTERY_THEME ? ThemeKind.MYSTERY : key == PUZZLE_THEME ? ThemeKind.PUZZLE : ThemeKind.ESCAPE);
            return theme;
        });
    }

    /** 방탈출 단계 방 (단계 번호 = 단계 id, 1부) */
    static ChatRoom stage(long stageId) {
        return ROOMS.computeIfAbsent("stage" + stageId, key -> {
            Stage stage = BeanUtils.instantiateClass(Stage.class);
            ReflectionTestUtils.setField(stage, "id", stageId);
            ReflectionTestUtils.setField(stage, "stageNo", (int) stageId);
            ReflectionTestUtils.setField(stage, "partNo", 1);
            ReflectionTestUtils.setField(stage, "stageType", StageType.PUZZLE);
            return withId(ChatRoom.stage(theme(ESCAPE_THEME), stage), 100 + stageId);
        });
    }

    /** 방탈출 부 후기 방 */
    static ChatRoom partReview(int partNo) {
        return ROOMS.computeIfAbsent("part" + partNo,
                key -> withId(ChatRoom.review(theme(ESCAPE_THEME), partNo), 200L + partNo));
    }

    static ChatRoom mysteryReview() {
        return ROOMS.computeIfAbsent("mystery", key -> withId(ChatRoom.review(theme(MYSTERY_THEME), 1), 300L));
    }

    /** 함께 푸는 방: 머더 미스터리 id 310, 퍼즐 id 410 */
    static ChatRoom playing(long themeId) {
        return ROOMS.computeIfAbsent("playing" + themeId,
                key -> withId(ChatRoom.playing(theme(themeId)), themeId == MYSTERY_THEME ? 310L : 410L));
    }

    /** 관리자 방 (id 500 + n) */
    static ChatRoom custom(long themeId, ChatRoomAccess access, int n) {
        return ROOMS.computeIfAbsent("custom" + themeId + access + n,
                key -> withId(ChatRoom.custom(theme(themeId), "관리자 방 " + n, access), 500L + n));
    }

    static ChatRoom puzzleReview() {
        return ROOMS.computeIfAbsent("puzzle", key -> withId(ChatRoom.review(theme(PUZZLE_THEME), 1), 400L));
    }

    private static ChatRoom withId(ChatRoom room, long id) {
        ReflectionTestUtils.setField(room, "id", id);
        return room;
    }
}
