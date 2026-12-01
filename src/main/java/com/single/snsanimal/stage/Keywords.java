package com.single.snsanimal.stage;

import java.util.List;

/**
 * 열쇠 낱말 (자동완성). 입력칸에 친 말에 이 낱말이 들어 있으면 그 문장이 자동완성에 뜬다.
 * "숫자가"처럼 조사가 붙어도 뜬다. 비교(공백·대소문자 무시)는 화면이 한다.
 * DB 에는 낱말 하나 = 행 하나로 둔다 (stage_expected_question_keyword · stage_dialogue_keyword, V10 정규화).
 */
public final class Keywords {

    public static final int MAX_COUNT = 5;
    public static final int MAX_LENGTH = 20;

    private Keywords() {
    }

    /**
     * 관리자 입력 정리: 앞뒤 공백 제거, 빈 것은 버리고 겹치면 하나로. 형식이 틀리면 null
     * (다섯 개 초과, 20자 초과)
     */
    public static List<String> clean(List<String> raw) {
        if (raw == null) {
            return List.of();
        }
        List<String> cleaned = raw.stream()
                .filter(k -> k != null && !k.isBlank())
                .map(String::strip)
                .distinct()
                .toList();
        boolean valid = cleaned.size() <= MAX_COUNT && cleaned.stream().allMatch(k -> k.length() <= MAX_LENGTH);
        return valid ? cleaned : null;
    }
}
