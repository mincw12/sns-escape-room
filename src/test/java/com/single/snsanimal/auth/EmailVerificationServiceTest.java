package com.single.snsanimal.auth;

import com.single.snsanimal.auth.dto.EmailVerificationIssueResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.SignupPolicy;
import com.single.snsanimal.member.WithdrawnMemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.matches;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final String EMAIL = "rabbit01@test.com";
    private static final LocalDateTime ISSUED_AT = LocalDateTime.of(2026, 11, 20, 12, 0);

    @Mock EmailVerificationRepository emailVerificationRepository;
    @Mock MemberRepository memberRepository;
    @Mock WithdrawnMemberRepository withdrawnMemberRepository;
    @Mock VerificationCodeSender codeSender;

    private EmailVerificationService serviceAt(LocalDateTime now) {
        Clock fixed = Clock.fixed(now.atZone(SEOUL).toInstant(), SEOUL);
        return new EmailVerificationService(emailVerificationRepository, memberRepository,
                withdrawnMemberRepository, new SignupPolicy(), codeSender, fixed);
    }

    private EmailVerification latest;

    @BeforeEach
    void setUp() {
        latest = EmailVerification.issue(EMAIL, "123456", ISSUED_AT);
    }

    private void givenLatest() {
        given(emailVerificationRepository.findTopByEmailOrderByIdDesc(EMAIL)).willReturn(Optional.of(latest));
    }

    private void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    @Test
    void 발급하면_6자리_숫자와_10분_뒤_만료시각을_돌려준다() {
        given(emailVerificationRepository.save(any())).willAnswer(inv -> inv.getArgument(0));
        given(codeSender.exposesCode()).willReturn(true); // 로컬 데모

        EmailVerificationIssueResponse response = serviceAt(ISSUED_AT).issue(" Rabbit01@Test.com ");

        assertThat(response.getEmail()).isEqualTo(EMAIL);
        assertThat(response.getCode()).matches("^\\d{6}$");
        assertThat(response.getExpiresAt()).isEqualTo(ISSUED_AT.plusMinutes(10));
    }

    @Test
    void 운영은_인증번호를_메일로만_보내고_응답에_담지_않는다() {
        given(emailVerificationRepository.save(any())).willAnswer(inv -> inv.getArgument(0));
        given(codeSender.exposesCode()).willReturn(false);

        EmailVerificationIssueResponse response = serviceAt(ISSUED_AT).issue(EMAIL);

        assertThat(response.getCode()).isNull();
        then(codeSender).should().send(eq(EMAIL), matches("^\\d{6}$"));
    }

    @Test
    void 메일을_못_보내면_발급_실패로_알린다() {
        given(emailVerificationRepository.save(any())).willAnswer(inv -> inv.getArgument(0));
        willThrow(new BusinessException(ErrorCode.VERIFICATION_SEND_FAILED)).given(codeSender).send(any(), any());

        assertError(() -> serviceAt(ISSUED_AT).issue(EMAIL), ErrorCode.VERIFICATION_SEND_FAILED);
    }

    @Test
    void 이미_가입된_이메일이면_발급하지_않는다() {
        given(memberRepository.existsByEmail(EMAIL)).willReturn(true);
        assertError(() -> serviceAt(ISSUED_AT).issue(EMAIL), ErrorCode.DUPLICATE_EMAIL);
    }

    @Test
    void 맞는_번호면_인증되고_30분_안에는_가입_가능하다() {
        givenLatest();
        serviceAt(ISSUED_AT.plusMinutes(3)).verify(EMAIL, "123456");

        assertThat(latest.isVerified()).isTrue();
        assertThatCode(() -> serviceAt(ISSUED_AT.plusMinutes(32)).assertVerified(EMAIL)).doesNotThrowAnyException();
        assertError(() -> serviceAt(ISSUED_AT.plusMinutes(34)).assertVerified(EMAIL), ErrorCode.EMAIL_NOT_VERIFIED);
    }

    @Test
    void 틀린_번호면_시도_횟수가_늘고_5회째부터는_시도_초과() {
        givenLatest();
        EmailVerificationService service = serviceAt(ISSUED_AT.plusMinutes(1));

        for (int i = 1; i <= 4; i++) {
            assertError(() -> service.verify(EMAIL, "000000"), ErrorCode.VERIFICATION_CODE_MISMATCH);
        }
        assertError(() -> service.verify(EMAIL, "000000"), ErrorCode.VERIFICATION_ATTEMPTS_EXCEEDED);
        // 횟수를 다 쓴 뒤에는 맞는 번호를 넣어도 실패
        assertError(() -> service.verify(EMAIL, "123456"), ErrorCode.VERIFICATION_ATTEMPTS_EXCEEDED);
        assertThat(latest.getAttemptCount()).isEqualTo(5);
        assertThat(latest.isVerified()).isFalse();
    }

    @Test
    void 만료된_번호는_맞아도_실패() {
        givenLatest();
        assertError(() -> serviceAt(ISSUED_AT.plusMinutes(10)).verify(EMAIL, "123456"), ErrorCode.VERIFICATION_EXPIRED);
    }

    @Test
    void 발급_이력이_없으면_먼저_요청하라는_에러() {
        given(emailVerificationRepository.findTopByEmailOrderByIdDesc(EMAIL)).willReturn(Optional.empty());
        assertError(() -> serviceAt(ISSUED_AT).verify(EMAIL, "123456"), ErrorCode.VERIFICATION_NOT_FOUND);
    }

    @Test
    void 인증하지_않은_이메일로는_가입_불가() {
        givenLatest();
        assertError(() -> serviceAt(ISSUED_AT.plusMinutes(1)).assertVerified(EMAIL), ErrorCode.EMAIL_NOT_VERIFIED);
    }

    @Test
    void Clock_고정이_실제로_적용되는지_확인용() {
        Instant instant = ISSUED_AT.atZone(SEOUL).toInstant();
        assertThat(LocalDateTime.now(Clock.fixed(instant, SEOUL))).isEqualTo(ISSUED_AT);
    }
}
