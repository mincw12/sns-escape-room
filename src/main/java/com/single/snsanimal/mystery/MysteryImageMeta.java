package com.single.snsanimal.mystery;

/** 사건 그림의 데이터 없는 정보 (판 화면 · 관리자 목록). size = 바이트 수 */
public record MysteryImageMeta(Long id, String imageKey, ImageReveal reveal, String clueKey, String alt, String overlays,
                               long size) {
}
