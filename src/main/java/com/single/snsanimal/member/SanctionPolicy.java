package com.single.snsanimal.member;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;

/**
 * 제재 확인 (PLAN.md 4장 관리자 페이지). 제재는 DB 에서 매번 확인한다 — 토큰에 담으면 토큰이 끝날 때까지 반영되지 않는다.
 * - 글쓰기 금지·계정 정지: 글·댓글 쓰기·고치기를 막는다
 * - 계정 정지: 로그인·토큰 재발급을 막는다 (AuthService)
 */
@Component
@RequiredArgsConstructor
public class SanctionPolicy {

    private static final EnumSet<SanctionType> BLOCKS_WRITING = EnumSet.of(SanctionType.WRITE_BAN, SanctionType.SUSPEND);
    private static final EnumSet<SanctionType> BLOCKS_LOGIN = EnumSet.of(SanctionType.SUSPEND);

    private final MemberSanctionRepository memberSanctionRepository;
    private final Clock clock;

    public void assertCanWrite(Long memberId) {
        if (memberSanctionRepository.existsActive(memberId, BLOCKS_WRITING, LocalDateTime.now(clock))) {
            throw new BusinessException(ErrorCode.WRITE_BANNED);
        }
    }

    public boolean isSuspended(Long memberId) {
        return memberSanctionRepository.existsActive(memberId, BLOCKS_LOGIN, LocalDateTime.now(clock));
    }
}
