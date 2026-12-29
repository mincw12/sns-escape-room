package com.single.snsanimal.stage;

import com.single.snsanimal.stage.Inscription.Mark;
import com.single.snsanimal.stage.Inscription.Tile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 해독할 글 형식. 실제 3·5단계 글이 아니라 아무 그림이나 쓴 예시 (정답이 저장소에 남지 않게) */
class InscriptionTest {

    @Test
    void 줄은_문장_빈_줄은_묶음_표시는_끝_그림에() {
        Inscription inscription = Inscription.parse("""
                me water eye
                person fire:future

                day  light:ban
                """);

        assertThat(inscription.blocks()).hasSize(2);
        assertThat(inscription.blocks().get(0)).containsExactly(
                java.util.List.of(new Tile("me", null), new Tile("water", null), new Tile("eye", null)),
                java.util.List.of(new Tile("person", null), new Tile("fire", Mark.FUTURE)));
        assertThat(inscription.blocks().get(1).get(0)).containsExactly(new Tile("day", null), new Tile("light", Mark.BAN));
        assertThat(Mark.PAST.code()).isEqualTo("past");
    }

    @Test
    void 빈_줄이_여러_개여도_묶음_하나로_나눈다() {
        assertThat(Inscription.parse("me eye\n\n\n\nday sleep:past").blocks()).hasSize(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "  ",
            "me cat eye",            // 1부에 없는 그림 (반전 그림)
            "me mouse eye",
            "me hole road",
            "me unknown eye",
            "me:past water eye",     // 표시는 문장 끝 그림에만
            "me water eye:soon",     // 없는 표시
            "me water eye:past:ban", // 표시 두 개
            "me water eye ME",       // 대문자는 다른 id
            "me me me me me me me me me"}) // 한 줄 9개
    void 형식이_틀리면_거절(String text) {
        assertThatThrownBy(() -> Inscription.parse(text)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 그림_목록은_31개이고_반전_그림은_없다() {
        assertThat(Inscription.ICONS).hasSize(31).doesNotContain("cat", "mouse", "hole");
    }

    @ParameterizedTest
    @ValueSource(strings = {"inscription-icons.svg"})
    void 석판과_사건_그림에_각_기호가_한_번씩_있다(String sprite) throws Exception {
        String svg;
        try (var input = getClass().getResourceAsStream("/static/img/" + sprite)) {
            assertThat(input).as(sprite).isNotNull();
            svg = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        java.util.Set<String> ids = new java.util.HashSet<>();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("<symbol id=\"muse-([a-z_]+)\"").matcher(svg);
        while (m.find()) {
            assertThat(ids.add(m.group(1))).as("중복 기호 %s", m.group(1)).isTrue();
        }
        assertThat(ids).isEqualTo(Inscription.ICONS);
    }
}
