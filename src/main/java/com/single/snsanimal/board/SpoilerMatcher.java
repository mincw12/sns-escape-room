package com.single.snsanimal.board;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Locale;

/**
 * 스포 규칙 필터의 비교 규칙 (PLAN.md 7-1). AI 없이 글자만 보고 정답과 그 변형을 찾는다.
 * - 띄어쓰기·특수문자 섞기 (`등 불`, `등.불`, `등-불`): 글자·숫자가 아닌 것을 모두 지우고 비교
 * - 대소문자·전각 (`LAMP`, `ｌａｍｐ`): NFKC + 소문자
 * - 초성 (`ㄷㅂ`): 한글로만 된 두 글자 이상 정답은 초성 묶음도 찾는다
 * - 영어 표기 (`lamp`): 관리자가 정답 표기로 따로 등록한다 (정답 표기 = 필터 단어)
 * 어떤 정답에 걸렸는지는 밖으로 알리지 않는다 (전체 게시판에서 다른 방 정답이 드러나므로).
 */
final class SpoilerMatcher {

    private static final char[] CHOSUNG = {
            'ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ', 'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'};
    private static final int HANGUL_FIRST = 0xAC00;
    private static final int HANGUL_LAST = 0xD7A3;
    private static final int SYLLABLES_PER_CHOSUNG = 21 * 28;

    private SpoilerMatcher() {
    }

    /** text 에 answers 중 하나라도 (변형 포함) 들어 있는지 */
    static boolean containsAny(String text, Collection<String> answers) {
        String compactText = compact(text);
        if (compactText.isEmpty()) {
            return false;
        }
        for (String answer : answers) {
            String word = compact(answer);
            if (!word.isEmpty() && compactText.contains(word)) {
                return true;
            }
            String chosung = chosung(answer);
            if (chosung != null && compactText.contains(compact(chosung))) {
                return true;
            }
        }
        return false;
    }

    /** 비교용 형태: NFKC + 소문자 + 글자·숫자만 남김 */
    static String compact(String text) {
        if (text == null) {
            return "";
        }
        String nfkc = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(nfkc.length());
        nfkc.codePoints().filter(Character::isLetterOrDigit).forEach(sb::appendCodePoint);
        return sb.toString();
    }

    /**
     * 초성 묶음 (예: "등불" → "ㄷㅂ"). 한글 완성형으로만 된 두 글자 이상일 때만 만든다
     * (한 글자 초성은 'ㅋㅋ' 같은 평범한 글에도 걸리므로). 해당 없으면 null.
     */
    static String chosung(String answer) {
        String word = compact(answer);
        if (word.codePointCount(0, word.length()) < 2) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (c < HANGUL_FIRST || c > HANGUL_LAST) {
                return null;
            }
            sb.append(CHOSUNG[(c - HANGUL_FIRST) / SYLLABLES_PER_CHOSUNG]);
        }
        return sb.toString();
    }
}
