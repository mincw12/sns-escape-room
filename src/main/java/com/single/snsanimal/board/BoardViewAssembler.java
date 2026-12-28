package com.single.snsanimal.board;

import com.single.snsanimal.achievement.TitleLookup;
import com.single.snsanimal.board.dto.AuthorResponse;
import com.single.snsanimal.board.dto.CommentResponse;
import com.single.snsanimal.board.dto.PostResponse;
import com.single.snsanimal.board.dto.PostSummaryResponse;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.stage.Stage;
import com.single.snsanimal.stage.StageProgress;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageProgressStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;

/**
 * 글·댓글 엔티티 → 응답 변환. 화면에 필요한 부가 정보(작성자의 지금 단계, 스포 가림·숨김 표시, 좋아요 수, 댓글 수,
 * 내가 좋아요했는지)를 글마다 따로 조회하지 않고 "한 페이지 분량을 쿼리 한 번씩" 으로 모아서 붙인다 (N+1 방지).
 * 피드 20개 기준: 글 1번 + 작성자·나의 진행 1번 + 작성자 칭호 1번 + 좋아요 수 1번 + 댓글 수 1번 + 내 좋아요 1번 = 쿼리 6번 (글 개수와 무관)
 *
 * 싱글톤 Bean 이므로 요청별 값은 필드에 두지 않고 지역 변수로만 다룬다 (동시 요청끼리 섞이지 않게).
 */
@Component
@RequiredArgsConstructor
public class BoardViewAssembler {

    static final String WITHDRAWN_NICKNAME = "탈퇴한 회원";

    private final StageProgressRepository stageProgressRepository;
    private final PostLikeRepository postLikeRepository;
    private final CommentRepository commentRepository;
    private final PostViewRepository postViewRepository;
    private final TitleLookup titleLookup;
    private final BoardAccessPolicy accessPolicy;

    public List<PostResponse> posts(List<Post> posts, Long viewerId) {
        return posts(posts, viewerId, false);
    }

    /** @param hideSpoilers '스포글 숨기기'가 켜져 있으면 댓글 수에서도 스포 댓글을 뺀다 (댓글 목록과 맞춘다) */
    public List<PostResponse> posts(List<Post> posts, Long viewerId, boolean hideSpoilers) {
        if (posts.isEmpty()) {
            return List.of();
        }
        List<Long> postIds = posts.stream().map(Post::getId).toList();
        Progresses progresses = progresses(posts.stream().map(p -> p.getMember().getId()).toList(), viewerId);
        Map<Long, Long> likeCounts = toMap(postLikeRepository.countByPostIds(postIds));
        Map<Long, Long> commentCounts = toMap(commentRepository.countByPostIds(postIds, viewerId, hideSpoilers));
        Set<Long> liked = new HashSet<>(postLikeRepository.findLikedPostIds(viewerId, postIds));
        Set<Long> truth = answerKnown(posts.stream().filter(Post::isSpoiler).map(Post::getRoom).toList(), viewerId);

        return posts.stream().map(post -> {
            Long authorId = post.getMember().getId();
            Long stageId = post.getBoardStageId();
            boolean mine = authorId.equals(viewerId);
            return new PostResponse(
                    post.getId(),
                    post.getRoom() == null ? null : post.getRoom().getId(),
                    author(post.getMember(), progresses),
                    post.getTitle(),
                    post.getContent(),
                    post.getCreatedAt(),
                    post.getEditedAt(),
                    likeCounts.getOrDefault(post.getId(), 0L),
                    commentCounts.getOrDefault(post.getId(), 0L),
                    liked.contains(post.getId()),
                    mine,
                    post.isSpoiler(),
                    progresses.masked(post.isSpoiler(), stageId, viewerId)
                            || roomMasked(post.isSpoiler(), post.getRoom(), mine, truth),
                    mine && progresses.hidden(post.isSpoiler(), stageId, authorId));
        }).toList();
    }

    public PostResponse post(Post post, Long viewerId) {
        return posts(List.of(post), viewerId).get(0);
    }

    /**
     * 전체 게시판 목록 줄 (제목 [댓글 수] · 작성자 · 작성일 · 조회수). 본문·좋아요는 담지 않는다.
     * 한 페이지 기준: 작성자 진행 1번 + 댓글 수 1번 + 조회수 1번 (글 개수와 무관).
     * 전체 게시판 글에는 스포글·숨김이 없어서 가림 계산은 하지 않는다
     */
    public List<PostSummaryResponse> summaries(List<Post> posts, Long viewerId) {
        if (posts.isEmpty()) {
            return List.of();
        }
        List<Long> postIds = posts.stream().map(Post::getId).toList();
        Progresses progresses = progresses(posts.stream().map(p -> p.getMember().getId()).toList(), viewerId);
        Map<Long, Long> commentCounts = toMap(commentRepository.countByPostIds(postIds, viewerId, false));
        Map<Long, Long> viewCounts = toMap(postViewRepository.countByPostIds(postIds));
        return posts.stream().map(post -> new PostSummaryResponse(
                post.getId(),
                post.getTitle(),
                author(post.getMember(), progresses),
                commentCounts.getOrDefault(post.getId(), 0L),
                viewCounts.getOrDefault(post.getId(), 0L),
                post.getCreatedAt(),
                post.isWrittenBy(viewerId))).toList();
    }

    public List<CommentResponse> comments(List<Comment> comments, Long viewerId) {
        if (comments.isEmpty()) {
            return List.of();
        }
        Progresses progresses = progresses(comments.stream().map(c -> c.getMember().getId()).toList(), viewerId);
        Set<Long> truth = answerKnown(comments.stream().filter(Comment::isSpoiler).map(c -> c.getPost().getRoom()).toList(), viewerId);
        return comments.stream().map(comment -> {
            Long authorId = comment.getMember().getId();
            Long stageId = comment.getPost().getBoardStageId();
            boolean mine = authorId.equals(viewerId);
            return new CommentResponse(
                    comment.getId(),
                    author(comment.getMember(), progresses),
                    comment.getContent(),
                    comment.getCreatedAt(),
                    mine,
                    comment.isSpoiler(),
                    progresses.masked(comment.isSpoiler(), stageId, viewerId)
                            || roomMasked(comment.isSpoiler(), comment.getPost().getRoom(), mine, truth),
                    mine && progresses.hidden(comment.isSpoiler(), stageId, authorId),
                    comment.getParentId());
        }).toList();
    }

    public CommentResponse comment(Comment comment, Long viewerId) {
        return comments(List.of(comment), viewerId).get(0);
    }

    // ---------------------------------------------------------------------

    /**
     * 스포글이 있는 채팅방(단계 방 제외) 중 보는 사람이 답을 아는 방들 (BoardAccessPolicy.knowsAnswer).
     * 스포글이 없으면 쿼리 없음, 방마다 한 번. 단계 방의 가림은 진행 기록으로 따로 계산한다 (Progresses)
     */
    private Set<Long> answerKnown(List<ChatRoom> spoilerRooms, Long viewerId) {
        Map<Long, ChatRoom> rooms = new HashMap<>();
        spoilerRooms.stream().filter(room -> room != null && !room.isStage())
                .forEach(room -> rooms.putIfAbsent(room.getId(), room));
        Set<Long> known = new HashSet<>();
        rooms.values().stream()
                .filter(room -> accessPolicy.knowsAnswer(viewerId, room))
                .forEach(room -> known.add(room.getId()));
        return known;
    }

    /** 단계 방이 아닌 채팅방의 스포글: 내 글이 아니고 답을 아직 모르면 가린다 (단계 방은 Progresses.masked) */
    private static boolean roomMasked(boolean spoiler, ChatRoom room, boolean mine, Set<Long> known) {
        return spoiler && room != null && !room.isStage() && !mine && !known.contains(room.getId());
    }

    /** 탈퇴한 작성자는 이름·id·칭호를 숨기고 "탈퇴한 회원" 으로 표시 (PLAN.md 4장) */
    private static AuthorResponse author(Member member, Progresses progresses) {
        if (member.isWithdrawn()) {
            return new AuthorResponse(null, WITHDRAWN_NICKNAME, null, null);
        }
        Stage currentStage = progresses.latest.get(member.getId());
        return new AuthorResponse(member.getId(), member.getNickname(),
                currentStage != null ? currentStage.getStageNo() : null,
                progresses.titles.get(member.getId()));
    }

    /**
     * 작성자들과 보는 사람의 진행 기록 (쿼리 한 번).
     * latest = 회원 id → 지금 있는 방. 방은 앞으로만 진행하므로 (부, 단계) 순서가 가장 뒤인 방
     * (모든 방을 탈출했으면 마지막으로 탈출한 방).
     */
    private Progresses progresses(Collection<Long> authorIds, Long viewerId) {
        Set<Long> memberIds = new HashSet<>(authorIds);
        memberIds.add(viewerId);
        List<StageProgress> all = stageProgressRepository.findAllWithStageByMemberIds(memberIds);

        BinaryOperator<Stage> later = BinaryOperator.maxBy(
                Comparator.comparingInt(Stage::getPartNo).thenComparingInt(Stage::getStageNo));
        Map<Long, Stage> latest = all.stream()
                .collect(Collectors.toMap(sp -> sp.getMember().getId(), StageProgress::getStage, later));
        Map<Long, Map<Long, StageProgressStatus>> statuses = new HashMap<>();
        all.forEach(sp -> statuses.computeIfAbsent(sp.getMember().getId(), id -> new HashMap<>())
                .put(sp.getStage().getId(), sp.getStatus()));
        // 작성자 칭호 (쿼리 한 번)
        Map<Long, String> titles = titleLookup.titles(new HashSet<>(authorIds));
        return new Progresses(latest, statuses, titles);
    }

    private record Progresses(Map<Long, Stage> latest, Map<Long, Map<Long, StageProgressStatus>> statuses,
                              Map<Long, String> titles) {

        boolean escaped(Long memberId, Long stageId) {
            return statuses.getOrDefault(memberId, Map.of()).get(stageId) == StageProgressStatus.ESCAPED;
        }

        /** 스포글이고 보는 사람이 그 단계를 아직 못 깸 → 가린다 */
        boolean masked(boolean spoiler, Long stageId, Long viewerId) {
            return spoiler && stageId != null && !escaped(viewerId, stageId);
        }

        /** 진행 중에 쓴 글인데 작성자가 그 단계를 깸 → 다른 사람에게 숨김 */
        boolean hidden(boolean spoiler, Long stageId, Long authorId) {
            return !spoiler && stageId != null && escaped(authorId, stageId);
        }
    }

    private static Map<Long, Long> toMap(List<PostCount> counts) {
        return counts.stream().collect(Collectors.toMap(PostCount::getPostId, PostCount::getTotal));
    }
}
