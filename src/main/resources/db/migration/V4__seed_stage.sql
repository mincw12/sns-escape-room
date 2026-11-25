-- =====================================================================
-- 스키마 4/4: 1부 방 7개 시드  (PLAN.md 5-1)
-- - 1 튜토리얼 / 2·4·6 바다거북 스프 / 3·5 방탈출 퍼즐 / 7 마무리
-- - 퍼즐 본문은 자리표시. 이야기·퍼즐 원고에는 정답과 반전이 있어서 이 저장소에 넣지 않는다
-- - 정답(stage_answer)도 여기에 넣지 않는다.
--   GitHub 저장소가 공개되면 이 파일을 읽는 것만으로 모든 정답이 드러나기 때문이다.
--   정답을 넣는 방법은 docs/SCHEMA.md 참고
-- =====================================================================

-- - 2단계는 질문 연습 방: 질문 자동완성 (question_autocomplete, PLAN.md 5-6)
INSERT INTO stage (id, part_no, stage_no, stage_type, puzzle, question_autocomplete) VALUES
    (1, 1, 1, 'TUTORIAL',    '(퍼즐 준비 중)', FALSE),
    (2, 1, 2, 'TURTLE_SOUP', '(퍼즐 준비 중)', TRUE),
    (3, 1, 3, 'PUZZLE',      '(퍼즐 준비 중)', FALSE),
    (4, 1, 4, 'TURTLE_SOUP', '(퍼즐 준비 중)', FALSE),
    (5, 1, 5, 'PUZZLE',      '(퍼즐 준비 중)', FALSE),
    (6, 1, 6, 'TURTLE_SOUP', '(퍼즐 준비 중)', FALSE),
    (7, 1, 7, 'FINALE',      '(퍼즐 준비 중)', FALSE);
