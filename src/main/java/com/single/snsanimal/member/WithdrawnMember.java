package com.single.snsanimal.member;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 탈퇴한 회원의 원래 아이디·이메일·닉네임 보관. 보관 중에는 같은 값으로 가입할 수 없다.
 * 30일이 지나면 관리자가 목록을 보고 직접 삭제한다 (자동 삭제 배치 없음).
 * 삭제 시점을 예측할 수 없게 해서 "탈퇴 후 정확히 30일 뒤 재가입" 악용을 막는 의도다 (설계서 3.4).
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WithdrawnMember {

    /** 최소 보관 기간. 이 기간이 지나야 관리자가 삭제할 수 있다 */
    public static final Duration MIN_RETENTION = Duration.ofDays(30);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, unique = true, updatable = false)
    private Member member;

    @Column(nullable = false, unique = true, length = 20, updatable = false)
    private String loginId;

    @Column(nullable = false, unique = true, length = 100, updatable = false)
    private String email;

    @Column(nullable = false, unique = true, length = 10, updatable = false)
    private String nickname;

    @Column(nullable = false, updatable = false)
    private LocalDateTime withdrawnAt;

    private WithdrawnMember(Member member, LocalDateTime withdrawnAt) {
        this.member = member;
        this.loginId = member.getLoginId();
        this.email = member.getEmail();
        this.nickname = member.getNickname();
        this.withdrawnAt = withdrawnAt;
    }

    /** member.withdraw() 로 값을 바꾸기 "전에" 호출해서 원래 값을 복사해 둔다 */
    public static WithdrawnMember keep(Member member, LocalDateTime withdrawnAt) {
        return new WithdrawnMember(member, withdrawnAt);
    }

    public boolean isDeletable(LocalDateTime now) {
        return !withdrawnAt.plus(MIN_RETENTION).isAfter(now);
    }
}
