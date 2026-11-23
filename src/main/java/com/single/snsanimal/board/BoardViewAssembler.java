package com.single.snsanimal.board;

import com.single.snsanimal.board.dto.AuthorResponse;
import com.single.snsanimal.board.dto.CommentResponse;
import com.single.snsanimal.board.dto.PostResponse;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberProfile;
import com.single.snsanimal.member.MemberProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 글·댓글 엔티티 → 응답 변환. 화면에 필요한 부가 정보(작성자 메인 동물, 좋아요 수, 댓글 수, 내가 좋아요했는지)를
 * 글마다 따로 조회하지 않고 "한 페이지 분량을 쿼리 한 번씩" 으로 모아서 붙인다 (N+1 방지).
 * 피드 20개 기준: 글 1번 + 작성자 동물 1번 + 좋아요 수 1번 + 댓글 수 1번 + 내 좋아요 1번 = 쿼리 5번 (글 개수와 무관)
 *
 * 싱글톤 Bean 이므로 요청별 값은 필드에 두지 않고 지역 변수로만 다룬다 (동시 요청끼리 섞이지 않게).
 */
@Component
@RequiredArgsConstructor
public class BoardViewAssembler {

    static final String WITHDRAWN_NICKNAME = "탈퇴한 회원";

    private final MemberProfileRepository memberProfileRepository;
    private final PostLikeRepository postLikeRepository;
    private final CommentRepository commentRepository;

    /** 작성자 id → 메인 동물 (id, 코드) */
    private record MainAnimal(Long id, String code) {
    }

    public List<PostResponse> posts(List<Post> posts, Long viewerId) {
        if (posts.isEmpty()) {
            return List.of();
        }
        List<Long> postIds = posts.stream().map(Post::getId).toList();
        Map<Long, MainAnimal> mainAnimals = mainAnimals(posts.stream().map(p -> p.getMember().getId()).toList());
        Map<Long, Long> likeCounts = toMap(postLikeRepository.countByPostIds(postIds));
        Map<Long, Long> commentCounts = toMap(commentRepository.countByPostIds(postIds));
        Set<Long> liked = new HashSet<>(postLikeRepository.findLikedPostIds(viewerId, postIds));

        return posts.stream().map(post -> {
            Long authorId = post.getMember().getId();
            MainAnimal authorMain = mainAnimals.get(authorId);
            return new PostResponse(
                    post.getId(),
                    post.getBoardAnimalId(),
                    author(post.getMember(), authorMain),
                    badge(post, authorMain),
                    post.getContent(),
                    post.getCreatedAt(),
                    post.getEditedAt(),
                    likeCounts.getOrDefault(post.getId(), 0L),
                    commentCounts.getOrDefault(post.getId(), 0L),
                    liked.contains(post.getId()),
                    authorId.equals(viewerId));
        }).toList();
    }

    public PostResponse post(Post post, Long viewerId) {
        return posts(List.of(post), viewerId).get(0);
    }

    public List<CommentResponse> comments(List<Comment> comments, Long viewerId) {
        if (comments.isEmpty()) {
            return List.of();
        }
        Map<Long, MainAnimal> mainAnimals = mainAnimals(comments.stream().map(c -> c.getMember().getId()).toList());
        return comments.stream().map(comment -> new CommentResponse(
                comment.getId(),
                author(comment.getMember(), mainAnimals.get(comment.getMember().getId())),
                comment.getContent(),
                comment.getCreatedAt(),
                comment.getMember().getId().equals(viewerId))).toList();
    }

    public CommentResponse comment(Comment comment, Long viewerId) {
        return comments(List.of(comment), viewerId).get(0);
    }

    // ---------------------------------------------------------------------

    /** ALL = 전체 게시판 글, MAIN = 작성자의 메인 동물 게시판 글, SUB = 서브 동물 게시판 글 */
    private static String badge(Post post, MainAnimal authorMain) {
        if (post.isAllBoard()) {
            return "ALL";
        }
        boolean mainBoard = authorMain != null && post.getBoardAnimalId().equals(authorMain.id());
        return mainBoard ? "MAIN" : "SUB";
    }

    /** 탈퇴한 작성자는 이름·id 를 숨기고 "탈퇴한 회원" 으로 표시 (설계서 3.4) */
    private static AuthorResponse author(Member member, MainAnimal mainAnimal) {
        if (member.isWithdrawn()) {
            return new AuthorResponse(null, WITHDRAWN_NICKNAME, null);
        }
        return new AuthorResponse(member.getId(), member.getNickname(), mainAnimal != null ? mainAnimal.code() : null);
    }

    private Map<Long, MainAnimal> mainAnimals(Collection<Long> memberIds) {
        return memberProfileRepository.findAllWithAnimalByIds(new HashSet<>(memberIds)).stream()
                .collect(Collectors.toMap(MemberProfile::getMemberId,
                        p -> new MainAnimal(p.getMainAnimal().getId(), p.getMainAnimal().getCode())));
    }

    private static Map<Long, Long> toMap(List<PostCount> counts) {
        return counts.stream().collect(Collectors.toMap(PostCount::getPostId, PostCount::getTotal));
    }
}
