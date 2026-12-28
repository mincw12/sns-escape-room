package com.single.snsanimal.puzzle;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.puzzle.dto.PuzzleContent;
import com.single.snsanimal.puzzle.dto.PuzzleGlyph;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 퍼즐 내용 검사 (관리자 넣기, PLAN.md 6-6 ③). 틀리면 ADMIN_022 + 무엇이 틀렸는지 (정답 값은 메시지에 넣지 않는다).
 * - 문양: 키는 대문자 한 글자 · 겹치지 않음 · 값 0~9 가 하나씩. SVG 는 허용한 도형 요소 · 숫자 속성만 (화면에서도 한 번 더 거른다)
 * - 스도쿠: 81칸, 정답이 스도쿠 규칙을 지키고 문제의 칸이 정답과 같다
 * - 합: 3×3 에 1~9 문양이 한 번씩, 줄 · 열 합이 값과 맞는다
 * - 로직: 정답 칸 수 = 줄 × 열, 줄 · 열 단서가 정답에서 센 것과 같다 (0 은 0 문양 하나)
 * - 수식: 쓸 수 있는 문자만, 기호 연속 · 0 으로 시작하는 수 · 기호로 시작 · 끝 · 0^0 없음, 나눗셈은 떨어지고 음수 없음,
 *   등호가 1개 이상이고 모든 변이 같다 (^ 는 오른쪽부터, × ÷ 다음 + −). 자판은 문양 10개를 한 번씩
 */
public final class PuzzleContentValidator {

    private PuzzleContentValidator() {
    }

    private static final Pattern KEY = Pattern.compile("^[A-Z]$");
    private static final String VALUE = "[0-9a-zA-Z\\s.,-]*";
    private static final String ATTR = "(?:d|cx|cy|r|rx|ry|x|y|x1|y1|x2|y2|width|height|points|fill|stroke-width)";
    /** 허용한 도형 요소 하나 (닫는 태그 없이 '/>' 로) */
    private static final Pattern SHAPE = Pattern.compile(
            "<(?:path|circle|ellipse|line|polyline|polygon|rect)(?:\\s+" + ATTR + "=\"" + VALUE + "\")*\\s*/>");

    public static void validate(PuzzleContent c) {
        if (c.getTitle() == null || c.getTitle().isBlank()) {
            fail("title 이 비어 있습니다.");
        }
        Map<String, Integer> values = glyphs(c);
        sudoku(c, values);
        sums(c, values);
        nonogram(c, values);
        equation(c, values);
        var ending = c.getEquation().getEnding();
        if (ending != null && !ending.getCode().matches("[0-9]{4}")) {
            fail("ending에는 숫자 네 자리가 필요합니다.");
        }
    }

    private static void fail(String detail) {
        throw new BusinessException(ErrorCode.INVALID_PUZZLE, detail);
    }

    // ---------------------------------------------------------------- 문양

    private static Map<String, Integer> glyphs(PuzzleContent c) {
        Set<String> keys = new HashSet<>();
        for (PuzzleGlyph g : c.getGlyphs()) {
            if (g.getKey() == null || !KEY.matcher(g.getKey()).matches()) {
                fail("문양 키는 대문자 한 글자여야 합니다: " + g.getKey());
            }
            if (!keys.add(g.getKey())) {
                fail("문양 키가 겹칩니다: " + g.getKey());
            }
            String rest = SHAPE.matcher(g.getSvg() == null ? "" : g.getSvg()).replaceAll("").strip();
            if (rest.length() > 0 || g.getSvg() == null || g.getSvg().isBlank()) {
                fail("문양 " + g.getKey() + " 의 SVG 에 허용하지 않은 내용이 있습니다 (path · circle · ellipse · line · polyline · polygon · rect 와 숫자 속성만, '/>' 로 닫기).");
            }
        }
        Map<String, Integer> values = c.getValues();
        if (values == null || !values.keySet().equals(keys)) {
            fail("values 의 키는 glyphs 의 키와 같아야 합니다.");
        }
        Set<Integer> seen = new HashSet<>();
        for (Integer v : values.values()) {
            if (v == null || v < 0 || v > 9 || !seen.add(v)) {
                fail("문양 값은 0~9 가 한 번씩이어야 합니다.");
            }
        }
        if (seen.size() != 10) {
            fail("문양은 10개(값 0~9)여야 합니다.");
        }
        return values;
    }

    // ---------------------------------------------------------------- 스도쿠

    private static void sudoku(PuzzleContent c, Map<String, Integer> values) {
        String puzzle = c.getSudoku().getPuzzle();
        String solution = c.getSudoku().getSolution();
        if (puzzle == null || solution == null || puzzle.length() != 81 || solution.length() != 81) {
            fail("sudoku 의 puzzle · solution 은 81칸이어야 합니다.");
        }
        for (int i = 0; i < 81; i++) {
            String s = String.valueOf(solution.charAt(i));
            if (!values.containsKey(s) || values.get(s) == 0) {
                fail("sudoku.solution 에 1~9 문양이 아닌 칸이 있습니다 (" + (i + 1) + "번째).");
            }
            char p = puzzle.charAt(i);
            if (p != '.' && p != solution.charAt(i)) {
                fail("sudoku.puzzle 의 " + (i + 1) + "번째 칸이 정답과 다릅니다.");
            }
        }
        for (int a = 0; a < 9; a++) {
            Set<Character> row = new HashSet<>();
            Set<Character> col = new HashSet<>();
            Set<Character> box = new HashSet<>();
            for (int b = 0; b < 9; b++) {
                row.add(solution.charAt(a * 9 + b));
                col.add(solution.charAt(b * 9 + a));
                box.add(solution.charAt((a / 3 * 3 + b / 3) * 9 + a % 3 * 3 + b % 3));
            }
            if (row.size() != 9 || col.size() != 9 || box.size() != 9) {
                fail("sudoku.solution 이 스도쿠 규칙(줄 · 열 · 3×3 에 한 번씩)을 지키지 않습니다 (" + (a + 1) + "번째 줄 · 열 · 묶음).");
            }
        }
    }

    // ---------------------------------------------------------------- 합

    private static void sums(PuzzleContent c, Map<String, Integer> values) {
        List<String> grid = c.getSums().getGrid();
        if (grid == null || grid.size() != 3 || grid.stream().anyMatch(r -> r == null || r.length() != 3)) {
            fail("sums.grid 는 3칸씩 3줄이어야 합니다.");
        }
        Set<String> used = new HashSet<>();
        for (String row : grid) {
            for (char ch : row.toCharArray()) {
                String k = String.valueOf(ch);
                if (!values.containsKey(k) || values.get(k) == 0 || !used.add(k)) {
                    fail("sums.grid 에는 1~9 문양이 한 번씩 들어가야 합니다.");
                }
            }
        }
        if (c.getSums().getRowSums().size() != 3 || c.getSums().getColSums().size() != 3) {
            fail("sums 의 rowSums · colSums 는 3개씩이어야 합니다.");
        }
        for (int i = 0; i < 3; i++) {
            int rowSum = 0;
            int colSum = 0;
            for (int j = 0; j < 3; j++) {
                rowSum += values.get(String.valueOf(grid.get(i).charAt(j)));
                colSum += values.get(String.valueOf(grid.get(j).charAt(i)));
            }
            if (!(number(c.getSums().getRowSums().get(i), values) + "").equals(rowSum + "")) {
                fail("sums.rowSums " + (i + 1) + "번째가 그 줄의 합과 다릅니다.");
            }
            if (!(number(c.getSums().getColSums().get(i), values) + "").equals(colSum + "")) {
                fail("sums.colSums " + (i + 1) + "번째가 그 열의 합과 다릅니다.");
            }
        }
    }

    /** 문양 키 문자열 → 수 (예 두 글자 = 두 자리). 모르는 키 · 0 으로 시작하는 여러 자리는 -1 */
    static long number(String keys, Map<String, Integer> values) {
        if (keys == null || keys.isEmpty()) {
            return -1;
        }
        StringBuilder digits = new StringBuilder();
        for (char ch : keys.toCharArray()) {
            Integer v = values.get(String.valueOf(ch));
            if (v == null) {
                return -1;
            }
            digits.append(v);
        }
        if (digits.length() > 1 && digits.charAt(0) == '0') {
            return -1;
        }
        return Long.parseLong(digits.toString());
    }

    // ---------------------------------------------------------------- 로직

    private static void nonogram(PuzzleContent c, Map<String, Integer> values) {
        List<List<String>> rows = c.getNonogram().getRows();
        List<List<String>> cols = c.getNonogram().getCols();
        String answer = c.getNonogram().getAnswer();
        int r = rows.size();
        int w = cols.size();
        if (r == 0 || w == 0 || answer == null || answer.length() != r * w || !answer.matches("[01]+")) {
            fail("nonogram.answer 는 줄 × 열 개의 0 · 1 이어야 합니다.");
        }
        for (int i = 0; i < r; i++) {
            if (!runs(answer.substring(i * w, i * w + w)).equals(clueNumbers(rows.get(i), values))) {
                fail("nonogram.rows " + (i + 1) + "번째 단서가 정답 그림과 다릅니다.");
            }
        }
        for (int j = 0; j < w; j++) {
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < r; i++) {
                line.append(answer.charAt(i * w + j));
            }
            if (!runs(line.toString()).equals(clueNumbers(cols.get(j), values))) {
                fail("nonogram.cols " + (j + 1) + "번째 단서가 정답 그림과 다릅니다.");
            }
        }
    }

    /** 한 줄에서 이어진 칠한 칸 수들 (없으면 [0]) */
    static List<Long> runs(String line) {
        List<Long> list = new ArrayList<>();
        long run = 0;
        for (char ch : line.toCharArray()) {
            if (ch == '1') {
                run++;
            } else if (run > 0) {
                list.add(run);
                run = 0;
            }
        }
        if (run > 0) {
            list.add(run);
        }
        return list.isEmpty() ? List.of(0L) : list;
    }

    private static List<Long> clueNumbers(List<String> clues, Map<String, Integer> values) {
        return clues == null ? List.of() : clues.stream().map(k -> number(k, values)).toList();
    }

    // ---------------------------------------------------------------- 수식

    private static void equation(PuzzleContent c, Map<String, Integer> values) {
        var eq = c.getEquation();
        if (eq.getProblems() == null || eq.getProblems().isEmpty()) {
            fail("equation.problems 가 비어 있습니다.");
        }
        if (eq.getAttempts() < 1 || eq.getAttempts() > 30) {
            fail("equation.attempts 는 1~30 이어야 합니다.");
        }
        if (eq.getKeyboard() == null || eq.getKeyboard().size() != values.size()
                || !new HashSet<>(eq.getKeyboard()).equals(values.keySet())) {
            fail("equation.keyboard 는 문양 10개를 한 번씩 담아야 합니다.");
        }
        for (int i = 0; i < eq.getProblems().size(); i++) {
            String problem = eq.getProblems().get(i);
            String why = checkEquation(problem == null ? "" : PuzzleRules.normalize(problem));
            if (why != null) {
                fail("equation.problems " + (i + 1) + "번째: " + why);
            }
        }
    }

    /** 참인 수식이면 null, 아니면 이유 */
    static String checkEquation(String eq) {
        if (eq.isEmpty() || !eq.matches("[0-9+−×÷^=]+")) {
            return "숫자와 + − × ÷ ^ = 만 쓸 수 있습니다.";
        }
        String[] sides = eq.split("=", -1);
        if (sides.length < 2) {
            return "등호(=)가 하나 이상 있어야 합니다.";
        }
        BigInteger first = null;
        for (String side : sides) {
            BigInteger value;
            try {
                value = new Expr(side).parse();
            } catch (IllegalArgumentException e) {
                return e.getMessage();
            }
            if (value.signum() < 0) {
                return "계산 결과가 음수인 변이 있습니다.";
            }
            if (first == null) {
                first = value;
            } else if (!first.equals(value)) {
                return "등호 양쪽 값이 같지 않습니다.";
            }
        }
        return null;
    }

    /** 수식 한 변: expr := term (± term)*, term := power (×÷ power)*, power := number (^ power)? */
    private static final class Expr {
        private final List<String> tokens = new ArrayList<>();
        private int pos;

        Expr(String text) {
            if (text.isEmpty()) {
                throw new IllegalArgumentException("기호로 시작하거나 끝나는 변이 있습니다.");
            }
            StringBuilder num = new StringBuilder();
            for (char ch : text.toCharArray()) {
                if (Character.isDigit(ch)) {
                    num.append(ch);
                } else {
                    if (num.isEmpty()) {
                        throw new IllegalArgumentException("기호가 이어지거나 기호로 시작합니다.");
                    }
                    tokens.add(num.toString());
                    num.setLength(0);
                    tokens.add(String.valueOf(ch));
                }
            }
            if (num.isEmpty()) {
                throw new IllegalArgumentException("기호로 끝나는 변이 있습니다.");
            }
            tokens.add(num.toString());
        }

        BigInteger parse() {
            BigInteger v = term();
            while (pos < tokens.size()) {
                String op = tokens.get(pos++);
                BigInteger right = term();
                v = op.equals("+") ? v.add(right) : v.subtract(right);
            }
            return v;
        }

        private BigInteger term() {
            BigInteger v = power();
            while (pos < tokens.size() && (tokens.get(pos).equals("×") || tokens.get(pos).equals("÷"))) {
                String op = tokens.get(pos++);
                BigInteger right = power();
                if (op.equals("×")) {
                    v = v.multiply(right);
                } else {
                    if (right.signum() == 0 || v.mod(right.abs()).signum() != 0) {
                        throw new IllegalArgumentException("나눗셈이 정확히 떨어지지 않습니다.");
                    }
                    v = v.divide(right);
                }
            }
            return v;
        }

        private BigInteger power() {
            BigInteger base = number();
            if (pos < tokens.size() && tokens.get(pos).equals("^")) {
                pos++;
                BigInteger exp = power();
                if (base.signum() == 0 && exp.signum() == 0) {
                    throw new IllegalArgumentException("0^0 은 쓸 수 없습니다.");
                }
                if (exp.signum() < 0 || exp.compareTo(BigInteger.valueOf(64)) > 0) {
                    throw new IllegalArgumentException("지수가 너무 크거나 음수입니다.");
                }
                return base.pow(exp.intValue());
            }
            return base;
        }

        private BigInteger number() {
            String t = tokens.get(pos++);
            if (t.length() > 1 && t.charAt(0) == '0') {
                throw new IllegalArgumentException("0 으로 시작하는 수가 있습니다.");
            }
            return new BigInteger(t);
        }
    }
}
