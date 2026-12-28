package com.single.snsanimal.escape;

import com.single.snsanimal.mystery.EndingKind;
import com.single.snsanimal.mystery.MysteryCase;
import com.single.snsanimal.mystery.MysteryCaseRepository;
import com.single.snsanimal.mystery.PlaySessionRepository;
import com.single.snsanimal.mystery.SessionStatus;
import com.single.snsanimal.stage.StageProgressRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 방탈출 테마의 부 진행 (V29, PLAN.md 6-8 ②). 부는 방 묶음(단계) 또는 머더 미스터리 사건 하나다.
 * - 부를 깼다: 방 묶음 = 마지막 방을 탈출 / 사건 = 진실 엔딩을 봤다
 * - 부에 들어갈 수 있다: 부가 공개됐고, 2부부터는 앞 부를 깼다 (방탈출 목록의 잠긴 부와 같은 기준)
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PartProgress {

    private final ThemePartRepository themePartRepository;
    private final StageProgressRepository stageProgressRepository;
    private final MysteryCaseRepository mysteryCaseRepository;
    private final PlaySessionRepository playSessionRepository;

    /** 그 부를 깼는지 */
    public boolean cleared(Long memberId, Long themeId, int partNo) {
        return mysteryCaseRepository.findByThemeIdAndPartNo(themeId, partNo)
                .map(c -> seenTruth(memberId, c.getId()))
                .orElseGet(() -> stageProgressRepository.hasClearedPart(memberId, partNo));
    }

    /** 사건에서 진실 엔딩을 봤는지 */
    public boolean seenTruth(Long memberId, Long caseId) {
        return playSessionRepository.existsByMemberIdAndCaseIdAndStatusAndEndingKind(
                memberId, caseId, SessionStatus.FINISHED, EndingKind.TRUE);
    }

    /** 부에 붙은 사건(V29)에 들어갈 수 있는지: 부가 공개됐고 앞 부를 깼다 (사건 자체의 공개 여부는 따로 본다) */
    public boolean canEnter(Long memberId, MysteryCase partCase) {
        int partNo = partCase.getPartNo();
        boolean released = themePartRepository.findById(new ThemePart.Key(partCase.getThemeId(), partNo))
                .map(ThemePart::isReleased).orElse(false);
        return released && (partNo == 1 || cleared(memberId, partCase.getThemeId(), partNo - 1));
    }
}
