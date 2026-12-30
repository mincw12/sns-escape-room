package com.single.snsanimal.board;

import com.single.snsanimal.global.entity.BaseTimeEntity;
import com.single.snsanimal.member.Member;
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
 * 게시판의 글. 전체 게시판 글은 제목 + 본문 (글 게시판 형식, 조회수는 PostView), 채팅방 글은 본문만 (피드 형식).
 * 어느 게시판인지는 boardRef():
 * 전체 게시판(room = null) / 테마의 채팅방(room, V24).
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

    /** 채팅방 (V24). 전체 게시판 글이면 null. 쓴 뒤에는 바꿀 수 없다 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", updatable = false)
    private ChatRoom room;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    /** 제목. 전체 게시판 글만 (필수). 채팅방 글은 null */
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

    private Post(ChatRoom room, Member member, String title, String content, boolean spoiler) {
        this.room = room;
        this.member = member;
        this.title = title;
        this.content = content;
        this.spoiler = spoiler;
    }

    /**
     * 채팅방에 쓰기 (제목 없음).
     * @param spoiler 단계 방 = 작성자가 그 단계를 이미 깼는지, 머더 미스터리 후기 방 = 늘 true, 다른 후기 방 = false
     */
    public static Post writeToRoom(ChatRoom room, Member member, String content, boolean spoiler) {
        return new Post(room, member, null, content, spoiler);
    }

    /** 전체 게시판에 쓰기 (제목 필수) */
    public static Post writeToAllBoard(Member member, String title, String content) {
        return new Post(null, member, title, content, false);
    }

    public BoardRef boardRef() {
        return BoardRef.of(room);
    }

    public boolean isAllBoard() {
        return room == null;
    }

    /** 단계 방의 단계 id. 다른 게시판이면 null */
    public Long getBoardStageId() {
        return room != null && room.isStage() ? room.getStageId() : null;
    }

    /** @param title 전체 게시판 글이면 새 제목, 채팅방 글이면 null (제목 없음 그대로) */
    public void edit(String title, String content, LocalDateTime now) {
        this.title = title;
        this.content = content;
        this.editedAt = now;
    }

    /**
     * 스포글로 올린다 (스포글을 일반 글로 내리지는 않는다): 작성자가 '스포 포함' 을 켰거나,
     * 끝내기 전에 쓴 글을 끝낸 뒤에 고칠 때 (단계 방이 아닌 채팅방 — 단계 방은 깨는 순간 그 글이 숨겨진다)
     */
    public void markSpoiler() {
        this.spoiler = true;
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
