package com.single.snsanimal.board;

import com.single.snsanimal.animal.Animal;
import com.single.snsanimal.animal.AnimalRepository;
import com.single.snsanimal.board.dto.FeedResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberAnimalRepository;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.member.MemberStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BoardServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 20, 12, 0);
    private static final long ME = 1L;
    private static final long OTHER = 2L;
    private static final long CAT = 5L;

    @Mock PostRepository postRepository;
    @Mock PostLikeRepository postLikeRepository;
    @Mock MemberRepository memberRepository;
    @Mock MemberAnimalRepository memberAnimalRepository;
    @Mock AnimalRepository animalRepository;
    @Mock BoardViewAssembler assembler;

    BoardService boardService;

    @BeforeEach
    void setUp() {
        boardService = new BoardService(postRepository, postLikeRepository, memberRepository, memberAnimalRepository,
                animalRepository, new BoardAccessPolicy(memberAnimalRepository), assembler,
                Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL));
        // 기본: 나는 고양이 게시판에 들어갈 수 있다
        lenient().when(memberAnimalRepository.existsByMemberIdAndAnimalId(ME, CAT)).thenReturn(true);
    }

    private static Member member(long id) {
        Member member = Member.signup("user" + id, "user" + id + "@test.com", "hash", "user" + id);
        ReflectionTestUtils.setField(member, "id", id);
        ReflectionTestUtils.setField(member, "status", MemberStatus.ACTIVE);
        return member;
    }

    private static Animal animal(long id) {
        Animal animal = (Animal) org.springframework.beans.BeanUtils.instantiateClass(Animal.class);
        ReflectionTestUtils.setField(animal, "id", id);
        return animal;
    }

    private static Post post(long id, long authorId, long animalId) {
        Post post = Post.write(animal(animalId), member(authorId), "글 " + id);
        ReflectionTestUtils.setField(post, "id", id);
        return post;
    }

    private void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    // ---------- 접근 제어 ----------

    @Test
    void 가지지_않은_동물의_게시판은_피드도_글쓰기도_막힌다() {
        given(memberAnimalRepository.existsByMemberIdAndAnimalId(ME, 1L)).willReturn(false);

        assertError(() -> boardService.feed(ME, 1L, null, null), ErrorCode.BOARD_ACCESS_DENIED);
        assertError(() -> boardService.write(ME, 1L, "안녕"), ErrorCode.BOARD_ACCESS_DENIED);
        verify(postRepository, never()).save(any());
    }

    @Test
    void 남의_동물_게시판_글은_id를_알아도_좋아요할_수_없다() {
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, OTHER, 1L)));
        given(memberAnimalRepository.existsByMemberIdAndAnimalId(ME, 1L)).willReturn(false);

        assertError(() -> boardService.like(ME, 10L), ErrorCode.BOARD_ACCESS_DENIED);
        verify(postLikeRepository, never()).insertIfAbsent(anyLong(), anyLong(), any());
    }

    // ---------- 전체 게시판 ----------

    private static Post allBoardPost(long id, long authorId) {
        Post post = Post.writeToAllBoard(member(authorId), "전체 글 " + id);
        ReflectionTestUtils.setField(post, "id", id);
        return post;
    }

    @Test
    void 게시판_목록의_첫_탭은_전체_게시판이고_그다음_내_동물() {
        given(memberAnimalRepository.findAllWithAnimalByMemberId(ME)).willReturn(List.of(
                com.single.snsanimal.member.MemberAnimal.main(member(ME), catAnimal(), NOW)));

        var boards = boardService.myBoards(ME);

        assertThat(boards).extracting("type").containsExactly("ALL", "ANIMAL");
        assertThat(boards.get(0).getAnimal()).isNull();
        assertThat(boards.get(1).getMain()).isTrue();
    }

    @Test
    void 전체_게시판은_동물_보유_검사_없이_읽고_쓸_수_있다() {
        given(postRepository.findAllBoardFeed(eq(null), eq(Limit.of(21)))).willReturn(List.of(allBoardPost(1, OTHER)));
        given(postRepository.save(any())).willAnswer(invocation -> invocation.getArgument(0));
        given(assembler.posts(any(), eq(ME))).willReturn(List.of());

        boardService.feed(ME, null, null, 20);
        boardService.write(ME, null, "모두 안녕");

        verify(memberAnimalRepository, never()).existsByMemberIdAndAnimalId(anyLong(), anyLong());
        verify(postRepository, never()).findFeed(any(), any(), any());
        verify(postRepository).save(org.mockito.ArgumentMatchers.argThat(Post::isAllBoard));
    }

    @Test
    void 전체_게시판_글에는_누구나_좋아요할_수_있다() {
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(allBoardPost(10, OTHER)));

        boardService.like(ME, 10L);

        verify(postLikeRepository).insertIfAbsent(10L, ME, NOW);
        verify(memberAnimalRepository, never()).existsByMemberIdAndAnimalId(anyLong(), anyLong());
    }

    private static Animal catAnimal() {
        Animal cat = animal(CAT);
        ReflectionTestUtils.setField(cat, "code", "CAT");
        ReflectionTestUtils.setField(cat, "name", "고양이");
        ReflectionTestUtils.setField(cat, "description", "내 기분과 페이스대로 사는 마이웨이");
        return cat;
    }

    // ---------- 피드 커서 ----------

    @Test
    void 피드는_size_보다_하나_더_읽어서_다음_묶음_여부를_판단한다() {
        List<Post> found = LongStream.rangeClosed(1, 21).map(i -> 100 - i)
                .mapToObj(id -> post(id, OTHER, CAT)).toList(); // 99 ~ 79, 21개
        given(postRepository.findFeed(eq(CAT), eq(null), eq(Limit.of(21)))).willReturn(found);
        given(assembler.posts(any(), eq(ME))).willReturn(List.of());

        FeedResponse feed = boardService.feed(ME, CAT, null, 20);

        assertThat(feed.getHasNext()).isTrue();
        assertThat(feed.getNextCursor()).isEqualTo(80L); // 20번째 글 id → 다음 요청은 id < 80
    }

    @Test
    void 마지막_묶음이면_다음_커서가_없다() {
        given(postRepository.findFeed(eq(CAT), eq(80L), eq(Limit.of(21)))).willReturn(List.of(post(79, OTHER, CAT)));
        given(assembler.posts(any(), eq(ME))).willReturn(List.of());

        FeedResponse feed = boardService.feed(ME, CAT, 80L, 20);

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
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, OTHER, CAT)));
        assertError(() -> boardService.edit(ME, 10L, "고침"), ErrorCode.NOT_AUTHOR);
    }

    @Test
    void 내_글을_수정하면_수정_시각이_남는다() {
        Post mine = post(10, ME, CAT);
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(mine));

        boardService.edit(ME, 10L, "  고친 내용  ");

        assertThat(mine.getContent()).isEqualTo("고친 내용");
        assertThat(mine.getEditedAt()).isEqualTo(NOW);
    }

    @Test
    void 남의_글은_삭제할_수_없지만_관리자는_어느_게시판_글이든_삭제할_수_있다() {
        Post others = post(10, OTHER, 1L);
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(others));
        given(memberAnimalRepository.existsByMemberIdAndAnimalId(ME, 1L)).willReturn(true);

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
        given(postRepository.findActiveById(10L)).willReturn(Optional.of(post(10, OTHER, CAT)));
        given(postLikeRepository.countByPostId(10L)).willReturn(3L);

        var response = boardService.like(ME, 10L);

        verify(postLikeRepository).insertIfAbsent(10L, ME, NOW);
        assertThat(response.getLiked()).isTrue();
        assertThat(response.getLikeCount()).isEqualTo(3L);
    }
}
