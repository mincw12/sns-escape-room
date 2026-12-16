package com.single.snsanimal.auth;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** 로컬 데모: 메일을 보내지 않는다. 번호는 발급 응답에 담겨 화면에 보인다. 운영(prod)에서는 이 빈이 없다 */
@Component
@Profile("!prod")
public class DemoVerificationCodeSender implements VerificationCodeSender {

    @Override
    public boolean exposesCode() {
        return true;
    }

    @Override
    public void send(String email, String code) {
        // 보내지 않는다 (화면에 보여 줌)
    }
}
