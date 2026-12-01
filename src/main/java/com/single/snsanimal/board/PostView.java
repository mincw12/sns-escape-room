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

/**
 * 조회 기록 1건 (전체 게시판 글 상세를 연 사람). UNIQUE(post_id, member_id) 로 한 사람이 한 글에 한 번만 →
 * 조회수 = 행 수 (새로고침으로 부풀릴 수 없다). 작성자 본인이 연 것은 남기지 않는다.
 * 넣기는 PostViewRepository.insertIfAbsent (동시 요청에도 충돌 없이)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostView extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false, updatable = false)
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;
}
