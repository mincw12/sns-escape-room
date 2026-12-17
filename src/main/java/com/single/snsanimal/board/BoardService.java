package com.single.snsanimal.board;

import com.single.snsanimal.board.dto.BoardResponse;
import com.single.snsanimal.board.dto.FeedResponse;
import com.single.snsanimal.board.dto.LikeResponse;
import com.single.snsanimal.admin.dto.PageResponse;
import com.single.snsanimal.board.dto.PostDetailResponse;
import com.single.snsanimal.board.dto.PostResponse;
import com.single.snsanimal.board.dto.PostSummaryResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberRole;
import com.single.snsanimal.member.SanctionPolicy;
import com.single.snsanimal.stage.StageProgress;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageRepository;
import com.single.snsanimal.stage.StageType;
import com.single.snsanimal.stage.dto.StageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * 게시판: 내 게시판 목록 · 피드(채팅방) · 목록·상세(전체 게시판) · 글 쓰기/수정/삭제 · 좋아요.
 * 게시판은 전체 게시판, 1부 채팅방의 단계별 채팅방, 후기 채팅방 (BoardRef, PLAN.md 6장).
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
    private final PostViewRepository postViewRepository;
    private final MemberRepository memberRepository;
    private final StageRepository stageRepository;
    private final StageProgressRepository stageProgressRepository;
    private final BoardAccessPolicy accessPolicy;
    private final SpoilerRuleFilter spoilerFilter;
    private final SanctionPolicy sanctionPolicy;
    private final BoardViewAssembler assembler;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    /**
     * 내가 들어갈 수 있는 게시판: 전체 게시판 + 1부 채팅방 (들어간 적 있는 단계의 채팅방, 다 깬 부의 후기 채팅방).
     * 튜토리얼에는 채팅방이 없다. 화면의 첫 탭은 전체 게시판
     */
    public List<BoardResponse> myBoards(Long memberId) {
        accessPolicy.assertSnsUnlocked(memberId);
        List<BoardResponse> boards = new ArrayList<>();
        boards.add(BoardResponse.allBoard());
        List<StageProgress> progresses = stageProgressRepository.findAllWithStageByMemberId(memberId);
        progresses.stream()
                .filter(progress -> progress.getStage().getStageType() != StageType.TUTORIAL)
                .forEach(progress -> boards.add(
                        BoardResponse.stageBoard(StageResponse.of(progress.getStage()), !progress.isInProgress())));
        Set<Integer> parts = new TreeSet<>();
        progresses.forEach(progress -> parts.add(progress.getStage().getPartNo()));
        parts.stream()
                .filter(partNo -> stageProgressRepository.hasClearedPart(memberId, partNo))
                .forEach(partNo -> boards.add(BoardResponse.reviewBoard(partNo)));
        return boards;
    }

    /**
     * 피드 (최신순). size + 1 개를 읽어서 다음 묶음이 있는지 판단한다 (전체 개수를 세는 COUNT 쿼리 없이).
     * 단계별 채팅방에서는 진행 중에 쓰고 작성자가 그 단계를 깬 글이 빠진다 (내 글은 숨김 표시로 남는다).
     * @param hideSpoilers 단계별 채팅방에서 스포글을 아예 뺄지 ('스포글 숨기기' 버튼)
     */
    public FeedResponse feed(Long memberId, BoardRef board, Long cursor, Integer size, boolean hideSpoilers) {
        accessPolicy.assertCanAccess(memberId, board);
        int pageSize = pageSize(size);
        Limit limit = Limit.of(pageSize + 1);
        List<Post> found = switch (board.type()) {
            case ALL -> postRepository.findAllBoardFeed(cursor, limit);
            case STAGE -> postRepository.findStageFeed(board.stageId(), memberId, hideSpoilers, cursor, limit);
            case REVIEW -> postRepository.findReviewFeed(board.partNo(), cursor, limit);
            case MYSTERY -> postRepository.findMysteryReviewFeed(board.caseId(), cursor, limit);
        };

        boolean hasNext = found.size() > pageSize;
        List<Post> page = hasNext ? found.subList(0, pageSize) : found;
        Long nextCursor = hasNext ? page.get(page.size() - 1).getId() : null;
        return new FeedResponse(assembler.posts(page, memberId, hideSpoilers), nextCursor, hasNext);
    }

    /**
     * 전체 게시판 목록 (글 게시판 형식, 번호 페이지, 최신순).
     * @param page 0부터. 범위를 넘으면 빈 목록 + 전체 쪽수 (화면이 마지막 쪽으로 옮긴다)
     */
    public PageResponse<PostSummaryResponse> allBoardPage(Long memberId, int page) {
        accessPolicy.assertCanAccess(memberId, BoardRef.all());
        Page<Post> found = postRepository.findAllBoardPage(PageRequest.of(Math.max(page, 0), DEFAULT_PAGE_SIZE));
        return new PageResponse<>(assembler.summaries(found.getContent(), memberId),
                found.getNumber(), found.getSize(), found.getTotalElements(), found.getTotalPages());
    }

    /**
     * 글 상세. 전체 게시판 글이면 조회 기록을 남긴다 (한 사람당 한 번, 작성자 본인 제외) → 조회수.
     * 1부 채팅방 글은 조회수를 세지 않는다 (viewCount = 0)
     */
    @Transactional
    public PostDetailResponse detail(Long memberId, Long postId) {
        Post post = findAccessiblePost(memberId, postId);
        long views = 0;
        if (post.isAllBoard()) {
            if (!post.isWrittenBy(memberId)) {
                postViewRepository.insertIfAbsent(postId, memberId, now());
            }
            views = postViewRepository.countByPostId(postId);
        }
        return new PostDetailResponse(assembler.post(post, memberId), views);
    }

    /**
     * 글 쓰기. 단계별 채팅방에서 그 단계를 이미 깬 사람의 글은 자동으로 스포글이 된다 (PLAN.md 6-2).
     * 스포 규칙 필터: 전체 게시판 = 모든 방 정답 (제목·본문), 단계별 채팅방 = 진행 중인 사람의 글에만 그 방 정답,
     * 후기 채팅방 = 걸지 않음 (다 깬 사람만 들어온다)
     * @param title 전체 게시판은 필수 (TITLE_REQUIRED). 1부 채팅방은 무시한다
     */
    @Transactional
    public PostResponse write(Long memberId, BoardRef board, String title, String content) {
        accessPolicy.assertCanAccess(memberId, board);
        sanctionPolicy.assertCanWrite(memberId); // 관리자 제재 (글쓰기 금지·계정 정지)
        Member author = memberRepository.getReferenceById(memberId);
        String text = content.strip();
        Post post = switch (board.type()) {
            case ALL -> {
                String heading = requireTitle(title);
                spoilerFilter.assertNoSpoiler(null, heading);
                spoilerFilter.assertNoSpoiler(null, text);
                yield Post.writeToAllBoard(author, heading, text);
            }
            case STAGE -> {
                boolean spoiler = accessPolicy.hasCleared(memberId, board.stageId());
                if (!spoiler) {
                    spoilerFilter.assertNoSpoiler(board.stageId(), text);
                }
                yield Post.writeToStage(stageRepository.getReferenceById(board.stageId()), author, text, spoiler);
            }
            case REVIEW -> Post.writeToReview(board.partNo(), author, text);
            case MYSTERY -> Post.writeToMysteryReview(board.caseId(), author, text); // 늘 스포, 필터 없음
        };
        Post saved = postRepository.save(post);
        events.publishEvent(new PostWrittenEvent(memberId, now()));
        return assembler.post(saved, memberId);
    }

    /** 수정은 작성자 본인만. 게시판 접근 권한도 다시 확인한다. 전체 게시판 글은 제목도 같이 (필수) */
    @Transactional
    public PostResponse edit(Long memberId, Long postId, String title, String content) {
        Post post = findAccessiblePost(memberId, postId);
        if (!post.isWrittenBy(memberId)) {
            throw new BusinessException(ErrorCode.NOT_AUTHOR);
        }
        sanctionPolicy.assertCanWrite(memberId);
        String text = content.strip();
        String heading = post.isAllBoard() ? requireTitle(title) : null;
        if (heading != null) {
            assertNoSpoiler(post, heading);
        }
        assertNoSpoiler(post, text); // 고치면서 정답을 넣을 수도 있다
        post.edit(heading, text, now());
        return assembler.post(post, memberId);
    }

    private static String requireTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new BusinessException(ErrorCode.TITLE_REQUIRED);
        }
        return title.strip();
    }

    /** 삭제는 작성자 본인 또는 관리자 (관리자는 게시판 접근 권한이 없어도 삭제 가능) */
    @Transactional
    public void delete(AuthMember viewer, Long postId) {
        Post post = postRepository.findActiveById(postId)
                .orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
        if (viewer.role() != MemberRole.ADMIN) {
            accessPolicy.assertCanAccess(viewer.memberId(), post.boardRef());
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
        Post post = findAccessiblePost(memberId, postId);
        if (postLikeRepository.insertIfAbsent(postId, memberId, now()) > 0) { // 새로 눌렀을 때만 (다시 보낸 PUT 은 아님)
            events.publishEvent(new PostLikedEvent(post.getMember().getId(), memberId, now()));
        }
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
     * 지워지지 않았고, 내가 그 게시판에 들어갈 수 있고, 나에게 숨겨지지 않은 글.
     * 숨겨진 글은 id 를 알아도 없는 글로 취급한다 (피드에서 빠진 글에 좋아요·댓글 불가).
     */
    Post findAccessiblePost(Long memberId, Long postId) {
        Post post = postRepository.findActiveById(postId)
                .orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
        accessPolicy.assertCanAccess(memberId, post.boardRef());
        if (!accessPolicy.isVisible(post, memberId)) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }
        return post;
    }

    /** 글 수정·댓글에 거는 스포 규칙 필터: 스포글·후기 채팅방은 걸지 않는다 */
    void assertNoSpoiler(Post post, String text) {
        switch (post.boardRef().type()) {
            case ALL -> spoilerFilter.assertNoSpoiler(null, text);
            case STAGE -> {
                if (!post.isSpoiler()) {
                    spoilerFilter.assertNoSpoiler(post.getBoardStageId(), text);
                }
            }
            case REVIEW, MYSTERY -> {
            }
        }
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
