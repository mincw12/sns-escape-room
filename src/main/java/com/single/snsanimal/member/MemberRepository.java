package com.single.snsanimal.member;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByLoginId(String loginId);

    /** 아이디 찾기 (email 은 정규화된 값). 탈퇴 회원은 이메일이 바뀌어 있어서 찾히지 않는다 */
    Optional<Member> findByEmail(String email);

    boolean existsByLoginId(String loginId);

    boolean existsByEmail(String email);

    boolean existsByNickname(String nickname);

    // ---------- 관리자 (PLAN.md 4장) ----------

    /**
     * 관리자 회원 검색: 아이디·닉네임에 pattern 이 들어간 회원 (최근 가입 순). pattern = null 이면 전부.
     * pattern 은 부르는 쪽이 %, _ 를 이스케이프하고 앞뒤에 % 를 붙여 넘긴다. 관리자 체험용 그림자 계정(@preview.local)은 뺀다.
     */
    @Query("""
            select m from Member m
            where (:pattern is null or m.loginId like :pattern escape '\\' or m.nickname like :pattern escape '\\')
              and m.email not like '%@preview.local'
            order by m.id desc
            """)
    Page<Member> search(@Param("pattern") String pattern, Pageable pageable);

    /** 관리자 통계 (emailPattern = 뺄 이메일, 체험용 그림자 계정) */
    long countByStatusAndEmailNotLike(MemberStatus status, String emailPattern);

    long countByCreatedAtGreaterThanEqualAndEmailNotLike(LocalDateTime from, String emailPattern);

    long countByLastLoginAtGreaterThanEqual(LocalDateTime from);
}
