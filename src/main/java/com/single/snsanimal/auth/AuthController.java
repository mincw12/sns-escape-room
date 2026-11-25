package com.single.snsanimal.auth;

import com.single.snsanimal.auth.dto.EmailVerificationIssueResponse;
import com.single.snsanimal.auth.dto.EmailVerificationRequest;
import com.single.snsanimal.auth.dto.EmailVerifyRequest;
import com.single.snsanimal.auth.dto.LoginRequest;
import com.single.snsanimal.auth.dto.RecoveryQuestionResponse;
import com.single.snsanimal.auth.dto.TokenResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.security.RefreshTokenCookie;
import com.single.snsanimal.member.MemberService;
import com.single.snsanimal.member.dto.SignupRequest;
import com.single.snsanimal.member.dto.SignupResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

@Tag(name = "Auth", description = "회원가입 · 이메일 인증 · 로그인")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final MemberService memberService;
    private final EmailVerificationService emailVerificationService;
    private final AuthService authService;
    private final RefreshTokenCookie refreshTokenCookie;

    @Operation(summary = "로그인",
            description = "응답 본문의 accessToken 을 Authorization: Bearer 헤더로 사용. Refresh 토큰은 HttpOnly 쿠키로 내려간다")
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest,
                               HttpServletResponse response) {
        // 실패 횟수 제한용 접속 IP. 프록시(로드밸런서) 뒤에 두면 프록시 IP 가 되므로 배포 때 forward-headers 설정을 정한다 (PLAN.md 4장)
        return respondWithTokens(
                authService.login(request.getLoginId(), request.getPassword(), httpRequest.getRemoteAddr()), response);
    }

    @Operation(summary = "Access 토큰 재발급",
            description = "refresh_token 쿠키로 새 Access 토큰 발급 + Refresh 교체. 페이지를 새로 열 때마다 호출해서 로그인 상태를 복구한다")
    @PostMapping("/reissue")
    public TokenResponse reissue(@CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken,
                                 HttpServletResponse response) {
        try {
            return respondWithTokens(authService.reissue(refreshToken), response);
        } catch (BusinessException e) {
            // 쓸 수 없는 쿠키는 지워서 다음 요청부터 보내지 않게 한다
            response.addHeader(HttpHeaders.SET_COOKIE, refreshTokenCookie.expire().toString());
            throw e;
        }
    }

    @Operation(summary = "로그아웃", description = "이 기기의 Refresh 토큰 삭제 + 쿠키 삭제. Access 토큰은 프론트가 버린다")
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken,
                       HttpServletResponse response) {
        authService.logout(refreshToken);
        response.addHeader(HttpHeaders.SET_COOKIE, refreshTokenCookie.expire().toString());
    }

    private TokenResponse respondWithTokens(AuthTokens tokens, HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE,
                refreshTokenCookie.create(tokens.refreshToken(), tokens.refreshTokenMaxAge()).toString());
        return new TokenResponse(tokens.accessToken(), "Bearer", tokens.accessTokenExpiresIn(),
                tokens.status(), tokens.nickname());
    }

    @Operation(summary = "이메일 인증번호 발급",
            description = "메일은 보내지 않고 응답의 code 를 화면에 표시한다. 10분 유효, 다시 요청하면 이전 번호는 무효")
    @PostMapping("/email-verifications")
    @ResponseStatus(HttpStatus.CREATED)
    public EmailVerificationIssueResponse issueEmailVerification(@Valid @RequestBody EmailVerificationRequest request) {
        return emailVerificationService.issue(request.getEmail());
    }

    @Operation(summary = "이메일 인증번호 확인", description = "5회 틀리면 무효. 성공 후 30분 안에 가입해야 한다")
    @PostMapping("/email-verifications/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verifyEmail(@Valid @RequestBody EmailVerifyRequest request) {
        emailVerificationService.verify(request.getEmail(), request.getCode());
    }

    @Operation(summary = "비밀 질문 목록", description = "가입 폼의 선택지. 가입 요청에는 code 를 보낸다")
    @GetMapping("/recovery-questions")
    public List<RecoveryQuestionResponse> recoveryQuestions() {
        return Arrays.stream(RecoveryQuestion.values())
                .map(q -> new RecoveryQuestionResponse(q.name(), q.getText()))
                .toList();
    }

    @Operation(summary = "회원가입", description = "이메일 인증 완료가 필요하다. 가입 직후 status = ACTIVE")
    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public SignupResponse signup(@Valid @RequestBody SignupRequest request) {
        return memberService.signup(request);
    }
}
