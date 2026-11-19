package com.single.snsanimal.auth;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /** 재발급 시 회원 상태(status)로 새 Access 토큰을 만들어야 하므로 회원을 함께 조회 */
    @EntityGraph(attributePaths = "member")
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("delete from RefreshToken t where t.tokenHash = :tokenHash")
    int deleteByTokenHash(@Param("tokenHash") String tokenHash);

    /** 비밀번호 재설정·탈퇴 시: 모든 기기 로그아웃 */
    @Modifying
    @Query("delete from RefreshToken t where t.member.id = :memberId")
    int deleteAllByMemberId(@Param("memberId") Long memberId);
}
