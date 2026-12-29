package com.single.snsanimal.stage;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 석판에 새긴 해독할 글 (3·5단계, story/뮤즈어-설계서.md 2·5장). 그림 하나가 낱말 하나다.
 * <pre>
 * 형식: 한 줄 = 한 문장, 빈 줄 = 묶음 구분, 토큰은 공백으로 나눈다
 * 토큰: {그림 id} 또는 {그림 id}:{past|future|ban}
 *   past = 모서리 ↖, future = 모서리 ↗, ban = 모서리 ※ (문장 끝 그림에만, 하나만)
 * </pre>
 * 1부에서 쓸 수 있는 그림은 {@link #ICONS} 뿐이다 (static/img/inscription-icons.svg 와 같은 목록).
 * 고양이 · 쥐 · 구멍 그림은 1부에 쓰지 않으므로 목록에 없다 (7단계 반전).
 */
public record Inscription(List<List<List<Tile>>> blocks) {

    public static final int MAX_LENGTH = 2000;
    public static final int MAX_BLOCKS = 10;
    public static final int MAX_LINES_PER_BLOCK = 12;
    public static final int MAX_TILES_PER_LINE = 8;

    /** 1부 그림 31개 (static/img/inscription-icons.svg 의 symbol id = "muse-" + 이 id) */
    public static final Set<String> ICONS = Set.of(
            "me", "person", "here", "out", "home", "door", "road", "wall", "water", "key", "fire", "light", "box",
            "night", "day", "time", "danger", "safe", "eye", "speech", "ear", "sleep", "search", "hourglass", "lock",
            "exit", "steps", "hand", "gift", "closed_eye", "food");

    /** 그림 칸 하나. mark 는 null(표시 없음) 또는 모서리 표시 */
    public record Tile(String icon, Mark mark) {
    }

    /** 모서리 표시: ↖ 왼쪽 위 / ↗ 오른쪽 위 / ※ 왼쪽 아래 */
    public enum Mark {
        PAST, FUTURE, BAN;

        public String code() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** 형식이 틀리면 IllegalArgumentException (메시지에 몇째 줄 · 어느 토큰이 왜 틀렸는지) */
    public static Inscription parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("글이 비어 있습니다.");
        }
        if (text.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("글은 " + MAX_LENGTH + "자까지입니다.");
        }
        List<List<List<Tile>>> blocks = new ArrayList<>();
        List<List<Tile>> block = new ArrayList<>();
        String[] lines = text.strip().split("\\R", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].strip();
            if (line.isEmpty()) {
                if (!block.isEmpty()) {
                    blocks.add(List.copyOf(block));
                    block = new ArrayList<>();
                }
                continue;
            }
            block.add(parseLine(line, i + 1));
            if (block.size() > MAX_LINES_PER_BLOCK) {
                throw new IllegalArgumentException("한 묶음은 " + MAX_LINES_PER_BLOCK + "줄까지입니다.");
            }
        }
        if (!block.isEmpty()) {
            blocks.add(List.copyOf(block));
        }
        if (blocks.size() > MAX_BLOCKS) {
            throw new IllegalArgumentException("묶음은 " + MAX_BLOCKS + "개까지입니다.");
        }
        return new Inscription(List.copyOf(blocks));
    }

    private static List<Tile> parseLine(String line, int lineNo) {
        String[] tokens = line.split("\\s+");
        if (tokens.length > MAX_TILES_PER_LINE) {
            throw new IllegalArgumentException(lineNo + "째 줄: 한 줄은 그림 " + MAX_TILES_PER_LINE + "개까지입니다.");
        }
        List<Tile> tiles = new ArrayList<>();
        for (int i = 0; i < tokens.length; i++) {
            String where = lineNo + "째 줄 '" + tokens[i] + "': ";
            String[] parts = tokens[i].split(":", -1);
            if (parts.length > 2) {
                throw new IllegalArgumentException(where + "표시는 하나만 붙일 수 있습니다.");
            }
            String icon = parts[0];
            if (!ICONS.contains(icon)) {
                throw new IllegalArgumentException(where + "1부에서 쓸 수 있는 그림이 아닙니다.");
            }
            Mark mark = null;
            if (parts.length == 2) {
                mark = switch (parts[1]) {
                    case "past" -> Mark.PAST;
                    case "future" -> Mark.FUTURE;
                    case "ban" -> Mark.BAN;
                    default -> throw new IllegalArgumentException(where + "표시는 past, future, ban 중 하나입니다.");
                };
                if (i != tokens.length - 1) {
                    throw new IllegalArgumentException(where + "표시는 문장 끝 그림(동사 자리)에만 붙입니다.");
                }
            }
            tiles.add(new Tile(icon, mark));
        }
        return List.copyOf(tiles);
    }
}
