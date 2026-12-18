package com.single.snsanimal.board;

import com.single.snsanimal.board.dto.ChatRoomResponse;
import com.single.snsanimal.board.dto.ChatThemeResponse;
import com.single.snsanimal.escape.EscapeThemeRepository;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.mystery.MysteryCase;
import com.single.snsanimal.mystery.MysteryCaseRepository;
import com.single.snsanimal.mystery.PlaySessionRepository;
import com.single.snsanimal.mystery.SessionStatus;
import com.single.snsanimal.stage.StageProgress;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageProgressStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ChatRoomServiceTest {

    private static final long ME = 1L;

    @Mock ChatRoomRepository chatRoomRepository;
    @Mock EscapeThemeRepository themeRepository;
    @Mock StageProgressRepository stageProgressRepository;
    @Mock PlaySessionRepository playSessionRepository;
    @Mock MysteryCaseRepository mysteryCaseRepository;

    ChatRoomService service;

    @BeforeEach
    void setUp() {
        BoardAccessPolicy policy = new BoardAccessPolicy(stageProgressRepository, playSessionRepository,
                mysteryCaseRepository, chatRoomRepository);
        service = new ChatRoomService(chatRoomRepository, themeRepository, stageProgressRepository, policy);
        // 방: 열세 시 2 · 3 · 4단계 방 + 1부 후기, 머더 미스터리 후기, 퍼즐 후기
        given(chatRoomRepository.findAllWithTheme()).willReturn(List.of(
                ChatRooms.stage(2), ChatRooms.stage(3), ChatRooms.stage(4), ChatRooms.partReview(1),
                ChatRooms.mysteryReview(), ChatRooms.puzzleReview()));
        MysteryCase mysteryCase = BeanUtils.instantiateClass(MysteryCase.class);
        ReflectionTestUtils.setField(mysteryCase, "id", 9L);
        lenient().when(mysteryCaseRepository.findByThemeId(ChatRooms.MYSTERY_THEME)).thenReturn(Optional.of(mysteryCase));
    }

    private static StageProgress progress(long stageId, StageProgressStatus status) {
        Member me = Member.signup("me", "me@test.com", "hash", "me");
        StageProgress progress = StageProgress.start(me, ChatRooms.stage(stageId).getStage(), LocalDateTime.now());
        ReflectionTestUtils.setField(progress, "status", status);
        return progress;
    }

    @Test
    void 방탈출은_들어간_단계의_방만_보이고_부를_다_깨야_후기_방이_보인다() {
        given(stageProgressRepository.hasClearedTutorial(ME)).willReturn(true);
        given(stageProgressRepository.findAllWithStageByMemberId(ME)).willReturn(List.of(
                progress(2, StageProgressStatus.ESCAPED), progress(3, StageProgressStatus.IN_PROGRESS)));

        List<ChatThemeResponse> themes = service.myRooms(ME);

        assertThat(themes).extracting(ChatThemeResponse::getKind).containsExactly("ESCAPE");
        List<ChatRoomResponse> rooms = themes.get(0).getRooms();
        assertThat(rooms).extracting(ChatRoomResponse::getName).containsExactly("2단계", "3단계");
        assertThat(rooms).extracting(ChatRoomResponse::getCleared).containsExactly(true, false);
        assertThat(rooms.get(0).getId()).isEqualTo(ChatRooms.stage(2).getId());
    }

    @Test
    void 부를_다_깨면_N부_후기_방이_더해진다() {
        given(stageProgressRepository.hasClearedTutorial(ME)).willReturn(true);
        given(stageProgressRepository.findAllWithStageByMemberId(ME)).willReturn(List.of(
                progress(2, StageProgressStatus.ESCAPED)));
        given(stageProgressRepository.hasClearedPart(ME, 1)).willReturn(true);

        List<ChatRoomResponse> rooms = service.myRooms(ME).get(0).getRooms();

        assertThat(rooms).extracting(ChatRoomResponse::getName).containsExactly("2단계", "1부 후기");
        assertThat(rooms.get(1).getKind()).isEqualTo("REVIEW");
    }

    @Test
    void 튜토리얼_전이라도_끝낸_테마의_후기_방은_보이고_방탈출_방은_안_보인다() {
        given(stageProgressRepository.hasClearedTutorial(ME)).willReturn(false);
        given(playSessionRepository.existsByMemberIdAndCaseIdAndStatus(ME, 9L, SessionStatus.FINISHED)).willReturn(true);
        given(chatRoomRepository.hasClearedPuzzle(ME, ChatRooms.PUZZLE_THEME)).willReturn(true);

        List<ChatThemeResponse> themes = service.myRooms(ME);

        assertThat(themes).extracting(ChatThemeResponse::getKind).containsExactly("MYSTERY", "PUZZLE");
        assertThat(themes.get(0).getRooms().get(0).getName()).isEqualTo("후기");
        assertThat(themes.get(0).getRooms().get(0).getRevealed()).isFalse(); // 진실 엔딩을 못 봤다
        assertThat(themes.get(1).getRooms().get(0).getRevealed()).isTrue();
        verify(stageProgressRepository, never()).findAllWithStageByMemberId(ME);
    }

    @Test
    void 들어갈_방이_없으면_빈_목록() {
        given(stageProgressRepository.hasClearedTutorial(ME)).willReturn(false);

        assertThat(service.myRooms(ME)).isEmpty();
    }
}
