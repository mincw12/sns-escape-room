package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminMysteryCaseResponse;
import com.single.snsanimal.admin.dto.AdminMysteryContentRequest;
import com.single.snsanimal.admin.dto.AdminMysteryContentResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 콘텐츠 관리의 대상 case (V29, PLAN.md 6-8 ②): 방탈출 테마의 부에 붙은 머더 미스터리 사건. 대상 id = 사건 id.
 * 형식 · 규칙은 머더 미스터리 테마의 사건과 같다 (AdminMysteryService)
 */
@Component
@RequiredArgsConstructor
public class AdminPartCaseContentHandler implements ContentHandler {

    private final AdminMysteryService mysteryService;
    private final ContentJson contentJson;

    @Override
    public ContentTarget target() {
        return ContentTarget.CASE;
    }

    @Override
    public Long themeId(Long caseId) {
        return mysteryService.partCase(caseId).getThemeId();
    }

    @Override
    public String export(Long caseId) {
        return mysteryService.exportCase(caseId);
    }

    @Override
    public Result apply(Long caseId, String json) {
        AdminMysteryContentResponse result = mysteryService.replaceCase(caseId,
                contentJson.read(json, AdminMysteryContentRequest.class));
        AdminMysteryCaseResponse m = result.getMystery();
        return new Result("단계 %d · 인물 %d · 단서 %d · 질문 %d · 대화 %d · 엔딩 %d".formatted(m.getStages(), m.getNpcs(),
                m.getClues(), m.getQuestions(), m.getDialogues(), m.getEndings()), result.getDeletedPlays());
    }
}
