package com.single.snsanimal.member;

import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.member.dto.DuplicateCheckResponse;
import com.single.snsanimal.member.dto.MeResponse;
import com.single.snsanimal.member.dto.SignupRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Member", description = "회원")
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @Operation(summary = "내 정보", description = "로그인 필요 (성향 테스트 전 ONBOARDING 도 호출 가능)")
    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal AuthMember authMember) {
        return memberService.getMe(authMember.memberId());
    }

    @Operation(summary = "아이디 중복 확인", description = "available=true 면 사용 가능. 예약어는 400 MEMBER_004")
    @GetMapping("/check-login-id")
    public DuplicateCheckResponse checkLoginId(
            @RequestParam @Pattern(regexp = SignupRequest.LOGIN_ID_REGEX,
                    message = "아이디는 영문으로 시작하는 4~20자의 영문·숫자만 사용할 수 있습니다.") String loginId) {
        return new DuplicateCheckResponse(memberService.isLoginIdAvailable(loginId));
    }

    @Operation(summary = "이메일 중복 확인", description = "available=true 면 사용 가능")
    @GetMapping("/check-email")
    public DuplicateCheckResponse checkEmail(
            @RequestParam @NotBlank(message = "이메일을 입력해주세요.")
            @Email(message = "이메일 형식이 올바르지 않습니다.") String email) {
        return new DuplicateCheckResponse(memberService.isEmailAvailable(email));
    }

    @Operation(summary = "닉네임 중복 확인", description = "available=true 면 사용 가능. 금칙어는 400 MEMBER_006")
    @GetMapping("/check-nickname")
    public DuplicateCheckResponse checkNickname(
            @RequestParam @Pattern(regexp = SignupRequest.NICKNAME_REGEX,
                    message = "닉네임은 2~10자의 한글·영문·숫자만 사용할 수 있습니다.") String nickname) {
        return new DuplicateCheckResponse(memberService.isNicknameAvailable(nickname));
    }
}
