package com.single.snsanimal.animal.dto

/** 동물 정보 (화면 표시용) */
data class AnimalResponse(
    val id: Long,
    val code: String,
    val name: String,
    val description: String,
)
