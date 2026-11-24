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
 * 게시판의 글 (본문만 있는 SNS 피드 형태).
 * stage 가 null 이면 전체 게시판, 값이 있으면 그 방(단계) 게시판의 글이다.
 * 좋아요 수·댓글 수·숨김 여부는 필드로 두지 않고 조회할 때 계산한다
 * (방 게시판 글은 작성자가 그 방을 탈출하면 다른 사람에게 숨겨진다 — PostRepository.findFeed).
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post extends BaseTimeEntity {

    public static final int MAX_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 어느 방 게시판인지. null = 전체 게시판. 쓴 뒤에는 바꿀 수 없다 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stage_id", updatable = false)
    private Stage stage;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    @Column(nullable = false, length = MAX_LENGTH)
    private String content;

    /**
     * 깬 뒤에 쓴 글(스포글)인지. 작성할 때 정해지고 바뀌지 않는다 (PLAN.md 5-5, 6-2).
     * 지금은 진행 중인 사람만 방 글을 쓸 수 있어서 항상 false. 깬 사람의 글쓰기는 MVP 5번(1부 채팅방)에서 연다
     */
    @Column(nullable = false, updatable = false)
    private boolean spoiler;

    private LocalDateTime editedAt;

    private LocalDateTime deletedAt;

    private Post(Stage stage, Member member, String content) {
        this.stage = stage;
        this.member = member;
        this.content = content;
    }

    /** 방 게시판에 쓰기 */
    public static Post write(Stage stage, Member member, String content) {
        return new Post(stage, member, content);
    }

    /** 전체 게시판에 쓰기 */
    public static Post writeToAllBoard(Member member, String content) {
        return new Post(null, member, content);
    }

    public boolean isAllBoard() {
        return stage == null;
    }

    /** 이 글이 있는 방 게시판의 방 id. 전체 게시판이면 null (BoardAccessPolicy 가 null 을 전체 게시판으로 본다) */
    public Long getBoardStageId() {
        return stage == null ? null : stage.getId();
    }

    public void edit(String content, LocalDateTime now) {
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
