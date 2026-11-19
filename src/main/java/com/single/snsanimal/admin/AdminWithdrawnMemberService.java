package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.DeleteResultResponse;
import com.single.snsanimal.admin.dto.PageResponse;
import com.single.snsanimal.admin.dto.WithdrawnMemberResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.WithdrawnMember;
import com.single.snsanimal.member.WithdrawnMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;

/**
 * 관리자: 탈퇴 보관 목록 조회·삭제 (설계서 3.4).
 * 자동 삭제 배치를 만들지 않고 관리자가 직접 지우게 한 이유: 삭제 시점을 예측할 수 없게 해서
 * "탈퇴 후 정확히 30일 뒤 같은 아이디로 재가입" 같은 악용을 막는다.
 * 삭제하면 그 아이디·이메일·닉네임으로 다시 가입할 수 있게 된다 (member 행은 그대로 남음).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminWithdrawnMemberService {

    private final WithdrawnMemberRepository withdrawnMemberRepository;
    private final Clock clock;

    /** eligible = true 면 30일이 지난(삭제 가능한) 항목만 */
    public PageResponse<WithdrawnMemberResponse> list(boolean eligible, Pageable pageable) {
        LocalDateTime now = LocalDateTime.now(clock);
        Page<WithdrawnMember> page = eligible
                ? withdrawnMemberRepository.findAllByWithdrawnAtLessThanEqual(now.minus(WithdrawnMember.MIN_RETENTION), pageable)
                : withdrawnMemberRepository.findAll(pageable);

        List<WithdrawnMemberResponse> content = page.getContent().stream()
                .map(w -> new WithdrawnMemberResponse(w.getId(), w.getMember().getId(), w.getLoginId(),
                        w.getNickname(), w.getWithdrawnAt(), w.isDeletable(now)))
                .toList();
        return new PageResponse<>(content, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    /**
     * 선택한 항목 일괄 삭제. 30일이 안 된 항목이 하나라도 섞여 있으면 전부 거절한다 (서버에서 다시 확인).
     * 이미 지워졌거나 없는 id 는 건너뛴다.
     */
    @Transactional
    public DeleteResultResponse delete(List<Long> ids) {
        List<WithdrawnMember> targets = withdrawnMemberRepository.findAllById(new HashSet<>(ids));
        LocalDateTime now = LocalDateTime.now(clock);
        if (targets.stream().anyMatch(w -> !w.isDeletable(now))) {
            throw new BusinessException(ErrorCode.RETENTION_NOT_PASSED);
        }
        withdrawnMemberRepository.deleteAllInBatch(targets);
        return new DeleteResultResponse(targets.size());
    }
}
