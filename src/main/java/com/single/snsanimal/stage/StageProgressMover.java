package com.single.snsanimal.stage;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * 회원의 한 부 진행을 원하는 단계로 바로 맞춘다 (방을 직접 풀지 않고). 엔티티 규칙(탈출 순서)을 거치지 않고 표를 직접 맞춘다:
 * 앞 단계 = 탈출(ESCAPED), 고른 단계 = 진행 중(처음부터), 뒤 단계 = 기록 없음. 보관함 보상은 탈출 기록으로 계산되므로 같이 맞춰진다.
 * 업적 · 글은 건드리지 않는다.
 * 누구를 옮겨도 되는지는 부르는 쪽이 정한다: 개발용 테스트 계정 이동(DevRoomService), 관리자 체험용 그림자 계정(AdminPreviewService)
 */
@Component
@RequiredArgsConstructor
public class StageProgressMover {

    private final JdbcTemplate jdbc;
    private final Clock clock;

    /** 부의 단계 번호 → stage id (번호 순) */
    public NavigableMap<Integer, Long> stageIds(int partNo) {
        return jdbc.query("SELECT stage_no, id FROM stage WHERE part_no = ? ORDER BY stage_no",
                        (rs, i) -> Map.entry(rs.getInt(1), rs.getLong(2)), partNo)
                .stream().collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, TreeMap::new));
    }

    /**
     * partNo 부의 stageNo 단계로 보낸다. 마지막 단계 + 1 이면 그 부를 클리어한 상태 (진행 중인 방 없음).
     * 고른 단계는 처음부터 (시도 · 힌트 · 대화 · 질문 기록 초기화)
     */
    @Transactional
    public void moveTo(Long memberId, int partNo, int stageNo) {
        NavigableMap<Integer, Long> stages = stageIds(partNo);
        int cleared = stages.isEmpty() ? 1 : stages.lastKey() + 1;
        if (stageNo < 1 || stageNo > cleared || (stageNo < cleared && !stages.containsKey(stageNo))) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "단계는 1~" + (cleared - 1) + ", 클리어는 " + cleared + " 입니다.");
        }
        Timestamp now = Timestamp.valueOf(LocalDateTime.now(clock));
        List<Long> from = stages.entrySet().stream().filter(e -> e.getKey() >= stageNo).map(Map.Entry::getValue).toList();
        if (!from.isEmpty()) {
            String ids = from.stream().map(String::valueOf).collect(Collectors.joining(","));
            // 그 단계 방에 쓴 글이 있으면 되돌리지 않는다 (글은 지우지 않는다. 진행 행이 없으면 글의 숨김 계산이 어긋난다)
            Integer posts = jdbc.queryForObject("SELECT COUNT(*) FROM post p JOIN chat_room r ON r.id = p.room_id "
                            + "WHERE p.member_id = ? AND r.stage_id IN (" + ids + ")",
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
        if (stageNo < cleared) {
            jdbc.update("INSERT INTO stage_progress (member_id, stage_id, status, started_at, dialogue_step, hints_opened, created_at, updated_at) "
                    + "VALUES (?, ?, 'IN_PROGRESS', ?, 0, 0, ?, ?)", memberId, stages.get(stageNo), now, now, now);
        }
    }

    /** 지금 단계를 처음부터: 시도 횟수 구간 · 연 힌트 · 대화 · 바다거북 스프 질문 기록. 진행 중인 방이 없으면 아무것도 안 한다 */
    @Transactional
    public void resetCurrent(Long memberId) {
        Timestamp now = Timestamp.valueOf(LocalDateTime.now(clock));
        jdbc.update("""
                DELETE q FROM turtle_soup_question q
                JOIN stage_progress sp ON sp.member_id = q.member_id AND sp.stage_id = q.stage_id
                WHERE q.member_id = ? AND sp.status = 'IN_PROGRESS'
                """, memberId);
        jdbc.update("UPDATE stage_progress SET window_started_at = NULL, hints_opened = 0, dialogue_step = 0, started_at = ?, updated_at = ? "
                + "WHERE member_id = ? AND status = 'IN_PROGRESS'", now, now, memberId);
    }
}
