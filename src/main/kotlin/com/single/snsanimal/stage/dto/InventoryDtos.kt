package com.single.snsanimal.stage.dto

import com.single.snsanimal.stage.ClockHand
import com.single.snsanimal.stage.StageReward

/** 보관함: 탈출한 방의 보상 (부, 단계 순). 1부 작업 명세 1-1 */
data class InventoryResponse(
    val items: List<InventoryItemResponse>,
)

/**
 * 보관함 물품 하나.
 * - CARD: hand 가 어느 바늘인지 (화면이 직접 그린다)
 * - PICTURE: image 로 그림을 받는다 (바늘은 그림에 그려져 있다). 누르면 그림 전체를 크게 보여 준다
 */
data class InventoryItemResponse(
    val stageId: Long,
    val partNo: Int,
    val stageNo: Int,
    val kind: StageReward.Kind,
    /** 보관함에 보이는 이름 ('1단계 힌트', '2단계 그림') */
    val name: String,
    val hand: ClockHand?,
    /** 그림 파일 (/api/inventory/{stageId}/image). 그림이 아직 없으면 null */
    val image: InventoryImageResponse?,
)

data class InventoryImageResponse(
    val url: String,
    /** 그림 설명 (alt) */
    val alt: String,
)
