package com.single.snsanimal.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmailVerificationRepository extends JpaRepository<EmailVerification, Long> {

    /** 같은 이메일의 가장 최근 인증번호 (이전 것들은 무효) */
    Optional<EmailVerification> findTopByEmailOrderByIdDesc(String email);
}
