package com.single.snsanimal.auth;

/**
 * 가입 인증번호를 회원에게 전하는 방법 (CLAUDE_REVIEW P0-3).
 * - 로컬 · 테스트 (prod 가 아님): {@link DemoVerificationCodeSender} — 메일을 보내지 않고 응답에 번호를 담아 화면에 보여 준다
 * - 운영 (prod): {@link SmtpVerificationCodeSender} — 메일로만 보낸다. 응답 · 화면 · 로그에 번호가 나가지 않는다.
 *   메일 설정(MAIL_HOST 등)이 빠지면 앱이 켜지지 않는다 (데모 방식으로 넘어가지 않는다)
 */
public interface VerificationCodeSender {

    /** 응답에 인증번호를 담아도 되는지 (데모만 true) */
    boolean exposesCode();

    /** 인증번호를 보낸다. 보내지 못하면 BusinessException(VERIFICATION_SEND_FAILED) */
    void send(String email, String code);
}
