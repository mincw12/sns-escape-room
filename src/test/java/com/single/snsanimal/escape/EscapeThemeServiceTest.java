package com.single.snsanimal.escape;

import com.single.snsanimal.escape.dto.EscapePartResponse;
import com.single.snsanimal.escape.dto.EscapeStageResponse;
import com.single.snsanimal.escape.dto.EscapeThemesResponse;
import com.single.snsanimal.escape.dto.PartAction;
import com.single.snsanimal.escape.dto.PartStatus;
import com.single.snsanimal.escape.dto.StageState;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import com.single.snsanimal.mystery.MysteryCase;
import com.single.snsanimal.mystery.MysteryCaseRepository;
import com.single.snsanimal.mystery.EndingCollection;
import com.single.snsanimal.mystery.dto.MysteryEndingsResponse;
import com.single.snsanimal.escape.dto.EscapeThemeResponse;
import com.single.snsanimal.stage.Stage;
import com.single.snsanimal.stage.StageProgress;
import com.single.snsanimal.stage.StageProgressRepository;
import com.single.snsanimal.stage.StageProgressStatus;
import com.single.snsanimal.stage.StageRepository;
import com.single.snsanimal.stage.StageType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class EscapeThemeServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 8, 12, 0);
    private static final StageType[] PART1 = {StageType.TUTORIAL, StageType.TURTLE_SOUP, StageType.PUZZLE,
            StageType.TURTLE_SOUP, StageType.PUZZLE, StageType.TURTLE_SOUP, StageType.FINALE};

    @Mock EscapeThemeRepository themeRepository;
    @Mock ThemePartRepository themePartRepository;
    @Mock StageRepository stageRepository;
    @Mock StageProgressRepository stageProgressRepository;
    @Mock MemberRepository memberRepository;
    @Mock MysteryCaseRepository mysteryCaseRepository;
    @Mock EndingCollection endingCollection;
    @Mock com.single.snsanimal.puzzle.PuzzleSetRepository puzzleSetRepository;
    @Mock ThemeCoverRepository coverRepository;
    @InjectMocks EscapeThemeService service;

    private final Member me = Member.signup("user1", "user1@test.local", "hash", "user1");
    private final List<Stage> stages = new ArrayList<>();

    private static Stage stage(long id, int partNo, int stageNo, StageType type) {
        Stage s = BeanUtils.instantiateClass(Stage.class);
        ReflectionTestUtils.setField(s, "id", id);
        ReflectionTestUtils.setField(s, "partNo", partNo);
        ReflectionTestUtils.setField(s, "stageNo", stageNo);
        ReflectionTestUtils.setField(s, "stageType", type);
        return s;
    }

    private static EscapeTheme theme(int plannedParts) {
        EscapeTheme t = BeanUtils.instantiateClass(EscapeTheme.class);
        ReflectionTestUtils.setField(t, "id", 1L);
        ReflectionTestUtils.setField(t, "slug", "sample");
        ReflectionTestUtils.setField(t, "title", "예시 테마");
        ReflectionTestUtils.setField(t, "genre", "추리");
        ReflectionTestUtils.setField(t, "difficulty", 3);
        ReflectionTestUtils.setField(t, "description", "소개");
        ReflectionTestUtils.setField(t, "plannedParts", plannedParts);
        ReflectionTestUtils.setField(t, "featured", true);
        return t;
    }

    private StageProgress progress(Stage s, StageProgressStatus status) {
        StageProgress p = StageProgress.start(me, s, NOW);
        ReflectionTestUtils.setField(p, "status", status);
        return p;
    }

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(me, "id", 1L);
        for (int i = 0; i < PART1.length; i++) {
            stages.add(stage(i + 1, 1, i + 1, PART1[i]));
        }
        given(themeRepository.findAllByOrderByDisplayOrderAscIdAsc()).willReturn(List.of(theme(3)));
        given(stageRepository.findAll()).willReturn(stages);
    }

    private void givenParts(ThemePart... parts) {
        given(themePartRepository.findByThemeIds(any())).willReturn(List.of(parts));
    }

    private EscapeThemesResponse themesWith(StageProgress... mine) {
        given(stageProgressRepository.findAllWithStageByMemberId(1L)).willReturn(List.of(mine));
        return service.themes(1L);
    }

    @Test
    void 일부는_깬_방과_지금_방을_보여_주고_못_간_방은_종류를_감춘다() {
        givenParts(ThemePart.of(1L, 1, "사건", "소개", true));

        EscapeThemesResponse res = themesWith(
                progress(stages.get(0), StageProgressStatus.ESCAPED),
                progress(stages.get(1), StageProgressStatus.ESCAPED),
                progress(stages.get(2), StageProgressStatus.IN_PROGRESS));

        assertThat(res.getFeaturedThemeId()).isEqualTo(1L);
        EscapePartResponse part1 = res.getThemes().get(0).getParts().get(0);
        assertThat(part1.getStatus()).isEqualTo(PartStatus.OPEN);
        assertThat(part1.getEscapedCount()).isEqualTo(2);
        assertThat(part1.getCurrentStageNo()).isEqualTo(3);
        assertThat(part1.getAction()).isEqualTo(PartAction.CONTINUE);
        assertThat(part1.getStages()).extracting(EscapeStageResponse::getStageNo, EscapeStageResponse::getState,
                EscapeStageResponse::getStageType).startsWith(
                tuple(1, StageState.DONE, StageType.TUTORIAL),
                tuple(2, StageState.DONE, StageType.TURTLE_SOUP),
                tuple(3, StageState.NOW, StageType.PUZZLE),
                tuple(4, StageState.LOCKED, null));
    }

    @Test
    void 계획된_부는_이름표가_없어도_준비_중으로_나오고_내용은_비운다() {
        givenParts(ThemePart.of(1L, 1, "사건", "소개", true), ThemePart.of(1L, 2, "비밀 이름", "비밀 소개", false));

        List<EscapePartResponse> parts = themesWith(progress(stages.get(0), StageProgressStatus.IN_PROGRESS))
                .getThemes().get(0).getParts();

        assertThat(parts).extracting(EscapePartResponse::getPartNo, EscapePartResponse::getStatus)
                .containsExactly(tuple(1, PartStatus.OPEN), tuple(2, PartStatus.COMING_SOON), tuple(3, PartStatus.COMING_SOON));
        EscapePartResponse part2 = parts.get(1);
        assertThat(part2.getSubtitle()).isNull();       // 공개 전 이름표는 내려가지 않는다
        assertThat(part2.getDescription()).isNull();
        assertThat(part2.getStages()).isEmpty();
    }

    @Test
    void 공개됐어도_방이_없으면_준비_중() {
        givenParts(ThemePart.of(1L, 1, "사건", "소개", true), ThemePart.of(1L, 2, "둘째", "소개", true));

        EscapePartResponse part2 = themesWith().getThemes().get(0).getParts().get(1);

        assertThat(part2.getStatus()).isEqualTo(PartStatus.COMING_SOON);
    }

    @Test
    void 이부가_공개돼도_일부를_다_깨야_들어간다() {
        stages.add(stage(8, 2, 1, StageType.PUZZLE));
        givenParts(ThemePart.of(1L, 1, "사건", "소개", true), ThemePart.of(1L, 2, "둘째", "둘째 소개", true));

        EscapePartResponse notYet = themesWith(progress(stages.get(3), StageProgressStatus.IN_PROGRESS))
                .getThemes().get(0).getParts().get(1);
        assertThat(notYet.getStatus()).isEqualTo(PartStatus.NEED_PREVIOUS);
        assertThat(notYet.getSubtitle()).isNull();

        List<StageProgress> allPart1 = stages.subList(0, 7).stream()
                .map(s -> progress(s, StageProgressStatus.ESCAPED)).toList();
        EscapePartResponse open = themesWith(allPart1.toArray(StageProgress[]::new))
                .getThemes().get(0).getParts().get(1);
        assertThat(open.getStatus()).isEqualTo(PartStatus.OPEN);
        assertThat(open.getSubtitle()).isEqualTo("둘째");
    }

    @Test
    void 부를_다_깨면_후기_채팅방으로() {
        givenParts(ThemePart.of(1L, 1, "사건", "소개", true));

        EscapePartResponse part1 = themesWith(stages.stream()
                .map(s -> progress(s, StageProgressStatus.ESCAPED)).toArray(StageProgress[]::new))
                .getThemes().get(0).getParts().get(0);

        assertThat(part1.getAction()).isEqualTo(PartAction.REVIEW);
        assertThat(part1.getEscapedCount()).isEqualTo(7);
        assertThat(part1.getCurrentStageNo()).isNull();
    }

    @Test
    void 준비_중인_지금_방은_일반_회원에게_막힘으로_나온다() {
        Member normal = Member.signup("user2", "user2@example.com", "hash", "user2");
        given(memberRepository.findById(1L)).willReturn(Optional.of(normal));
        ReflectionTestUtils.setField(stages.get(0), "preparing", true);
        givenParts(ThemePart.of(1L, 1, "사건", "소개", true));

        EscapeStageResponse first = themesWith(progress(stages.get(0), StageProgressStatus.IN_PROGRESS))
                .getThemes().get(0).getParts().get(0).getStages().get(0);

        assertThat(first.getPreparing()).isTrue();
        assertThat(first.getClosed()).isTrue();
    }

    @Test
    void 테스트_계정은_준비_중이어도_막히지_않는다() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(me)); // user1@test.local
        ReflectionTestUtils.setField(stages.get(0), "preparing", true);
        givenParts(ThemePart.of(1L, 1, "사건", "소개", true));

        EscapeStageResponse first = themesWith(progress(stages.get(0), StageProgressStatus.IN_PROGRESS))
                .getThemes().get(0).getParts().get(0).getStages().get(0);

        assertThat(first.getPreparing()).isTrue();
        assertThat(first.getClosed()).isFalse();
    }

    // ---------------------------------------------------------------- 머더 미스터리 (시작 가능 여부 = MysteryService 와 같은 기준)

    private Long mysteryCaseIdFor(Member viewer, boolean released) {
        return themeFor(viewer, released).getMysteryCaseId();
    }

    private EscapeThemeResponse themeFor(Member viewer, boolean released) {
        EscapeTheme t = theme(1);
        ReflectionTestUtils.setField(t, "kind", ThemeKind.MYSTERY);
        given(themeRepository.findAllByOrderByDisplayOrderAscIdAsc()).willReturn(List.of(t));
        givenParts();
        given(memberRepository.findById(1L)).willReturn(Optional.ofNullable(viewer));
        MysteryCase c = MysteryCase.of(1L, "예시 사건", "소개", "보고자", "없음", released);
        ReflectionTestUtils.setField(c, "id", 9L);
        given(mysteryCaseRepository.findByThemeIdInAndPartNoIsNull(List.of(1L))).willReturn(List.of(c));
        return themesWith().getThemes().get(0);
    }

    @Test
    void 공개_전_사건은_일반_회원에게_준비_중이라_사건_id_를_주지_않는다() {
        assertThat(mysteryCaseIdFor(Member.signup("user2", "user2@example.com", "hash", "user2"), false)).isNull();
    }

    @Test
    void 공개_전_사건도_테스트_계정에게는_시작할_수_있게_준다() {
        assertThat(mysteryCaseIdFor(me, false)).isEqualTo(9L); // user1@test.local
    }

    @Test
    void 공개된_사건은_누구나_시작한다() {
        assertThat(mysteryCaseIdFor(Member.signup("user2", "user2@example.com", "hash", "user2"), true)).isEqualTo(9L);
    }

    @Test
    void 시작할_수_있는_사건에는_본_엔딩_수와_전체_수를_준다() {
        given(endingCollection.cards(any(), any()))
                .willReturn(Map.of(9L, new MysteryEndingsResponse(9L, 2, 4, List.of())));

        EscapeThemeResponse theme = themeFor(me, false);

        assertThat(theme.getMysteryEndingsCollected()).isEqualTo(2);
        assertThat(theme.getMysteryEndingsTotal()).isEqualTo(4);
    }

    private Long puzzleSetIdFor(Member viewer, boolean released) {
        EscapeTheme t = theme(1);
        ReflectionTestUtils.setField(t, "kind", ThemeKind.PUZZLE);
        given(themeRepository.findAllByOrderByDisplayOrderAscIdAsc()).willReturn(List.of(t));
        givenParts();
        given(memberRepository.findById(1L)).willReturn(Optional.ofNullable(viewer));
        com.single.snsanimal.puzzle.PuzzleSet s = com.single.snsanimal.puzzle.PuzzleSet.of(1L, "예시 퍼즐", "{}", released);
        ReflectionTestUtils.setField(s, "id", 4L);
        given(puzzleSetRepository.findByThemeIdIn(List.of(1L))).willReturn(List.of(s));
        EscapeThemeResponse res = themesWith().getThemes().get(0);
        assertThat(res.getParts()).isEmpty(); // 부 없이 묶음 하나
        return res.getPuzzleSetId();
    }

    @Test
    void 퍼즐_테마는_공개됐거나_테스트_계정이면_묶음_id_를_주고_아니면_준비_중() {
        Member normal = Member.signup("user2", "user2@example.com", "hash", "user2");
        assertThat(puzzleSetIdFor(normal, true)).isEqualTo(4L);
        assertThat(puzzleSetIdFor(normal, false)).isNull();
        assertThat(puzzleSetIdFor(me, false)).isEqualTo(4L); // user1@test.local
    }

    @Test
    void 사건이_없는_머더_미스터리_테마는_준비_중() {
        EscapeTheme t = theme(1);
        ReflectionTestUtils.setField(t, "kind", ThemeKind.MYSTERY);
        given(themeRepository.findAllByOrderByDisplayOrderAscIdAsc()).willReturn(List.of(t));
        givenParts();
        given(mysteryCaseRepository.findByThemeIdInAndPartNoIsNull(List.of(1L))).willReturn(List.of());

        assertThat(themesWith().getThemes().get(0).getMysteryCaseId()).isNull();
    }

    @Test
    void 공개된_방은_누구에게도_막히지_않는다() {
        givenParts(ThemePart.of(1L, 1, "사건", "소개", true));

        EscapeStageResponse first = themesWith(progress(stages.get(0), StageProgressStatus.IN_PROGRESS))
                .getThemes().get(0).getParts().get(0).getStages().get(0);

        assertThat(first.getClosed()).isFalse();
    }
}
