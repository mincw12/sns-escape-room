package com.single.snsanimal.achievement;

import com.single.snsanimal.member.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * 회원이 얻은 업적 하나. UNIQUE(member_id, achievement) 로 한 번만.
 * 넣기는 MemberAchievementRepository.insertIfAbsent (동시에 같은 업적을 두 번 줘도 충돌 없이).
 * notifiedAt = 화면에 토스트로 알린 시각 (null = 아직)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberAchievement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private Achievement achievement;

    @Column(nullable = false, updatable = false)
    private LocalDateTime earnedAt;

    private LocalDateTime notifiedAt;

    public void markNotified(LocalDateTime now) {
        this.notifiedAt = now;
    }
}
