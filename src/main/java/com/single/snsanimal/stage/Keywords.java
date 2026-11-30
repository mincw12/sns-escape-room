package com.single.snsanimal.stage;

import java.util.Arrays;
import java.util.List;

/**
 * 열쇠 낱말 (자동완성). 입력칸에 친 말에 이 낱말이 들어 있으면 그 문장이 자동완성에 뜬다.
 * "숫자가"처럼 조사가 붙어도 뜬다. 비교(공백·대소문자 무시)는 화면이 한다.
 * DB 에는 쉼표로 이어 한 칸에 둔다 ("숫자,주소").
 */
public final class Keywords {

    public static final int MAX_COUNT = 5;
    public static final int MAX_LENGTH = 20;
    public static final int COLUMN_LENGTH = 200;
    private static final String SEPARATOR = ",";

    private Keywords() {
    }

    /** DB 값 → 낱말 목록 */
    public static List<String> split(String stored) {
        if (stored == null || stored.isBlank()) {
            return List.of();
        }
        return Arrays.stream(stored.split(SEPARATOR)).filter(k -> !k.isBlank()).toList();
    }

    /** 낱말 목록 → DB 값 (없으면 null) */
    public static String join(List<String> keywords) {
        return keywords == null || keywords.isEmpty() ? null : String.join(SEPARATOR, keywords);
    }

    /**
     * 관리자 입력 정리: 앞뒤 공백 제거, 빈 것은 버리고 겹치면 하나로. 형식이 틀리면 null
     * (다섯 개 초과, 20자 초과, 쉼표가 들어간 낱말)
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
        boolean valid = cleaned.size() <= MAX_COUNT
                && cleaned.stream().allMatch(k -> k.length() <= MAX_LENGTH && !k.contains(SEPARATOR));
        return valid ? cleaned : null;
    }
}
