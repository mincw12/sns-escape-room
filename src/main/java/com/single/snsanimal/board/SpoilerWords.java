package com.single.snsanimal.board;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 내용 JSON 의 spoilerWords 를 스포 필터 낱말 표에 맞춘다 (V35). 머더 미스터리 사건 · 퍼즐 넣기가 같은 트랜잭션에서 부른다
 * → '검사만 하기' 는 되돌려지고, 버전 되돌리기 · 내려받기도 내용과 함께 움직인다.
 */
@Component
@RequiredArgsConstructor
public class SpoilerWords {

    private final SpoilerWordRepository repository;

    /** 검사: 낱말마다 2~50자, 50개까지. 앞뒤 공백을 빼고 같은 낱말은 하나로 */
    public static List<String> clean(List<String> words) {
        if (words == null) {
            return List.of();
        }
        Set<String> result = new LinkedHashSet<>();
        for (String w : words) {
            String word = w == null ? "" : w.strip();
            int length = word.codePointCount(0, word.length());
            if (length < SpoilerWord.MIN_LENGTH || length > SpoilerWord.MAX_LENGTH) {
                throw new BusinessException(ErrorCode.INVALID_CONTENT,
                        "스포 필터 낱말은 %d~%d자로 적어 주세요: '%s'".formatted(SpoilerWord.MIN_LENGTH, SpoilerWord.MAX_LENGTH, word));
            }
            result.add(word);
        }
        if (result.size() > SpoilerWord.MAX_COUNT) {
            throw new BusinessException(ErrorCode.INVALID_CONTENT, "스포 필터 낱말은 %d개까지입니다.".formatted(SpoilerWord.MAX_COUNT));
        }
        return new ArrayList<>(result);
    }

    /** (테마, 부)의 낱말을 통째로 바꾼다 */
    public void replace(Long themeId, int partNo, List<String> words) {
        List<String> cleaned = clean(words);
        repository.deleteWords(themeId, partNo);
        repository.saveAll(cleaned.stream().map(w -> SpoilerWord.of(themeId, partNo, w)).toList());
    }

    /** 내려받기용. 없으면 null (JSON 에 칸이 생기지 않게) */
    public List<String> export(Long themeId, int partNo) {
        List<String> words = repository.findWords(themeId, partNo);
        return words.isEmpty() ? null : words;
    }
}
