package com.single.snsanimal.board;

import com.single.snsanimal.escape.ThemeAccess;
import com.single.snsanimal.mystery.EndingKind;
import com.single.snsanimal.mystery.MysteryCase;
import com.single.snsanimal.mystery.MysteryCaseRepository;
import com.single.snsanimal.mystery.PlaySessionRepository;
import com.single.snsanimal.mystery.SessionStatus;
import com.single.snsanimal.stage.StageProgressRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;

/** 방탈출 테마의 사건이 붙은 부(V29, 열세 시 2부)의 함께 푸는 방 · 후기 방은 그 사건으로 정한다 */
@ExtendWith(MockitoExtension.class)
class PartCaseRoomTest {

    static final long ME = 7L;
    static final long CASE_ID = 20L;

    @Mock StageProgressRepository stageProgressRepository;
    @Mock PlaySessionRepository playSessionRepository;
    @Mock MysteryCaseRepository mysteryCaseRepository;
    @Mock ChatRoomRepository chatRoomRepository;
    @Mock ThemeAccess themeAccess;
    BoardAccessPolicy policy;

    ChatRoom playing2;
    ChatRoom review2;

    @BeforeEach
    void setUp() {
        policy = new BoardAccessPolicy(stageProgressRepository, playSessionRepository, mysteryCaseRepository,
                chatRoomRepository, themeAccess);
        playing2 = ChatRoom.playing(ChatRooms.theme(ChatRooms.ESCAPE_THEME), 2);
        review2 = ChatRoom.review(ChatRooms.theme(ChatRooms.ESCAPE_THEME), 2);
        MysteryCase partCase = MysteryCase.ofPart(ChatRooms.ESCAPE_THEME, 2, "2부 사건", "소개");
        ReflectionTestUtils.setField(partCase, "id", CASE_ID);
        lenient().when(mysteryCaseRepository.findByThemeIdAndPartNo(ChatRooms.ESCAPE_THEME, 2)).thenReturn(Optional.of(partCase));
        lenient().when(stageProgressRepository.hasClearedTutorial(ME)).thenReturn(true);
    }

    @Test
    void 방_이름은_부를_붙여_부른다() {
        assertThat(playing2.displayName()).isEqualTo("2부 함께 푸는 방");
        assertThat(review2.displayName()).isEqualTo("2부 후기");
    }

    @Test
    void 함께_푸는_방은_그_사건을_시작한_사람만() {
        assertThat(policy.canEnter(ME, playing2)).isFalse();
        given(playSessionRepository.existsByMemberIdAndCaseId(ME, CASE_ID)).willReturn(true);
        assertThat(policy.canEnter(ME, playing2)).isTrue();
    }

    @Test
    void 후기_방은_사건을_끝낸_사람만이고_글은_늘_스포이며_진실을_본_사람에게만_보인다() {
        assertThat(policy.canEnter(ME, review2)).isFalse();
        given(playSessionRepository.existsByMemberIdAndCaseIdAndStatus(ME, CASE_ID, SessionStatus.FINISHED)).willReturn(true);
        assertThat(policy.canEnter(ME, review2)).isTrue();
        assertThat(policy.writesSpoiler(ME, review2)).isTrue();
        assertThat(policy.knowsAnswer(ME, review2)).isFalse();
        given(playSessionRepository.existsByMemberIdAndCaseIdAndStatusAndEndingKind(ME, CASE_ID, SessionStatus.FINISHED,
                EndingKind.TRUE)).willReturn(true);
        assertThat(policy.knowsAnswer(ME, review2)).isTrue();
    }

    @Test
    void 사건이_없는_부의_후기_방은_예전처럼_부를_다_깼는지로() {
        ChatRoom review1 = ChatRoom.review(ChatRooms.theme(ChatRooms.ESCAPE_THEME), 1);
        given(stageProgressRepository.hasClearedPart(ME, 1)).willReturn(true);
        assertThat(policy.canEnter(ME, review1)).isTrue();
        assertThat(policy.writesSpoiler(ME, review1)).isFalse();
    }
}
