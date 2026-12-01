/**
 * 보관함 (방탈출 화면, 1부 작업 명세 1-1)
 * - 🎒 버튼 → 물품 목록 (GET /api/inventory, 탈출한 방의 보상, 단계 순)
 * - 카드(시침·분침·초침): 이미지 없이 SVG 로 그린다. 그 바늘만 그려서 어느 바늘인지 알아보게 한다.
 *   시침은 짧고 굵게, 분침은 길게, 초침은 가늘고 빨갛게. 카드는 확대하지 않는다 (명세: 실제 크기를 보고 결정)
 * - 그림: 누르면 그림 전체를 화면 가운데에 크게 보여 준다. 그림 파일은 토큰이 필요해서 Api.blob 으로 받아 blob URL 로 보여 준다.
 *   (2026-12-02: 시계만 둥글게 잘라 확대하던 방식을 그림 전체 확대로 바꿨다. 7단계는 방 안의 돌리는 시계로 푼다, meta-clock.js)
 * - 밝은·다크 모드 상관없이 항상 보인다
 */
const Inventory = (() => {
    const $ = (id) => document.getElementById(id);
    const SVG = 'http://www.w3.org/2000/svg';
    const HAND_NAMES = { HOUR: '시침', MINUTE: '분침', SECOND: '초침' };
    /** 바늘 모양: 길이(반지름 45 기준)·굵기·꼬리 */
    const HAND_SHAPES = {
        HOUR: { length: 24, width: 7, tail: 0 },
        MINUTE: { length: 36, width: 4, tail: 0 },
        SECOND: { length: 40, width: 1.6, tail: 10 },
    };
    const blobUrls = new Map(); // 그림 url → blob URL (한 번만 받는다)

    function svg(name, attrs) {
        const el = document.createElementNS(SVG, name);
        Object.entries(attrs).forEach(([k, v]) => el.setAttribute(k, v));
        return el;
    }

    /** 바늘 카드 그림: 시계판 + 그 바늘 하나 (12시 방향) */
    function cardSvg(hand) {
        const shape = HAND_SHAPES[hand];
        const root = svg('svg', { viewBox: '0 0 100 100', class: 'card-clock', 'aria-hidden': 'true' });
        root.append(svg('circle', { cx: 50, cy: 50, r: 45, class: 'card-clock-face' }));
        for (let i = 0; i < 12; i++) {
            const tick = svg('line', { x1: 50, y1: 9, x2: 50, y2: i % 3 === 0 ? 16 : 13, class: 'card-clock-tick' });
            tick.setAttribute('transform', `rotate(${i * 30} 50 50)`);
            root.append(tick);
        }
        root.append(svg('line', {
            x1: 50, y1: 50 + shape.tail, x2: 50, y2: 50 - shape.length,
            'stroke-width': shape.width, 'stroke-linecap': 'round',
            class: `card-clock-hand card-clock-hand-${hand.toLowerCase()}`,
        }));
        root.append(svg('circle', { cx: 50, cy: 50, r: 3, class: 'card-clock-pin' }));
        return root;
    }

    /** 그림 url → blob URL (한 번만 받는다) */
    function blobUrl(url) {
        if (blobUrls.has(url)) return Promise.resolve(blobUrls.get(url));
        return Api.blob(url).then((blob) => {
            const objectUrl = URL.createObjectURL(blob);
            blobUrls.set(url, objectUrl);
            return objectUrl;
        });
    }

    function loadImage(img, url, onFail) {
        blobUrl(url).then((objectUrl) => { img.src = objectUrl; }).catch(onFail);
    }

    function pictureImg(item, onFail) {
        const img = document.createElement('img');
        img.alt = item.image.alt;
        loadImage(img, item.image.url, onFail);
        return img;
    }

    function renderItem(item) {
        const li = document.createElement('li');
        li.className = 'inventory-item';
        const label = document.createElement('span');
        label.className = 'inventory-item-name';
        label.textContent = item.name;

        if (item.kind === 'CARD') {
            const card = document.createElement('div');
            card.className = 'inventory-thumb inventory-card';
            card.setAttribute('role', 'img');
            card.setAttribute('aria-label', `${HAND_NAMES[item.hand] || ''} 카드`);
            card.append(cardSvg(item.hand));
            li.append(card, label);
            return li;
        }

        // 그림: 누르면 확대
        const button = document.createElement('button');
        button.type = 'button';
        button.className = 'inventory-thumb inventory-picture';
        button.setAttribute('aria-label', `${item.name} 크게 보기`);
        if (item.image) {
            button.append(pictureImg(item, () => { button.textContent = '그림을 불러오지 못했어요'; }));
            button.addEventListener('click', () => zoom(item));
        } else {
            button.textContent = '그림 준비 중';
            button.disabled = true;
        }
        li.append(button, label);
        return li;
    }

    async function open() {
        const dialog = $('inventory');
        const status = $('inventory-status');
        const list = $('inventory-list');
        status.textContent = '불러오는 중…';
        list.replaceChildren();
        if (!dialog.open) dialog.showModal();
        try {
            const { items } = await Api.get('/api/inventory');
            status.textContent = items.length === 0 ? '아직 받은 물품이 없어요. 방을 깨면 여기에 하나씩 들어와요.' : '';
            list.replaceChildren(...items.map(renderItem));
        } catch (e) {
            status.textContent = e.message;
        }
    }

    /** 그림 전체를 화면 가운데에 크게. 목록 창은 닫는다 (확대한 그림 위를 가리지 않게) */
    function zoom(item) {
        $('inventory').close();
        $('inventory-zoom-caption').textContent = item.name;
        const fail = () => { $('inventory-zoom-caption').textContent = `${item.name} · 그림을 불러오지 못했어요`; };
        $('inventory-zoom-figure').replaceChildren(pictureImg(item, fail));
        $('inventory-zoom').hidden = false;
        $('inventory-zoom-close').focus();
    }

    /** 확대를 닫으면 목록으로 돌아간다 */
    function closeZoom() {
        if ($('inventory-zoom').hidden) return;
        $('inventory-zoom').hidden = true;
        open();
    }

    function init() {
        $('room-tools').hidden = false;
        $('inventory-open').addEventListener('click', open);
        $('inventory-close').addEventListener('click', () => $('inventory').close());
        $('inventory-zoom-close').addEventListener('click', closeZoom);
        // 확대 바깥(어두운 곳)을 누르면 닫는다
        $('inventory-zoom').addEventListener('click', (e) => {
            if (e.target === $('inventory-zoom')) closeZoom();
        });
        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape') closeZoom();
        });
    }

    /** "보관함에 '1단계 힌트'가 추가됐어요" — 받침에 따라 이/가 */
    function addedMessage(name) {
        const last = name.charCodeAt(name.length - 1);
        let particle = '이(가)';
        if (last >= 0xAC00 && last <= 0xD7A3) {
            particle = (last - 0xAC00) % 28 === 0 ? '가' : '이';
        }
        return `보관함에 '${name}'${particle} 추가됐어요`;
    }

    return { init, addedMessage };
})();
