package com.single.snsanimal.achievement;

import com.single.snsanimal.board.CommentRepository;
import com.single.snsanimal.board.CommentWrittenEvent;
import com.single.snsanimal.board.PostLikeRepository;
import com.single.snsanimal.board.PostLikedEvent;
import com.single.snsanimal.board.PostWrittenEvent;
import com.single.snsanimal.stage.QuestionAskedEvent;
import com.single.snsanimal.stage.StageEscapedEvent;
import com.single.snsanimal.stage.TurtleSoupQuestionRepository;
import com.single.snsanimal.mystery.EndingCollection;
import com.single.snsanimal.mystery.MysteryFinishedEvent;
import com.single.snsanimal.mystery.dto.MysteryEndingsResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 업적 조건 판단. 방·게시판 쪽은 업적을 모르고 일어난 일(이벤트)만 알린다 → 여기서 받아 업적을 준다.
 * @EventListener 는 알린 쪽의 트랜잭션 안에서 바로 실행된다: 탈출·글쓰기가 취소(rollback)되면 업적도 같이 취소된다.
 * 이미 얻은 업적은 다시 주지 않는다 (AchievementService.grant, DB UNIQUE)
 */
@Component
@RequiredArgsConstructor
public class AchievementEventListener {

    private final AchievementService achievementService;
    private final CommentRepository commentRepository;
    private final PostLikeRepository postLikeRepository;
    private final TurtleSoupQuestionRepository turtleSoupQuestionRepository;
    private final EndingCollection endingCollection;

    @EventListener
    public void onEscaped(StageEscapedEvent e) {
        if (e.partNo() == 1) {
            if (e.stageNo() == 1) achievementService.grant(e.memberId(), Achievement.FIRST_STEP, e.escapedAt());
            if (e.stageNo() == Achievement.HALFWAY_STAGE) achievementService.grant(e.memberId(), Achievement.HALFWAY, e.escapedAt());
            if (e.lastOfPart()) achievementService.grant(e.memberId(), Achievement.PART1_CLEAR, e.escapedAt());
        }
        if (e.escapedAt().getHour() < Achievement.MIDNIGHT_END_HOUR) {
            achievementService.grant(e.memberId(), Achievement.MIDNIGHT_ESCAPE, e.escapedAt());
        }
    }

    @EventListener
    public void onPostWritten(PostWrittenEvent e) {
        achievementService.grant(e.memberId(), Achievement.FIRST_POST, e.writtenAt());
    }

    @EventListener
    public void onCommentWritten(CommentWrittenEvent e) {
        achievementService.grant(e.memberId(), Achievement.FIRST_COMMENT, e.writtenAt());
        if (commentRepository.countByMemberIdAndDeletedAtIsNull(e.memberId()) >= Achievement.COMMENTS_GOAL) {
            achievementService.grant(e.memberId(), Achievement.COMMENTS_10, e.writtenAt());
        }
    }

    /** 좋아요를 받은 사람(글쓴이)의 업적. 자기 글에 자기가 누른 것은 세지 않는다 */
    @EventListener
    public void onPostLiked(PostLikedEvent e) {
        if (e.authorId().equals(e.likerId())) {
            return;
        }
        if (postLikeRepository.countReceivedByAuthor(e.authorId()) >= Achievement.LIKES_GOAL) {
            achievementService.grant(e.authorId(), Achievement.LIKES_RECEIVED_10, e.likedAt());
        }
    }

    /** '모든 결말' 을 줄 수 있는 사건의 최소 엔딩 수 */
    static final int MIN_ENDINGS_FOR_ALL = 2;

    /**
     * 머더 미스터리 한 판을 끝냄 → 그 사건의 엔딩을 모두 모았으면 '모든 결말' (방금 끝낸 판도 센다: 같은 트랜잭션).
     * 모을 엔딩이 둘 이상인 사건만 — 엔딩이 하나뿐이면 (열세 시 2부처럼 히든 엔딩은 모음에 안 셈) 깨기만 해도 주게 되므로
     */
    @EventListener
    public void onMysteryFinished(MysteryFinishedEvent e) {
        MysteryEndingsResponse endings = endingCollection.of(e.memberId(), e.caseId());
        if (endings.getTotal() >= MIN_ENDINGS_FOR_ALL && endings.getCollected() >= endings.getTotal()) {
            achievementService.grant(e.memberId(), Achievement.ALL_ENDINGS, e.finishedAt());
        }
    }

    @EventListener
    public void onQuestionAsked(QuestionAskedEvent e) {
        if (turtleSoupQuestionRepository.countByMemberId(e.memberId()) >= Achievement.QUESTIONS_GOAL) {
            achievementService.grant(e.memberId(), Achievement.QUESTIONS_100, e.askedAt());
        }
    }
}
