/**
 * 석판에 새긴 해독할 글 (3·5단계, 뮤즈어 = 그림 하나가 낱말 하나인 고대 언어). room.js 가 부른다.
 * 서버는 묶음 → 줄(문장) → 그림 칸 { icon, mark } 만 준다 (낱말 뜻 · 해독문 · 정답은 없다).
 * - 그림: /img/muse-icons.svg 의 symbol "muse-{icon}" 을 <use> 로 (64 × 64 금빛 선화)
 * - 모서리 표시: past ↖ 왼쪽 위 / future ↗ 오른쪽 위 / ban ※ 왼쪽 아래 (설계서 4장 배지)
 * - 한 줄에 한 문장, 묶음 사이는 띄운다. 문장 구분 기호는 없다
 * 화면 낭독기에는 낱말을 읽어 주지 않는다 ("그림 3") — 낱말을 알려 주면 퍼즐이 풀리므로. 처리 방식은 설계서 [미정]
 */
const InscriptionTablet = (() => {
    const NS = 'http://www.w3.org/2000/svg';
    const SPRITE = '/img/muse-icons.svg?v=gold1';

    function el(name, attrs = {}) {
        const node = document.createElementNS(NS, name);
        Object.entries(attrs).forEach(([key, value]) => node.setAttribute(key, String(value)));
        return node;
    }

    /** 배지: 원 + 흰 그림 (설계서 4장 SVG 그대로) */
    function badge(mark) {
        if (mark === 'past') {
            const g = el('g', { transform: 'translate(-9 -8) scale(1.2)', class: 'tile-badge' });
            g.append(el('circle', { cx: 9, cy: 9, r: 8.5, fill: '#3b2a1a' }),
                el('path', { d: 'M13 13L6 6M6 11V6H11', fill: 'none', stroke: '#fff', 'stroke-width': 2, 'stroke-linecap': 'round', 'stroke-linejoin': 'round' }));
            return g;
        }
        if (mark === 'future') {
            const g = el('g', { transform: 'translate(51 -8) scale(1.2)', class: 'tile-badge' });
            g.append(el('circle', { cx: 9, cy: 9, r: 8.5, fill: '#3b2a1a' }),
                el('path', { d: 'M5 13L12 6M7 6H12V11', fill: 'none', stroke: '#fff', 'stroke-width': 2, 'stroke-linecap': 'round', 'stroke-linejoin': 'round' }));
            return g;
        }
        if (mark === 'ban') {
            const g = el('g', { transform: 'translate(-9 46) scale(1.2)', class: 'tile-badge' });
            g.append(el('circle', { cx: 9, cy: 9, r: 8.5, fill: '#c8312b' }),
                el('path', { d: 'M5.5 5.5L12.5 12.5M12.5 5.5L5.5 12.5', fill: 'none', stroke: '#fff', 'stroke-width': 1.6, 'stroke-linecap': 'round' }));
            [[9, 4.2], [9, 13.8], [4.2, 9], [13.8, 9]].forEach(([cx, cy]) => g.append(el('circle', { cx, cy, r: 1.1, fill: '#fff' })));
            return g;
        }
        return null;
    }

    /** 그림 한 칸. href 가 있으면 그 symbol (2부 사건 아이콘처럼 저장소 밖의 그림), 없으면 저장소 그림 */
    function tile(cell, number, href) {
        const svg = el('svg', { viewBox: '0 0 64 64', class: 'tile', role: 'img', 'aria-label': `그림 ${number}` });
        if (/^[a-z_]+$/.test(cell.icon)) {
            svg.append(el('use', { href: href || `${SPRITE}#muse-${cell.icon}` }));
        }
        const mark = badge(cell.mark);
        if (mark) {
            const position = { past: '왼쪽 위 화살표', future: '오른쪽 위 화살표', ban: '왼쪽 아래 금지 표시' };
            svg.setAttribute('aria-label', `그림 ${number}, ${position[cell.mark]}`);
            svg.append(mark);
        }
        return svg;
    }

    /** container 에 석판을 그린다. blocks 가 비어 있으면 아무것도 하지 않는다 */
    function render(container, blocks) {
        if (!blocks || blocks.length === 0) return;
        let number = 0;
        container.replaceChildren(...blocks.map((block) => {
            const group = document.createElement('div');
            group.className = 'tablet-block';
            block.forEach((line) => {
                const row = document.createElement('div');
                row.className = 'tablet-line';
                line.forEach((cell) => {
                    number += 1;
                    row.append(tile(cell, number));
                });
                group.append(row);
            });
            return group;
        }));
        container.hidden = false;
    }

    return { render, tile };
})();
