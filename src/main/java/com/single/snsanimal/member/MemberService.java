package com.single.snsanimal.member;

import com.single.snsanimal.auth.EmailVerificationService;
import com.single.snsanimal.auth.MemberRecovery;
import com.single.snsanimal.auth.MemberRecoveryRepository;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.dto.MeResponse;
import com.single.snsanimal.member.dto.SignupRequest;
import com.single.snsanimal.member.dto.SignupResponse;
import com.single.snsanimal.stage.Stage;
import com.single.snsanimal.stage.StageProgress;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageRepository;
import com.single.snsanimal.stage.dto.StageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService {

    private final MemberRepository memberRepository;
    private final WithdrawnMemberRepository withdrawnMemberRepository;
    private final MemberRecoveryRepository memberRecoveryRepository;
    private final StageRepository stageRepository;
    private final StageProgressRepository stageProgressRepository;
    private final EmailVerificationService emailVerificationService;
    private final SignupPolicy signupPolicy;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    /**
     * 내 정보. 토큰은 아직 유효한데 회원이 없거나 탈퇴했으면 401.
     * (Access 토큰은 DB를 보지 않으므로 탈퇴 직후 최대 30분은 살아 있다. 개인정보를 돌려주는 여기서는 상태를 다시 확인한다)
     */
    public MeResponse getMe(Long memberId) {
        Member member = memberRepository.findById(memberId)
                .filter(m -> !m.isWithdrawn())
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_REQUIRED));
        StageResponse currentStage = stageProgressRepository.findInProgressWithStage(memberId)
                .map(progress -> StageResponse.of(progress.getStage()))
                .orElse(null);
        return new MeResponse(member.getId(), member.getLoginId(), member.getEmail(), member.getNickname(),
                member.getRole(), member.getStatus(), currentStage,
                stageProgressRepository.hasClearedTutorial(memberId));
    }

    /** 실시간 아이디 확인. 예약어면 400, 사용 중(탈퇴 보관 포함)이면 available = false */
    public boolean isLoginIdAvailable(String loginId) {
        String normalized = signupPolicy.normalizeLoginId(loginId);
        validateLoginIdRule(normalized);
        return !isLoginIdTaken(normalized);
    }

    /** 실시간 이메일 확인. 사용 중(탈퇴 보관 포함)이면 available = false */
    public boolean isEmailAvailable(String email) {
        return !isEmailTaken(signupPolicy.normalizeEmail(email));
    }

    /** 실시간 닉네임 확인. 금칙어면 400, 사용 중(탈퇴 보관 포함)이면 available = false */
    public boolean isNicknameAvailable(String nickname) {
        validateNicknameRule(nickname);
        return !isNicknameTaken(nickname);
    }

    @Transactional
    public SignupResponse signup(SignupRequest request) {
        String loginId = signupPolicy.normalizeLoginId(request.getLoginId());
        String email = signupPolicy.normalizeEmail(request.getEmail());
        String password = request.getPassword();
        String nickname = request.getNickname();

        // 1. 규칙 검사 (형식 검사는 DTO에서 이미 끝남)
        if (!password.equals(request.getPasswordConfirm())) {
            throw new BusinessException(ErrorCode.PASSWORD_CONFIRM_MISMATCH);
        }
        validateLoginIdRule(loginId);
        if (signupPolicy.passwordContainsLoginId(password, loginId)) {
            throw new BusinessException(ErrorCode.PASSWORD_CONTAINS_LOGIN_ID);
        }
        validateNicknameRule(nickname);

        // 2. 중복 검사 (1차 방어): 사용 중인 회원 + 탈퇴 보관 중인 값
        if (isLoginIdTaken(loginId)) {
            throw new BusinessException(ErrorCode.DUPLICATE_LOGIN_ID);
        }
        if (isEmailTaken(email)) {
            throw new BusinessException(ErrorCode.DUPLICATE_EMAIL);
        }
        if (isNicknameTaken(nickname)) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }

        // 3. 이메일 인증 확인 (인증 완료 후 30분 안)
        emailVerificationService.assertVerified(email);

        // 4. 저장 (2차 방어): 조회와 저장 사이에 같은 값으로 동시에 가입하면 DB UNIQUE 제약이 막음.
        //    saveAndFlush 로 INSERT 를 즉시 실행해야 여기서 예외를 잡을 수 있음 (save 만 하면 커밋 시점에 터짐)
        Member member = Member.signup(loginId, email, passwordEncoder.encode(password), nickname);
        try {
            memberRepository.saveAndFlush(member);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(resolveDuplicateError(e));
        }

        // 5. 비밀 질문 (답은 정규화 후 해시)
        String answerHash = passwordEncoder.encode(MemberRecovery.normalizeAnswer(request.getRecoveryAnswer()));
        memberRecoveryRepository.save(MemberRecovery.create(member, request.getRecoveryQuestion(), answerHash));

        // 6. 1단계 방 시작 (PLAN.md 4장: 가입하면 바로 ACTIVE + 1단계)
        Stage firstStage = stageRepository.findFirstByOrderByPartNoAscStageNoAsc()
                .orElseThrow(() -> new IllegalStateException("방 데이터가 없습니다 (V4__seed_stage.sql 확인)"));
        stageProgressRepository.save(StageProgress.start(member, firstStage, LocalDateTime.now(clock)));

        return new SignupResponse(member.getId(), member.getNickname(), member.getStatus());
    }

    private void validateLoginIdRule(String normalizedLoginId) {
        if (signupPolicy.isReservedLoginId(normalizedLoginId)) {
            throw new BusinessException(ErrorCode.RESERVED_LOGIN_ID);
        }
    }

    private void validateNicknameRule(String nickname) {
        if (signupPolicy.containsBannedWord(nickname)) {
            throw new BusinessException(ErrorCode.BANNED_NICKNAME);
        }
    }

    private boolean isLoginIdTaken(String loginId) {
        return memberRepository.existsByLoginId(loginId) || withdrawnMemberRepository.existsByLoginId(loginId);
    }

    private boolean isEmailTaken(String email) {
        return memberRepository.existsByEmail(email) || withdrawnMemberRepository.existsByEmail(email);
    }

    private boolean isNicknameTaken(String nickname) {
        return memberRepository.existsByNickname(nickname) || withdrawnMemberRepository.existsByNickname(nickname);
    }

    /** 어떤 UNIQUE 제약(V1__create_member.sql 의 제약 이름)에 걸렸는지로 에러 코드 결정 */
    private ErrorCode resolveDuplicateError(DataIntegrityViolationException e) {
        String message = String.valueOf(e.getMostSpecificCause().getMessage());
        if (message.contains("uk_member_nickname")) {
            return ErrorCode.DUPLICATE_NICKNAME;
        }
        if (message.contains("uk_member_email")) {
            return ErrorCode.DUPLICATE_EMAIL;
        }
        return ErrorCode.DUPLICATE_LOGIN_ID;
    }
}
