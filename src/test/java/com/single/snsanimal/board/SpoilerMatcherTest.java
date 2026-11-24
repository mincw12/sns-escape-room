package com.single.snsanimal.board;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SpoilerMatcherTest {

    /** 관리자가 등록한 정답 표기 (정규화된 저장값) */
    private static final List<String> ANSWERS = List.of("등불", "무인등불", "lamp");

    @ParameterizedTest
    @ValueSource(strings = {
            "그녀는 등불을 탔어요",       // 그대로
            "등 불 이 었 어",               // 띄어쓰기 섞기
            "등.불", "등-불", "등*불!",   // 특수문자 섞기
            "ㄷㅂ 아닐까요",              // 초성
            "ㄷ ㅂ",                     // 초성 + 띄어쓰기
            "답은 LAMP", "Ｌａｍｐ",      // 영어 표기, 대소문자·전각
            "l-a-m-p",
    })
    void 정답과_그_변형을_찾는다(String text) {
        assertThat(SpoilerMatcher.containsAny(text, ANSWERS)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "버스를 탔을까요?",
            "등대가 보여요",             // '등'만 같다
            "ㅋㅋㅋ 어렵다",
            "",
    })
    void 상관없는_글은_통과한다(String text) {
        assertThat(SpoilerMatcher.containsAny(text, ANSWERS)).isFalse();
    }

    @Test
    void 한_글자_정답의_초성은_검사하지_않는다() {
        // 'ㄷ' 하나로 막으면 평범한 글이 너무 많이 걸린다
        assertThat(SpoilerMatcher.chosung("달")).isNull();
        assertThat(SpoilerMatcher.containsAny("ㄷㄷ 무섭다", List.of("달"))).isFalse();
    }

    @Test
    void 한글이_아닌_글자가_섞인_정답은_초성을_만들지_않는다() {
        assertThat(SpoilerMatcher.chosung("등불2")).isNull();
        assertThat(SpoilerMatcher.chosung("무인등불")).isEqualTo("ㅁㅇㄷㅂ");
    }

    @Test
    void 정답이_없으면_항상_통과한다() {
        assertThat(SpoilerMatcher.containsAny("등불", List.of())).isFalse();
    }
}
