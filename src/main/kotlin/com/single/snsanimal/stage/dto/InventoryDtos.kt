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
 * - PICTURE: image 로 그림을 받고, clockTime("12:10:30")이 있으면 그 위에 시계를 겹쳐 그린다
 */
data class InventoryItemResponse(
    val stageId: Long,
    val partNo: Int,
    val stageNo: Int,
    val kind: StageReward.Kind,
    /** 보관함에 보이는 이름 ('1단계 힌트', '2단계 그림') */
    val name: String,
    val hand: ClockHand?,
    val clockTime: String?,
    /** 그림 파일 (/api/inventory/{stageId}/image). 그림이 아직 없으면 null */
    val image: InventoryImageResponse?,
    /** 그림 속 시계 위치. 있으면 확대 화면에서 시계를 화면 한가운데에 놓는다 (7단계) */
    val clock: ClockPositionResponse?,
)

/** 그림 속 시계: 중심 x(그림 너비 대비 0~1), y(높이 대비 0~1), 반지름(너비 대비) */
data class ClockPositionResponse(
    val x: Double,
    val y: Double,
    val radius: Double,
)

data class InventoryImageResponse(
    val url: String,
    /** 그림 설명 (alt) */
    val alt: String,
)
