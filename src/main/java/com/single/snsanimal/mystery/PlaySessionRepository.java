package com.single.snsanimal.mystery;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlaySessionRepository extends JpaRepository<PlaySession, Long> {

    Optional<PlaySession> findFirstByMemberIdAndCaseIdAndStatusOrderByIdDesc(Long memberId, Long caseId,
                                                                            SessionStatus status);

    /** 머더 미스터리 후기 방: 이 사건을 끝냈는지 · 진실 엔딩을 봤는지 */
    boolean existsByMemberIdAndCaseIdAndStatus(Long memberId, Long caseId, SessionStatus status);

    /** 그 사건을 시작한 적이 있는지 (어떤 상태든, V29 사건이 붙은 부의 함께 푸는 방) */
    boolean existsByMemberIdAndCaseId(Long memberId, Long caseId);

    boolean existsByMemberIdAndCaseIdAndStatusAndEndingKind(Long memberId, Long caseId, SessionStatus status,
                                                            EndingKind endingKind);

    /** 이 회원이 진실 엔딩을 본 마지막 판 ('마지막 단계부터 다시' 의 수사 기록) */
    Optional<PlaySession> findFirstByMemberIdAndCaseIdAndStatusAndEndingKindOrderByIdDesc(Long memberId, Long caseId,
                                                                                          SessionStatus status,
                                                                                          EndingKind endingKind);

    /** 이 회원이 이 사건들에서 끝낸 판 (엔딩 모음) */
    List<PlaySession> findByMemberIdAndCaseIdInAndStatus(Long memberId, java.util.Collection<Long> caseIds,
                                                         SessionStatus status);

    /** 이 회원의 이 사건 마지막 판 (상태 무관) */
    Optional<PlaySession> findFirstByMemberIdAndCaseIdOrderByIdDesc(Long memberId, Long caseId);

    /** 다른 회원의 판은 없는 것처럼 */
    Optional<PlaySession> findByIdAndMemberId(Long id, Long memberId);
}
