package com.single.snsanimal.auth;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * 운영(prod): 인증번호를 메일로 보낸다. 설정은 application-prod.properties (MAIL_HOST · MAIL_USERNAME · MAIL_PASSWORD · MAIL_FROM).
 * 메일 서버 설정이 없으면 JavaMailSender 빈이 없어 앱이 켜지지 않는다. 로그에는 인증번호를 남기지 않는다
 */
@Slf4j
@Component
@Profile("prod")
public class SmtpVerificationCodeSender implements VerificationCodeSender {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpVerificationCodeSender(JavaMailSender mailSender, @Value("${app.mail.from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public boolean exposesCode() {
        return false;
    }

    @Override
    public void send(String email, String code) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject("[열세 시] 가입 인증번호");
        message.setText("인증번호: " + code + "\n\n10분 안에 가입 화면에 입력해 주세요.\n"
                + "직접 요청하지 않았다면 이 메일은 무시해도 괜찮아요.");
        try {
            mailSender.send(message);
        } catch (MailException e) {
            log.warn("인증 메일 발송 실패: {}", e.getClass().getSimpleName()); // 주소 · 번호는 남기지 않는다
            throw new BusinessException(ErrorCode.VERIFICATION_SEND_FAILED);
        }
    }
}
