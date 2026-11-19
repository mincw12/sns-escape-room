package com.single.snsanimal.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EmailVerificationRepository extends JpaRepository<EmailVerification, Long> {

    /** 같은 이메일의 가장 최근 인증번호 (이전 것들은 무효) */
    Optional<EmailVerification> findTopByEmailOrderByIdDesc(String email);

    /** 탈퇴 시 그 이메일의 인증 기록 정리 */
    @Modifying
    @Query("delete from EmailVerification v where v.email = :email")
    int deleteAllByEmail(@Param("email") String email);
}
