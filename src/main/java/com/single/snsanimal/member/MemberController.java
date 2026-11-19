package com.single.snsanimal.member;

import com.single.snsanimal.global.security.AuthMember;
import com.single.snsanimal.global.security.RefreshTokenCookie;
import com.single.snsanimal.member.dto.DuplicateCheckResponse;
import com.single.snsanimal.member.dto.MeResponse;
import com.single.snsanimal.member.dto.SignupRequest;
import com.single.snsanimal.member.dto.WithdrawRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Member", description = "회원")
@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;
    private final WithdrawalService withdrawalService;
    private final RefreshTokenCookie refreshTokenCookie;

    @Operation(summary = "내 정보", description = "로그인 필요 (성향 테스트 전 ONBOARDING 도 호출 가능)")
    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal AuthMember authMember) {
        return memberService.getMe(authMember.memberId());
    }

    @Operation(summary = "회원 탈퇴",
            description = "비밀번호 재확인 필요. 원래 아이디·이메일·닉네임은 최소 30일 보관되어 그동안 재가입에 쓸 수 없다. 모든 기기 로그아웃")
    @PostMapping("/me/withdraw")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@AuthenticationPrincipal AuthMember authMember,
                         @Valid @RequestBody WithdrawRequest request,
                         HttpServletResponse response) {
        withdrawalService.withdraw(authMember.memberId(), request.getPassword());
        response.addHeader(HttpHeaders.SET_COOKIE, refreshTokenCookie.expire().toString());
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
