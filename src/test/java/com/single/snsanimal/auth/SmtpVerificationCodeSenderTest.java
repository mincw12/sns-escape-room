package com.single.snsanimal.auth;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

/** 운영 메일 발송 (CLAUDE_REVIEW P0-3) */
@ExtendWith(MockitoExtension.class)
class SmtpVerificationCodeSenderTest {

    @Mock JavaMailSender mailSender;

    @Test
    void 받는_사람에게_인증번호를_담은_메일을_보내고_응답에는_번호를_담지_않는다() {
        SmtpVerificationCodeSender sender = new SmtpVerificationCodeSender(mailSender, "no-reply@example.com");

        sender.send("rabbit01@example.com", "123456");

        ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.forClass(SimpleMailMessage.class);
        then(mailSender).should().send(sent.capture());
        assertThat(sent.getValue().getTo()).containsExactly("rabbit01@example.com");
        assertThat(sent.getValue().getFrom()).isEqualTo("no-reply@example.com");
        assertThat(sent.getValue().getText()).contains("123456");
        assertThat(sender.exposesCode()).isFalse();
    }

    @Test
    void 메일_서버가_실패하면_발송_실패_오류() {
        SmtpVerificationCodeSender sender = new SmtpVerificationCodeSender(mailSender, "no-reply@example.com");
        willThrow(new MailSendException("down")).given(mailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> sender.send("rabbit01@example.com", "123456"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.VERIFICATION_SEND_FAILED);
    }
}
