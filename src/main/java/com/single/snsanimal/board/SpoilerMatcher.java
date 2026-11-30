package com.single.snsanimal.board;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 스포 규칙 필터의 비교 규칙 (PLAN.md 7-1). AI 없이 글자만 보고 정답과 그 변형을 찾는다.
 * - 띄어쓰기·특수문자 섞기 (`등 불`, `등.불`, `등-불`): 글자·숫자가 아닌 것을 모두 지우고 비교
 * - 대소문자·전각 (`LAMP`, `ｌａｍｐ`): NFKC + 소문자
 * - 초성 (`ㄷㅂ`): 한글로만 된 두 글자 이상 정답은 초성 묶음도 찾는다
 * - 영어 표기 (`lamp`): 관리자가 정답 표기로 따로 등록한다 (정답 표기 = 필터 단어)
 * - 영문·숫자로만 된 정답은 낱말 단위로 찾는다 (1부 작업 명세 1-5): `kit` 은 "Kit", "k.i.t", "kit은" 에 걸리고
 *   "skit", "kitchen", "kite" 에는 걸리지 않는다. 한글 정답은 그대로 포함 검사 (한글은 조사가 붙어 낱말 경계가 없다)
 * - 바다거북 스프 빈칸 표현은 흔한 말이 많아 여기 오지 않는다. 거를 표현은 관리자가 필터 전용 단어로 넣는다
 * 어떤 정답에 걸렸는지는 밖으로 알리지 않는다 (전체 게시판에서 다른 방 정답이 드러나므로).
 */
final class SpoilerMatcher {

    private static final char[] CHOSUNG = {
            'ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ', 'ㅅ', 'ㅆ', 'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'};
    private static final int HANGUL_FIRST = 0xAC00;
    private static final int HANGUL_LAST = 0xD7A3;
    private static final int SYLLABLES_PER_CHOSUNG = 21 * 28;
    /** 영문·숫자로만 된 정답 (compact 뒤) */
    private static final Pattern LATIN_WORD = Pattern.compile("[a-z0-9]+");
    /** 글자 사이에 끼워 넣은 띄어쓰기·특수문자 (글자·숫자가 아닌 것) */
    private static final String SEPARATORS = "[^\\p{L}\\p{N}]*";

    private SpoilerMatcher() {
    }

    /** text 에 answers 중 하나라도 (변형 포함) 들어 있는지 */
    static boolean containsAny(String text, Collection<String> answers) {
        String compactText = compact(text);
        if (compactText.isEmpty()) {
            return false;
        }
        String lowerText = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        for (String answer : answers) {
            String word = compact(answer);
            if (word.isEmpty()) {
                continue;
            }
            // 영문·숫자로만 된 정답은 낱말 단위로 (명세 1-5: kit 이 skit·kitchen·kite 에 걸리지 않게)
            if (LATIN_WORD.matcher(word).matches()) {
                if (wholeWord(word).matcher(lowerText).find()) {
                    return true;
                }
                continue;
            }
            if (compactText.contains(word)) {
                return true;
            }
            String chosung = chosung(answer);
            if (chosung != null && compactText.contains(compact(chosung))) {
                return true;
            }
        }
        return false;
    }

    /**
     * 영문·숫자 정답을 낱말로 찾는 패턴. 글자 사이에 띄어쓰기·특수문자가 끼어도 찾고 ("k.i.t", "K I T"),
     * 앞뒤에 영문·숫자가 붙어 있으면 다른 낱말로 본다 ("skit", "kite"). 한글이 붙는 건 괜찮다 ("kit은").
     */
    static Pattern wholeWord(String word) {
        StringBuilder regex = new StringBuilder("(?<![a-z0-9])");
        for (int i = 0; i < word.length(); i++) {
            if (i > 0) {
                regex.append(SEPARATORS);
            }
            regex.append(Pattern.quote(String.valueOf(word.charAt(i))));
        }
        return Pattern.compile(regex.append("(?![a-z0-9])").toString());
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
