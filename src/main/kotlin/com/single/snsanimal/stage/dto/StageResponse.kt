package com.single.snsanimal.stage.dto

import com.single.snsanimal.stage.Stage
import com.single.snsanimal.stage.StageType

/** 방 정보 (화면 표시용). 화면에는 'N단계'로만 부른다. 퍼즐 본문과 정답은 담지 않는다 */
data class StageResponse(
    val id: Long,
    /** 부 번호 (1부 ...) */
    val partNo: Int,
    /** 부 안에서의 단계 번호 */
    val stageNo: Int,
    /** 단계 종류 (화면 구성이 달라진다) */
    val stageType: StageType,
) {
    companion object {
        @JvmStatic
        fun of(stage: Stage) = StageResponse(stage.id, stage.partNo, stage.stageNo, stage.stageType)
    }
}
