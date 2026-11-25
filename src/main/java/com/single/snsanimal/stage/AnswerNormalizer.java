package com.single.snsanimal.stage;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 정답 비교 전 정규화 (PLAN.md 5-2, 5-6). 관리자 등록값과 제출값에 똑같이 적용한다.
 * 1. NFKC: 전각 문자(Ａ, １, ！)를 반각으로, 맥에서 입력한 풀어쓴 한글(NFD)을 완성형으로 맞춘다
 * 2. 공백 전부 제거 (줄바꿈, 전각 공백, NBSP 포함)
 * 3. 영문 소문자로 통일
 * 4. 끝 문장부호 제거 ("…사라졌다." = "…사라졌다"). 문장 가운데의 문장부호는 그대로 둔다
 */
public final class AnswerNormalizer {

    private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}]+");
    /** 끝에 붙는 문장부호 (NFKC 뒤라 전각 ！？ 등은 이미 반각) */
    private static final Pattern TRAILING_PUNCTUATION = Pattern.compile("[.,!?~…。、·]+$");

    private AnswerNormalizer() {
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String nfkc = Normalizer.normalize(raw, Normalizer.Form.NFKC);
        String compact = SPACES.matcher(nfkc).replaceAll("").toLowerCase(Locale.ROOT);
        return TRAILING_PUNCTUATION.matcher(compact).replaceAll("");
    }
}
