package com.single.snsanimal.member;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

/** 탈퇴 보관 중인 아이디·이메일·닉네임은 가입 중복 검사 대상 */
public interface WithdrawnMemberRepository extends JpaRepository<WithdrawnMember, Long> {

    boolean existsByLoginId(String loginId);

    boolean existsByEmail(String email);

    boolean existsByNickname(String nickname);

    /** 관리자 목록: cutoff(지금 − 30일) 이전에 탈퇴한 = 삭제 가능한 항목 */
    Page<WithdrawnMember> findAllByWithdrawnAtLessThanEqual(LocalDateTime cutoff, Pageable pageable);
}
