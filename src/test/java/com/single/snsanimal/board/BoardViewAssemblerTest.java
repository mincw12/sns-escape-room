package com.single.snsanimal.board;

import com.single.snsanimal.animal.Animal;
import com.single.snsanimal.board.dto.PostResponse;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberProfile;
import com.single.snsanimal.member.MemberProfileRepository;
import com.single.snsanimal.member.MemberStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class BoardViewAssemblerTest {

    @Mock MemberProfileRepository memberProfileRepository;
    @Mock PostLikeRepository postLikeRepository;
    @Mock CommentRepository commentRepository;

    private static Animal animal(long id, String code) {
        Animal animal = BeanUtils.instantiateClass(Animal.class);
        ReflectionTestUtils.setField(animal, "id", id);
        ReflectionTestUtils.setField(animal, "code", code);
        return animal;
    }

    private static Member member(long id) {
        Member member = Member.signup("user" + id, "user" + id + "@test.com", "hash", "user" + id);
        ReflectionTestUtils.setField(member, "id", id);
        ReflectionTestUtils.setField(member, "status", MemberStatus.ACTIVE);
        return member;
    }

    private static MemberProfile profile(Member member, Animal main) {
        MemberProfile profile = MemberProfile.create(member, main);
        ReflectionTestUtils.setField(profile, "memberId", member.getId());
        return profile;
    }

    private static Post post(long id, Member author, Animal board) {
        Post post = Post.write(board, author, "글");
        ReflectionTestUtils.setField(post, "id", id);
        // 실제로는 저장할 때 JPA Auditing 이 채우는 값
        ReflectionTestUtils.setField(post, "createdAt", java.time.LocalDateTime.of(2026, 11, 20, 12, 0));
        return post;
    }

    private static PostCount count(long postId, long total) {
        return new PostCount() {
            public Long getPostId() { return postId; }
            public long getTotal() { return total; }
        };
    }

    @Test
    void 메인_동물_게시판에_쓴_글은_MAIN_서브_게시판에_쓴_글은_SUB() {
        Animal cat = animal(5, "CAT");
        Animal rabbit = animal(6, "RABBIT");
        Member author = member(1);
        given(memberProfileRepository.findAllWithAnimalByIds(any())).willReturn(List.of(profile(author, cat)));

        List<PostResponse> responses = new BoardViewAssembler(memberProfileRepository, postLikeRepository, commentRepository)
                .posts(List.of(post(10, author, cat), post(11, author, rabbit)), 2L);

        assertThat(responses).extracting(PostResponse::getBadge).containsExactly("MAIN", "SUB");
        assertThat(responses.get(0).getAuthor().getMainAnimalCode()).isEqualTo("CAT");
    }

    @Test
    void 전체_게시판_글은_ALL이고_게시판_id는_없지만_작성자_메인_동물은_보인다() {
        Animal tiger = animal(1, "TIGER");
        Member author = member(1);
        given(memberProfileRepository.findAllWithAnimalByIds(any())).willReturn(List.of(profile(author, tiger)));
        Post post = Post.writeToAllBoard(author, "모두 안녕");
        ReflectionTestUtils.setField(post, "id", 10L);
        ReflectionTestUtils.setField(post, "createdAt", java.time.LocalDateTime.of(2026, 11, 20, 12, 0));

        PostResponse response = new BoardViewAssembler(memberProfileRepository, postLikeRepository, commentRepository)
                .post(post, 2L);

        assertThat(response.getBadge()).isEqualTo("ALL");
        assertThat(response.getAnimalId()).isNull();
        assertThat(response.getAuthor().getMainAnimalCode()).isEqualTo("TIGER");
    }

    @Test
    void 좋아요_수_댓글_수_내_좋아요_내_글_여부를_한_번에_붙인다() {
        Animal cat = animal(5, "CAT");
        Member me = member(1);
        Member other = member(2);
        given(memberProfileRepository.findAllWithAnimalByIds(any()))
                .willReturn(List.of(profile(me, cat), profile(other, cat)));
        given(postLikeRepository.countByPostIds(any())).willReturn(List.of(count(10, 3)));
        given(commentRepository.countByPostIds(any())).willReturn(List.of(count(11, 2)));
        given(postLikeRepository.findLikedPostIds(anyLong(), any())).willReturn(List.of(10L));

        List<PostResponse> responses = new BoardViewAssembler(memberProfileRepository, postLikeRepository, commentRepository)
                .posts(List.of(post(10, other, cat), post(11, me, cat)), 1L);

        PostResponse first = responses.get(0);
        assertThat(first.getLikeCount()).isEqualTo(3);
        assertThat(first.getCommentCount()).isZero();
        assertThat(first.getLikedByMe()).isTrue();
        assertThat(first.getMine()).isFalse();

        PostResponse second = responses.get(1);
        assertThat(second.getLikeCount()).isZero();
        assertThat(second.getCommentCount()).isEqualTo(2);
        assertThat(second.getLikedByMe()).isFalse();
        assertThat(second.getMine()).isTrue();
    }

    @Test
    void 탈퇴한_작성자는_탈퇴한_회원으로_표시하고_id를_숨긴다() {
        Animal cat = animal(5, "CAT");
        Member author = member(1);
        author.withdraw();
        given(memberProfileRepository.findAllWithAnimalByIds(any())).willReturn(List.of(profile(author, cat)));

        PostResponse response = new BoardViewAssembler(memberProfileRepository, postLikeRepository, commentRepository)
                .post(post(10, author, cat), 2L);

        assertThat(response.getAuthor().getNickname()).isEqualTo("탈퇴한 회원");
        assertThat(response.getAuthor().getMemberId()).isNull();
    }
}
