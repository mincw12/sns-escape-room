package com.single.snsanimal.board;

import com.single.snsanimal.member.MemberSanctionRepository;
import com.single.snsanimal.member.SanctionPolicy;
import com.single.snsanimal.board.dto.FeedResponse;
import com.single.snsanimal.board.dto.PostResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.member.MemberStatus;
import com.single.snsanimal.stage.StageAnswerRepository;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageProgressStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BoardServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 24, 12, 0);
    private static final long ME = 1L;
    private static final long OTHER = 2L;
    /** 나와 OTHER 가 지금 같이 진행 중인 단계 (채팅방이 열려 있다) */
    private static final long ROOM = 3L;
    /** 나는 아직 못 간 단계 */
    private static final long LATER_ROOM = 4L;

    @Mock org.springframework.context.ApplicationEventPublisher events;
    @Mock PostRepository postRepository;
    @Mock PostLikeRepository postLikeRepository;
    @Mock PostViewRepository postViewRepository;
    @Mock MemberRepository memberRepository;
    @Mock StageProgressRepository stageProgressRepository;
    @Mock com.single.snsanimal.mystery.PlaySessionRepository playSessionRepository;
    @Mock com.single.snsanimal.mystery.MysteryCaseRepository mysteryCaseRepository;
    @Mock ChatRoomRepository chatRoomRepository;
    @Mock com.single.snsanimal.escape.ThemeAccess themeAccess;
    @Mock BoardViewAssembler assembler;
    @Mock StageAnswerRepository stageAnswerRepository;
    @Mock SpoilerWordRepository spoilerWordRepository;
    @Mock MemberSanctionRepository memberSanctionRepository;

    BoardService boardService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL);
        boardService = new BoardService(postRepository, postLikeRepository, postViewRepository, memberRepository,
                new BoardAccessPolicy(stageProgressRepository, playSessionRepository, mysteryCaseRepository, chatRoomRepository, themeAccess),
                new SpoilerRuleFilter(stageAnswerRepository, spoilerWordRepository), new SanctionPolicy(memberSanctionRepository, clock),
                assembler, clock, events);
        // 기본: 나와 OTHER 모두 1단계를 깼고, ROOM 단계를 진행 중이다. 그 밖의 (회원, 단계) 는 들어간 적 없다
        lenient().when(stageProgressRepository.hasClearedTutorial(anyLong())).thenReturn(true);
        lenient().when(stageProgressRepository.hasEnteredStageRoom(ME, ROOM)).thenReturn(true);
        lenient().when(stageProgressRepository.hasEnteredStageRoom(OTHER, ROOM)).thenReturn(true);
        lenient().when(stageProgressRepository.existsByMemberIdAndStageIdAndStatus(ME, ROOM, StageProgressStatus.IN_PROGRESS))
                .thenReturn(true);
        lenient().when(stageProgressRepository.existsByMemberIdAndStageIdAndStatus(OTHER, ROOM, StageProgressStatus.IN_PROGRESS))
                .thenReturn(true);
        lenient().when(postRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        com.single.snsanimal.mystery.MysteryCase mysteryCase = BeanUtils.instantiateClass(com.single.snsanimal.mystery.MysteryCase.class);
        ReflectionTestUtils.setField(mysteryCase, "id", 9L);
        lenient().when(mysteryCaseRepository.findByThemeIdAndPartNoIsNull(ChatRooms.MYSTERY_THEME)).thenReturn(Optional.of(mysteryCase));
    }

    private void givenICleared(long stageId) {
        given(stageProgressRepository.existsByMemberIdAndStageIdAndStatus(ME, stageId, StageProgressStatus.ESCAPED))
                .willReturn(true);
    }

    private static Member member(long id) {
        Member member = Member.signup("user" + id, "user" + id + "@test.com", "hash", "user" + id);
        ReflectionTestUtils.setField(member, "id", id);
        ReflectionTestUtils.setField(member, "status", MemberStatus.ACTIVE);
        return member;
    }

    private static Post post(long id, long authorId, long stageId) {
        return post(id, authorId, stageId, false);
    }

    private static Post post(long id, long authorId, long stageId, boolean spoiler) {
        Post post = Post.writeToRoom(ChatRooms.stage(stageId), member(authorId), "글 " + id, spoiler);
        ReflectionTestUtils.setField(post, "id", id);
        return post;
    }

    private static Post allBoardPost(long id, long authorId) {
        Post post = Post.writeToAllBoard(member(authorId), "제목 " + id, "전체 글 " + id);
        ReflectionTestUtils.setField(post, "id", id);
        return post;
    }

    private void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    private Post savedPost() {
        ArgumentCaptor<Post> saved = ArgumentCaptor.forClass(Post.class);
        verify(postRepository).save(saved.capture());
        return saved.getValue();
    }

    // ---------- 1단계를 깨기 전 잠금 (PLAN.md 5-4-1) ----------

    @Test
    void 튜토리얼을_깨기_전에는_전체_게시판도_채팅방도_막는다() {
        given(stageProgressRepository.hasClearedTutorial(ME)).willReturn(false);

        assertError(() -> boardService.feed(ME, BoardRef.all(), null, null, false), ErrorCode.SNS_LOCKED);
        assertError(() -> boardService.feed(ME, BoardRef.of(ChatRooms.stage(ROOM)), null, null, false), ErrorCode.SNS_LOCKED);
    }

    // ---------- 채팅방 접근 제어 ----------

    @Test
    void 아직_못_간_단계의_채팅방은_피드도_글쓰기도_막힌다() {
        assertError(() -> boardService.feed(ME, BoardRef.of(ChatRooms.stage(LATER_ROOM)), null, null, false), ErrorCode.BOARD_ACCESS_DENIED);
        assertError(() -> boardService.write(ME, BoardRef.of(ChatRooms.stage(LATER_ROOM)), null, "안녕"), ErrorCode.BOARD_ACCESS_DENIED);
        verify(postRepository, never()).save(any());
    }

    @Test
    void 부를_다_깨지_않으면_후기_채팅방에_들어갈_수_없다() {
        assertError(() -> boardService.feed(ME, BoardRef.of(ChatRooms.partReview(1)), null, null, false), ErrorCode.BOARD_ACCESS_DENIED);
    }

    @Test
    void 못_간_단계의_글은_id를_알아도_좋아요할_수_없다() {
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, OTHER, LATER_ROOM)));

        assertError(() -> boardService.like(ME, 10L), ErrorCode.BOARD_ACCESS_DENIED);
        verify(postLikeRepository, never()).insertIfAbsent(anyLong(), anyLong(), any());
    }

    // ---------- 깬 뒤 진행 중 글 숨김 · 스포글 (PLAN.md 5-5, 6-2) ----------

    @Test
    void 진행_중에_쓰고_작성자가_깬_글은_다른_사람에게_없는_글이다() {
        long escapedAuthor = 5L; // ROOM 을 깸 (진행 중 아님)
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, escapedAuthor, ROOM)));

        assertError(() -> boardService.like(ME, 10L), ErrorCode.POST_NOT_FOUND);
        verify(postLikeRepository, never()).insertIfAbsent(anyLong(), anyLong(), any());
    }

    @Test
    void 숨겨진_내_글은_나에게는_보인다() {
        // 내가 진행 중에 쓴 글. 내가 ROOM 을 깼든 아니든 나에게는 보인다 (진행 상태를 보기 전에 통과)
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, ME, ROOM)));

        boardService.like(ME, 10L);

        verify(postLikeRepository).insertIfAbsent(10L, ME, NOW);
        verify(stageProgressRepository, never())
                .existsByMemberIdAndStageIdAndStatus(ME, ROOM, StageProgressStatus.IN_PROGRESS);
    }

    @Test
    void 스포글은_작성자가_깼어도_보인다() {
        long escapedAuthor = 5L;
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, escapedAuthor, ROOM, true)));

        boardService.like(ME, 10L);

        verify(postLikeRepository).insertIfAbsent(10L, ME, NOW);
    }

    @Test
    void 깬_단계의_채팅방에_쓴_글은_자동으로_스포글이고_스포_필터를_걸지_않는다() {
        givenICleared(ROOM);

        boardService.write(ME, BoardRef.of(ChatRooms.stage(ROOM)), null, "정답은 등불이었어요");

        assertThat(savedPost().isSpoiler()).isTrue();
        verify(stageAnswerRepository, never()).findAnswersByStageId(anyLong());
    }

    @Test
    void 진행_중인_사람의_글은_스포글이_아니고_그_방_정답으로_막는다() {
        given(stageAnswerRepository.findAnswersByStageId(ROOM)).willReturn(List.of("등불"));

        assertError(() -> boardService.write(ME, BoardRef.of(ChatRooms.stage(ROOM)), null, "ㄷㅂ 아닐까?"), ErrorCode.SPOILER_BLOCKED);
        boardService.write(ME, BoardRef.of(ChatRooms.stage(ROOM)), null, "버스일까?");

        assertThat(savedPost().isSpoiler()).isFalse();
    }

    @Test
    void 스포글_숨기기를_켜면_피드_쿼리에_넘긴다() {
        given(postRepository.findStageFeed(ChatRooms.stage(ROOM).getId(), ROOM, ME, true, null, Limit.of(21))).willReturn(List.of());
        given(assembler.posts(any(), eq(ME), anyBoolean())).willReturn(List.of());

        boardService.feed(ME, BoardRef.of(ChatRooms.stage(ROOM)), null, 20, true);

        verify(postRepository).findStageFeed(ChatRooms.stage(ROOM).getId(), ROOM, ME, true, null, Limit.of(21));
        verify(assembler).posts(any(), eq(ME), eq(true)); // 댓글 수에서도 스포 댓글을 뺀다
    }

    // ---------- 후기 채팅방 ----------

    @Test
    void 관리자_제재_중이면_글을_쓸_수_없다() {
        given(memberSanctionRepository.existsActive(eq(ME), any(), any())).willReturn(true);

        assertError(() -> boardService.write(ME, BoardRef.all(), "제목", "안녕"), ErrorCode.WRITE_BANNED);
        verify(postRepository, never()).save(any());
    }

    @Test
    void 후기_채팅방은_스포_필터_없이_쓴다() {
        given(stageProgressRepository.hasClearedPart(ME, 1)).willReturn(true);

        boardService.write(ME, BoardRef.of(ChatRooms.partReview(1)), null, "등불이었다니!");

        assertThat(savedPost().getRoom()).isSameAs(ChatRooms.partReview(1));
        assertThat(savedPost().isSpoiler()).isFalse();
        verify(stageAnswerRepository, never()).findAllAnswers();
    }

    // ---------- 머더 미스터리 사건 후기 방 ----------

    @Test
    void 사건을_끝낸_사람은_튜토리얼과_상관없이_후기_방에_들어가고_글은_늘_스포다() {
        given(playSessionRepository.existsByMemberIdAndCaseIdAndStatus(ME, 9L,
                com.single.snsanimal.mystery.SessionStatus.FINISHED)).willReturn(true);

        boardService.feed(ME, BoardRef.of(ChatRooms.mysteryReview()), null, null, false);
        boardService.write(ME, BoardRef.of(ChatRooms.mysteryReview()), null, "범인 이야기");

        Post saved = savedPost();
        assertThat(saved.getRoom()).isSameAs(ChatRooms.mysteryReview());
        assertThat(saved.isSpoiler()).isTrue();
        assertThat(saved.isAllBoard()).isFalse();
        assertThat(saved.boardRef()).isEqualTo(BoardRef.of(ChatRooms.mysteryReview()));
        verify(stageAnswerRepository, never()).findAllAnswers(); // 스포 필터 없음
        verify(stageProgressRepository, never()).hasClearedTutorial(ME); // 방탈출 튜토리얼은 보지 않는다
    }

    @Test
    void 사건을_끝내지_않았으면_후기_방에_못_들어간다() {
        assertError(() -> boardService.feed(ME, BoardRef.of(ChatRooms.mysteryReview()), null, null, false), ErrorCode.BOARD_ACCESS_DENIED);
        assertError(() -> boardService.write(ME, BoardRef.of(ChatRooms.mysteryReview()), null, "글"), ErrorCode.BOARD_ACCESS_DENIED);
    }

    // ---------- 퍼즐 후기 방 ----------

    @Test
    void 퍼즐을_다_깬_사람은_튜토리얼과_상관없이_후기_방에_쓰고_글은_스포가_아니다() {
        given(chatRoomRepository.hasClearedPuzzle(ME, ChatRooms.PUZZLE_THEME)).willReturn(true);

        boardService.write(ME, BoardRef.of(ChatRooms.puzzleReview()), null, "문양이 숫자였다니");

        Post saved = savedPost();
        assertThat(saved.getRoom()).isSameAs(ChatRooms.puzzleReview());
        assertThat(saved.isSpoiler()).isFalse();
        verify(stageAnswerRepository, never()).findAllAnswers();
        verify(stageProgressRepository, never()).hasClearedTutorial(ME);
    }

    @Test
    void 퍼즐을_다_깨지_않았으면_후기_방에_못_들어간다() {
        assertError(() -> boardService.feed(ME, BoardRef.of(ChatRooms.puzzleReview()), null, null, false),
                ErrorCode.BOARD_ACCESS_DENIED);
    }

    // ---------- 함께 푸는 방 · 관리자 방 (V26) ----------

    @Test
    void 퍼즐을_시작한_사람은_함께_푸는_방에_쓰고_아직_못_깼으면_스포글이_아니다() {
        given(chatRoomRepository.hasStartedPuzzle(ME, ChatRooms.PUZZLE_THEME)).willReturn(true);

        boardService.write(ME, BoardRef.of(ChatRooms.playing(ChatRooms.PUZZLE_THEME)), null, "2단계 어렵네요");

        assertThat(savedPost().isSpoiler()).isFalse();
        verify(stageProgressRepository, never()).hasClearedTutorial(ME);
    }

    @Test
    void 퍼즐을_다_깬_사람이_함께_푸는_방에_쓰면_스포글이다() {
        given(chatRoomRepository.hasStartedPuzzle(ME, ChatRooms.PUZZLE_THEME)).willReturn(true);
        given(chatRoomRepository.hasClearedPuzzle(ME, ChatRooms.PUZZLE_THEME)).willReturn(true);

        boardService.write(ME, BoardRef.of(ChatRooms.playing(ChatRooms.PUZZLE_THEME)), null, "마지막은 이렇게");

        assertThat(savedPost().isSpoiler()).isTrue();
    }

    @Test
    void 사건을_시작하지_않았으면_함께_푸는_방에_못_들어간다() {
        assertError(() -> boardService.feed(ME, BoardRef.of(ChatRooms.playing(ChatRooms.MYSTERY_THEME)), null, null, false),
                ErrorCode.BOARD_ACCESS_DENIED);
    }

    @Test
    void 누구나_방은_튜토리얼을_깨야_들어간다() {
        ChatRoom anyone = ChatRooms.custom(ChatRooms.PUZZLE_THEME, ChatRoomAccess.ANYONE, 1);
        boardService.feed(ME, BoardRef.of(anyone), null, null, false);

        given(stageProgressRepository.hasClearedTutorial(ME)).willReturn(false);
        assertError(() -> boardService.feed(ME, BoardRef.of(anyone), null, null, false), ErrorCode.SNS_LOCKED);
    }

    @Test
    void 숨긴_방은_조건을_채워도_못_들어간다() {
        ChatRoom hidden = ChatRooms.custom(ChatRooms.PUZZLE_THEME, ChatRoomAccess.ANYONE, 2);
        hidden.setHidden(true);

        assertError(() -> boardService.feed(ME, BoardRef.of(hidden), null, null, false), ErrorCode.BOARD_ACCESS_DENIED);
    }

    // ---------- 전체 게시판 ----------

    @Test
    void 전체_게시판은_단계_검사_없이_읽고_쓸_수_있다() {
        given(postRepository.findAllBoardPage(any())).willReturn(new PageImpl<>(List.of(allBoardPost(1, OTHER))));

        boardService.allBoardPage(ME, 0);
        boardService.write(ME, BoardRef.all(), "  인사  ", "모두 안녕");

        verify(stageProgressRepository, never()).hasEnteredStageRoom(anyLong(), anyLong());
        verify(postRepository).save(argThat(p -> p.isAllBoard() && p.getTitle().equals("인사")));
    }

    @Test
    void 전체_게시판_목록은_한_쪽_20개_최신순이고_음수_쪽은_첫_쪽으로() {
        given(postRepository.findAllBoardPage(any())).willReturn(new PageImpl<>(List.of()));

        boardService.allBoardPage(ME, -3);

        verify(postRepository).findAllBoardPage(PageRequest.of(0, 20));
    }

    @Test
    void 전체_게시판_글은_제목이_있어야_한다() {
        assertError(() -> boardService.write(ME, BoardRef.all(), "   ", "본문"), ErrorCode.TITLE_REQUIRED);
        assertError(() -> boardService.write(ME, BoardRef.all(), null, "본문"), ErrorCode.TITLE_REQUIRED);
        verify(postRepository, never()).save(any());
    }

    @Test
    void 채팅방_글은_제목을_보내도_저장하지_않는다() {
        boardService.write(ME, BoardRef.of(ChatRooms.stage(ROOM)), "제목", "본문");

        assertThat(savedPost().getTitle()).isNull();
    }

    @Test
    void 전체_게시판은_모든_방의_정답으로_막고_저장하지_않는다() {
        given(stageAnswerRepository.findAllAnswers()).willReturn(List.of("등불", "계단"));

        assertError(() -> boardService.write(ME, BoardRef.all(), "제목", "계 단 이었어"), ErrorCode.SPOILER_BLOCKED);
        assertError(() -> boardService.write(ME, BoardRef.all(), "답은 등불", "본문"), ErrorCode.SPOILER_BLOCKED); // 제목도
        verify(postRepository, never()).save(any());
    }

    @Test
    void 전체_게시판_글을_고칠_때도_제목이_필요하다() {
        Post mine = allBoardPost(10, ME);
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(mine));

        assertError(() -> boardService.edit(ME, 10L, "", "고침"), ErrorCode.TITLE_REQUIRED);
        boardService.edit(ME, 10L, "새 제목", "고침");

        assertThat(mine.getTitle()).isEqualTo("새 제목");
        assertThat(mine.getContent()).isEqualTo("고침");
    }

    // ---------- 글 상세 · 조회수 ----------

    @Test
    void 남의_전체_게시판_글을_열면_조회_기록을_남긴다() {
        given(assembler.post(any(), eq(ME))).willReturn(org.mockito.Mockito.mock(PostResponse.class));
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(allBoardPost(10, OTHER)));
        given(postViewRepository.countByPostId(10L)).willReturn(5L);

        assertThat(boardService.detail(ME, 10L).getViewCount()).isEqualTo(5L);
        verify(postViewRepository).insertIfAbsent(10L, ME, NOW); // 한 사람당 한 번은 DB 의 UNIQUE 가 보장
    }

    @Test
    void 내_글을_내가_열면_조회수가_오르지_않는다() {
        given(assembler.post(any(), eq(ME))).willReturn(org.mockito.Mockito.mock(PostResponse.class));
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(allBoardPost(10, ME)));

        boardService.detail(ME, 10L);

        verify(postViewRepository, never()).insertIfAbsent(anyLong(), anyLong(), any());
    }

    @Test
    void 채팅방_글은_조회수를_세지_않는다() {
        given(assembler.post(any(), eq(ME))).willReturn(org.mockito.Mockito.mock(PostResponse.class));
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, OTHER, ROOM)));

        assertThat(boardService.detail(ME, 10L).getViewCount()).isZero();
        verify(postViewRepository, never()).insertIfAbsent(anyLong(), anyLong(), any());
    }

    @Test
    void 전체_게시판_글에는_누구나_좋아요할_수_있다() {
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(allBoardPost(10, OTHER)));

        boardService.like(ME, 10L);

        verify(postLikeRepository).insertIfAbsent(10L, ME, NOW);
    }

    // ---------- 피드 커서 ----------

    @Test
    void 피드는_size_보다_하나_더_읽어서_다음_묶음_여부를_판단한다() {
        List<Post> found = LongStream.rangeClosed(1, 21).map(i -> 100 - i)
                .mapToObj(id -> post(id, OTHER, ROOM)).toList(); // 99 ~ 79, 21개
        given(postRepository.findStageFeed(ChatRooms.stage(ROOM).getId(), ROOM, ME, false, null, Limit.of(21))).willReturn(found);
        given(assembler.posts(any(), eq(ME), anyBoolean())).willReturn(List.of());

        FeedResponse feed = boardService.feed(ME, BoardRef.of(ChatRooms.stage(ROOM)), null, 20, false);

        assertThat(feed.getHasNext()).isTrue();
        assertThat(feed.getNextCursor()).isEqualTo(80L); // 20번째 글 id → 다음 요청은 id < 80
    }

    @Test
    void 마지막_묶음이면_다음_커서가_없다() {
        given(postRepository.findStageFeed(ChatRooms.stage(ROOM).getId(), ROOM, ME, false, 80L, Limit.of(21))).willReturn(List.of(post(79, OTHER, ROOM)));
        given(assembler.posts(any(), eq(ME), anyBoolean())).willReturn(List.of());

        FeedResponse feed = boardService.feed(ME, BoardRef.of(ChatRooms.stage(ROOM)), 80L, 20, false);

        assertThat(feed.getHasNext()).isFalse();
        assertThat(feed.getNextCursor()).isNull();
    }

    @Test
    void size_는_최대_50으로_제한된다() {
        assertThat(BoardService.pageSize(1000)).isEqualTo(50);
        assertThat(BoardService.pageSize(null)).isEqualTo(20);
        assertThat(BoardService.pageSize(0)).isEqualTo(20);
    }

    // ---------- 수정·삭제 권한 ----------

    @Test
    void 남의_글은_수정할_수_없다() {
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, OTHER, ROOM)));
        assertError(() -> boardService.edit(ME, 10L, null, "고침"), ErrorCode.NOT_AUTHOR);
    }

    @Test
    void 내_글을_수정하면_수정_시각이_남는다() {
        Post mine = post(10, ME, ROOM);
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(mine));

        boardService.edit(ME, 10L, null, "  고친 내용  ");

        assertThat(mine.getContent()).isEqualTo("고친 내용");
        assertThat(mine.getEditedAt()).isEqualTo(NOW);
    }

    @Test
    void 글을_고칠_때도_스포_필터를_건다() {
        Post mine = post(10, ME, ROOM);
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(mine));
        given(stageAnswerRepository.findAnswersByStageId(ROOM)).willReturn(List.of("등불"));

        assertError(() -> boardService.edit(ME, 10L, null, "사실 등.불"), ErrorCode.SPOILER_BLOCKED);
        assertThat(mine.getContent()).isEqualTo("글 10");
    }

    @Test
    void 남의_글은_삭제할_수_없지만_관리자는_어느_게시판_글이든_삭제할_수_있다() {
        Post others = post(10, OTHER, ROOM);
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(others));

        assertError(() -> boardService.delete(new AuthMember(ME, MemberRole.USER, MemberStatus.ACTIVE), 10L),
                ErrorCode.NOT_AUTHOR);

        boardService.delete(new AuthMember(99L, MemberRole.ADMIN, MemberStatus.ACTIVE), 10L);
        assertThat(others.isDeleted()).isTrue();
    }

    @Test
    void 지워진_글은_찾을_수_없다() {
        given(postRepository.findActiveById(10L)).willReturn(Optional.empty());
        assertError(() -> boardService.edit(ME, 10L, null, "고침"), ErrorCode.POST_NOT_FOUND);
    }

    // ---------- 좋아요 ----------

    @Test
    void 좋아요는_DB에서_한_번에_넣고_현재_개수를_돌려준다() {
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, OTHER, ROOM)));
        given(postLikeRepository.countByPostId(10L)).willReturn(3L);

        var response = boardService.like(ME, 10L);

        verify(postLikeRepository).insertIfAbsent(10L, ME, NOW);
        assertThat(response.getLiked()).isTrue();
        assertThat(response.getLikeCount()).isEqualTo(3L);
    }

    // ---------- 이벤트 (업적) ----------

    @Test
    void 좋아요를_새로_눌렀을_때만_글쓴이에게_좋아요_이벤트를_알린다() {
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, OTHER, ROOM)));
        given(postLikeRepository.insertIfAbsent(10L, ME, NOW)).willReturn(1, 0);

        boardService.like(ME, 10L);
        boardService.like(ME, 10L); // 이미 눌러 둔 것을 다시 보냄

        verify(events, org.mockito.Mockito.times(1)).publishEvent(new PostLikedEvent(OTHER, ME, NOW));
    }

    @Test
    void 글을_쓰면_글_이벤트를_알린다() {
        boardService.write(ME, BoardRef.of(ChatRooms.stage(ROOM)), null, "안녕");

        verify(events).publishEvent(new PostWrittenEvent(ME, NOW));
    }

    // ---------- 스포 필터 낱말 (V35) · 스포 포함 (PLAN.md 6-2) ----------

    @Test
    void 전체_게시판은_사건_퍼즐의_스포_필터_낱말로도_막는다() {
        given(spoilerWordRepository.findAllWords()).willReturn(List.of("예시낱말"));

        assertError(() -> boardService.write(ME, BoardRef.all(), "제목", "범인은 예시 낱말"), ErrorCode.SPOILER_BLOCKED);
        verify(postRepository, never()).save(any());
    }

    @Test
    void 함께_푸는_방은_아직_못_끝낸_사람의_글에_그_부의_낱말을_건다() {
        given(chatRoomRepository.hasStartedPuzzle(ME, ChatRooms.PUZZLE_THEME)).willReturn(true);
        given(spoilerWordRepository.findWords(ChatRooms.PUZZLE_THEME, 1)).willReturn(List.of("예시낱말"));

        assertError(() -> boardService.write(ME, BoardRef.of(ChatRooms.playing(ChatRooms.PUZZLE_THEME)), null, "예시낱말 맞죠?"),
                ErrorCode.SPOILER_BLOCKED);
        verify(postRepository, never()).save(any());
    }

    @Test
    void 함께_푸는_방에서_끝낸_사람의_글은_낱말을_걸지_않고_스포글이다() {
        given(chatRoomRepository.hasStartedPuzzle(ME, ChatRooms.PUZZLE_THEME)).willReturn(true);
        given(chatRoomRepository.hasClearedPuzzle(ME, ChatRooms.PUZZLE_THEME)).willReturn(true);
        lenient().when(spoilerWordRepository.findWords(ChatRooms.PUZZLE_THEME, 1)).thenReturn(List.of("예시낱말"));

        boardService.write(ME, BoardRef.of(ChatRooms.playing(ChatRooms.PUZZLE_THEME)), null, "예시낱말 였어요");

        assertThat(savedPost().isSpoiler()).isTrue();
    }

    @Test
    void 관리자_방은_테마의_모든_낱말과_단계_정답을_건다() {
        given(spoilerWordRepository.findThemeWords(ChatRooms.ESCAPE_THEME)).willReturn(List.of("둘째낱말"));
        given(stageAnswerRepository.findAnswersByTheme(ChatRooms.ESCAPE_THEME, null)).willReturn(List.of("등불"));
        ChatRoom anyone = ChatRooms.custom(ChatRooms.ESCAPE_THEME, ChatRoomAccess.ANYONE, 1);

        assertError(() -> boardService.write(ME, BoardRef.of(anyone), null, "둘째 낱말"), ErrorCode.SPOILER_BLOCKED);
        assertError(() -> boardService.write(ME, BoardRef.of(anyone), null, "등불이었어"), ErrorCode.SPOILER_BLOCKED);
    }

    @Test
    void 후기_방은_낱말을_걸지_않는다() {
        given(chatRoomRepository.hasClearedPuzzle(ME, ChatRooms.PUZZLE_THEME)).willReturn(true);

        boardService.write(ME, BoardRef.of(ChatRooms.puzzleReview()), null, "예시낱말 였네요");

        verify(spoilerWordRepository, never()).findWords(anyLong(), anyInt());
    }

    @Test
    void 스포_포함을_켜면_끝내기_전이라도_스포글로_저장하고_필터를_걸지_않는다() {
        given(chatRoomRepository.hasStartedPuzzle(ME, ChatRooms.PUZZLE_THEME)).willReturn(true);
        lenient().when(spoilerWordRepository.findWords(ChatRooms.PUZZLE_THEME, 1)).thenReturn(List.of("예시낱말"));

        boardService.write(ME, BoardRef.of(ChatRooms.playing(ChatRooms.PUZZLE_THEME)), null, "예시낱말 같아요", true);

        assertThat(savedPost().isSpoiler()).isTrue();
    }

    @Test
    void 단계_방에서도_스포_포함을_켜면_스포글이다() {
        lenient().when(stageAnswerRepository.findAnswersByStageId(ROOM)).thenReturn(List.of("등불"));

        boardService.write(ME, BoardRef.of(ChatRooms.stage(ROOM)), null, "등불 아닐까", true);

        assertThat(savedPost().isSpoiler()).isTrue();
    }

    @Test
    void 전체_게시판은_스포_포함을_무시하고_필터를_건다() {
        given(stageAnswerRepository.findAllAnswers()).willReturn(List.of("등불"));

        assertError(() -> boardService.write(ME, BoardRef.all(), "제목", "등불", true), ErrorCode.SPOILER_BLOCKED);
    }

    @Test
    void 끝내기_전에_쓴_글을_끝낸_뒤에_고치면_스포글로_올린다() {
        given(chatRoomRepository.hasStartedPuzzle(ME, ChatRooms.PUZZLE_THEME)).willReturn(true);
        given(chatRoomRepository.hasClearedPuzzle(ME, ChatRooms.PUZZLE_THEME)).willReturn(true);
        lenient().when(spoilerWordRepository.findWords(ChatRooms.PUZZLE_THEME, 1)).thenReturn(List.of("예시낱말"));
        Post mine = Post.writeToRoom(ChatRooms.playing(ChatRooms.PUZZLE_THEME), member(ME), "어렵네요", false);
        ReflectionTestUtils.setField(mine, "id", 10L);
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(mine));

        boardService.edit(ME, 10L, null, "답은 예시낱말");

        assertThat(mine.isSpoiler()).isTrue();
        assertThat(mine.getContent()).isEqualTo("답은 예시낱말");
    }

    @Test
    void 아직_못_끝낸_사람이_고칠_때는_낱말을_걸고_스포_포함을_켜면_스포글로_올린다() {
        given(chatRoomRepository.hasStartedPuzzle(ME, ChatRooms.PUZZLE_THEME)).willReturn(true);
        given(spoilerWordRepository.findWords(ChatRooms.PUZZLE_THEME, 1)).willReturn(List.of("예시낱말"));
        Post mine = Post.writeToRoom(ChatRooms.playing(ChatRooms.PUZZLE_THEME), member(ME), "어렵네요", false);
        ReflectionTestUtils.setField(mine, "id", 10L);
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(mine));

        assertError(() -> boardService.edit(ME, 10L, null, "예시낱말 인가"), ErrorCode.SPOILER_BLOCKED);
        assertThat(mine.isSpoiler()).isFalse();

        boardService.edit(ME, 10L, null, "예시낱말 인가", true);
        assertThat(mine.isSpoiler()).isTrue();
    }
}
