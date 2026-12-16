package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.ActivityStats;
import com.single.snsanimal.admin.dto.AdminActionLogResponse;
import com.single.snsanimal.admin.dto.AdminStatsResponse;
import com.single.snsanimal.admin.dto.MemberStats;
import com.single.snsanimal.admin.dto.PageResponse;
import com.single.snsanimal.admin.dto.StageStats;
import com.single.snsanimal.board.CommentRepository;
import com.single.snsanimal.board.PostRepository;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberSanctionRepository;
import com.single.snsanimal.member.MemberStatus;
import com.single.snsanimal.member.TestAccounts;
import com.single.snsanimal.stage.AnswerAttemptRepository;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageRepository;
import com.single.snsanimal.stage.StageStatRow;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 관리자: 이용자 통계와 작업 기록 (PLAN.md 4장 관리자 페이지).
 * 통계는 저장하지 않고 볼 때마다 집계한다 (이용자가 적어서 충분히 빠르고, 따로 맞춰 둘 값이 없다).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminStatsService {

    private final MemberRepository memberRepository;
    private final MemberSanctionRepository memberSanctionRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final StageRepository stageRepository;
    private final StageProgressRepository stageProgressRepository;
    private final AnswerAttemptRepository answerAttemptRepository;
    private final AdminActionLogRepository adminActionLogRepository;
    /** 관리자 체험용 그림자 계정 (AdminPreviewService) — 회원 수에서 뺀다 */
    private static final String PREVIEW_EMAILS = "%@" + TestAccounts.PREVIEW_DOMAIN;

    private final Clock clock;

    public AdminStatsResponse stats() {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime today = LocalDate.now(clock).atStartOfDay();

        MemberStats members = new MemberStats(
                memberRepository.countByStatusAndEmailNotLike(MemberStatus.ACTIVE, PREVIEW_EMAILS),
                memberRepository.countByStatusAndEmailNotLike(MemberStatus.WITHDRAWN, PREVIEW_EMAILS),
                memberRepository.countByCreatedAtGreaterThanEqualAndEmailNotLike(today, PREVIEW_EMAILS),
                memberRepository.countByCreatedAtGreaterThanEqualAndEmailNotLike(today.minusDays(6), PREVIEW_EMAILS), // 오늘 포함 7일
                memberSanctionRepository.countActiveMembers(now));
        ActivityStats activity = new ActivityStats(
                postRepository.countByCreatedAtGreaterThanEqual(today),
                commentRepository.countByCreatedAtGreaterThanEqual(today),
                memberRepository.countByLastLoginAtGreaterThanEqual(today));

        Map<Long, StageStatRow> inProgress = byId(stageProgressRepository.countInProgressByStage());
        Map<Long, StageStatRow.WithExtra> escapes = byId(stageProgressRepository.escapeStatsByStage());
        Map<Long, StageStatRow.WithExtra> attempts = byId(answerAttemptRepository.countByStage());
        List<StageStats> stages = stageRepository.findAll(Sort.by("partNo", "stageNo")).stream()
                .sorted(Comparator.comparingInt(s -> s.getPartNo() * 1000 + s.getStageNo()))
                .map(s -> new StageStats(s.getId(), s.getPartNo(), s.getStageNo(),
                        total(inProgress.get(s.getId())),
                        total(escapes.get(s.getId())),
                        total(attempts.get(s.getId())),
                        extraLong(attempts.get(s.getId())),
                        escapes.containsKey(s.getId()) ? Long.valueOf(extraLong(escapes.get(s.getId()))) : null))
                .toList();

        Map<Integer, Long> partCleared = new TreeMap<>();
        stageProgressRepository.countClearedByPart()
                .forEach(row -> partCleared.put(row.getId().intValue(), row.getTotal()));
        return new AdminStatsResponse(members, activity, stages, partCleared);
    }

    /** 작업 기록 (최근 것부터) */
    public PageResponse<AdminActionLogResponse> logs(Pageable pageable) {
        Page<AdminActionLog> page = adminActionLogRepository.findRecent(pageable);
        List<AdminActionLogResponse> content = page.getContent().stream()
                .map(l -> new AdminActionLogResponse(l.getId(), l.getAdmin().getNickname(), l.getAction(),
                        l.getTargetType(), l.getTargetId(), l.getDetail(), l.getCreatedAt()))
                .toList();
        return new PageResponse<>(content, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    private static <T extends StageStatRow> Map<Long, T> byId(List<T> rows) {
        return rows.stream().collect(Collectors.toMap(StageStatRow::getId, Function.identity()));
    }

    private static long total(StageStatRow row) {
        return row == null || row.getTotal() == null ? 0 : row.getTotal();
    }

    private static long extraLong(StageStatRow.WithExtra row) {
        return row == null || row.getExtra() == null ? 0 : Math.round(row.getExtra().doubleValue());
    }
}
