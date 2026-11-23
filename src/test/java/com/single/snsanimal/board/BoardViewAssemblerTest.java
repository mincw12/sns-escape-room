package com.single.snsanimal.board;

import com.single.snsanimal.board.dto.PostResponse;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberStatus;
import com.single.snsanimal.stage.Stage;
import com.single.snsanimal.stage.StageProgress;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageProgressStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class BoardViewAssemblerTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 24, 12, 0);

    @Mock StageProgressRepository stageProgressRepository;
    @Mock PostLikeRepository postLikeRepository;
    @Mock CommentRepository commentRepository;

    private BoardViewAssembler assembler() {
        return new BoardViewAssembler(stageProgressRepository, postLikeRepository, commentRepository);
    }

    private static Stage stage(long id, int stageNo, String code) {
        Stage stage = BeanUtils.instantiateClass(Stage.class);
        ReflectionTestUtils.setField(stage, "id", id);
        ReflectionTestUtils.setField(stage, "stageNo", stageNo);
        ReflectionTestUtils.setField(stage, "animalCode", code);
        return stage;
    }

    private static Member member(long id) {
        Member member = Member.signup("user" + id, "user" + id + "@test.com", "hash", "user" + id);
        ReflectionTestUtils.setField(member, "id", id);
        ReflectionTestUtils.setField(member, "status", MemberStatus.ACTIVE);
        return member;
    }

    private static StageProgress progress(Member member, Stage stage, StageProgressStatus status) {
        StageProgress progress = StageProgress.start(member, stage, NOW);
        ReflectionTestUtils.setField(progress, "status", status);
        return progress;
    }

    private static Post post(long id, Member author, Stage board) {
        Post post = board == null ? Post.writeToAllBoard(author, "글") : Post.write(board, author, "글");
        ReflectionTestUtils.setField(post, "id", id);
        // 실제로는 저장할 때 JPA Auditing 이 채우는 값
        ReflectionTestUtils.setField(post, "createdAt", NOW);
        return post;
    }

    private static PostCount count(long postId, long total) {
        return new PostCount() {
            public Long getPostId() { return postId; }
            public long getTotal() { return total; }
        };
    }

    @Test
    void 작성자_아이콘은_지금_있는_방의_동물이다() {
        Stage rat = stage(1, 1, "RAT");
        Stage ox = stage(2, 2, "OX");
        Member author = member(1);
        // 쥐의 방은 탈출, 지금은 소의 방 → 단계 번호가 가장 큰 방이 현재 방
        given(stageProgressRepository.findAllWithStageByMemberIds(any())).willReturn(List.of(
                progress(author, rat, StageProgressStatus.ESCAPED),
                progress(author, ox, StageProgressStatus.IN_PROGRESS)));

        PostResponse response = assembler().post(post(10, author, ox), 2L);

        assertThat(response.getAuthor().getStageAnimalCode()).isEqualTo("OX");
        assertThat(response.getStageId()).isEqualTo(2L);
    }

    @Test
    void 전체_게시판_글은_방_id가_없지만_작성자_동물은_보인다() {
        Stage rat = stage(1, 1, "RAT");
        Member author = member(1);
        given(stageProgressRepository.findAllWithStageByMemberIds(any()))
                .willReturn(List.of(progress(author, rat, StageProgressStatus.IN_PROGRESS)));

        PostResponse response = assembler().post(post(10, author, null), 2L);

        assertThat(response.getStageId()).isNull();
        assertThat(response.getAuthor().getStageAnimalCode()).isEqualTo("RAT");
    }

    @Test
    void 좋아요_수_댓글_수_내_좋아요_내_글_여부를_한_번에_붙인다() {
        Stage rat = stage(1, 1, "RAT");
        Member me = member(1);
        Member other = member(2);
        given(stageProgressRepository.findAllWithStageByMemberIds(any())).willReturn(List.of(
                progress(me, rat, StageProgressStatus.IN_PROGRESS),
                progress(other, rat, StageProgressStatus.IN_PROGRESS)));
        given(postLikeRepository.countByPostIds(any())).willReturn(List.of(count(10, 3)));
        given(commentRepository.countByPostIds(any())).willReturn(List.of(count(11, 2)));
        given(postLikeRepository.findLikedPostIds(anyLong(), any())).willReturn(List.of(10L));

        List<PostResponse> responses = assembler().posts(List.of(post(10, other, rat), post(11, me, rat)), 1L);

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
    void 탈퇴한_작성자는_탈퇴한_회원으로_표시하고_id와_동물을_숨긴다() {
        Stage rat = stage(1, 1, "RAT");
        Member author = member(1);
        author.withdraw();
        given(stageProgressRepository.findAllWithStageByMemberIds(any()))
                .willReturn(List.of(progress(author, rat, StageProgressStatus.IN_PROGRESS)));

        PostResponse response = assembler().post(post(10, author, null), 2L);

        assertThat(response.getAuthor().getNickname()).isEqualTo("탈퇴한 회원");
        assertThat(response.getAuthor().getMemberId()).isNull();
        assertThat(response.getAuthor().getStageAnimalCode()).isNull();
    }
}
