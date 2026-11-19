package com.single.snsanimal.member;

import org.springframework.data.jpa.repository.JpaRepository;

/** 탈퇴 보관 중인 아이디·이메일·닉네임은 가입 중복 검사 대상 */
public interface WithdrawnMemberRepository extends JpaRepository<WithdrawnMember, Long> {

    boolean existsByLoginId(String loginId);

    boolean existsByEmail(String email);

    boolean existsByNickname(String nickname);
}
