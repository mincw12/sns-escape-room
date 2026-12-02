package com.single.snsanimal.achievement;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 작성자 칭호 읽기 (게시판 · 채팅방 글쓴이 표시용). 회원 id 여러 명 → 칭호 이름, 쿼리 한 번.
 * 칭호를 고르지 않은 회원은 결과에 없다
 */
@Component
@RequiredArgsConstructor
public class TitleLookup {

    private final MemberTitleRepository memberTitleRepository;

    public Map<Long, String> titles(Collection<Long> memberIds) {
        if (memberIds.isEmpty()) {
            return Map.of();
        }
        return memberTitleRepository.findAllById(memberIds).stream()
                .collect(Collectors.toMap(MemberTitle::getMemberId, t -> t.getAchievement().getTitle()));
    }
}
