package com.single.snsanimal.member;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface MemberSanctionRepository extends JpaRepository<MemberSanction, Long> {

    /** 이 회원에게 types 중 하나가 지금 걸려 있는지 (글쓰기·로그인 때마다, 인덱스 member_id + lifted_at) */
    @Query("""
            select count(s) > 0 from MemberSanction s
            where s.member.id = :memberId and s.type in :types and s.liftedAt is null
              and s.startsAt <= :now and (s.endsAt is null or s.endsAt > :now)
            """)
    boolean existsActive(@Param("memberId") Long memberId, @Param("types") Collection<SanctionType> types,
                         @Param("now") LocalDateTime now);

    /** 지금 걸려 있는 제재 전부 (제재 중인 사람 목록, 최근 것부터) */
    @Query(value = """
            select s from MemberSanction s join fetch s.member join fetch s.admin
            where s.liftedAt is null and s.startsAt <= :now and (s.endsAt is null or s.endsAt > :now)
            order by s.id desc
            """, countQuery = """
            select count(s) from MemberSanction s
            where s.liftedAt is null and s.startsAt <= :now and (s.endsAt is null or s.endsAt > :now)
            """)
    Page<MemberSanction> findActive(@Param("now") LocalDateTime now, Pageable pageable);

    /** 지금 제재 중인 사람 수 (통계) */
    @Query("""
            select count(distinct s.member.id) from MemberSanction s
            where s.liftedAt is null and s.startsAt <= :now and (s.endsAt is null or s.endsAt > :now)
            """)
    long countActiveMembers(@Param("now") LocalDateTime now);

    /** 회원들의 제재 기록 전부 (최근 것부터). 회원 목록·상세에 붙인다 */
    @Query("""
            select s from MemberSanction s join fetch s.admin
            where s.member.id in :memberIds order by s.id desc
            """)
    List<MemberSanction> findByMemberIds(@Param("memberIds") Collection<Long> memberIds);
}
