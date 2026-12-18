package com.single.snsanimal.puzzle;

import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.puzzle.dto.PuzzleContent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** puzzle_set.content (JSON) → PuzzleContent. 읽지 못하면 준비 안 된 퍼즐 (PUZZLE_006) */
@Component
@RequiredArgsConstructor
public class PuzzleContentReader {

    private final JsonMapper jsonMapper;

    public PuzzleContent read(PuzzleSet set) {
        try {
            return jsonMapper.readValue(set.getContent(), PuzzleContent.class);
        } catch (JacksonException e) {
            throw new BusinessException(ErrorCode.PUZZLE_NOT_READY);
        }
    }

    public String write(PuzzleContent content) {
        return jsonMapper.writeValueAsString(content);
    }
}
