package com.single.snsanimal.stage.dto

import com.single.snsanimal.stage.Stage

/** 방 정보 (화면 표시용). 퍼즐 본문과 정답은 담지 않는다 */
data class StageResponse(
    val id: Long,
    val stageNo: Int,
    /** RAT / OX / TIGER / RABBIT ... (화면의 동물 이모지용) */
    val animalCode: String,
    val animalName: String,
    val title: String,
) {
    companion object {
        @JvmStatic
        fun of(stage: Stage) = StageResponse(stage.id, stage.stageNo, stage.animalCode, stage.animalName, stage.title)
    }
}
