package com.single.snsanimal.mystery;

/**
 * 살펴볼 곳의 지금 상태 (현장 보고 버튼에 보인다). 서버가 얻은 단서와 지금 단계로 계산한다 — 남은 단서 내용 · 수는 보내지 않는다.
 * UNVISITED 아직 안 살펴봄 / MORE 살펴봤고 더 볼 게 있음 / DONE 지금 단계에선 더 볼 게 없음
 */
public enum PlaceState {
    UNVISITED, MORE, DONE
}
