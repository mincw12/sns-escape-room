package com.single.snsanimal.puzzle;

import com.single.snsanimal.puzzle.dto.EquationContent;
import com.single.snsanimal.puzzle.dto.NonogramContent;
import com.single.snsanimal.puzzle.dto.PuzzleContent;
import com.single.snsanimal.puzzle.dto.PuzzleGlyph;
import com.single.snsanimal.puzzle.dto.SudokuContent;
import com.single.snsanimal.puzzle.dto.SumsContent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 테스트용 가짜 퍼즐 (실제 '이름 없는 숫자' 의 판 · 정답 · 수식은 저장소에 두지 않는다 — story/ 와 로컬 DB).
 * 문양 값은 키 순서 그대로 A=1 … I=9, Z=0 (실제 값과 다르다). 스도쿠는 규칙으로 만든 판, 로직은 3×3
 */
final class PuzzleFixtures {

    private PuzzleFixtures() {
    }

    static final String KEYS = "ABCDEFGHI";

    /** 규칙으로 만든 스도쿠 정답: (r, c) → ((r×3 + r/3 + c) mod 9) 번째 키 */
    static String sudokuSolution() {
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                sb.append(KEYS.charAt((r * 3 + r / 3 + c) % 9));
            }
        }
        return sb.toString();
    }

    /** 정답에서 몇 칸을 '.' 으로 비운 문제 */
    static String sudokuPuzzle() {
        char[] chars = sudokuSolution().toCharArray();
        for (int i = 0; i < chars.length; i += 2) {
            chars[i] = '.';
        }
        return new String(chars);
    }

    static PuzzleContent content() {
        Map<String, Integer> values = new LinkedHashMap<>();
        for (int i = 0; i < KEYS.length(); i++) {
            values.put(String.valueOf(KEYS.charAt(i)), i + 1);
        }
        values.put("Z", 0);
        List<PuzzleGlyph> glyphs = new java.util.ArrayList<>();
        values.keySet().forEach(k -> glyphs.add(new PuzzleGlyph(k, "<circle cx=\"12\" cy=\"12\" r=\"8\"/>")));
        return new PuzzleContent("예시 퍼즐", glyphs, values,
                new SudokuContent(sudokuPuzzle(), sudokuSolution()),
                // 가짜 합 판: ABC / DEF / GHI → 줄 합 6 15 24 (F, AE, BD), 열 합 12 15 18 (AB, AE, AH)
                new SumsContent(List.of("ABC", "DEF", "GHI"), List.of("F", "AE", "BD"), List.of("AB", "AE", "AH")),
                // 가짜 3×3 로직: ■□■ / □■□ / ■□■
                new NonogramContent(List.of(List.of("A", "A"), List.of("A"), List.of("A", "A")),
                        List.of(List.of("A", "A"), List.of("A"), List.of("A", "A")), "101010101"),
                new EquationContent(List.of("1+1=2", "2×3=6", "9-4=5"), 3, List.of("C", "A", "Z", "I", "E", "B", "H", "D", "G", "F")));
    }
}
