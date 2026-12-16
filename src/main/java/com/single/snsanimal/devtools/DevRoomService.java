package com.single.snsanimal.devtools;

import com.single.snsanimal.devtools.dto.DevAccountResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.TestAccounts;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 개발용: 테스트 계정의 1부 진행을 바로 바꾼다 (방을 직접 풀지 않고 원하는 단계에서 테스트하려고).
 * 운영(prod)에는 이 빈이 없다 (@Profile("!prod")). 테스트 계정 = 이메일 도메인이 TestAccounts.DOMAINS 인 회원뿐 — 실제 회원은 못 바꾼다.
 * 진행은 엔티티 규칙(탈출 순서)을 거치지 않고 표를 직접 맞춘다:
 * 앞 단계 = 탈출(ESCAPED), 고른 단계 = 진행 중(처음부터), 뒤 단계 = 기록 없음. 보관함 보상은 탈출 기록으로 계산되므로 같이 맞춰진다.
 * 업적 · 글 · 정답 제출 기록은 건드리지 않는다.
 */
@Profile("!prod")
@Service
@RequiredArgsConstructor
public class DevRoomService {

    /** 1부의 마지막 단계 다음 = 클리어 */
    static final int CLEARED = 8;
    private static final int PART = 1;

    private final JdbcTemplate jdbc;
    private final Clock clock;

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
        Map<Integer, Long> stages = stageIds();
        if (stageNo < 1 || stageNo > CLEARED || (stageNo < CLEARED && !stages.containsKey(stageNo))) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "단계는 1~7, 클리어는 8 입니다.");
        }
        Timestamp now = Timestamp.valueOf(LocalDateTime.now(clock));
        List<Long> from = stages.entrySet().stream().filter(e -> e.getKey() >= stageNo).map(Map.Entry::getValue).toList();
        if (!from.isEmpty()) {
            String ids = from.stream().map(String::valueOf).collect(Collectors.joining(","));
            // 그 단계에서 쓴 채팅 글이 진행 행을 참조하면 지울 수 없다 (글은 지우지 않는다) → 500 대신 알아볼 수 있는 오류
            Integer posts = jdbc.queryForObject("SELECT COUNT(*) FROM post WHERE member_id = ? AND stage_id IN (" + ids + ")",
                    Integer.class, memberId);
            if (posts != null && posts > 0) {
                throw new BusinessException(ErrorCode.INVALID_INPUT,
                        stageNo + "단계 이후 채팅방에 쓴 글이 있어서 " + stageNo + "단계로 되돌릴 수 없어요.");
            }
            // 정답 제출 · 바다거북 스프 질문 기록이 진행 행을 참조하므로 먼저 지운다
            jdbc.update("DELETE FROM answer_attempt WHERE member_id = ? AND stage_id IN (" + ids + ")", memberId);
            jdbc.update("DELETE FROM turtle_soup_question WHERE member_id = ? AND stage_id IN (" + ids + ")", memberId);
            jdbc.update("DELETE FROM stage_progress WHERE member_id = ? AND stage_id IN (" + ids + ")", memberId);
        }
        // 앞 단계는 모두 탈출로 (진행 중이던 앞 단계 포함, 없던 단계는 새로)
        jdbc.update("UPDATE stage_progress SET status = 'ESCAPED', escaped_at = COALESCE(escaped_at, ?), updated_at = ? "
                + "WHERE member_id = ? AND status = 'IN_PROGRESS'", now, now, memberId);
        stages.forEach((no, stageId) -> {
            if (no < stageNo) {
                jdbc.update("INSERT IGNORE INTO stage_progress (member_id, stage_id, status, started_at, escaped_at, dialogue_step, hints_opened, created_at, updated_at) "
                        + "VALUES (?, ?, 'ESCAPED', ?, ?, 0, 0, ?, ?)", memberId, stageId, now, now, now, now);
            }
        });
        if (stageNo < CLEARED) {
            jdbc.update("INSERT INTO stage_progress (member_id, stage_id, status, started_at, dialogue_step, hints_opened, created_at, updated_at) "
                    + "VALUES (?, ?, 'IN_PROGRESS', ?, 0, 0, ?, ?)", memberId, stages.get(stageNo), now, now, now);
        }
    }

    /** 지금 단계를 처음부터: 시도 횟수 구간 · 연 힌트 · 대화 · 바다거북 스프 질문 기록. 진행 중인 방이 없으면 아무것도 안 한다 */
    @Transactional
    public void resetCurrent(Long memberId) {
        assertTestAccount(memberId);
        Timestamp now = Timestamp.valueOf(LocalDateTime.now(clock));
        jdbc.update("""
                DELETE q FROM turtle_soup_question q
                JOIN stage_progress sp ON sp.member_id = q.member_id AND sp.stage_id = q.stage_id
                WHERE q.member_id = ? AND sp.status = 'IN_PROGRESS'
                """, memberId);
        jdbc.update("UPDATE stage_progress SET window_started_at = NULL, hints_opened = 0, dialogue_step = 0, started_at = ?, updated_at = ? "
                + "WHERE member_id = ? AND status = 'IN_PROGRESS'", now, now, memberId);
    }

    /** 1부 단계 번호 → stage id (번호 순) */
    private Map<Integer, Long> stageIds() {
        return jdbc.query("SELECT stage_no, id FROM stage WHERE part_no = ? ORDER BY stage_no", (rs, i) -> Map.entry(rs.getInt(1), rs.getLong(2)), PART)
                .stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, java.util.TreeMap::new));
    }

    private void assertTestAccount(Long memberId) {
        List<String> emails = jdbc.queryForList("SELECT email FROM member WHERE id = ? AND status = 'ACTIVE'", String.class, memberId);
        if (emails.isEmpty() || !TestAccounts.isTestEmail(emails.get(0))) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND, "테스트 계정(test.local · demo.local)만 바꿀 수 있습니다.");
        }
    }

}
