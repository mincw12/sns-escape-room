package com.single.snsanimal.board;

import com.single.snsanimal.board.dto.BoardResponse;
import com.single.snsanimal.board.dto.FeedResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.member.MemberStatus;
import com.single.snsanimal.stage.Stage;
import com.single.snsanimal.stage.StageProgress;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageProgressStatus;
import com.single.snsanimal.stage.StageAnswerRepository;
import com.single.snsanimal.stage.StageRepository;
import com.single.snsanimal.stage.StageType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.data.domain.Limit;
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
    /** 나와 OTHER 가 지금 같이 있는 방 */
    private static final long RAT_ROOM = 1L;
    /** 아무도 진행 중이 아닌 방 (탈출했거나 아직 못 간 방) */
    private static final long OX_ROOM = 2L;

    @Mock PostRepository postRepository;
    @Mock PostLikeRepository postLikeRepository;
    @Mock MemberRepository memberRepository;
    @Mock StageRepository stageRepository;
    @Mock StageProgressRepository stageProgressRepository;
    @Mock BoardViewAssembler assembler;
    @Mock StageAnswerRepository stageAnswerRepository;

    BoardService boardService;

    @BeforeEach
    void setUp() {
        boardService = new BoardService(postRepository, postLikeRepository, memberRepository, stageRepository,
                stageProgressRepository, new BoardAccessPolicy(stageProgressRepository),
                new SpoilerRuleFilter(stageAnswerRepository), assembler,
                Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL));
        // 기본: 나와 OTHER 모두 쥐의 방을 진행 중. 그 밖의 (회원, 방) 은 진행 중이 아니다 (mock 기본값 false)
        lenient().when(stageProgressRepository.existsByMemberIdAndStageIdAndStatus(ME, RAT_ROOM, StageProgressStatus.IN_PROGRESS))
                .thenReturn(true);
        lenient().when(stageProgressRepository.existsByMemberIdAndStageIdAndStatus(OTHER, RAT_ROOM, StageProgressStatus.IN_PROGRESS))
                .thenReturn(true);
        // 기본: 둘 다 1단계(튜토리얼)를 깼다 → 게시판이 열려 있다
        lenient().when(stageProgressRepository.hasClearedTutorial(ME)).thenReturn(true);
        lenient().when(stageProgressRepository.hasClearedTutorial(OTHER)).thenReturn(true);
    }

    // ---------- 스포 규칙 필터 (PLAN.md 7-1) ----------

    @Test
    void 전체_게시판은_모든_방의_정답으로_막고_저장하지_않는다() {
        given(stageAnswerRepository.findAllAnswers()).willReturn(List.of("등불", "계단"));

        assertError(() -> boardService.write(ME, null, "계 단 이었어"), ErrorCode.SPOILER_BLOCKED);
        verify(postRepository, never()).save(any());
    }

    @Test
    void 방_게시판은_그_방의_정답으로_막는다() {
        given(stageAnswerRepository.findAnswersByStageId(RAT_ROOM)).willReturn(List.of("등불"));

        assertError(() -> boardService.write(ME, RAT_ROOM, "ㄷㅂ 아닐까?"), ErrorCode.SPOILER_BLOCKED);
        verify(postRepository, never()).save(any());
    }

    @Test
    void 글을_고칠_때도_막는다() {
        Post post = post(10, ME, RAT_ROOM);
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post));
        given(stageAnswerRepository.findAnswersByStageId(RAT_ROOM)).willReturn(List.of("등불"));

        assertError(() -> boardService.edit(ME, 10L, "사실 등.불"), ErrorCode.SPOILER_BLOCKED);
        assertThat(post.getContent()).isEqualTo("글 10");
    }

    // ---------- 1단계를 깨기 전 잠금 (PLAN.md 5-4-1) ----------

    @Test
    void 튜토리얼을_깨기_전에는_전체_게시판도_막는다() {
        given(stageProgressRepository.hasClearedTutorial(ME)).willReturn(false);

        assertError(() -> boardService.feed(ME, null, null, null), ErrorCode.SNS_LOCKED);
        assertError(() -> boardService.myBoards(ME), ErrorCode.SNS_LOCKED);
    }

    private static Member member(long id) {
        Member member = Member.signup("user" + id, "user" + id + "@test.com", "hash", "user" + id);
        ReflectionTestUtils.setField(member, "id", id);
        ReflectionTestUtils.setField(member, "status", MemberStatus.ACTIVE);
        return member;
    }

    private static Stage stage(long id) {
        Stage stage = BeanUtils.instantiateClass(Stage.class);
        ReflectionTestUtils.setField(stage, "id", id);
        ReflectionTestUtils.setField(stage, "stageNo", (int) id);
        ReflectionTestUtils.setField(stage, "partNo", 1);
        ReflectionTestUtils.setField(stage, "stageType", StageType.PUZZLE);
        return stage;
    }

    private static Post post(long id, long authorId, long stageId) {
        Post post = Post.write(stage(stageId), member(authorId), "글 " + id);
        ReflectionTestUtils.setField(post, "id", id);
        return post;
    }

    private static Post allBoardPost(long id, long authorId) {
        Post post = Post.writeToAllBoard(member(authorId), "전체 글 " + id);
        ReflectionTestUtils.setField(post, "id", id);
        return post;
    }

    private void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    // ---------- 게시판 목록 ----------

    @Test
    void 게시판_목록은_전체_게시판_다음에_지금_있는_방() {
        given(stageProgressRepository.findInProgressWithStage(ME))
                .willReturn(Optional.of(StageProgress.start(member(ME), stage(RAT_ROOM), NOW)));

        List<BoardResponse> boards = boardService.myBoards(ME);

        assertThat(boards).extracting(BoardResponse::getType).containsExactly("ALL", "STAGE");
        assertThat(boards.get(0).getStage()).isNull();
        assertThat(boards.get(1).getStage().getStageNo()).isEqualTo(1);
    }

    @Test
    void 모든_방을_탈출했으면_전체_게시판만_남는다() {
        given(stageProgressRepository.findInProgressWithStage(ME)).willReturn(Optional.empty());

        assertThat(boardService.myBoards(ME)).extracting(BoardResponse::getType).containsExactly("ALL");
    }

    // ---------- 방 게시판 접근 제어 ----------

    @Test
    void 지금_있는_방이_아니면_탈출한_방이든_아직_못_간_방이든_피드도_글쓰기도_막힌다() {
        assertError(() -> boardService.feed(ME, OX_ROOM, null, null), ErrorCode.BOARD_ACCESS_DENIED);
        assertError(() -> boardService.write(ME, OX_ROOM, "안녕"), ErrorCode.BOARD_ACCESS_DENIED);
        verify(postRepository, never()).save(any());
    }

    @Test
    void 다른_방_게시판_글은_id를_알아도_좋아요할_수_없다() {
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, OTHER, OX_ROOM)));

        assertError(() -> boardService.like(ME, 10L), ErrorCode.BOARD_ACCESS_DENIED);
        verify(postLikeRepository, never()).insertIfAbsent(anyLong(), anyLong(), any());
    }

    @Test
    void 작성자가_탈출해서_숨겨진_글은_같은_방에_있어도_없는_글로_취급한다() {
        long escapedAuthor = 3L; // 쥐의 방을 이미 탈출 (진행 중 아님)
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, escapedAuthor, RAT_ROOM)));

        assertError(() -> boardService.like(ME, 10L), ErrorCode.POST_NOT_FOUND);
        verify(postLikeRepository, never()).insertIfAbsent(anyLong(), anyLong(), any());
    }

    // ---------- 전체 게시판 ----------

    @Test
    void 전체_게시판은_방_진행_검사_없이_읽고_쓸_수_있다() {
        given(postRepository.findAllBoardFeed(eq(null), eq(Limit.of(21)))).willReturn(List.of(allBoardPost(1, OTHER)));
        given(postRepository.save(any())).willAnswer(invocation -> invocation.getArgument(0));
        given(assembler.posts(any(), eq(ME))).willReturn(List.of());

        boardService.feed(ME, null, null, 20);
        boardService.write(ME, null, "모두 안녕");

        verify(stageProgressRepository, never()).existsByMemberIdAndStageIdAndStatus(anyLong(), anyLong(), any());
        verify(postRepository, never()).findFeed(any(), any(), any());
        verify(postRepository).save(argThat(Post::isAllBoard));
    }

    @Test
    void 전체_게시판_글에는_누구나_좋아요할_수_있다() {
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(allBoardPost(10, OTHER)));

        boardService.like(ME, 10L);

        verify(postLikeRepository).insertIfAbsent(10L, ME, NOW);
        verify(stageProgressRepository, never()).existsByMemberIdAndStageIdAndStatus(anyLong(), anyLong(), any());
    }

    // ---------- 피드 커서 ----------

    @Test
    void 피드는_size_보다_하나_더_읽어서_다음_묶음_여부를_판단한다() {
        List<Post> found = LongStream.rangeClosed(1, 21).map(i -> 100 - i)
                .mapToObj(id -> post(id, OTHER, RAT_ROOM)).toList(); // 99 ~ 79, 21개
        given(postRepository.findFeed(eq(RAT_ROOM), eq(null), eq(Limit.of(21)))).willReturn(found);
        given(assembler.posts(any(), eq(ME))).willReturn(List.of());

        FeedResponse feed = boardService.feed(ME, RAT_ROOM, null, 20);

        assertThat(feed.getHasNext()).isTrue();
        assertThat(feed.getNextCursor()).isEqualTo(80L); // 20번째 글 id → 다음 요청은 id < 80
    }

    @Test
    void 마지막_묶음이면_다음_커서가_없다() {
        given(postRepository.findFeed(eq(RAT_ROOM), eq(80L), eq(Limit.of(21)))).willReturn(List.of(post(79, OTHER, RAT_ROOM)));
        given(assembler.posts(any(), eq(ME))).willReturn(List.of());

        FeedResponse feed = boardService.feed(ME, RAT_ROOM, 80L, 20);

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
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, OTHER, RAT_ROOM)));
        assertError(() -> boardService.edit(ME, 10L, "고침"), ErrorCode.NOT_AUTHOR);
    }

    @Test
    void 내_글을_수정하면_수정_시각이_남는다() {
        Post mine = post(10, ME, RAT_ROOM);
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(mine));

        boardService.edit(ME, 10L, "  고친 내용  ");

        assertThat(mine.getContent()).isEqualTo("고친 내용");
        assertThat(mine.getEditedAt()).isEqualTo(NOW);
    }

    @Test
    void 남의_글은_삭제할_수_없지만_관리자는_어느_게시판_글이든_삭제할_수_있다() {
        Post others = post(10, OTHER, RAT_ROOM);
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(others));

        assertError(() -> boardService.delete(new AuthMember(ME, MemberRole.USER, MemberStatus.ACTIVE), 10L),
                ErrorCode.NOT_AUTHOR);

        boardService.delete(new AuthMember(99L, MemberRole.ADMIN, MemberStatus.ACTIVE), 10L);
        assertThat(others.isDeleted()).isTrue();
    }

    @Test
    void 지워진_글은_찾을_수_없다() {
        given(postRepository.findActiveById(10L)).willReturn(Optional.empty());
        assertError(() -> boardService.edit(ME, 10L, "고침"), ErrorCode.POST_NOT_FOUND);
    }

    // ---------- 좋아요 ----------

    @Test
    void 좋아요는_DB에서_한_번에_넣고_현재_개수를_돌려준다() {
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, OTHER, RAT_ROOM)));
        given(postLikeRepository.countByPostId(10L)).willReturn(3L);

        var response = boardService.like(ME, 10L);

        verify(postLikeRepository).insertIfAbsent(10L, ME, NOW);
        assertThat(response.getLiked()).isTrue();
        assertThat(response.getLikeCount()).isEqualTo(3L);
    }
}
