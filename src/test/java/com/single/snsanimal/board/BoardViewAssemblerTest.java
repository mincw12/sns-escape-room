package com.single.snsanimal.board;

import com.single.snsanimal.achievement.TitleLookup;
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
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class BoardViewAssemblerTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 24, 12, 0);

    @Mock StageProgressRepository stageProgressRepository;
    @Mock PostLikeRepository postLikeRepository;
    @Mock CommentRepository commentRepository;
    @Mock PostViewRepository postViewRepository;
    @Mock TitleLookup titleLookup;
    @Mock BoardAccessPolicy accessPolicy;

    private BoardViewAssembler assembler() {
        return new BoardViewAssembler(stageProgressRepository, postLikeRepository, commentRepository, postViewRepository,
                titleLookup, accessPolicy);
    }

    private static Stage stage(long id, int stageNo) {
        Stage stage = BeanUtils.instantiateClass(Stage.class);
        ReflectionTestUtils.setField(stage, "id", id);
        ReflectionTestUtils.setField(stage, "stageNo", stageNo);
        ReflectionTestUtils.setField(stage, "partNo", 1);
        return stage;
    }

    /** 단계의 채팅방 (방 id = 100 + 단계 id) */
    private static ChatRoom room(Stage stage) {
        ChatRoom room = ChatRoom.stage(ChatRooms.theme(ChatRooms.ESCAPE_THEME), stage);
        ReflectionTestUtils.setField(room, "id", 100 + stage.getId());
        return room;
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
        Post post = board == null ? Post.writeToAllBoard(author, "제목", "글") : Post.writeToRoom(room(board), author, "글", false);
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
    void 작성자_옆에는_지금_있는_단계를_보여준다() {
        Stage rat = stage(1, 1);
        Stage ox = stage(2, 2);
        Member author = member(1);
        // 1단계는 탈출, 지금은 2단계 → 순서가 가장 뒤인 방이 현재 방
        given(stageProgressRepository.findAllWithStageByMemberIds(any())).willReturn(List.of(
                progress(author, rat, StageProgressStatus.ESCAPED),
                progress(author, ox, StageProgressStatus.IN_PROGRESS)));

        PostResponse response = assembler().post(post(10, author, ox), 2L);

        assertThat(response.getAuthor().getStageNo()).isEqualTo(2);
        assertThat(response.getRoomId()).isEqualTo(102L);
    }

    @Test
    void 작성자_옆에_고른_칭호를_보여_주고_탈퇴한_회원은_칭호도_숨긴다() {
        Member author = member(1);
        Member gone = member(3);
        gone.withdraw();
        given(stageProgressRepository.findAllWithStageByMemberIds(any())).willReturn(List.of());
        given(titleLookup.titles(any())).willReturn(java.util.Map.of(1L, "1부 클리어", 3L, "첫 글"));

        List<PostResponse> posts = assembler().posts(List.of(post(10, author, null), post(11, gone, null)), 2L);

        assertThat(posts.get(0).getAuthor().getTitle()).isEqualTo("1부 클리어");
        assertThat(posts.get(1).getAuthor().getTitle()).isNull();
    }

    @Test
    void 부가_다르면_뒤_부의_방이_지금_방이다() {
        Stage part1Last = stage(7, 7);
        Stage part2First = stage(8, 1);
        ReflectionTestUtils.setField(part2First, "partNo", 2);
        Member author = member(1);
        // 1부 7단계는 탈출, 지금은 2부 1단계 → 단계 번호만 보면 7이 크지만 부가 먼저
        given(stageProgressRepository.findAllWithStageByMemberIds(any())).willReturn(List.of(
                progress(author, part1Last, StageProgressStatus.ESCAPED),
                progress(author, part2First, StageProgressStatus.IN_PROGRESS)));

        PostResponse response = assembler().post(post(10, author, null), 2L);

        assertThat(response.getAuthor().getStageNo()).isEqualTo(1);
    }

    @Test
    void 전체_게시판_글은_방_id가_없지만_작성자_단계는_보인다() {
        Stage rat = stage(1, 1);
        Member author = member(1);
        given(stageProgressRepository.findAllWithStageByMemberIds(any()))
                .willReturn(List.of(progress(author, rat, StageProgressStatus.IN_PROGRESS)));

        PostResponse response = assembler().post(post(10, author, null), 2L);

        assertThat(response.getRoomId()).isNull();
        assertThat(response.getAuthor().getStageNo()).isEqualTo(1);
    }

    @Test
    void 좋아요_수_댓글_수_내_좋아요_내_글_여부를_한_번에_붙인다() {
        Stage rat = stage(1, 1);
        Member me = member(1);
        Member other = member(2);
        given(stageProgressRepository.findAllWithStageByMemberIds(any())).willReturn(List.of(
                progress(me, rat, StageProgressStatus.IN_PROGRESS),
                progress(other, rat, StageProgressStatus.IN_PROGRESS)));
        given(postLikeRepository.countByPostIds(any())).willReturn(List.of(count(10, 3)));
        given(commentRepository.countByPostIds(any(), any(), anyBoolean())).willReturn(List.of(count(11, 2)));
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

    // ---------- 스포글 가림 · 숨김 표시 (PLAN.md 6-2, 5-5) ----------

    private static Post spoilerPost(long id, Member author, Stage board) {
        Post post = Post.writeToRoom(room(board), author, "깬 사람의 글", true);
        ReflectionTestUtils.setField(post, "id", id);
        ReflectionTestUtils.setField(post, "createdAt", NOW);
        return post;
    }

    @Test
    void 스포글은_그_단계를_못_깬_사람에게만_가린다() {
        Stage room = stage(3, 3);
        Member author = member(1);   // 깬 사람
        Member playing = member(2);  // 진행 중
        Member cleared = member(3);  // 깬 사람
        given(stageProgressRepository.findAllWithStageByMemberIds(any())).willReturn(List.of(
                progress(author, room, StageProgressStatus.ESCAPED),
                progress(playing, room, StageProgressStatus.IN_PROGRESS),
                progress(cleared, room, StageProgressStatus.ESCAPED)));

        PostResponse toPlaying = assembler().post(spoilerPost(10, author, room), 2L);
        PostResponse toCleared = assembler().post(spoilerPost(10, author, room), 3L);

        assertThat(toPlaying.getSpoiler()).isTrue();
        assertThat(toPlaying.getMasked()).isTrue();
        assertThat(toCleared.getMasked()).isFalse();
    }

    @Test
    void 머더_미스터리_후기_방_글은_진실_엔딩을_본_사람과_쓴_사람에게만_보이고_나머지는_가린다() {
        Member author = member(1);
        Post post = Post.writeToRoom(ChatRooms.mysteryReview(), author, "범인은…", true);
        ReflectionTestUtils.setField(post, "id", 20L);
        ReflectionTestUtils.setField(post, "createdAt", NOW);
        given(accessPolicy.hasSeenTruth(2L, ChatRooms.mysteryReview())).willReturn(false); // 증거 부족만 본 사람
        given(accessPolicy.hasSeenTruth(3L, ChatRooms.mysteryReview())).willReturn(true);  // 진실을 본 사람

        assertThat(assembler().post(post, 2L).getMasked()).isTrue();
        assertThat(assembler().post(post, 3L).getMasked()).isFalse();
        assertThat(assembler().post(post, 1L).getMasked()).isFalse(); // 쓴 사람 (진실을 못 봤어도)
        assertThat(assembler().post(post, 1L).getSpoiler()).isTrue();
    }

    @Test
    void 진행_중에_쓰고_깬_내_글에는_숨김_표시를_붙인다() {
        Stage room = stage(3, 3);
        Member me = member(1);
        given(stageProgressRepository.findAllWithStageByMemberIds(any()))
                .willReturn(List.of(progress(me, room, StageProgressStatus.ESCAPED)));

        PostResponse response = assembler().post(post(10, me, room), 1L);

        assertThat(response.getHiddenFromOthers()).isTrue();
        assertThat(response.getMasked()).isFalse();
    }

    @Test
    void 탈퇴한_작성자는_탈퇴한_회원으로_표시하고_id와_단계를_숨긴다() {
        Stage rat = stage(1, 1);
        Member author = member(1);
        author.withdraw();
        given(stageProgressRepository.findAllWithStageByMemberIds(any()))
                .willReturn(List.of(progress(author, rat, StageProgressStatus.IN_PROGRESS)));

        PostResponse response = assembler().post(post(10, author, null), 2L);

        assertThat(response.getAuthor().getNickname()).isEqualTo("탈퇴한 회원");
        assertThat(response.getAuthor().getMemberId()).isNull();
        assertThat(response.getAuthor().getStageNo()).isNull();
    }
}
