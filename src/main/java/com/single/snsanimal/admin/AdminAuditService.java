package com.single.snsanimal.admin;

import com.single.snsanimal.member.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 작업 기록 남기기 (PLAN.md 4장). 방 콘텐츠 등록·탈퇴 보관 삭제처럼 서비스가 기록을 직접 남기지 않는 작업을
 * 컨트롤러가 성공한 뒤에 기록한다. 정답·진상 같은 비밀 값은 detail 에 넣지 않는다.
 */
@Service
@RequiredArgsConstructor
public class AdminAuditService {

    private final AdminActionLogRepository adminActionLogRepository;
    private final MemberRepository memberRepository;

    @Transactional
    public void record(Long adminId, AdminActionLog.Action action, AdminActionLog.TargetType targetType,
                       Long targetId, String detail) {
        adminActionLogRepository.save(AdminActionLog.of(
                memberRepository.getReferenceById(adminId), action, targetType, targetId, detail));
    }
}
