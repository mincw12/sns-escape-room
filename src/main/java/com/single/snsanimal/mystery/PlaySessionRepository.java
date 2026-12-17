package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PlaySessionRepository extends JpaRepository<PlaySession, Long> {

    Optional<PlaySession> findFirstByMemberIdAndCaseIdAndStatusOrderByIdDesc(Long memberId, Long caseId,
                                                                            SessionStatus status);

    /** 이 회원의 이 사건 마지막 판 (상태 무관) */
    Optional<PlaySession> findFirstByMemberIdAndCaseIdOrderByIdDesc(Long memberId, Long caseId);

    /** 다른 회원의 판은 없는 것처럼 */
    Optional<PlaySession> findByIdAndMemberId(Long id, Long memberId);
}
