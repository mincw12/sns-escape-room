package com.single.snsanimal.member;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.dto.SignupRequest;
import com.single.snsanimal.member.dto.SignupResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    @Mock
    MemberRepository memberRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    @InjectMocks
    MemberService memberService;

    private SignupRequest request(String email, String password, String confirm, String nickname) {
        return new SignupRequest(email, password, confirm, nickname);
    }

    @Test
    void 회원가입_성공시_ONBOARDING_상태이고_비밀번호는_암호화되고_이메일은_소문자로_저장된다() {
        given(passwordEncoder.encode("abcd1234!")).willReturn("encoded");
        // 실제 DB처럼 저장 시 AUTO_INCREMENT id 를 채워줌
        given(memberRepository.saveAndFlush(any())).willAnswer(invocation -> {
            Member member = invocation.getArgument(0);
            ReflectionTestUtils.setField(member, "id", 1L);
            return member;
        });

        SignupResponse response = memberService.signup(
                request(" User@Test.com ", "abcd1234!", "abcd1234!", "토끼좋아"));

        ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository).saveAndFlush(captor.capture());
        Member saved = captor.getValue();
        assertThat(saved.getEmail()).isEqualTo("user@test.com");
        assertThat(saved.getPassword()).isEqualTo("encoded");
        assertThat(saved.getRole()).isEqualTo(MemberRole.USER);
        assertThat(response.getMemberId()).isEqualTo(1L);
        assertThat(response.getNickname()).isEqualTo("토끼좋아");
        assertThat(response.getStatus()).isEqualTo(MemberStatus.ONBOARDING);
    }

    @Test
    void 비밀번호_확인이_다르면_MEMBER_003() {
        assertThatThrownBy(() -> memberService.signup(
                request("user@test.com", "abcd1234!", "different1!", "토끼좋아")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PASSWORD_CONFIRM_MISMATCH);
        verify(memberRepository, never()).saveAndFlush(any());
    }

    @Test
    void 이메일이_중복이면_MEMBER_001() {
        given(memberRepository.existsByEmail("user@test.com")).willReturn(true);

        assertThatThrownBy(() -> memberService.signup(
                request("user@test.com", "abcd1234!", "abcd1234!", "토끼좋아")))
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_EMAIL);
    }

    @Test
    void 닉네임이_중복이면_MEMBER_002() {
        given(memberRepository.existsByNickname("토끼좋아")).willReturn(true);

        assertThatThrownBy(() -> memberService.signup(
                request("user@test.com", "abcd1234!", "abcd1234!", "토끼좋아")))
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_NICKNAME);
    }

    @Test
    void 동시_가입으로_DB_UNIQUE_제약에_걸리면_해당_중복_에러로_변환한다() {
        given(passwordEncoder.encode(any())).willReturn("encoded");
        given(memberRepository.saveAndFlush(any()))
                .willThrow(new DataIntegrityViolationException("Duplicate entry '토끼좋아' for key 'member.uk_member_nickname'"));

        assertThatThrownBy(() -> memberService.signup(
                request("user@test.com", "abcd1234!", "abcd1234!", "토끼좋아")))
                .extracting("errorCode").isEqualTo(ErrorCode.DUPLICATE_NICKNAME);
    }
}
