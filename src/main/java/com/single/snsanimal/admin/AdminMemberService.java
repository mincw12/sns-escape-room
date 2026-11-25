package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminMemberResponse;
import com.single.snsanimal.admin.dto.PageResponse;
import com.single.snsanimal.admin.dto.SanctionResponse;
import com.single.snsanimal.auth.LoginAttemptLimiter;
import com.single.snsanimal.auth.RefreshTokenRepository;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.member.MemberSanction;
import com.single.snsanimal.member.MemberSanctionRepository;
import com.single.snsanimal.member.SanctionType;
import com.single.snsanimal.member.WithdrawalService;
import com.single.snsanimal.stage.Stage;
import com.single.snsanimal.stage.StageProgress;
import com.single.snsanimal.stage.StageProgressRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 관리자: 회원 검색 · 제재 · 해제 · 강제 탈퇴 (PLAN.md 4장 관리자 페이지).
 * 보안 규칙
 * - 관리자는 관리자(자기 자신 포함)를 제재하거나 탈퇴시킬 수 없다 — 관리자 계정 하나가 털려도 다른 관리자를 쫓아낼 수 없다
 * - 바꾸는 작업은 모두 작업 기록(AdminActionLog)에 남긴다 (누가, 무엇을, 누구에게, 왜)
 * - 응답에 비밀번호·비밀 질문을 담지 않고, 이메일은 일부를 가린다
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminMemberService {

    /** 제재 기간으로 고를 수 있는 일 수 (null = 영구) */
    static final Set<Integer> ALLOWED_DAYS = Set.of(1, 7, 30);

    private final MemberRepository memberRepository;
    private final MemberSanctionRepository memberSanctionRepository;
    private final StageProgressRepository stageProgressRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final WithdrawalService withdrawalService;
    private final AdminActionLogRepository adminActionLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptLimiter attemptLimiter;
    private final Clock clock;

    // ---------- 조회 ----------

    /** 아이디·닉네임 검색 (최근 가입 순). keyword 가 비면 전부 */
    public PageResponse<AdminMemberResponse> search(String keyword, Pageable pageable) {
        Page<Member> page = memberRepository.search(likePattern(keyword), pageable);
        List<Long> ids = page.getContent().stream().map(Member::getId).toList();
        Map<Long, List<MemberSanction>> sanctions = sanctionsOf(ids);
        Map<Long, List<StageProgress>> progresses = progressesOf(ids);
        LocalDateTime now = now();
        List<AdminMemberResponse> content = page.getContent().stream()
                .map(m -> toResponse(m, progresses.getOrDefault(m.getId(), List.of()),
                        sanctions.getOrDefault(m.getId(), List.of()), false, now))
                .toList();
        return new PageResponse<>(content, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    /** 회원 한 명 (제재 기록 전부 포함) */
    public AdminMemberResponse detail(Long memberId) {
        Member member = member(memberId);
        List<Long> ids = List.of(memberId);
        return toResponse(member, progressesOf(ids).getOrDefault(memberId, List.of()),
                sanctionsOf(ids).getOrDefault(memberId, List.of()), true, now());
    }

    /** 지금 제재 중인 사람 목록 (최근 것부터) */
    public PageResponse<SanctionResponse> activeSanctions(Pageable pageable) {
        LocalDateTime now = now();
        Page<MemberSanction> page = memberSanctionRepository.findActive(now, pageable);
        List<SanctionResponse> content = page.getContent().stream().map(s -> toResponse(s, now)).toList();
        return new PageResponse<>(content, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    // ---------- 바꾸는 작업 (모두 작업 기록에 남긴다) ----------

    /**
     * 제재. days = 1 / 7 / 30, null = 영구. 계정 정지면 모든 기기에서 로그아웃시킨다
     * (이미 받은 Access 토큰은 최대 30분 남지만 재발급이 막히고, 글쓰기는 요청마다 DB 로 확인해서 바로 막힌다).
     * 계정 정지·영구 제재는 관리자 본인 비밀번호를 다시 확인한다.
     */
    @Transactional
    public SanctionResponse sanction(Long adminId, Long memberId, SanctionType type, Integer days, String reason,
                                     String adminPassword) {
        if (days != null && !ALLOWED_DAYS.contains(days)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        Member target = manageable(adminId, memberId);
        if (type == SanctionType.SUSPEND || days == null) {
            confirmAdminPassword(adminId, adminPassword);
        }
        Member admin = memberRepository.getReferenceById(adminId);
        LocalDateTime now = now();
        String why = reason.strip();

        MemberSanction sanction = memberSanctionRepository.save(MemberSanction.impose(target, type, why, now, days, admin));
        if (type == SanctionType.SUSPEND) {
            refreshTokenRepository.deleteAllByMemberId(memberId);
        }
        log(admin, AdminActionLog.Action.SANCTION, AdminActionLog.TargetType.MEMBER, memberId,
                type + " " + (days == null ? "영구" : days + "일") + " · " + why);
        return toResponse(sanction, now);
    }

    /** 걸려 있는 제재 해제 */
    @Transactional
    public void lift(Long adminId, Long sanctionId, String reason) {
        LocalDateTime now = now();
        MemberSanction sanction = memberSanctionRepository.findById(sanctionId)
                .filter(s -> s.isActive(now))
                .orElseThrow(() -> new BusinessException(ErrorCode.SANCTION_NOT_FOUND));
        Member admin = memberRepository.getReferenceById(adminId);
        sanction.lift(admin, now);
        log(admin, AdminActionLog.Action.LIFT_SANCTION, AdminActionLog.TargetType.SANCTION, sanctionId,
                "회원 " + sanction.getMember().getId() + (reason == null || reason.isBlank() ? "" : " · " + reason.strip()));
    }

    /**
     * 강제 탈퇴 (사유·관리자 비밀번호 필수). 일반 탈퇴와 같은 처리: 식별 정보 보관·익명화·모든 기기 로그아웃.
     * 되돌릴 수 없는 작업이라 일반 탈퇴처럼 비밀번호를 다시 확인한다.
     */
    @Transactional
    public void forceWithdraw(Long adminId, Long memberId, String reason, String adminPassword) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        Member target = manageable(adminId, memberId);
        confirmAdminPassword(adminId, adminPassword);
        String before = target.getLoginId() + " / " + target.getNickname(); // 익명화되기 전 값을 기록에 남긴다
        withdrawalService.forceWithdraw(target);
        log(memberRepository.getReferenceById(adminId), AdminActionLog.Action.FORCE_WITHDRAW,
                AdminActionLog.TargetType.MEMBER, memberId, before + " · " + reason.strip());
    }

    // ---------------------------------------------------------------------

    /**
     * 위험한 작업 전에 관리자 본인 비밀번호를 다시 확인한다. 자리를 비운 관리자 PC 나 훔친 토큰만으로는 할 수 없게 한다.
     * 틀리면 PASSWORD_MISMATCH, 15분에 5번 틀리면 그 관리자는 잠시 막힌다 (비밀번호 대입 방지, LOGIN_TOO_MANY_ATTEMPTS)
     */
    private void confirmAdminPassword(Long adminId, String rawPassword) {
        String key = LoginAttemptLimiter.reauthKey(adminId);
        attemptLimiter.assertAllowed(key, LoginAttemptLimiter.MAX_FAILURES_PER_REAUTH);
        String hash = member(adminId).getPassword();
        if (rawPassword == null || rawPassword.isEmpty() || hash == null || !passwordEncoder.matches(rawPassword, hash)) {
            attemptLimiter.recordFailure(key);
            throw new BusinessException(ErrorCode.PASSWORD_MISMATCH);
        }
        attemptLimiter.reset(key);
    }

    /** 관리할 수 있는 회원: 있고, 탈퇴하지 않았고, 관리자가 아니다 (자기 자신 포함) */
    private Member manageable(Long adminId, Long memberId) {
        Member target = member(memberId);
        if (target.isWithdrawn()) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        if (target.isAdmin() || target.getId().equals(adminId)) {
            throw new BusinessException(ErrorCode.CANNOT_MANAGE_ADMIN);
        }
        return target;
    }

    private Member member(Long memberId) {
        return memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
    }

    private void log(Member admin, AdminActionLog.Action action, AdminActionLog.TargetType type, Long targetId, String detail) {
        adminActionLogRepository.save(AdminActionLog.of(admin, action, type, targetId, detail));
    }

    private Map<Long, List<MemberSanction>> sanctionsOf(List<Long> memberIds) {
        if (memberIds.isEmpty()) {
            return Map.of();
        }
        return memberSanctionRepository.findByMemberIds(memberIds).stream()
                .collect(Collectors.groupingBy(s -> s.getMember().getId()));
    }

    private Map<Long, List<StageProgress>> progressesOf(List<Long> memberIds) {
        if (memberIds.isEmpty()) {
            return Map.of();
        }
        return stageProgressRepository.findAllWithStageByMemberIds(memberIds).stream()
                .collect(Collectors.groupingBy(sp -> sp.getMember().getId()));
    }

    private AdminMemberResponse toResponse(Member m, List<StageProgress> progresses, List<MemberSanction> sanctions,
                                           boolean withHistory, LocalDateTime now) {
        // 지금 있는 단계: 진행 중인 방, 없으면 (부, 단계) 순서로 가장 뒤의 방 (모든 방 탈출)
        StageProgress latest = progresses.stream()
                .max(Comparator.comparing((StageProgress sp) -> sp.getStage().getPartNo())
                        .thenComparing(sp -> sp.getStage().getStageNo()))
                .orElse(null);
        Stage stage = latest == null ? null : latest.getStage();
        boolean partCleared = latest != null && !latest.isInProgress();
        List<SanctionResponse> active = sanctions.stream().filter(s -> s.isActive(now)).map(s -> toResponse(s, now)).toList();
        List<SanctionResponse> history = withHistory ? sanctions.stream().map(s -> toResponse(s, now)).toList() : List.of();
        return new AdminMemberResponse(m.getId(), m.getLoginId(), m.getNickname(), maskEmail(m.getEmail()),
                m.getRole(), m.getStatus(), m.getCreatedAt(), m.getLastLoginAt(),
                stage == null ? null : stage.getPartNo(), stage == null ? null : stage.getStageNo(), partCleared,
                active, history);
    }

    private static SanctionResponse toResponse(MemberSanction s, LocalDateTime now) {
        Member m = s.getMember();
        return new SanctionResponse(s.getId(), m.getId(), m.getLoginId(), m.getNickname(), s.getType(), s.getReason(),
                s.getStartsAt(), s.getEndsAt(), s.getAdmin().getNickname(), s.getLiftedAt(), s.isActive(now));
    }

    /** 이메일 일부 가리기: abcd@gmail.com → a***@gmail.com (관리에 필요한 만큼만 보여 준다) */
    static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }

    /** LIKE 검색어: %, _, \ 를 이스케이프하고 앞뒤에 % 를 붙인다. 비면 null (전부) */
    static String likePattern(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String escaped = keyword.strip().toLowerCase()
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
