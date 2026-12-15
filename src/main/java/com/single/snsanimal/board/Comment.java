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
 * 댓글. 내용 수정 없이 작성·삭제(soft delete)만.
 * 삭제도 행을 바꾸므로 updated_at 이 있는 BaseTimeEntity 를 쓴다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Comment extends BaseTimeEntity {

    public static final int MAX_LENGTH = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false, updatable = false)
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    /** 답글이면 답글을 단 맨 위 댓글의 id (V15). 맨 위 댓글이면 null. 답글은 한 단계만 */
    @Column(updatable = false)
    private Long parentId;

    @Column(nullable = false, length = MAX_LENGTH, updatable = false)
    private String content;

    /** 깬 뒤에 단 댓글인지 (Post.spoiler 와 같은 뜻, 단계 채팅방 글에서만 true 가 될 수 있다) */
    @Column(nullable = false, updatable = false)
    private boolean spoiler;

    private LocalDateTime deletedAt;

    private Comment(Post post, Member member, String content, boolean spoiler) {
        this.post = post;
        this.member = member;
        this.content = content;
        this.spoiler = spoiler;
    }

    public static Comment write(Post post, Member member, String content) {
        return new Comment(post, member, content, false);
    }

    /** spoiler = 작성자가 글이 있는 단계를 이미 깼는지 */
    public static Comment write(Post post, Member member, String content, boolean spoiler) {
        return new Comment(post, member, content, spoiler);
    }

    /**
     * 답글. parent 가 답글이면 그 부모(맨 위 댓글)에 단다 — 답글은 한 단계만.
     * 같은 글의 댓글인지는 부르는 쪽(CommentService)이 확인한다
     */
    public static Comment reply(Comment parent, Member member, String content, boolean spoiler) {
        Comment reply = new Comment(parent.getPost(), member, content, spoiler);
        reply.parentId = parent.rootId();
        return reply;
    }

    /** 이 댓글이 속한 맨 위 댓글의 id (맨 위 댓글이면 자기 자신) */
    public Long rootId() {
        return parentId != null ? parentId : id;
    }

    public boolean isReply() {
        return parentId != null;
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
