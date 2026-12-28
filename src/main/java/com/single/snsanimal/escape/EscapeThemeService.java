package com.single.snsanimal.escape;

import com.single.snsanimal.escape.dto.EscapePartResponse;
import com.single.snsanimal.escape.dto.EscapeStageResponse;
import com.single.snsanimal.escape.dto.EscapeThemeResponse;
import com.single.snsanimal.escape.dto.EscapeThemesResponse;
import com.single.snsanimal.escape.dto.PartAction;
import com.single.snsanimal.escape.dto.PartStatus;
import com.single.snsanimal.escape.dto.StageState;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.mystery.MysteryCase;
import com.single.snsanimal.mystery.EndingCollection;
import com.single.snsanimal.mystery.MysteryCaseRepository;
import com.single.snsanimal.mystery.dto.MysteryEndingsResponse;
import com.single.snsanimal.puzzle.PuzzleSet;
import com.single.snsanimal.puzzle.PuzzleSetRepository;
import com.single.snsanimal.stage.RoomGate;
import com.single.snsanimal.stage.Stage;
import com.single.snsanimal.stage.StageProgress;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageProgressStatus;
import com.single.snsanimal.stage.StageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 방탈출 목록 화면 (PLAN.md 6-4): 테마 → 부 → 내 단계 진행.
 * 쿼리는 테마 1번 + 부 1번 + 방 1번 + 내 진행 1번 (테마 · 부 수와 상관없이). 머더 미스터리 테마가 있으면 사건 1번 + 엔딩 모음 2번
 *
 * 부를 여는 조건:
 * - 관리자가 공개(released)했고 그 부의 방이 있어야 보인다. 아니면 COMING_SOON '준비 중'
 * - 2부부터는 앞 부를 다 깬 사람만 들어간다. 아니면 NEED_PREVIOUS '앞 부를 깨면 열려요'
 * - 공개되지 않은 부는 이름표 · 소개 · 단계를 내려보내지 않는다. 아직 못 간 방은 종류도 감춘다
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EscapeThemeService {

    private final EscapeThemeRepository themeRepository;
    private final ThemePartRepository themePartRepository;
    private final StageRepository stageRepository;
    private final StageProgressRepository stageProgressRepository;
    private final MemberRepository memberRepository;
    private final MysteryCaseRepository mysteryCaseRepository;
    private final EndingCollection endingCollection;
    private final PuzzleSetRepository puzzleSetRepository;
    private final ThemeCoverRepository coverRepository;
    private final PartProgress partProgress;
    private final com.single.snsanimal.mystery.PlaySessionRepository playSessionRepository;

    public EscapeThemesResponse themes(Long memberId) {
        Member viewer = memberRepository.findById(memberId).orElse(null);
        boolean tester = viewer != null && RoomGate.canTest(viewer);
        // 숨긴 테마(V27)는 관리자 · 테스트 계정에게만
        List<EscapeTheme> themes = themeRepository.findAllByOrderByDisplayOrderAscIdAsc().stream()
                .filter(t -> !t.isHidden() || tester).toList();
        if (themes.isEmpty()) {
            return new EscapeThemesResponse(null, List.of());
        }
        Map<Long, List<ThemePart>> partsByTheme = themePartRepository
                .findByThemeIds(themes.stream().map(EscapeTheme::getId).toList()).stream()
                .collect(Collectors.groupingBy(ThemePart::getThemeId));
        Map<Integer, List<Stage>> stagesByPart = stageRepository.findAll().stream()
                .sorted(Comparator.comparingInt(Stage::getStageNo))
                .collect(Collectors.groupingBy(Stage::getPartNo));
        Map<Long, StageProgressStatus> myStatus = stageProgressRepository.findAllWithStageByMemberId(memberId).stream()
                .collect(Collectors.toMap(sp -> sp.getStage().getId(), StageProgress::getStatus));
        Member member = memberRepository.findById(memberId).orElse(null);
        Progress progress = new Progress(stagesByPart, myStatus, member);

        Long featured = themes.stream().filter(EscapeTheme::isFeatured).findFirst()
                .orElse(themes.get(0)).getId();
        Map<Long, Long> caseByTheme = mysteryCases(themes, member);
        Map<Long, MysteryEndingsResponse> endings = caseByTheme.isEmpty() ? Map.of()
                : endingCollection.cards(memberId, caseByTheme.values());
        Map<Long, Long> setByTheme = puzzleSets(themes, member);
        PartCases partCases = partCases(themes, memberId);
        List<EscapeThemeResponse> list = themes.stream()
                .map(t -> t.getKind() == ThemeKind.MYSTERY
                        ? mystery(t, caseByTheme.get(t.getId()), endings)
                        : t.getKind() == ThemeKind.PUZZLE ? puzzle(t, setByTheme.get(t.getId()))
                        : theme(t, partsByTheme.getOrDefault(t.getId(), List.of()), progress, partCases))
                .toList();
        Map<Long, String> covers = coverRepository.coverUrls();
        list.forEach(t -> t.setCoverUrl(covers.get(t.getId())));
        return new EscapeThemesResponse(featured, list);
    }

    /**
     * 머더 미스터리 테마의 이 회원이 시작할 수 있는 사건 id (테마 id → 사건 id). 머더 미스터리 테마가 없으면 읽지 않는다.
     * 공개 전 사건은 관리자 · 테스트 계정에게만 (MysteryService.assertCanPlay 와 같은 기준) — 일반 회원에게는 '준비 중'
     */
    private Map<Long, Long> mysteryCases(List<EscapeTheme> themes, Member member) {
        List<Long> ids = themes.stream().filter(t -> t.getKind() == ThemeKind.MYSTERY).map(EscapeTheme::getId).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        boolean tester = member != null && RoomGate.canTest(member);
        return mysteryCaseRepository.findByThemeIdInAndPartNoIsNull(ids).stream()
                .filter(c -> c.isReleased() || tester)
                .collect(Collectors.toMap(MysteryCase::getThemeId, MysteryCase::getId, (a, b) -> a));
    }

    /**
     * 퍼즐 테마의 이 회원이 시작할 수 있는 묶음 id (테마 id → 묶음 id). 퍼즐 테마가 없으면 읽지 않는다.
     * 공개 전 묶음은 관리자 · 테스트 계정에게만 (PuzzleService.assertCanPlay 와 같은 기준)
     */
    private Map<Long, Long> puzzleSets(List<EscapeTheme> themes, Member member) {
        List<Long> ids = themes.stream().filter(t -> t.getKind() == ThemeKind.PUZZLE).map(EscapeTheme::getId).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        boolean tester = member != null && RoomGate.canTest(member);
        return puzzleSetRepository.findByThemeIdIn(ids).stream()
                .filter(s -> s.isReleased() || tester)
                .collect(Collectors.toMap(PuzzleSet::getThemeId, PuzzleSet::getId, (a, b) -> a));
    }

    /** 퍼즐: 부 없이 묶음 하나. 시작할 수 없으면 puzzleSetId 가 없다 ('준비 중') */
    private static EscapeThemeResponse puzzle(EscapeTheme t, Long setId) {
        return new EscapeThemeResponse(t.getId(), t.getSlug(), t.getKind(), null, t.getTitle(), t.getGenre(),
                t.getDifficulty(), t.getDescription(), t.getPlannedParts(), List.of(), null, null, setId);
    }

    /** 머더 미스터리: 부 없이 사건 하나. 시작할 수 없는 사건이면 caseId 가 없다 ('준비 중') */
    private static EscapeThemeResponse mystery(EscapeTheme t, Long caseId, Map<Long, MysteryEndingsResponse> endings) {
        MysteryEndingsResponse e = caseId == null ? null : endings.get(caseId);
        return new EscapeThemeResponse(t.getId(), t.getSlug(), t.getKind(), caseId, t.getTitle(), t.getGenre(),
                t.getDifficulty(), t.getDescription(), t.getPlannedParts(), List.of(),
                e == null ? null : e.getCollected(), e == null ? null : e.getTotal());
    }

    /**
     * 방탈출 테마의 부에 붙은 머더 미스터리 사건 (V29): 테마 → 부 → 사건, 이 회원이 진실을 본 사건 · 진행 중인 사건.
     * 부에 사건이 없으면 읽지 않는다
     */
    private record PartCases(Map<Long, Map<Integer, MysteryCase>> byTheme, java.util.Set<Long> truth,
                             java.util.Set<Long> playing, boolean tester) {
        Map<Integer, MysteryCase> of(Long themeId) {
            return byTheme.getOrDefault(themeId, Map.of());
        }
    }

    private PartCases partCases(List<EscapeTheme> themes, Long memberId) {
        List<Long> ids = themes.stream().filter(t -> t.getKind() == ThemeKind.ESCAPE).map(EscapeTheme::getId).toList();
        Member member = memberRepository.findById(memberId).orElse(null);
        boolean tester = member != null && RoomGate.canTest(member);
        List<MysteryCase> cases = ids.isEmpty() ? List.of() : mysteryCaseRepository.findByThemeIdInAndPartNoIsNotNull(ids);
        Map<Long, Map<Integer, MysteryCase>> byTheme = new java.util.HashMap<>();
        java.util.Set<Long> truth = new java.util.HashSet<>();
        java.util.Set<Long> playing = new java.util.HashSet<>();
        for (MysteryCase c : cases) {
            byTheme.computeIfAbsent(c.getThemeId(), k -> new java.util.HashMap<>()).put(c.getPartNo(), c);
            if (partProgress.seenTruth(memberId, c.getId())) {
                truth.add(c.getId());
            }
            if (playSessionRepository.existsByMemberIdAndCaseIdAndStatus(memberId, c.getId(),
                    com.single.snsanimal.mystery.SessionStatus.PLAYING)) {
                playing.add(c.getId());
            }
        }
        return new PartCases(byTheme, truth, playing, tester);
    }

    private EscapeThemeResponse theme(EscapeTheme t, List<ThemePart> rows, Progress progress, PartCases partCases) {
        Map<Integer, ThemePart> byNo = rows.stream().collect(Collectors.toMap(ThemePart::getPartNo, Function.identity()));
        int last = Math.max(t.getPlannedParts(), rows.stream().mapToInt(ThemePart::getPartNo).max().orElse(0));
        Map<Integer, MysteryCase> cases = partCases.of(t.getId());
        // 부를 깼는지: 사건이 붙은 부는 진실 엔딩, 아니면 마지막 방 탈출
        java.util.function.IntPredicate cleared = no -> cases.containsKey(no)
                ? partCases.truth().contains(cases.get(no).getId()) : progress.cleared(no);
        List<EscapePartResponse> parts = new ArrayList<>();
        for (int no = 1; no <= last; no++) {
            MysteryCase c = cases.get(no);
            parts.add(c != null ? casePart(no, byNo.get(no), c, partCases, cleared)
                    : part(no, byNo.get(no), progress, cleared)); // 이름표가 없는 계획된 부도 '준비 중' 으로
        }
        return new EscapeThemeResponse(t.getId(), t.getSlug(), t.getKind(), null, t.getTitle(), t.getGenre(), t.getDifficulty(),
                t.getDescription(), t.getPlannedParts(), parts);
    }

    /**
     * 사건이 붙은 부 (V29): 부와 사건이 모두 공개여야 (사건은 관리자 · 테스트 계정이면 공개 전도) 열리고, 앞 부를 깨야 들어간다.
     * 진실을 봤으면 REVIEW(후기 방), 아니면 CONTINUE(사건 화면). 단계 칸은 없다
     */
    private static EscapePartResponse casePart(int partNo, ThemePart row, MysteryCase c, PartCases partCases,
                                               java.util.function.IntPredicate cleared) {
        boolean released = row != null && row.isReleased() && (c.isReleased() || partCases.tester());
        if (!released) {
            return closed(partNo, PartStatus.COMING_SOON);
        }
        if (partNo > 1 && !cleared.test(partNo - 1)) {
            return closed(partNo, PartStatus.NEED_PREVIOUS);
        }
        PartAction action = partCases.truth().contains(c.getId()) ? PartAction.REVIEW : PartAction.CONTINUE;
        return new EscapePartResponse(partNo, row.getSubtitle(), row.getDescription(), PartStatus.OPEN,
                List.of(), 0, null, action, c.getId(), partCases.playing().contains(c.getId()));
    }

    private EscapePartResponse part(int partNo, ThemePart row, Progress progress, java.util.function.IntPredicate cleared) {
        List<Stage> stages = progress.stages(partNo);
        boolean released = row != null && row.isReleased() && !stages.isEmpty();
        if (!released) {
            return closed(partNo, PartStatus.COMING_SOON);
        }
        if (partNo > 1 && !cleared.test(partNo - 1)) {
            return closed(partNo, PartStatus.NEED_PREVIOUS);
        }
        List<EscapeStageResponse> cells = new ArrayList<>();
        int escaped = 0;
        Integer current = null;
        for (Stage s : stages) {
            StageProgressStatus status = progress.status(s);
            StageState state;
            if (status == StageProgressStatus.ESCAPED) {
                state = StageState.DONE;
                escaped++;
            } else if (status == StageProgressStatus.IN_PROGRESS) {
                state = StageState.NOW;
                current = s.getStageNo();
            } else {
                state = StageState.LOCKED;
            }
            // 아직 못 간 방은 종류도 감춘다
            cells.add(new EscapeStageResponse(s.getStageNo(), state, state == StageState.LOCKED ? null : s.getStageType(),
                    s.isPreparing(), progress.closedFor(s)));
        }
        PartAction action = current != null ? PartAction.CONTINUE
                : escaped == stages.size() ? PartAction.REVIEW
                : PartAction.NONE;
        return new EscapePartResponse(partNo, row.getSubtitle(), row.getDescription(), PartStatus.OPEN,
                cells, escaped, current, action);
    }

    private static EscapePartResponse closed(int partNo, PartStatus status) {
        return new EscapePartResponse(partNo, null, null, status, List.of(), 0, null, PartAction.NONE);
    }

    /** 방 목록과 내 진행 (부, 단계) */
    private record Progress(Map<Integer, List<Stage>> stagesByPart, Map<Long, StageProgressStatus> myStatus, Member member) {

        /** 준비 중이라 이 회원은 들어가도 막히는지 (관리자 · 테스트 계정은 열림, RoomGate) */
        boolean closedFor(Stage stage) {
            return stage.isPreparing() && (member == null || RoomGate.isClosedFor(stage, member));
        }

        List<Stage> stages(int partNo) {
            return stagesByPart.getOrDefault(partNo, List.of());
        }

        StageProgressStatus status(Stage stage) {
            return myStatus.get(stage.getId());
        }

        /** 그 부를 다 깼는지 = 부의 마지막 방을 탈출했다 (후기 채팅방 조건과 같다) */
        boolean cleared(int partNo) {
            List<Stage> stages = stages(partNo);
            return !stages.isEmpty() && status(stages.get(stages.size() - 1)) == StageProgressStatus.ESCAPED;
        }
    }
}
