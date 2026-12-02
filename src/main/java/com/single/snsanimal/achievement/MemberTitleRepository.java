package com.single.snsanimal.achievement;

import org.springframework.data.jpa.repository.JpaRepository;

/** 작성자 칭호. id = 회원 id. 글 목록 한 쪽 분량은 findAllById 로 한 번에 읽는다 */
public interface MemberTitleRepository extends JpaRepository<MemberTitle, Long> {
}
