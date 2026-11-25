package com.single.snsanimal.member;

import com.single.snsanimal.global.entity.BaseCreatedEntity;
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
 * 관리자가 건 제재 한 건. 끝나거나 해제돼도 지우지 않는다 (회원별 제재 기록).
 * 걸려 있음 = 해제되지 않았고, 시작했고, 끝나지 않았다 (endsAt null = 영구)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberSanction extends BaseCreatedEntity {

    public static final int REASON_MAX_LENGTH = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, updatable = false)
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private SanctionType type;

    @Column(nullable = false, length = REASON_MAX_LENGTH, updatable = false)
    private String reason;

    @Column(nullable = false, updatable = false)
    private LocalDateTime startsAt;

    /** null = 영구 */
    @Column(updatable = false)
    private LocalDateTime endsAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admin_id", nullable = false, updatable = false)
    private Member admin;

    private LocalDateTime liftedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lifted_by")
    private Member liftedBy;

    private MemberSanction(Member member, SanctionType type, String reason, LocalDateTime startsAt,
                           LocalDateTime endsAt, Member admin) {
        this.member = member;
        this.type = type;
        this.reason = reason;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.admin = admin;
    }

    /** @param days 기간(일). null = 영구 */
    public static MemberSanction impose(Member member, SanctionType type, String reason, LocalDateTime now,
                                        Integer days, Member admin) {
        return new MemberSanction(member, type, reason, now, days == null ? null : now.plusDays(days), admin);
    }

    public boolean isActive(LocalDateTime now) {
        return liftedAt == null && !startsAt.isAfter(now) && (endsAt == null || endsAt.isAfter(now));
    }

    public void lift(Member admin, LocalDateTime now) {
        this.liftedAt = now;
        this.liftedBy = admin;
    }
}
