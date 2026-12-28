package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminMysteryCaseResponse;
import com.single.snsanimal.admin.dto.AdminPuzzleSetResponse;
import com.single.snsanimal.admin.dto.AdminStageReadinessResponse;
import com.single.snsanimal.admin.dto.AdminThemeCreateRequest;
import com.single.snsanimal.admin.dto.AdminThemePartRequest;
import com.single.snsanimal.admin.dto.AdminThemePartResponse;
import com.single.snsanimal.admin.dto.AdminThemeRequest;
import com.single.snsanimal.admin.dto.AdminThemeResponse;
import com.single.snsanimal.board.ChatRoomService;
import com.single.snsanimal.escape.EscapeTheme;
import com.single.snsanimal.escape.EscapeThemeRepository;
import com.single.snsanimal.escape.ThemePart;
import com.single.snsanimal.escape.ThemeKind;
import com.single.snsanimal.escape.ThemePartRepository;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.stage.StageReward;
import com.single.snsanimal.stage.StageType;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 테마 관리 (/admin/themes, PLAN.md 6-4 '나중에: 관리자가 테마 · 부 이름표 · 공개를 바꾸는 API').
 * - 보기: 테마 → 부(1 ~ 몇 부작) → 단계별 콘텐츠 준비 정도 (있는지 · 몇 개인지만. 정답 · 진상 값은 읽지 않는다)
 * - 바꾸기: 테마 정보, 부 이름표 · 소개 · 공개. 방(단계)은 stage 표에 있고 부 번호로 잇는다 (테마 표와 직접 연결은 없다)
 */
@Service
@RequiredArgsConstructor
public class AdminThemeService {

    private final EscapeThemeRepository themeRepository;
    private final ThemePartRepository partRepository;
    private final JdbcTemplate jdbc;
    private final AdminMysteryService mysteryService;
    private final AdminPuzzleService puzzleService;
    private final ChatRoomService chatRoomService;
    private final com.single.snsanimal.escape.ThemeCoverRepository coverRepository;
    private final java.time.Clock clock;

    @Transactional(readOnly = true)
    public List<AdminThemeResponse> themes() {
        List<EscapeTheme> themes = themeRepository.findAllByOrderByDisplayOrderAscIdAsc();
        Map<ThemePart.Key, ThemePart> parts = partRepository.findByThemeIds(themes.stream().map(EscapeTheme::getId).toList())
                .stream().collect(Collectors.toMap(ThemePart::getId, Function.identity()));
        Map<Integer, List<AdminStageReadinessResponse>> stagesByPart = readiness().stream()
                .collect(Collectors.groupingBy(Row::partNo, Collectors.mapping(Row::stage, Collectors.toList())));
        Map<Long, AdminMysteryCaseResponse> cases = mysteryService.readiness(themes.stream()
                .filter(t -> t.getKind() == ThemeKind.MYSTERY).map(EscapeTheme::getId).toList());
        Map<Long, AdminPuzzleSetResponse> sets = puzzleService.readiness(themes.stream()
                .filter(t -> t.getKind() == ThemeKind.PUZZLE).map(EscapeTheme::getId).toList());
        Map<Long, Map<Integer, AdminMysteryCaseResponse>> partCases = mysteryService.partReadiness(themes.stream()
                .filter(t -> t.getKind() == ThemeKind.ESCAPE).map(EscapeTheme::getId).toList());
        Map<Long, java.time.LocalDateTime> covers = coverRepository.findStamps().stream().collect(Collectors.toMap(
                com.single.snsanimal.escape.ThemeCoverRepository.CoverStamp::getThemeId,
                com.single.snsanimal.escape.ThemeCoverRepository.CoverStamp::getUpdatedAt));
        return themes.stream().map(t -> {
            AdminThemeResponse r = t.getKind() == ThemeKind.MYSTERY
                    ? mysteryResponse(t, cases.get(t.getId()))
                    : t.getKind() == ThemeKind.PUZZLE ? puzzleResponse(t, sets.get(t.getId()))
                    : response(t, parts, stagesByPart, partCases.getOrDefault(t.getId(), Map.of()));
            r.setHidden(t.isHidden());
            java.time.LocalDateTime cover = covers.get(t.getId());
            if (cover != null) {
                r.setCoverUrl("/api/escape/themes/" + t.getId() + "/cover?v=" + cover.toEpochSecond(java.time.ZoneOffset.UTC));
            }
            return r;
        }).toList();
    }

    /** 새 테마. 목록 맨 뒤에, 대표는 아니게. 머더 미스터리는 부 대신 사건 하나라 몇 부작 = 1 (내용은 사건 넣기로) */
    @Transactional
    public AdminThemeResponse create(AdminThemeCreateRequest request) {
        String slug = request.getSlug().strip();
        if (themeRepository.findAll().stream().anyMatch(t -> t.getSlug().equals(slug))) {
            throw new BusinessException(ErrorCode.INVALID_THEME, "이미 있는 주소 이름(slug)입니다.");
        }
        int order = themeRepository.findAll().stream().mapToInt(EscapeTheme::getDisplayOrder).max().orElse(0) + 1;
        EscapeTheme saved = themeRepository.saveAndFlush(EscapeTheme.create(slug, request.getKind(), request.getTitle().strip(),
                request.getGenre().strip(), request.getDifficulty(), request.getDescription().strip(), 1, order));
        return themes().stream().filter(t -> t.getId() == saved.getId().longValue()).findFirst().orElseThrow();
    }

    @Transactional
    public AdminThemeResponse update(Long themeId, AdminThemeRequest request) {
        EscapeTheme theme = theme(themeId);
        // 방(stage)은 방탈출 테마의 것이라 머더 미스터리 테마에는 이 제한이 없다
        int lastPartWithRooms = theme.getKind() == ThemeKind.MYSTERY || theme.getKind() == ThemeKind.PUZZLE ? 0
                : jdbc.queryForObject("SELECT COALESCE(MAX(part_no), 0) FROM stage", Integer.class);
        if (request.getPlannedParts() < lastPartWithRooms) {
            throw new BusinessException(ErrorCode.INVALID_THEME,
                    "몇 부작은 방이 있는 마지막 부(" + lastPartWithRooms + "부)보다 작게 할 수 없습니다.");
        }
        if (Boolean.TRUE.equals(request.getFeatured())) {
            // 대표는 하나만 (목록 맨 위 큰 자리)
            themeRepository.findAll().stream().filter(t -> !t.getId().equals(themeId)).forEach(EscapeTheme::unfeature);
        }
        theme.update(request.getTitle().strip(), request.getGenre().strip(), request.getDifficulty(),
                request.getDescription().strip(), request.getPlannedParts(), request.getFeatured(), request.getDisplayOrder());
        return themes().stream().filter(t -> t.getId() == themeId.longValue()).findFirst().orElseThrow();
    }

    /** 부 이름표 · 소개 · 공개. 부 번호는 1 ~ 몇 부작. 행이 없으면 만든다 */
    @Transactional
    public AdminThemeResponse updatePart(Long themeId, int partNo, AdminThemePartRequest request) {
        EscapeTheme theme = theme(themeId);
        if (theme.getKind() == ThemeKind.MYSTERY) {
            throw new BusinessException(ErrorCode.INVALID_THEME, "머더 미스터리 테마에는 부가 없습니다.");
        }
        if (theme.getKind() == ThemeKind.PUZZLE) {
            throw new BusinessException(ErrorCode.INVALID_THEME, "퍼즐 테마에는 부가 없습니다.");
        }
        if (partNo < 1 || partNo > theme.getPlannedParts()) {
            throw new BusinessException(ErrorCode.INVALID_THEME, "부 번호는 1 ~ " + theme.getPlannedParts() + " 입니다.");
        }
        String subtitle = blankToNull(request.getSubtitle());
        String description = blankToNull(request.getDescription());
        ThemePart.Key key = ThemePart.key(themeId, partNo);
        partRepository.findById(key).ifPresentOrElse(
                p -> p.update(subtitle, description, request.getReleased()),
                () -> partRepository.save(ThemePart.of(themeId, partNo, subtitle, description, request.getReleased())));
        partRepository.flush();
        chatRoomService.ensureReviewRoom(themeId, partNo); // 부마다 후기 방 (V24)
        return themes().stream().filter(t -> t.getId() == themeId.longValue()).findFirst().orElseThrow();
    }

    /** 테마 숨기기 · 보이기 (V27): 숨기면 방탈출 목록 · 채팅방에서 빠지고 플레이 · 입장이 막힌다 (관리자 · 테스트 계정은 보인다) */
    @Transactional
    public AdminThemeResponse setHidden(Long themeId, boolean hidden) {
        theme(themeId).setHidden(hidden);
        themeRepository.flush();
        return themes().stream().filter(t -> t.getId() == themeId.longValue()).findFirst().orElseThrow();
    }

    /**
     * 표지 그림 바꾸기 (V27). 형식은 파일 앞부분으로 판별한 PNG · JPEG · WebP 만, 2MB 까지 (ADMIN_009).
     * data = null 이면 지운다 (화면은 기본 그림)
     */
    @Transactional
    public AdminThemeResponse replaceCover(Long themeId, byte[] data) {
        theme(themeId);
        if (data == null) {
            coverRepository.findById(themeId).ifPresent(coverRepository::delete);
        } else {
            if (data.length == 0 || data.length > com.single.snsanimal.escape.ThemeCover.MAX_BYTES) {
                throw new BusinessException(ErrorCode.INVALID_IMAGE);
            }
            com.single.snsanimal.stage.ImageFormat format = com.single.snsanimal.stage.ImageFormat.detect(data)
                    .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_IMAGE));
            java.time.LocalDateTime now = java.time.LocalDateTime.now(clock);
            coverRepository.findById(themeId).ifPresentOrElse(
                    c -> c.replace(format.contentType(), data, now),
                    () -> coverRepository.save(com.single.snsanimal.escape.ThemeCover.of(themeId, format.contentType(), data, now)));
        }
        coverRepository.flush();
        return themes().stream().filter(t -> t.getId() == themeId.longValue()).findFirst().orElseThrow();
    }

    private EscapeTheme theme(Long themeId) {
        return themeRepository.findById(themeId).orElseThrow(() -> new BusinessException(ErrorCode.THEME_NOT_FOUND));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static AdminThemeResponse response(EscapeTheme t, Map<ThemePart.Key, ThemePart> parts,
                                               Map<Integer, List<AdminStageReadinessResponse>> stagesByPart,
                                               Map<Integer, AdminMysteryCaseResponse> partCases) {
        List<AdminThemePartResponse> partList = IntStream.rangeClosed(1, t.getPlannedParts())
                .mapToObj(no -> {
                    ThemePart p = parts.get(ThemePart.key(t.getId(), no));
                    AdminMysteryCaseResponse c = partCases.get(no); // 사건이 붙은 부(V29)에는 방이 없다
                    return new AdminThemePartResponse(no,
                            p == null ? null : p.getSubtitle(),
                            p == null ? null : p.getDescription(),
                            p != null && p.isReleased(),
                            c != null ? List.of() : stagesByPart.getOrDefault(no, List.of()), c);
                })
                .toList();
        return new AdminThemeResponse(t.getId(), t.getSlug(), t.getKind(), t.getTitle(), t.getGenre(), t.getDifficulty(),
                t.getDescription(), t.getPlannedParts(), t.isFeatured(), t.getDisplayOrder(), partList, null);
    }

    /** 머더 미스터리: 부 · 방 없이 사건 준비 정도만 (stage 표의 방은 방탈출 테마의 것) */
    /** 퍼즐: 부 없이 묶음 하나 */
    private static AdminThemeResponse puzzleResponse(EscapeTheme t, AdminPuzzleSetResponse puzzle) {
        return new AdminThemeResponse(t.getId(), t.getSlug(), t.getKind(), t.getTitle(), t.getGenre(), t.getDifficulty(),
                t.getDescription(), t.getPlannedParts(), t.isFeatured(), t.getDisplayOrder(), List.of(), null, puzzle);
    }

    private static AdminThemeResponse mysteryResponse(EscapeTheme t, AdminMysteryCaseResponse mystery) {
        return new AdminThemeResponse(t.getId(), t.getSlug(), t.getKind(), t.getTitle(), t.getGenre(), t.getDifficulty(),
                t.getDescription(), t.getPlannedParts(), t.isFeatured(), t.getDisplayOrder(), List.of(), mystery);
    }

    private record Row(int partNo, AdminStageReadinessResponse stage) {
    }

    /** 단계마다 콘텐츠가 있는지 · 몇 개인지 (한 번의 쿼리). 정답 · 힌트 · 진상의 값은 읽지 않는다 */
    private List<Row> readiness() {
        return jdbc.query("""
                SELECT s.id, s.part_no, s.stage_no, s.stage_type, s.preparing,
                       (s.puzzle IS NOT NULL AND TRIM(s.puzzle) <> '') AS has_puzzle,
                       (SELECT COUNT(*) FROM stage_answer a WHERE a.stage_id = s.id) AS answers,
                       (SELECT COUNT(*) FROM stage_hint h WHERE h.stage_id = s.id) AS hints,
                       (SELECT COUNT(*) FROM stage_image i WHERE i.stage_id = s.id AND i.seq > 0) AS images,
                       EXISTS (SELECT 1 FROM stage_dialogue d WHERE d.stage_id = s.id) AS has_dialogue,
                       (SELECT COUNT(*) FROM stage_expected_question q WHERE q.stage_id = s.id) AS questions,
                       (SELECT r.kind FROM stage_reward r WHERE r.stage_id = s.id) AS reward,
                       EXISTS (SELECT 1 FROM stage_image i WHERE i.stage_id = s.id AND i.seq = 0) AS reward_image
                FROM stage s ORDER BY s.part_no, s.stage_no
                """, (rs, i) -> {
            String reward = rs.getString("reward");
            return new Row(rs.getInt("part_no"), new AdminStageReadinessResponse(
                    rs.getLong("id"), rs.getInt("stage_no"), StageType.valueOf(rs.getString("stage_type")),
                    rs.getBoolean("preparing"), rs.getBoolean("has_puzzle"), rs.getInt("answers"), rs.getInt("hints"),
                    rs.getInt("images"), rs.getBoolean("has_dialogue"), rs.getInt("questions"),
                    reward == null ? null : StageReward.Kind.valueOf(reward), rs.getBoolean("reward_image")));
        });
    }
}
