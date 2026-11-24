package com.single.snsanimal.member;

import com.single.snsanimal.auth.EmailVerificationService;
import com.single.snsanimal.auth.MemberRecovery;
import com.single.snsanimal.auth.MemberRecoveryRepository;
import com.single.snsanimal.auth.RecoveryQuestion;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.dto.SignupRequest;
import com.single.snsanimal.member.dto.SignupResponse;
import com.single.snsanimal.stage.Stage;
import com.single.snsanimal.stage.StageProgress;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageProgressStatus;
import com.single.snsanimal.stage.StageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 24, 12, 0);

    @Mock MemberRepository memberRepository;
    @Mock WithdrawnMemberRepository withdrawnMemberRepository;
    @Mock MemberRecoveryRepository memberRecoveryRepository;
    @Mock StageRepository stageRepository;
    @Mock StageProgressRepository stageProgressRepository;
    @Mock EmailVerificationService emailVerificationService;
    @Mock PasswordEncoder passwordEncoder;

    MemberService memberService;

    @BeforeEach
    void setUp() {
        // SignupPolicy 는 규칙 자체를 검증해야 하므로 mock 이 아닌 실제 객체 사용
        memberService = new MemberService(memberRepository, withdrawnMemberRepository, memberRecoveryRepository,
                stageRepository, stageProgressRepository, emailVerificationService, new SignupPolicy(), passwordEncoder,
                Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL));
    }

    private static Stage firstStage() {
        Stage stage = BeanUtils.instantiateClass(Stage.class);
        ReflectionTestUtils.setField(stage, "id", 1L);
        ReflectionTestUtils.setField(stage, "stageNo", 1);
        ReflectionTestUtils.setField(stage, "partNo", 1);
        return stage;
    }

    /** 가입 성공 경로에 필요한 저장 동작 (id 채우기, 1단계 방) */
    private void givenSignupSucceeds() {
        given(passwordEncoder.encode(any())).willAnswer(inv -> "hash(" + inv.getArgument(0) + ")");
        // 실제 DB처럼 저장 시 AUTO_INCREMENT id 를 채워줌
        given(memberRepository.saveAndFlush(any())).willAnswer(inv -> {
            Member member = inv.getArgument(0);
            ReflectionTestUtils.setField(member, "id", 1L);
            return member;
        });
    }

    private SignupRequest request(String loginId, String email, String password, String confirm, String nickname) {
        return new SignupRequest(loginId, email, password, confirm, nickname, RecoveryQuestion.FIRST_PET, " 초 코 ");
    }

    private SignupRequest validRequest() {
        return request("rabbit01", "rabbit01@test.com", "abcd1234!", "abcd1234!", "토끼좋아");
    }

    private void assertError(SignupRequest request, ErrorCode expected) {
        assertThatThrownBy(() -> memberService.signup(request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    @Test
    void 가입_성공시_아이디_이메일은_소문자로_비밀번호와_비밀질문_답은_해시로_저장되고_ACTIVE() {
        givenSignupSucceeds();
        given(stageRepository.findFirstByOrderByPartNoAscStageNoAsc()).willReturn(Optional.of(firstStage()));

        SignupResponse response = memberService.signup(
                request(" Rabbit01 ", " Rabbit01@Test.com ", "abcd1234!", "abcd1234!", "토끼좋아"));

        ArgumentCaptor<Member> memberCaptor = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository).saveAndFlush(memberCaptor.capture());
        Member saved = memberCaptor.getValue();
        assertThat(saved.getLoginId()).isEqualTo("rabbit01");
        assertThat(saved.getEmail()).isEqualTo("rabbit01@test.com");
        assertThat(saved.getPassword()).isEqualTo("hash(abcd1234!)");
        assertThat(saved.getRole()).isEqualTo(MemberRole.USER);
        verify(emailVerificationService).assertVerified("rabbit01@test.com");

        ArgumentCaptor<MemberRecovery> recoveryCaptor = ArgumentCaptor.forClass(MemberRecovery.class);
        verify(memberRecoveryRepository).save(recoveryCaptor.capture());
        assertThat(recoveryCaptor.getValue().getQuestion()).isEqualTo(RecoveryQuestion.FIRST_PET);
        assertThat(recoveryCaptor.getValue().getAnswerHash()).isEqualTo("hash(초코)"); // 공백 제거 후 해시

        assertThat(response.getMemberId()).isEqualTo(1L);
        assertThat(response.getStatus()).isEqualTo(MemberStatus.ACTIVE);
    }

    @Test
    void 가입하면_1단계_방이_진행_중으로_시작된다() {
        givenSignupSucceeds();
        given(stageRepository.findFirstByOrderByPartNoAscStageNoAsc()).willReturn(Optional.of(firstStage()));

        memberService.signup(validRequest());

        ArgumentCaptor<StageProgress> captor = ArgumentCaptor.forClass(StageProgress.class);
        verify(stageProgressRepository).save(captor.capture());
        StageProgress progress = captor.getValue();
        assertThat(progress.getStage().getStageNo()).isEqualTo(1);
        assertThat(progress.getStatus()).isEqualTo(StageProgressStatus.IN_PROGRESS);
        assertThat(progress.getStartedAt()).isEqualTo(NOW);
        assertThat(progress.getMember().getId()).isEqualTo(1L);
    }

    @Test
    void 방_데이터가_없으면_가입을_끝내지_못한다() {
        givenSignupSucceeds();
        given(stageRepository.findFirstByOrderByPartNoAscStageNoAsc()).willReturn(Optional.empty());

        assertThatThrownBy(() -> memberService.signup(validRequest()))
                .isInstanceOf(IllegalStateException.class);
        verify(stageProgressRepository, never()).save(any());
    }

    @Test
    void 비밀번호_확인이_다르면_MEMBER_003() {
        assertError(request("rabbit01", "rabbit01@test.com", "abcd1234!", "different1!", "토끼좋아"),
                ErrorCode.PASSWORD_CONFIRM_MISMATCH);
        verify(memberRepository, never()).saveAndFlush(any());
    }

    @Test
    void 예약어_아이디는_대소문자_상관없이_MEMBER_004() {
        assertError(request("Admin", "rabbit01@test.com", "abcd1234!", "abcd1234!", "토끼좋아"),
                ErrorCode.RESERVED_LOGIN_ID);
    }

    @Test
    void 비밀번호에_아이디가_들어가면_대소문자_상관없이_MEMBER_005() {
        assertError(request("rabbit01", "rabbit01@test.com", "RABBIT01!x", "RABBIT01!x", "토끼좋아"),
                ErrorCode.PASSWORD_CONTAINS_LOGIN_ID);
    }

    @Test
    void 운영자_사칭_닉네임은_MEMBER_006() {
        assertError(request("rabbit01", "rabbit01@test.com", "abcd1234!", "abcd1234!", "공식운영자"),
                ErrorCode.BANNED_NICKNAME);
    }

    @Test
    void 탈퇴회원으로_시작하는_닉네임은_탈퇴_처리와_겹치므로_MEMBER_006() {
        assertError(request("rabbit01", "rabbit01@test.com", "abcd1234!", "abcd1234!", "탈퇴회원5"),
                ErrorCode.BANNED_NICKNAME);
    }

    @Test
    void 사용_중인_아이디면_MEMBER_001() {
        given(memberRepository.existsByLoginId("rabbit01")).willReturn(true);
        assertError(validRequest(), ErrorCode.DUPLICATE_LOGIN_ID);
    }

    @Test
    void 탈퇴_보관_중인_아이디도_MEMBER_001() {
        given(withdrawnMemberRepository.existsByLoginId("rabbit01")).willReturn(true);
        assertError(validRequest(), ErrorCode.DUPLICATE_LOGIN_ID);
    }

    @Test
    void 탈퇴_보관_중인_이메일이면_MEMBER_007() {
        given(withdrawnMemberRepository.existsByEmail("rabbit01@test.com")).willReturn(true);
        assertError(validRequest(), ErrorCode.DUPLICATE_EMAIL);
    }

    @Test
    void 탈퇴_보관_중인_닉네임이면_MEMBER_002() {
        given(withdrawnMemberRepository.existsByNickname("토끼좋아")).willReturn(true);
        assertError(validRequest(), ErrorCode.DUPLICATE_NICKNAME);
    }

    @Test
    void 이메일_인증을_안_했으면_가입되지_않는다() {
        willThrow(new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED))
                .given(emailVerificationService).assertVerified("rabbit01@test.com");

        assertError(validRequest(), ErrorCode.EMAIL_NOT_VERIFIED);
        verify(memberRepository, never()).saveAndFlush(any());
    }

    @Test
    void 동시_가입으로_DB_UNIQUE_제약에_걸리면_해당_중복_에러로_변환한다() {
        given(passwordEncoder.encode(any())).willReturn("encoded");
        given(memberRepository.saveAndFlush(any()))
                .willThrow(new DataIntegrityViolationException("Duplicate entry 'x' for key 'member.uk_member_email'"));

        assertError(validRequest(), ErrorCode.DUPLICATE_EMAIL);
        verify(memberRecoveryRepository, never()).save(any());
    }

    @Test
    void 아이디_확인_API는_대문자로_입력해도_소문자로_조회한다() {
        given(memberRepository.existsByLoginId("rabbit01")).willReturn(true);
        assertThat(memberService.isLoginIdAvailable("RABBIT01")).isFalse();
    }
}
