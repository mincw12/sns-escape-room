package com.single.snsanimal.achievement;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 작성자 칭호: 얻은 업적 중 하나 (한 사람에 하나, member_id 가 기본키).
 * (member_id, achievement) 는 member_achievement 에 있어야 한다 — DB 외래키로도 막는다 (V12).
 * 칭호 이름은 저장하지 않고 Achievement enum 의 이름을 쓴다
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberTitle {

    @Id
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Achievement achievement;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    private MemberTitle(Long memberId, Achievement achievement, LocalDateTime now) {
        this.memberId = memberId;
        this.achievement = achievement;
        this.updatedAt = now;
    }

    public static MemberTitle of(Long memberId, Achievement achievement, LocalDateTime now) {
        return new MemberTitle(memberId, achievement, now);
    }

    public void change(Achievement achievement, LocalDateTime now) {
        this.achievement = achievement;
        this.updatedAt = now;
    }
}
