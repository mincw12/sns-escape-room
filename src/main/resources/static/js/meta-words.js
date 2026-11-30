/**
 * 7단계 메타 퍼즐: 화면 정가운데(확대한 그림의 시계 중심) 둘레에 단어를 놓는다 (1부 작업 명세 8).
 * - 밝은 모드에서만 그린다. 다크 모드에서는 DOM 에서 아예 지운다 (글자색을 배경색과 같게 숨기지 않는다, 명세 1-3)
 * - 위치 = 화면 중심에서 각도(12시 = 0°, 시계방향) 방향으로 거리 × 확대 원 반지름 (Inventory.zoomRadius)
 *   → 화면 크기가 달라도 확대한 그림의 바늘을 이으면 단어에 닿는다
 * - 모든 단어는 글꼴·크기·색이 같다 (정답·오답·가짜가 겉모습으로 구분되면 안 된다)
 * - 클릭을 막지 않는다 (pointer-events: none)
 */
const MetaWords = (() => {
    let words = [];
    let layer = null;

    function clear() {
        if (layer) layer.remove();
        layer = null;
    }

    function render() {
        clear();
        if (words.length === 0 || Theme.get() !== 'light') return;
        const r = Inventory.zoomRadius();
        const cx = window.innerWidth / 2;
        const cy = window.innerHeight / 2;
        layer = document.createElement('div');
        layer.className = 'meta-words';
        words.forEach((w) => {
            const rad = (w.angle * Math.PI) / 180;
            const span = document.createElement('span');
            span.className = 'meta-word';
            span.textContent = w.word; // 글자로만 넣는다 (XSS 방지)
            span.style.left = `${cx + Math.sin(rad) * w.distance * r}px`;
            span.style.top = `${cy - Math.cos(rad) * w.distance * r}px`;
            layer.append(span);
        });
        document.body.append(layer);
    }

    function init(list) {
        words = list || [];
        if (words.length === 0) return;
        render();
        document.addEventListener('themechange', render);
        window.addEventListener('resize', render);
    }

    return { init, clear };
})();
