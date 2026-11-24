package com.single.snsanimal.stage;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 정답 비교 전 정규화 (PLAN.md 5-2). 관리자 등록값과 제출값에 똑같이 적용한다.
 * 1. NFKC: 전각 문자(Ａ, １)를 반각으로, 맥에서 입력한 풀어쓴 한글(NFD)을 완성형으로 맞춘다
 * 2. 공백 전부 제거 (줄바꿈, 전각 공백, NBSP 포함)
 * 3. 영문 소문자로 통일
 */
public final class AnswerNormalizer {

    private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}]+");

    private AnswerNormalizer() {
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String nfkc = Normalizer.normalize(raw, Normalizer.Form.NFKC);
        return SPACES.matcher(nfkc).replaceAll("").toLowerCase(Locale.ROOT);
    }
}
