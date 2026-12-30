package com.single.snsanimal.board;

import com.single.snsanimal.global.entity.BaseCreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 스포 필터 낱말 하나 (V35, PLAN.md 6-2). 머더 미스터리 사건 · 퍼즐처럼 단계 정답이 없는 내용에서 관리자가 고른 낱말.
 * partNo = 사건이 붙은 부 (머더 미스터리 · 퍼즐 테마는 1 — 채팅방의 partNo 와 같은 뜻)
 */
@Getter
@Entity
@Table(name = "spoiler_word")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SpoilerWord extends BaseCreatedEntity {

    public static final int MIN_LENGTH = 2;
    public static final int MAX_LENGTH = 50;
    public static final int MAX_COUNT = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long themeId;

    @Column(nullable = false, updatable = false)
    private int partNo;

    @Column(nullable = false, length = MAX_LENGTH, updatable = false)
    private String word;

    public static SpoilerWord of(Long themeId, int partNo, String word) {
        SpoilerWord w = new SpoilerWord();
        w.themeId = themeId;
        w.partNo = partNo;
        w.word = word;
        return w;
    }
}
