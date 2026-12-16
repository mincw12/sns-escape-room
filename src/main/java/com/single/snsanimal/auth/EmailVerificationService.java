package com.single.snsanimal.auth;

import com.single.snsanimal.auth.dto.EmailVerificationIssueResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.SignupPolicy;
import com.single.snsanimal.member.WithdrawnMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 가입 이메일 인증. 흐름: 발급(issue) → 전달(로컬은 화면, 운영은 메일: VerificationCodeSender) → 확인(verify) → 가입 시 assertVerified
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EmailVerificationService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmailVerificationRepository emailVerificationRepository;
    private final MemberRepository memberRepository;
    private final WithdrawnMemberRepository withdrawnMemberRepository;
    private final SignupPolicy signupPolicy;
    private final VerificationCodeSender codeSender;
    private final Clock clock;

    /** 인증번호 발급. 이미 가입(또는 탈퇴 보관)된 이메일이면 발급하지 않는다 */
    @Transactional
    public EmailVerificationIssueResponse issue(String rawEmail) {
        String email = signupPolicy.normalizeEmail(rawEmail);
        if (memberRepository.existsByEmail(email) || withdrawnMemberRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        EmailVerification verification = emailVerificationRepository.save(
                EmailVerification.issue(email, code, now()));
        codeSender.send(email, code); // 못 보내면 예외 → 발급도 롤백
        return new EmailVerificationIssueResponse(email, codeSender.exposesCode() ? code : null, verification.getExpiresAt(),
                EmailVerification.CODE_TTL.toSeconds());
    }

    /**
     * 인증번호 확인. 가장 최근에 발급한 인증번호만 유효하다.
     * noRollbackFor: 틀렸을 때 attempt_count +1 을 저장한 뒤 예외를 던져야 하는데,
     * 기본 설정이면 예외 때문에 롤백돼서 횟수가 안 쌓인다 (무제한 대입 가능해짐).
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public void verify(String rawEmail, String code) {
        EmailVerification verification = findLatest(signupPolicy.normalizeEmail(rawEmail));
        LocalDateTime now = now();

        if (verification.isVerified()) {
            return; // 이미 인증됨 (버튼 중복 클릭 등) → 성공으로 처리
        }
        if (verification.isExpired(now)) {
            throw new BusinessException(ErrorCode.VERIFICATION_EXPIRED);
        }
        if (verification.isAttemptsExceeded()) {
            throw new BusinessException(ErrorCode.VERIFICATION_ATTEMPTS_EXCEEDED);
        }
        if (!verification.tryVerify(code, now)) {
            throw new BusinessException(verification.isAttemptsExceeded()
                    ? ErrorCode.VERIFICATION_ATTEMPTS_EXCEEDED
                    : ErrorCode.VERIFICATION_CODE_MISMATCH);
        }
    }

    /** 가입 시 호출: 인증 완료 후 30분 안이어야 한다 (email 은 정규화된 값) */
    public void assertVerified(String normalizedEmail) {
        boolean verified = emailVerificationRepository.findTopByEmailOrderByIdDesc(normalizedEmail)
                .map(v -> v.isVerifiedAndFresh(now()))
                .orElse(false);
        if (!verified) {
            throw new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED);
        }
    }

    private EmailVerification findLatest(String email) {
        return emailVerificationRepository.findTopByEmailOrderByIdDesc(email)
                .orElseThrow(() -> new BusinessException(ErrorCode.VERIFICATION_NOT_FOUND));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
