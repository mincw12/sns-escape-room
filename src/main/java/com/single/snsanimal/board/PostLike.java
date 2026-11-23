package com.single.snsanimal.board;

import com.single.snsanimal.global.entity.BaseCreatedEntity;
import com.single.snsanimal.member.Member;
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

/** 좋아요 1건. UNIQUE(post_id, member_id) 로 한 사람이 한 글에 한 번만. 취소하면 행을 지운다 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostLike extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false, updatable = false)
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    private PostLike(Post post, Member member) {
        this.post = post;
        this.member = member;
    }

    public static PostLike of(Post post, Member member) {
        return new PostLike(post, member);
    }
}
