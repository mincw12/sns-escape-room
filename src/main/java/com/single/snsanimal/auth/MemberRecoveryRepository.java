package com.single.snsanimal.auth;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MemberRecoveryRepository extends JpaRepository<MemberRecovery, Long> {

    /**
     * 아이디·비밀번호 찾기에서 답을 확인할 때. 행을 잠가서 같은 계정에 동시에 틀린 답을 보내도
     * 실패 횟수가 빠짐없이 쌓이게 한다 (안 잠그면 둘 다 0 → 1 로 저장해서 5번 제한을 넘길 수 있다)
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from MemberRecovery r where r.memberId = :memberId")
    Optional<MemberRecovery> findForUpdate(@Param("memberId") Long memberId);
}
