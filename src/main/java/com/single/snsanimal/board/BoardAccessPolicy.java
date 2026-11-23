package com.single.snsanimal.board;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.MemberAnimalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 게시판 접근 제어 (이력서 포인트: 동물별 접근 제어).
 * - 전체 게시판 (animalId == null): ACTIVE 회원 누구나. ACTIVE 여부는 SecurityConfig 가 이미 막는다
 *   (탈퇴 회원의 남은 토큰 등 ACTIVE 가 아니면 /api/** 전체가 403)
 * - 동물 게시판: member_animal 에 (나, 그 동물) 행이 있어야 한다
 *   · 메인 동물: step 0 (성향 테스트 폐기로 지금은 만드는 곳이 없다 → 단계 기준 접근 제어로 교체 예정)
 *   · 서브 동물: 해금하면 step 1~ 으로 들어감 → 해금 기능이 생기면 여기 수정 없이 자동으로 열린다
 * 남의 동물 게시판은 글 목록뿐 아니라 개별 글·댓글·좋아요도 모두 막는다 (글 id 를 알아도 접근 불가).
 * 글쓰기는 DB 복합 FK post(member_id, animal_id) → member_animal 로도 한 번 더 막힌다.
 */
@Component
@RequiredArgsConstructor
public class BoardAccessPolicy {

    private final MemberAnimalRepository memberAnimalRepository;

    /** @param animalId 동물 게시판의 동물 id. null = 전체 게시판 */
    public void assertCanAccess(Long memberId, Long animalId) {
        if (animalId == null) {
            return;
        }
        if (!memberAnimalRepository.existsByMemberIdAndAnimalId(memberId, animalId)) {
            throw new BusinessException(ErrorCode.BOARD_ACCESS_DENIED);
        }
    }
}
