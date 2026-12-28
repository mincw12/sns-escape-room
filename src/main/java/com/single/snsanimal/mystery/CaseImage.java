package com.single.snsanimal.mystery;

import com.single.snsanimal.mystery.dto.MysteryImageOverlay;

import java.util.List;

/** 판 화면에 쓰는 사건 그림 하나 (V30, 데이터 없이 · 겹치는 것은 읽어 둔 목록) */
public record CaseImage(Long id, String key, ImageReveal reveal, String clueKey, String alt,
                        List<MysteryImageOverlay> overlays) {
}
