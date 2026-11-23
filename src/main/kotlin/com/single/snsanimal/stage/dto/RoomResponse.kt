package com.single.snsanimal.stage.dto

/**
 * 지금 있는 방 (방탈출 화면용). 퍼즐 본문은 그 방에 있는 사람에게만 내려준다. 정답은 절대 담지 않는다.
 * 모든 방을 탈출했으면 stage, puzzle 모두 null.
 */
data class RoomResponse(
    val stage: StageResponse?,
    val puzzle: String?,
)
