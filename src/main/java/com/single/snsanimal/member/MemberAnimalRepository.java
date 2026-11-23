package com.single.snsanimal.member;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MemberAnimalRepository extends JpaRepository<MemberAnimal, Long> {

    /** 게시판 접근 판단: 이 동물을 가지고 있는가 (메인 또는 해금한 서브) */
    boolean existsByMemberIdAndAnimalId(Long memberId, Long animalId);

    /** 내가 들어갈 수 있는 게시판 목록 (메인 먼저, 해금 순) */
    @Query("select ma from MemberAnimal ma join fetch ma.animal where ma.member.id = :memberId order by ma.unlockStep")
    List<MemberAnimal> findAllWithAnimalByMemberId(@Param("memberId") Long memberId);
}
