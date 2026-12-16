package com.single.snsanimal.devtools;

import com.single.snsanimal.devtools.dto.DevAccountResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.TestAccounts;
import com.single.snsanimal.stage.StageProgressMover;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 개발용: 테스트 계정의 1부 진행을 바로 바꾼다 (방을 직접 풀지 않고 원하는 단계에서 테스트하려고).
 * 운영(prod)에는 이 빈이 없다 (@Profile("!prod")). 테스트 계정 = 이메일 도메인이 TestAccounts.DOMAINS 인 회원뿐 — 실제 회원은 못 바꾼다.
 * 진행을 맞추는 일은 StageProgressMover (관리자 체험과 같은 코드).
 */
@Profile("!prod")
@Service
@RequiredArgsConstructor
public class DevRoomService {

    /** 1부의 마지막 단계 다음 = 클리어 */
    static final int CLEARED = 8;
    private static final int PART = 1;

    private final JdbcTemplate jdbc;
    private final StageProgressMover mover;

    /** 테스트 계정 목록과 지금 단계 (클리어면 8) */
    @Transactional(readOnly = true)
    public List<DevAccountResponse> accounts() {
        return jdbc.query("""
                        SELECT m.id, m.login_id, m.nickname, m.role, s.stage_no
                        FROM member m
                        LEFT JOIN stage_progress sp ON sp.member_id = m.id AND sp.status = 'IN_PROGRESS'
                        LEFT JOIN stage s ON s.id = sp.stage_id
                        WHERE m.status = 'ACTIVE' AND (m.email LIKE '%@test.local' OR m.email LIKE '%@demo.local')
                        ORDER BY m.role = 'ADMIN' DESC, m.login_id
                        """,
                (rs, i) -> {
                    int stageNo = rs.getInt("stage_no");
                    boolean cleared = rs.wasNull(); // 진행 중인 방이 없음 = 1부 클리어
                    return new DevAccountResponse(rs.getLong("id"), rs.getString("login_id"), rs.getString("nickname"),
                            "ADMIN".equals(rs.getString("role")), cleared ? CLEARED : stageNo);
                });
    }

    /** 1부 stageNo 단계로 보낸다 (1~7, 8 = 클리어). 고른 단계는 처음부터 (시도 · 힌트 · 대화 · 질문 기록 초기화) */
    @Transactional
    public void moveTo(Long memberId, int stageNo) {
        assertTestAccount(memberId);
        mover.moveTo(memberId, PART, stageNo);
    }

    /** 지금 단계를 처음부터: 시도 횟수 구간 · 연 힌트 · 대화 · 바다거북 스프 질문 기록. 진행 중인 방이 없으면 아무것도 안 한다 */
    @Transactional
    public void resetCurrent(Long memberId) {
        assertTestAccount(memberId);
        mover.resetCurrent(memberId);
    }

    private void assertTestAccount(Long memberId) {
        List<String> emails = jdbc.queryForList("SELECT email FROM member WHERE id = ? AND status = 'ACTIVE'", String.class, memberId);
        if (emails.isEmpty() || !TestAccounts.isTestEmail(emails.get(0))) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND, "테스트 계정(test.local · demo.local)만 바꿀 수 있습니다.");
        }
    }

}
