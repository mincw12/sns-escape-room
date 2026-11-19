package com.single.snsanimal.auth;

import com.single.snsanimal.auth.dto.EmailVerificationIssueResponse;
import com.single.snsanimal.auth.dto.EmailVerificationRequest;
import com.single.snsanimal.auth.dto.EmailVerifyRequest;
import com.single.snsanimal.auth.dto.RecoveryQuestionResponse;
import com.single.snsanimal.member.MemberService;
import com.single.snsanimal.member.dto.SignupRequest;
import com.single.snsanimal.member.dto.SignupResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;

@Tag(name = "Auth", description = "회원가입 · 이메일 인증")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final MemberService memberService;
    private final EmailVerificationService emailVerificationService;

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

    @Operation(summary = "회원가입", description = "이메일 인증 완료가 필요하다. 가입 직후 status = ONBOARDING (성향 테스트 필요)")
    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public SignupResponse signup(@Valid @RequestBody SignupRequest request) {
        return memberService.signup(request);
    }
}
