package com.single.snsanimal.stage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.text.Normalizer;

import static org.assertj.core.api.Assertions.assertThat;

class AnswerNormalizerTest {

    @Test
    void 공백을_모두_없앤다() {
        assertThat(AnswerNormalizer.normalize(" 달 빛\t\n")).isEqualTo("달빛");
    }

    @Test
    void 전각_공백과_NBSP도_없앤다() {
        assertThat(AnswerNormalizer.normalize("달　빛 ")).isEqualTo("달빛");
    }

    @Test
    void 영문은_소문자로() {
        assertThat(AnswerNormalizer.normalize("MoonLight")).isEqualTo("moonlight");
    }

    @Test
    void 전각_영문_숫자는_반각으로() {
        assertThat(AnswerNormalizer.normalize("ＡＢＣ１２")).isEqualTo("abc12");
    }

    @Test
    void 풀어쓴_한글도_완성형과_같게() {
        String nfd = Normalizer.normalize("달빛", Normalizer.Form.NFD);
        assertThat(nfd).isNotEqualTo("달빛");
        assertThat(AnswerNormalizer.normalize(nfd)).isEqualTo("달빛");
    }

    @ParameterizedTest
    @ValueSource(strings = {"등불을 탔다.", "등불을 탔다!", "등불을 탔다?", "등불을 탔다…", "등불을 탔다~", "등불을 탔다 . ",
            "등불을 탔다。", "등불을 탔다！？", "등불을 탔다...", "등불을 탔다,"})
    void 끝_문장부호는_지운다(String raw) {
        assertThat(AnswerNormalizer.normalize(raw)).isEqualTo("등불을탔다");
    }

    @Test
    void 문장_가운데의_문장부호는_그대로_둔다() {
        assertThat(AnswerNormalizer.normalize("바람이 불고, 등불을 탔다.")).isEqualTo("바람이불고,등불을탔다");
    }

    @Test
    void 문장부호뿐이면_빈_문자열() {
        assertThat(AnswerNormalizer.normalize(" ?! ")).isEmpty();
    }

    @Test
    void null_은_빈_문자열() {
        assertThat(AnswerNormalizer.normalize(null)).isEmpty();
    }
}
