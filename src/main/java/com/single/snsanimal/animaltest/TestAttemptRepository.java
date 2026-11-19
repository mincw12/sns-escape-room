package com.single.snsanimal.animaltest;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface TestAttemptRepository extends JpaRepository<TestAttempt, Long> {

    /**
     * 답변 제출·동물 선택 시 사용 (SELECT ... FOR UPDATE).
     * 같은 응시에 버튼을 두 번 눌러 요청이 동시에 오면, 두 번째 요청은 첫 번째가 끝날 때까지 기다렸다가
     * "이미 제출/선택됨" 으로 막힌다. 잠금이 없으면 둘 다 검사를 통과해서 결과가 두 번 저장될 수 있다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from TestAttempt a join fetch a.member where a.id = :id")
    Optional<TestAttempt> findByIdForUpdate(@Param("id") Long id);
}
