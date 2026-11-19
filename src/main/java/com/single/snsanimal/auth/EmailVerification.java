package com.single.snsanimal.auth;

import com.single.snsanimal.global.entity.BaseCreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 가입 이메일 인증번호 1건. 메일은 보내지 않고 발급 응답으로 화면에 보여준다 (가입 전용).
 * 같은 이메일로 다시 요청하면 새 행이 생기고, 항상 가장 최근 행만 유효하다.
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EmailVerification extends BaseCreatedEntity {

    /** 인증번호 유효시간 */
    public static final Duration CODE_TTL = Duration.ofMinutes(10);
    /** 틀릴 수 있는 횟수. 넘으면 이 인증번호는 무효 → 다시 요청 */
    public static final int MAX_ATTEMPTS = 5;
    /** 인증 성공 후 이 시간 안에 가입해야 한다 */
    public static final Duration VERIFIED_TTL = Duration.ofMinutes(30);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100, updatable = false)
    private String email;

    @Column(nullable = false, length = 6, updatable = false, columnDefinition = "char(6)")
    private String code;

    @Column(nullable = false, updatable = false)
    private LocalDateTime expiresAt;

    private LocalDateTime verifiedAt;

    @Column(nullable = false)
    private int attemptCount;

    private EmailVerification(String email, String code, LocalDateTime expiresAt) {
        this.email = email;
        this.code = code;
        this.expiresAt = expiresAt;
        this.attemptCount = 0;
    }

    public static EmailVerification issue(String email, String code, LocalDateTime now) {
        return new EmailVerification(email, code, now.plus(CODE_TTL));
    }

    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(expiresAt);
    }

    public boolean isAttemptsExceeded() {
        return attemptCount >= MAX_ATTEMPTS;
    }

    public boolean isVerified() {
        return verifiedAt != null;
    }

    /** 인증 성공 후 VERIFIED_TTL 안이면 가입 가능 */
    public boolean isVerifiedAndFresh(LocalDateTime now) {
        return isVerified() && now.isBefore(verifiedAt.plus(VERIFIED_TTL));
    }

    /** 맞으면 인증 완료 처리 후 true, 틀리면 시도 횟수 +1 후 false */
    public boolean tryVerify(String inputCode, LocalDateTime now) {
        if (code.equals(inputCode)) {
            this.verifiedAt = now;
            return true;
        }
        this.attemptCount++;
        return false;
    }
}
