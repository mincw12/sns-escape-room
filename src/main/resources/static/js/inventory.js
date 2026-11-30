/**
 * 보관함 (방탈출 화면, 1부 작업 명세 1-1)
 * - 🎒 버튼 → 물품 목록 (GET /api/inventory, 탈출한 방의 보상, 단계 순)
 * - 카드(시침·분침·초침): 이미지 없이 SVG 로 그린다. 그 바늘만 그려서 어느 바늘인지 알아보게 한다.
 *   시침은 짧고 굵게, 분침은 길게, 초침은 가늘고 빨갛게. 카드는 확대하지 않는다 (명세: 실제 크기를 보고 결정)
 * - 그림: 누르면 화면 정가운데에 확대된다. 그림 파일은 토큰이 필요해서 Api.blob 으로 받아 blob URL 로 보여 준다.
 *   시계 위치가 있는 그림은 시계가 화면 정가운데에 오도록 둥글게 잘라 보여 준다 (7단계, 명세 7·8)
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
    const ZOOM_RATIO = 0.24;    // 확대 원 반지름 = 화면 짧은 변 × 0.24
    const CLOCK_CROP = 3.2;     // 둥근 확대에 보이는 범위 = 시계 반지름의 3.2배 (시계가 원 지름의 약 1/3)
    let zoomed = null;          // 지금 확대 중인 물품 (+ 그림 원래 크기 natural)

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

    /**
     * 확대 원의 반지름(px). 7단계 단어(meta-words.js)도 이 값을 기준으로 거리를 잰다 (명세 8-3: 거리 = 반지름 대비).
     * 단어가 1.6배 거리까지 놓여도 화면 안에 들어오게 화면 짧은 변의 24%
     */
    function zoomRadius() {
        return Math.min(window.innerWidth, window.innerHeight) * ZOOM_RATIO;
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

    /**
     * 그림을 화면 가운데에 크게. 목록 창은 닫는다 (확대한 그림 위를 가리지 않게).
     * 시계 위치(item.clock)가 있으면 시계가 화면 정가운데에 오도록 둥글게 잘라 보여 준다 (명세 7·8):
     * 7단계에서 바늘을 그림 밖으로 이으면 둘레의 단어(meta-words.js)에 닿아야 하기 때문
     */
    function zoom(item) {
        $('inventory').close();
        const figure = $('inventory-zoom-figure');
        $('inventory-zoom-caption').textContent = item.name;
        const fail = () => { $('inventory-zoom-caption').textContent = `${item.name} · 그림을 불러오지 못했어요`; };
        zoomed = item;
        if (item.clock) {
            const circle = document.createElement('div');
            circle.className = 'zoom-circle';
            circle.setAttribute('role', 'img');
            circle.setAttribute('aria-label', item.image.alt);
            figure.replaceChildren(circle);
            figure.classList.add('zoom-clock');
            blobUrl(item.image.url).then((objectUrl) => {
                const probe = new Image();
                probe.onload = () => {
                    zoomed.natural = { width: probe.naturalWidth, height: probe.naturalHeight };
                    circle.style.backgroundImage = `url("${objectUrl}")`;
                    layoutClock();
                };
                probe.src = objectUrl;
            }).catch(fail);
            layoutClock();
        } else {
            figure.classList.remove('zoom-clock');
            figure.replaceChildren(pictureImg(item, fail));
        }
        $('inventory-zoom').hidden = false;
        $('inventory-zoom-close').focus();
    }

    /**
     * 둥근 확대: 지름 = 2 × zoomRadius(). 그림 속 시계 둘레 CLOCK_CROP 배 반지름 만큼을 보여 주고,
     * 시계 중심이 원의 중심에 오게 배경 위치를 맞춘다 (그림 밖은 배경색)
     */
    function layoutClock() {
        const circle = document.querySelector('#inventory-zoom-figure .zoom-circle');
        if (!circle || !zoomed || !zoomed.clock) return;
        const r = zoomRadius();
        circle.style.width = circle.style.height = `${2 * r}px`;
        if (!zoomed.natural) return;
        const { width, height } = zoomed.natural;
        const scale = r / (CLOCK_CROP * zoomed.clock.radius * width);
        circle.style.backgroundSize = `${width * scale}px ${height * scale}px`;
        circle.style.backgroundPosition = `${r - zoomed.clock.x * width * scale}px ${r - zoomed.clock.y * height * scale}px`;
    }

    /** 확대를 닫으면 목록으로 돌아간다 */
    function closeZoom() {
        if ($('inventory-zoom').hidden) return;
        $('inventory-zoom').hidden = true;
        zoomed = null;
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
        window.addEventListener('resize', layoutClock);
    }

    /** "보관함에 '시침'이 추가됐어요" — 받침에 따라 이/가 */
    function addedMessage(name) {
        const last = name.charCodeAt(name.length - 1);
        let particle = '이(가)';
        if (last >= 0xAC00 && last <= 0xD7A3) {
            particle = (last - 0xAC00) % 28 === 0 ? '가' : '이';
        }
        return `보관함에 '${name}'${particle} 추가됐어요`;
    }

    return { init, addedMessage, zoomRadius };
})();
