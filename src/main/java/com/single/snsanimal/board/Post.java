package com.single.snsanimal.board;

import com.single.snsanimal.global.entity.BaseTimeEntity;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.stage.Stage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 게시판의 글. 전체 게시판 글은 제목 + 본문 (글 게시판 형식, 조회수는 PostView), 1부 채팅방 글은 본문만 (피드 형식).
 * 어느 게시판인지는 boardRef():
 * 전체 게시판 / 단계별 채팅방(stage) / 후기 채팅방(reviewPartNo).
 * 좋아요 수·댓글 수·숨김 여부는 필드로 두지 않고 조회할 때 계산한다
 * (단계 채팅방에서 진행 중에 쓴 글은 작성자가 그 단계를 깨면 다른 사람에게 숨겨진다 — PostRepository.findStageFeed).
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post extends BaseTimeEntity {

    public static final int MAX_LENGTH = 500;
    public static final int TITLE_MAX_LENGTH = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 단계별 채팅방의 단계. 쓴 뒤에는 바꿀 수 없다 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stage_id", updatable = false)
    private Stage stage;

    /** 후기 채팅방의 부 번호 */
    @Column(updatable = false)
    private Integer reviewPartNo;

    /** 머더 미스터리 후기 방의 사건 id (V20) */
    @Column(updatable = false)
    private Long reviewCaseId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    /** 제목. 전체 게시판 글만 (필수). 1부 채팅방 글은 null */
    @Column(length = TITLE_MAX_LENGTH)
    private String title;

    @Column(nullable = false, length = MAX_LENGTH)
    private String content;

    /**
     * 깬 뒤에 쓴 글(스포글)인지. 작성할 때 정해지고 바뀌지 않는다 (PLAN.md 5-5, 6-2).
     * 그 단계를 아직 못 깬 사람에게는 가려서 보여 준다.
     */
    @Column(nullable = false, updatable = false)
    private boolean spoiler;

    private LocalDateTime editedAt;

    private LocalDateTime deletedAt;

    private Post(Stage stage, Integer reviewPartNo, Member member, String title, String content, boolean spoiler) {
        this.title = title;
        this.stage = stage;
        this.reviewPartNo = reviewPartNo;
        this.member = member;
        this.content = content;
        this.spoiler = spoiler;
    }

    /** 단계별 채팅방에 쓰기. spoiler = 작성자가 그 단계를 이미 깼는지 */
    public static Post writeToStage(Stage stage, Member member, String content, boolean spoiler) {
        return new Post(stage, null, member, null, content, spoiler);
    }

    /** 후기 채팅방에 쓰기 */
    public static Post writeToReview(int partNo, Member member, String content) {
        return new Post(null, partNo, member, null, content, false);
    }

    /** 전체 게시판에 쓰기 (제목 필수) */
    public static Post writeToAllBoard(Member member, String title, String content) {
        return new Post(null, null, member, title, content, false);
    }

    /** 머더 미스터리 후기 방에 쓰기. 늘 스포 — 그 사건의 진실 엔딩을 본 사람에게만 바로 보인다 */
    public static Post writeToMysteryReview(Long caseId, Member member, String content) {
        Post post = new Post(null, null, member, null, content, true);
        post.reviewCaseId = caseId;
        return post;
    }

    public BoardRef boardRef() {
        if (stage != null) {
            return BoardRef.stage(stage.getId());
        }
        if (reviewCaseId != null) {
            return BoardRef.mystery(reviewCaseId);
        }
        return reviewPartNo != null ? BoardRef.review(reviewPartNo) : BoardRef.all();
    }

    public boolean isAllBoard() {
        return stage == null && reviewPartNo == null && reviewCaseId == null;
    }

    /** 단계별 채팅방의 단계 id. 다른 게시판이면 null */
    public Long getBoardStageId() {
        return stage == null ? null : stage.getId();
    }

    /** @param title 전체 게시판 글이면 새 제목, 1부 채팅방 글이면 null (제목 없음 그대로) */
    public void edit(String title, String content, LocalDateTime now) {
        this.title = title;
        this.content = content;
        this.editedAt = now;
    }

    public void delete(LocalDateTime now) {
        this.deletedAt = now;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public boolean isWrittenBy(Long memberId) {
        return member.getId().equals(memberId);
    }
}
