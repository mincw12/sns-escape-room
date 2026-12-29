package com.single.snsanimal.mystery;

import java.util.regex.Pattern;

/**
 * 뮤즈어를 그림 위에 겹칠 때의 규칙 (V31, PLAN.md 6-8).
 * - 토큰: 그림 id 또는 id:past|future|ban, 공백으로 이어 한 줄 (1부 석판과 같은 문법 — story/뮤즈어-설계서.md)
 * - 사건 아이콘 SVG: 64×64 도형만 (path · circle · ellipse · line · polyline · polygon · rect 와 숫자 속성, '/>' 로 닫기).
 *   색은 fill · stroke 에 #RGB(A) · none 만 (저장소 석판 그림 inscription-icons.svg 와 같은 색 그림). 색을 안 적으면 화면이 금빛 선으로 그린다
 */
public final class MuseTokens {

    public static final Pattern ICON_ID = Pattern.compile("^[a-z_]{1,20}$");
    private static final Pattern TOKENS = Pattern.compile("^[a-z_]{1,20}(?::(?:past|future|ban))?(?: [a-z_]{1,20}(?::(?:past|future|ban))?){0,11}$");
    private static final String VALUE = "[0-9a-zA-Z\\s.,#-]*";
    private static final String ATTR = "(?:d|cx|cy|r|rx|ry|x|y|x1|y1|x2|y2|width|height|points|stroke-width|fill|stroke|stroke-linecap|stroke-linejoin)";
    private static final Pattern SHAPES = Pattern.compile(
            "^(?:\\s*<(?:path|circle|ellipse|line|polyline|polygon|rect)(?:\\s+" + ATTR + "=\"" + VALUE + "\")*\\s*/>)+\\s*$");

    private MuseTokens() {
    }

    /** 'cat sleep:past' 같은 한 줄 (그림 12개까지) */
    public static boolean isTokens(String text) {
        return text != null && TOKENS.matcher(text.strip()).matches();
    }

    /** 허용한 도형만 있는 SVG 조각 */
    public static boolean isSafeSvg(String svg) {
        return svg != null && svg.length() <= 4000 && SHAPES.matcher(svg).matches();
    }
}
