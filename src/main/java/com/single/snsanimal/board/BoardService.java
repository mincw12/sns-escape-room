package com.single.snsanimal.board;

import com.single.snsanimal.board.dto.BoardResponse;
import com.single.snsanimal.board.dto.FeedResponse;
import com.single.snsanimal.board.dto.LikeResponse;
import com.single.snsanimal.board.dto.PostResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageRepository;
import com.single.snsanimal.stage.dto.StageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 게시판: 내 게시판 목록 · 피드 · 글 쓰기/수정/삭제 · 좋아요.
 * stageId == null 은 전체 게시판, 값이 있으면 그 방(단계) 게시판이다.
 * 모든 작업 전에 BoardAccessPolicy 로 "그 게시판에 들어갈 수 있는지" 확인한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BoardService {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 50;

    private final PostRepository postRepository;
    private final PostLikeRepository postLikeRepository;
    private final MemberRepository memberRepository;
    private final StageRepository stageRepository;
    private final StageProgressRepository stageProgressRepository;
    private final BoardAccessPolicy accessPolicy;
    private final SpoilerRuleFilter spoilerFilter;
    private final BoardViewAssembler assembler;
    private final Clock clock;

    /** 내가 들어갈 수 있는 게시판 = 전체 게시판 + 지금 있는 방. 화면의 첫 탭은 전체 게시판 */
    public List<BoardResponse> myBoards(Long memberId) {
        accessPolicy.assertSnsUnlocked(memberId);
        List<BoardResponse> boards = new ArrayList<>();
        boards.add(BoardResponse.allBoard());
        stageProgressRepository.findInProgressWithStage(memberId)
                .ifPresent(progress -> boards.add(BoardResponse.stageBoard(StageResponse.of(progress.getStage()))));
        return boards;
    }

    /**
     * 피드 (최신순). size + 1 개를 읽어서 다음 묶음이 있는지 판단한다 (전체 개수를 세는 COUNT 쿼리 없이).
     * 방 게시판에서는 작성자가 이미 탈출한 글이 빠진다 (PostRepository.findFeed).
     * @param stageId null = 전체 게시판
     */
    public FeedResponse feed(Long memberId, Long stageId, Long cursor, Integer size) {
        accessPolicy.assertCanAccess(memberId, stageId);
        int pageSize = pageSize(size);
        List<Post> found = stageId == null
                ? postRepository.findAllBoardFeed(cursor, Limit.of(pageSize + 1))
                : postRepository.findFeed(stageId, cursor, Limit.of(pageSize + 1));

        boolean hasNext = found.size() > pageSize;
        List<Post> page = hasNext ? found.subList(0, pageSize) : found;
        Long nextCursor = hasNext ? page.get(page.size() - 1).getId() : null;
        return new FeedResponse(assembler.posts(page, memberId), nextCursor, hasNext);
    }

    /** @param stageId null = 전체 게시판 */
    @Transactional
    public PostResponse write(Long memberId, Long stageId, String content) {
        accessPolicy.assertCanAccess(memberId, stageId);
        spoilerFilter.assertNoSpoiler(stageId, content);
        Member author = memberRepository.getReferenceById(memberId);
        Post post = postRepository.save(stageId == null
                ? Post.writeToAllBoard(author, content.strip())
                : Post.write(stageRepository.getReferenceById(stageId), author, content.strip()));
        return assembler.post(post, memberId);
    }

    /** 수정은 작성자 본인만. 게시판 접근 권한도 다시 확인한다 (그 사이 방을 탈출했을 수 있음) */
    @Transactional
    public PostResponse edit(Long memberId, Long postId, String content) {
        Post post = findAccessiblePost(memberId, postId);
        if (!post.isWrittenBy(memberId)) {
            throw new BusinessException(ErrorCode.NOT_AUTHOR);
        }
        spoilerFilter.assertNoSpoiler(post.getBoardStageId(), content); // 고치면서 정답을 넣을 수도 있다
        post.edit(content.strip(), now());
        return assembler.post(post, memberId);
    }

    /** 삭제는 작성자 본인 또는 관리자 (관리자는 게시판 접근 권한이 없어도 삭제 가능) */
    @Transactional
    public void delete(AuthMember viewer, Long postId) {
        Post post = postRepository.findActiveById(postId)
                .orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
        if (viewer.role() != MemberRole.ADMIN) {
            accessPolicy.assertCanAccess(viewer.memberId(), post.getBoardStageId());
            if (!post.isWrittenBy(viewer.memberId())) {
                throw new BusinessException(ErrorCode.NOT_AUTHOR);
            }
        }
        post.delete(now());
    }

    /**
     * 좋아요 (PUT). 이미 눌렀어도 성공 — 몇 번 보내도 결과가 같다(멱등).
     * "조회 후 없으면 저장" 은 동시 요청 때 둘 다 저장을 시도하므로, DB에서 한 번에 처리한다 (insertIfAbsent).
     */
    @Transactional
    public LikeResponse like(Long memberId, Long postId) {
        findAccessiblePost(memberId, postId);
        postLikeRepository.insertIfAbsent(postId, memberId, now());
        return new LikeResponse(true, postLikeRepository.countByPostId(postId));
    }

    /** 좋아요 취소 (DELETE). 안 눌렀어도 성공 (멱등) */
    @Transactional
    public LikeResponse unlike(Long memberId, Long postId) {
        findAccessiblePost(memberId, postId);
        postLikeRepository.deleteByPostIdAndMemberId(postId, memberId);
        return new LikeResponse(false, postLikeRepository.countByPostId(postId));
    }

    /**
     * 지워지지 않았고, 내가 그 게시판에 들어갈 수 있고, 숨겨지지 않은 글.
     * 작성자가 탈출해서 숨겨진 글은 id 를 알아도 없는 글로 취급한다 (피드에서 빠진 글에 좋아요·댓글 불가).
     */
    Post findAccessiblePost(Long memberId, Long postId) {
        Post post = postRepository.findActiveById(postId)
                .orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
        accessPolicy.assertCanAccess(memberId, post.getBoardStageId());
        if (!accessPolicy.isVisible(post.getMember().getId(), post.getBoardStageId())) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        return post;
    }

    static int pageSize(Integer size) {
        if (size == null || size < 1) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
