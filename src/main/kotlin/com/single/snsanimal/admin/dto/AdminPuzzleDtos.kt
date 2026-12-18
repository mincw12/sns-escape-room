package com.single.snsanimal.admin.dto

/**
 * 퍼즐 테마의 묶음 (테마 관리 화면). 정답 · 판 값은 담지 않고 개수 · 상태만.
 * plays = 시작한 판 수, problems = 4단계 수식 문제 수
 */
data class AdminPuzzleSetResponse(
    val setId: Long,
    val title: String,
    val released: Boolean,
    val plays: Long,
    val problems: Int,
)

/** 내용 넣기 결과: deletedPlays = 바꾸면서 지운 진행 수 (옛 판을 가리키므로) */
data class AdminPuzzleContentResponse(val puzzle: AdminPuzzleSetResponse, val deletedPlays: Int)
