package com.single.snsanimal.puzzle;

import com.single.snsanimal.puzzle.dto.PuzzleContent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 퍼즐 테마의 판정 규칙 (PLAN.md 6-6). DB 를 모르고 내용(PuzzleContent)과 제출만으로 판정한다.
 * - 1단계 문양 스도쿠: 81칸이 정답과 똑같으면 통과 (판 전체 제출)
 * - 2단계 문양 합: 문양 9개를 작은 값부터 순서대로 내면 통과 (화면에 숫자가 나오지 않게)
 * - 3단계 문양 로직: 칠한 칸(true)이 정답과 똑같으면 통과 (세모 · × · 빈칸은 false)
 * - 4단계 수식 신호등: 칸마다 초록 G(자리까지 맞음) → 남은 개수만큼 왼쪽 칸부터 노랑 Y → 나머지 회색 X
 */
public final class PuzzleRules {

    private PuzzleRules() {
    }

    public static final int LAST_STAGE = 4;

    /** 수식에 쓰는 기호 (빼기는 '−' 하나로 맞춘다) */
    public static final List<String> SYMBOLS = List.of("+", "−", "×", "÷", "^", "=");

    /** 단계: 번호 → 종류 · 이름. 이름은 풀이 방식을 드러내지 않는다 (방식은 화면이 5분 뒤 힌트로) */
    public record StageInfo(int stageNo, String type, String title) {
    }

    public static final List<StageInfo> STAGES = List.of(
            new StageInfo(1, "SUDOKU", "첫 번째 판"),
            new StageInfo(2, "SUMS", "두 번째 판"),
            new StageInfo(3, "NONOGRAM", "세 번째 판"),
            new StageInfo(4, "EQUATION", "마지막 판"));

    // ---------------------------------------------------------------- 1 · 2 · 3단계

    /** 1단계: 81칸 (빈칸은 빈 문자열 · null) 이 정답과 똑같은지 */
    public static boolean sudoku(PuzzleContent content, List<String> cells) {
        String solution = content.getSudoku().getSolution();
        if (cells == null || cells.size() != solution.length()) {
            return false;
        }
        for (int i = 0; i < cells.size(); i++) {
            String cell = cells.get(i);
            if (cell == null || cell.length() != 1 || cell.charAt(0) != solution.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    /** 2단계: 작은 값부터 순서대로 낸 문양 9개가 맞는지 (0 문양은 2단계에 없다) */
    public static boolean order(PuzzleContent content, List<String> order) {
        return Objects.equals(ascendingKeys(content), order);
    }

    /** 값 1~9 의 문양을 작은 값부터 */
    static List<String> ascendingKeys(PuzzleContent content) {
        return content.getValues().entrySet().stream()
                .filter(e -> e.getValue() != null && e.getValue() > 0)
                .sorted(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).toList();
    }

    /** 3단계: 줄마다 칸 (칠함 true) 이 정답과 똑같은지. 판 크기는 단서 줄 · 열 수 */
    public static boolean nonogram(PuzzleContent content, List<List<Boolean>> cells) {
        int rows = content.getNonogram().getRows().size();
        int cols = content.getNonogram().getCols().size();
        String answer = content.getNonogram().getAnswer();
        if (cells == null || cells.size() != rows) {
            return false;
        }
        StringBuilder got = new StringBuilder(rows * cols);
        for (List<Boolean> row : cells) {
            if (row == null || row.size() != cols) {
                return false;
            }
            row.forEach(b -> got.append(Boolean.TRUE.equals(b) ? '1' : '0'));
        }
        return got.toString().equals(answer);
    }

    // ---------------------------------------------------------------- 4단계

    /** 수식 표기 맞추기: 공백 빼기, '-' → '−', '*' → '×', '/' → '÷' */
    public static String normalize(String equation) {
        return equation.replaceAll("\\s+", "").replace('-', '−').replace('*', '×').replace('/', '÷');
    }

    /** 수식을 칸으로 (한 칸 = 숫자 하나 또는 기호 하나) */
    public static List<String> cells(String equation) {
        String normalized = normalize(equation);
        List<String> list = new ArrayList<>();
        normalized.codePoints().forEach(cp -> list.add(new String(Character.toChars(cp))));
        return list;
    }

    /**
     * 화면이 보낸 칸(문양 키 또는 기호)을 수식 칸(숫자 또는 기호)으로. 모르는 키 · 기호가 있으면 null.
     * 화면은 문양의 값을 모르므로 숫자는 늘 문양 키로 온다
     */
    public static List<String> toCells(Map<String, Integer> values, List<String> tokens) {
        List<String> list = new ArrayList<>();
        for (String token : tokens) {
            if (token == null) {
                return null;
            }
            String t = normalize(token);
            if (SYMBOLS.contains(t)) {
                list.add(t);
            } else if (values.containsKey(token)) {
                list.add(String.valueOf(values.get(token)));
            } else {
                return null;
            }
        }
        return list;
    }

    /**
     * 신호: 자리까지 맞으면 G. 남은 정답 문자 개수만큼만 왼쪽 칸부터 Y, 나머지 X.
     * 예) 정답 1+1=2, 추측 1×1×1 → G X G X X
     */
    public static List<String> judge(List<String> answer, List<String> guess) {
        int n = answer.size();
        String[] result = new String[n];
        Map<String, Integer> left = new HashMap<>();
        for (int i = 0; i < n; i++) {
            if (answer.get(i).equals(guess.get(i))) {
                result[i] = "G";
            } else {
                left.merge(answer.get(i), 1, Integer::sum);
            }
        }
        for (int i = 0; i < n; i++) {
            if (result[i] != null) {
                continue;
            }
            int count = left.getOrDefault(guess.get(i), 0);
            if (count > 0) {
                result[i] = "Y";
                left.put(guess.get(i), count - 1);
            } else {
                result[i] = "X";
            }
        }
        return List.of(result);
    }

    /** 0 을 뜻하는 문양 (3단계에서 처음 보인다). 없으면 null */
    public static String zeroKey(PuzzleContent content) {
        return content.getValues().entrySet().stream().filter(e -> Integer.valueOf(0).equals(e.getValue()))
                .map(Map.Entry::getKey).findFirst().orElse(null);
    }

    /** 2단계에서 줄 세울 문양 9개 — 값과 상관없이 키 순서 */
    static List<String> orderKeys(PuzzleContent content) {
        return ascendingKeys(content).stream().sorted(Comparator.naturalOrder()).toList();
    }
}
