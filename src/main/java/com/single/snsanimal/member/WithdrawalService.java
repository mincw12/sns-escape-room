package com.single.snsanimal.member;

import com.single.snsanimal.auth.EmailVerificationRepository;
import com.single.snsanimal.auth.MemberRecoveryRepository;
import com.single.snsanimal.auth.RefreshTokenRepository;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 회원 탈퇴 (PLAN.md 4장).
 * member 행은 지우지 않는다: 글·댓글·단계 진행·정답 제출 기록이 member 를 FK 로 참조하고 있어서
 * 지우면 그 기록들이 함께 사라지거나 FK 오류가 난다. 대신 식별 정보만 바꾸고 원래 값은 보관한다.
 * 단계 진행 기록(stage_progress)도 남긴다 (글쓴이 표시는 "탈퇴한 회원"으로 바뀐다).
 */
@Service
@RequiredArgsConstructor
public class WithdrawalService {

    private final MemberRepository memberRepository;
    private final WithdrawnMemberRepository withdrawnMemberRepository;
    private final MemberRecoveryRepository memberRecoveryRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final EmailVerificationRepository emailVerificationRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Transactional
    public void withdraw(Long memberId, String rawPassword) {
        Member member = memberRepository.findById(memberId)
                .filter(m -> !m.isWithdrawn())
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_REQUIRED));

        // 토큰만 가진 사람(예: 잠깐 자리 비운 PC)이 탈퇴시키지 못하게 비밀번호를 다시 확인
        if (!passwordEncoder.matches(rawPassword, member.getPassword())) {
            throw new BusinessException(ErrorCode.PASSWORD_MISMATCH);
        }
        withdrawNow(member);
    }

    /**
     * 관리자 강제 탈퇴 (PLAN.md 4장 관리자 페이지). 비밀번호 확인 없이 일반 탈퇴와 같은 처리를 한다.
     * 누가 해도 되는지(관리자인지, 대상이 관리자가 아닌지)와 작업 기록은 부르는 쪽(AdminMemberService)이 맡는다.
     */
    @Transactional
    public void forceWithdraw(Member member) {
        if (member.isWithdrawn()) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        withdrawNow(member);
    }

    private void withdrawNow(Member member) {
        Long memberId = member.getId();
        String originalEmail = member.getEmail();

        // 1. 원래 아이디·이메일·닉네임 보관 (값을 바꾸기 전에!) → 보관 중 재가입 불가
        withdrawnMemberRepository.save(WithdrawnMember.keep(member, LocalDateTime.now(clock)));
        // 2. member 의 식별 정보 교체 + 비밀번호 제거 + WITHDRAWN
        member.withdraw();
        // 3. 모든 기기 로그아웃
        refreshTokenRepository.deleteAllByMemberId(memberId);
        // 4. 더 이상 쓸 일 없는 민감 정보 정리: 비밀 질문 답(해시), 이메일 인증 기록
        memberRecoveryRepository.deleteById(memberId);
        emailVerificationRepository.deleteAllByEmail(originalEmail);
    }
}
