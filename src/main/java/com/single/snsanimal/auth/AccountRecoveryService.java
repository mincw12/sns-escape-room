package com.single.snsanimal.auth;

import com.single.snsanimal.auth.dto.RecoveryQuestionResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.SignupPolicy;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 아이디·비밀번호 찾기 (PLAN.md 4장, 비밀 질문 방식).
 * 흐름: 이메일(+ 아이디)로 내 비밀 질문 보기 → 답을 맞히면 아이디를 보여 주거나 새 비밀번호로 바꾼다.
 *
 * - 답을 연속 5번 틀리면 30분 잠금. 아이디 찾기·비밀번호 찾기가 같은 횟수를 쓴다 (member_recovery.failed_count).
 * - 회원이 없을 때 "없다"고 알리는 것: 가입 폼의 이메일 중복 확인이 이미 같은 정보를 주므로 숨겨도 얻는 게 없다.
 *   대신 답은 서버에서만 비교하고, 틀린 답은 횟수를 남긴다.
 * - 비밀번호를 바꾸면 모든 기기에서 로그아웃시키고 (남이 쓰던 Refresh 토큰도 끊긴다), 로그인 실패 횟수도 지운다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountRecoveryService {

    private final MemberRepository memberRepository;
    private final MemberRecoveryRepository memberRecoveryRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final LoginAttemptLimiter loginAttemptLimiter;
    private final SignupPolicy signupPolicy;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    /**
     * 내 비밀 질문. 잠금 중이면 질문도 보여 주지 않는다 (답을 쳐 보기 전에 막혔다는 걸 알 수 있게).
     * @param rawLoginId 비밀번호 찾기일 때 아이디, 아이디 찾기면 null
     */
    public RecoveryQuestionResponse question(String rawEmail, String rawLoginId) {
        Member member = findMember(rawEmail, rawLoginId);
        MemberRecovery recovery = memberRecoveryRepository.findById(member.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RECOVERY_MEMBER_NOT_FOUND));
        if (recovery.isLocked(now())) {
            throw new BusinessException(ErrorCode.RECOVERY_LOCKED);
        }
        RecoveryQuestion question = recovery.getQuestion();
        return new RecoveryQuestionResponse(question.name(), question.getText());
    }

    /**
     * 아이디 찾기. 메일을 보내지 않으므로 답을 맞히면 아이디를 그대로 돌려준다.
     * noRollbackFor: 틀렸을 때 실패 횟수를 저장한 뒤 예외를 던져야 한다 (롤백되면 무제한 대입이 된다)
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public String findLoginId(String rawEmail, String answer) {
        Member member = findMember(rawEmail, null);
        verifyAnswer(member, answer);
        return member.getLoginId();
    }

    /** 비밀번호 재설정. 새 비밀번호 규칙은 답을 확인하기 전에 본다 (규칙을 틀려서 답 기회를 쓰지 않게) */
    @Transactional(noRollbackFor = BusinessException.class)
    public void resetPassword(String rawLoginId, String rawEmail, String answer,
                              String newPassword, String newPasswordConfirm) {
        Member member = findMember(rawEmail, rawLoginId);
        if (!newPassword.equals(newPasswordConfirm)) {
            throw new BusinessException(ErrorCode.PASSWORD_CONFIRM_MISMATCH);
        }
        if (signupPolicy.passwordContainsLoginId(newPassword, member.getLoginId())) {
            throw new BusinessException(ErrorCode.PASSWORD_CONTAINS_LOGIN_ID);
        }
        verifyAnswer(member, answer);

        member.changePassword(passwordEncoder.encode(newPassword));
        refreshTokenRepository.deleteAllByMemberId(member.getId());
        loginAttemptLimiter.reset(LoginAttemptLimiter.loginIdKey(member.getLoginId()));
    }

    /** 이메일로 회원을 찾고, 아이디가 있으면 같은 회원인지까지 본다. 다르면 없는 것과 같은 에러 */
    private Member findMember(String rawEmail, String rawLoginId) {
        Member member = memberRepository.findByEmail(signupPolicy.normalizeEmail(rawEmail))
                .filter(m -> !m.isWithdrawn())
                .orElseThrow(() -> new BusinessException(ErrorCode.RECOVERY_MEMBER_NOT_FOUND));
        if (rawLoginId != null && !rawLoginId.isBlank()
                && !member.getLoginId().equals(signupPolicy.normalizeLoginId(rawLoginId))) {
            throw new BusinessException(ErrorCode.RECOVERY_MEMBER_NOT_FOUND);
        }
        return member;
    }

    /** 잠금 확인 → 답 비교. 틀리면 횟수 +1 (5번째면 30분 잠금) */
    private void verifyAnswer(Member member, String answer) {
        LocalDateTime now = now();
        MemberRecovery recovery = memberRecoveryRepository.findForUpdate(member.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RECOVERY_MEMBER_NOT_FOUND));
        if (recovery.isLocked(now)) {
            throw new BusinessException(ErrorCode.RECOVERY_LOCKED);
        }
        if (!passwordEncoder.matches(MemberRecovery.normalizeAnswer(answer), recovery.getAnswerHash())) {
            boolean locked = recovery.recordFailure(now);
            throw new BusinessException(locked ? ErrorCode.RECOVERY_LOCKED : ErrorCode.RECOVERY_ANSWER_MISMATCH);
        }
        recovery.recordSuccess();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
