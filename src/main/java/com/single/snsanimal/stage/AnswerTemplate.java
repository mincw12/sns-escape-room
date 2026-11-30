package com.single.snsanimal.stage;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 빈칸 정답 문장 (1부 작업 명세 1-4). 빈칸 자리는 {1}, {2} … 로 적는다.
 * 예: "{1}은 {2} 중이었고, {3}는 {4}를 챙겼다"
 * 빈칸 번호는 1 부터 빠짐없이, 한 번씩만 나와야 한다.
 */
public final class AnswerTemplate {

    public static final int MAX_LENGTH = 300;
    public static final int MAX_BLANKS = 10;
    private static final Pattern BLANK = Pattern.compile("\\{(\\d{1,2})}");

    private AnswerTemplate() {
    }

    /** 문장에 나온 빈칸 번호 (나온 순서대로) */
    static List<Integer> blankNumbers(String template) {
        List<Integer> numbers = new ArrayList<>();
        Matcher m = BLANK.matcher(template);
        while (m.find()) {
            numbers.add(Integer.parseInt(m.group(1)));
        }
        return numbers;
    }

    /** 빈칸 개수. 형식이 맞는 문장에만 쓴다 */
    public static int blankCount(String template) {
        return blankNumbers(template).size();
    }

    /** 빈칸이 blanks 개이고, 번호가 1..blanks 로 한 번씩 나오는지 */
    public static boolean isValid(String template, int blanks) {
        if (template == null || template.isBlank() || template.length() > MAX_LENGTH
                || blanks < 1 || blanks > MAX_BLANKS) {
            return false;
        }
        List<Integer> numbers = blankNumbers(template);
        return numbers.size() == blanks
                && numbers.stream().distinct().count() == blanks
                && numbers.stream().allMatch(n -> n >= 1 && n <= blanks);
    }
}
