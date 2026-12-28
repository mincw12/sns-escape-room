/**
 * 7단계 메타 퍼즐의 시계 (1부 작업 명세 8, 2026-12-02 바뀜).
 * 방 화면에 시계판을 그리고, 시침·분침·초침을 하나씩 잡아 돌릴 수 있게 한다 (서로 연동하지 않는다).
 * 보관함 그림 속 시계의 바늘 방향대로 맞추면, 바늘 끝 방향의 둘레 단어가 답의 글자를 알려 준다.
 * - 둘레 단어: 시계판 바깥 고리에 각도(12시 = 0°, 시계방향) 방향으로, 바깥으로 뻗게 놓는다 (관리자 API 의 stage_word)
 *   밝은 모드에서만 그린다. 다크 모드에서는 DOM 에서 아예 지운다 (글자색을 배경색과 같게 숨기지 않는다, 명세 1-3)
 *   모든 단어는 글꼴·크기·색이 같다 (정답·오답·가짜가 겉모습으로 구분되면 안 된다)
 * - 조작: 바늘을 끌어서 돌린다 (마우스·터치). 바늘에 초점을 두고 화살표 키로 1°, Shift+화살표로 6°씩.
 *   시계 아래 시침·분침·초침 버튼으로 바늘을 고르면 그 바늘이 맨 위로 오고, 시계판 아무 데나 끌어도 그 바늘이 돈다
 *   (겹친 바늘을 따로 잡을 수 있게, CLAUDE_REVIEW P1-7)
 * - 바늘 각도는 이 브라우저에만 기억한다 (localStorage). 서버는 바늘 위치를 저장·판정하지 않는다
 *   (정답은 글자 칸으로 낸다)
 */
const MetaClock = (() => {
    const NS = 'http://www.w3.org/2000/svg';
    const STORE_KEY = 'meta-clock-angles';
    /** viewBox -100~100 (지름 200) 안에서 시계판 반지름. 단어가 1.6배까지 놓여도 상자 안에 들어오게 */
    const R = 48;
    /** 단어 고리: 시계판 바로 바깥 (단어 안쪽 끝이 여기서 시작) */
    const WORD_RING = R * 1.12;
    /** 바늘 모양: 길이(시계 반지름 대비)·굵기·꼬리. 보관함 카드 그림과 같은 생김새 */
    const HANDS = [
        { key: 'hour', label: '시침', length: 0.55, width: 5, tail: 0 },
        { key: 'minute', label: '분침', length: 0.82, width: 3, tail: 0 },
        { key: 'second', label: '초침', length: 0.92, width: 1.2, tail: 0.2 },
    ];

    /** 밝기 힌트: 7단계가 열려 있는 동안 이 간격마다 머리 막대의 밝기 버튼이 잠깐 빛난다 (어두운 화면일 때만) */
    const THEME_HINT_EVERY_MS = 3 * 60 * 1000;
    const THEME_HINT_GLOW_MS = 4000;

    let words = [];
    let box = null;
    let svgRoot = null;
    let themeHintTimer = null;
    let wordLayer = null;
    let angles = { hour: 0, minute: 0, second: 0 };
    const handEls = {};
    /** 지금 고른 바늘 (시계판을 끌면 이 바늘이 돈다). 처음엔 맨 위에 그려지는 초침 */
    let selected = 'second';
    let picker = null;

    function el(name, attrs = {}) {
        const node = document.createElementNS(NS, name);
        Object.entries(attrs).forEach(([k, v]) => node.setAttribute(k, v));
        return node;
    }

    function loadAngles() {
        try {
            const saved = JSON.parse(localStorage.getItem(STORE_KEY) || 'null');
            if (saved) HANDS.forEach(({ key }) => {
                if (Number.isFinite(saved[key])) angles[key] = saved[key];
            });
        } catch (e) { /* 저장소를 못 쓰는 환경이면 12시에서 시작 */ }
    }

    function saveAngles() {
        try {
            localStorage.setItem(STORE_KEY, JSON.stringify(angles));
        } catch (e) { /* 기억하지 못해도 돌리는 데는 문제없다 */ }
    }

    const normalize = (deg) => ((Math.round(deg) % 360) + 360) % 360;

    function setAngle(key, deg) {
        angles[key] = normalize(deg);
        const hand = handEls[key];
        hand.setAttribute('transform', `rotate(${angles[key]})`);
        hand.setAttribute('aria-valuenow', angles[key]);
        hand.setAttribute('aria-valuetext', `${angles[key]}도`);
    }

    // ---------- 시계판 ----------

    function face() {
        const root = el('svg', { viewBox: '-100 -100 200 200', class: 'meta-clock-svg' });
        root.append(el('circle', { r: R + 2.5, class: 'meta-clock-rim' }));
        root.append(el('circle', { r: R, class: 'meta-clock-face' }));
        root.append(el('circle', { r: R - 10, class: 'meta-clock-inset' }));
        for (let i = 0; i < 60; i++) {
            const major = i % 5 === 0;
            root.append(el('line', {
                x1: 0, y1: -R + 2, x2: 0, y2: -R + (major ? 8 : 4.5),
                class: major ? 'meta-clock-tick is-major' : 'meta-clock-tick',
                transform: `rotate(${i * 6})`,
            }));
        }
        HANDS.forEach((shape) => root.append(hand(shape, root)));
        root.append(el('circle', { r: 3, class: 'meta-clock-pin' }));

        // 바늘이 아닌 곳(시계판 · 빈자리)을 끌면 선택한 바늘이 돌아간다 — 겹친 바늘 · 가는 초침을 잡기 어려워서 (CLAUDE_REVIEW P1-7)
        root.addEventListener('pointerdown', (event) => {
            event.preventDefault();
            root.setPointerCapture(event.pointerId);
            setAngle(selected, angleFrom(root, event));
        });
        root.addEventListener('pointermove', (event) => {
            if (root.hasPointerCapture(event.pointerId)) setAngle(selected, angleFrom(root, event));
        });
        const stop = (event) => {
            if (!root.hasPointerCapture(event.pointerId)) return;
            root.releasePointerCapture(event.pointerId);
            saveAngles();
        };
        root.addEventListener('pointerup', stop);
        root.addEventListener('pointercancel', stop);
        return root;
    }

    /** 시계 중심에서 포인터까지의 방향 = 바늘 각도 */
    function angleFrom(root, event) {
        const rect = root.getBoundingClientRect();
        const dx = event.clientX - (rect.left + rect.width / 2);
        const dy = event.clientY - (rect.top + rect.height / 2);
        return (Math.atan2(dx, -dy) * 180) / Math.PI;
    }

    // ---------- 바늘 고르기 (CLAUDE_REVIEW P1-7) ----------

    /**
     * 고른 바늘을 맨 위로 올리고 강조한다 (처음엔 세 바늘이 12시에 겹쳐 있어 아래 바늘을 잡을 수 없었다).
     * 시계 아래 버튼 · 바늘을 잡거나 키보드로 초점을 옮겨도 고른다
     */
    function select(key, raise = true) {
        selected = key;
        HANDS.forEach(({ key: k }) => {
            handEls[k].classList.toggle('is-selected', k === key);
            if (picker) picker.querySelector(`[data-hand="${k}"]`).setAttribute('aria-pressed', String(k === key));
        });
        const g = handEls[key];
        const pin = svgRoot && svgRoot.querySelector('.meta-clock-pin');
        if (raise && pin && g.nextSibling !== pin) svgRoot.insertBefore(g, pin); // 맨 위 (중심 핀 바로 아래)
    }

    function handPicker() {
        const wrap = document.createElement('div');
        wrap.className = 'meta-clock-picker';
        const guide = document.createElement('p');
        guide.className = 'meta-clock-guide';
        guide.textContent = '바늘을 골라 시계판을 끌면 돌아가요. 고른 바늘은 화살표 키로도 돌릴 수 있어요.';
        const buttons = document.createElement('div');
        buttons.className = 'meta-clock-buttons';
        buttons.setAttribute('role', 'group');
        buttons.setAttribute('aria-label', '돌릴 바늘 고르기');
        HANDS.forEach(({ key, label }) => {
            const b = document.createElement('button');
            b.type = 'button';
            b.className = 'btn btn-secondary';
            b.dataset.hand = key;
            b.textContent = label;
            b.setAttribute('aria-pressed', 'false');
            b.addEventListener('click', () => select(key));
            buttons.append(b);
        });
        wrap.append(buttons, guide);
        return wrap;
    }

    /** 바늘 하나 = 보이는 선 + 잡기 쉬운 넓은 투명 선. 화면 읽기 프로그램에는 각도 조절기(slider)로 알린다 */
    function hand({ key, label, length, width, tail }, root) {
        const g = el('g', {
            class: `meta-hand meta-hand-${key}`,
            tabindex: 0,
            role: 'slider',
            'aria-label': label,
            'aria-valuemin': 0,
            'aria-valuemax': 359,
        });
        g.append(
            el('line', { x1: 0, y1: R * tail, x2: 0, y2: -R * length, class: 'meta-hand-hit' }),
            el('line', { x1: 0, y1: R * tail, x2: 0, y2: -R * length, class: 'meta-hand-line', 'stroke-width': width }),
        );
        handEls[key] = g;
        const angleAt = (event) => angleFrom(root, event);
        g.addEventListener('pointerdown', (event) => {
            event.preventDefault();
            event.stopPropagation(); // 시계판 끌기(선택한 바늘 돌리기)와 겹치지 않게
            select(key);
            g.setPointerCapture(event.pointerId);
            g.classList.add('is-dragging');
            g.focus({ preventScroll: true });
        });
        g.addEventListener('focus', () => select(key, false)); // 초점이 있는 채로 옮기면 초점을 잃으므로 강조만
        g.addEventListener('pointermove', (event) => {
            if (g.hasPointerCapture(event.pointerId)) setAngle(key, angleAt(event));
        });
        const stop = (event) => {
            if (!g.hasPointerCapture(event.pointerId)) return;
            g.releasePointerCapture(event.pointerId);
            g.classList.remove('is-dragging');
            saveAngles();
        };
        g.addEventListener('pointerup', stop);
        g.addEventListener('pointercancel', stop);

        g.addEventListener('keydown', (event) => {
            const step = event.shiftKey ? 6 : 1;
            const delta = { ArrowRight: step, ArrowUp: step, ArrowLeft: -step, ArrowDown: -step }[event.key];
            if (delta === undefined) return;
            event.preventDefault();
            setAngle(key, angles[key] + delta);
            saveAngles();
        });
        return g;
    }

    // ---------- 둘레 단어 ----------

    /**
     * 단어는 시계판 바로 바깥의 고리 하나에, 중심에서 바깥으로 뻗는 방향으로 놓는다 (2026-12-02 정렬).
     * 바늘을 그 각도로 돌리면 바늘 연장선이 단어 한가운데를 지난다. 단어끼리 각도가 10° 이상 떨어져 있어 겹치지 않는다.
     * 오른쪽 반(0~180°)은 바깥으로 읽고, 왼쪽 반은 글자가 뒤집히지 않게 안쪽으로 읽는다.
     * (예전의 거리 값은 V10 에서 지웠다 — 세 겹으로 엇갈려 놓으면 지저분해서 한 겹으로)
     */
    function renderWords() {
        if (wordLayer) wordLayer.remove();
        wordLayer = null;
        if (!svgRoot) return;
        const showWords = words.length > 0 && Theme.get() === 'light';
        svgRoot.setAttribute('viewBox', showWords ? '-100 -100 200 200' : '-62 -62 124 124');
        box.classList.toggle('has-words', showWords);
        if (!showWords) return;
        wordLayer = el('g', { class: 'meta-words' });
        words.forEach((w) => {
            const right = w.angle <= 180;
            const text = el('text', {
                class: 'meta-word',
                'text-anchor': right ? 'start' : 'end',
                'dominant-baseline': 'central',
                transform: right
                    ? `rotate(${w.angle - 90}) translate(${WORD_RING}, 0)`
                    : `rotate(${w.angle + 90}) translate(${-WORD_RING}, 0)`,
            });
            text.textContent = w.word.charAt(0).toUpperCase() + w.word.slice(1).toLowerCase();
            wordLayer.append(text);
        });
        // 바늘보다 아래에 (바늘을 잡는 데 방해되지 않게)
        svgRoot.insertBefore(wordLayer, svgRoot.querySelector('.meta-hand'));
    }

    // ---------- 밝기 힌트 ----------

    /**
     * 둘레 단어는 밝은 화면에서만 보인다 (renderWords). 7단계에 오래 머무는 사람에게 3분마다 밝기 버튼을 잠깐 빛내
     * '화면 밝기를 바꿔 보라' 고 넌지시 알린다. 이미 밝은 화면이거나 다른 탭을 보는 중이면 건너뛴다.
     * 동작 줄이기면 깜빡이지 않고 테두리만 잠깐 (app.css)
     */
    function glowThemeButton() {
        const button = document.getElementById('theme-toggle');
        if (!button || document.hidden || Theme.get() === 'light') return;
        button.classList.remove('is-hint-glow');
        void button.offsetWidth; // 같은 클래스를 다시 붙여도 애니메이션이 처음부터 돌게
        button.classList.add('is-hint-glow');
        setTimeout(() => button.classList.remove('is-hint-glow'), THEME_HINT_GLOW_MS);
    }

    function startThemeHint() {
        stopThemeHint();
        themeHintTimer = setInterval(glowThemeButton, THEME_HINT_EVERY_MS);
    }

    function stopThemeHint() {
        if (themeHintTimer) clearInterval(themeHintTimer);
        themeHintTimer = null;
        const button = document.getElementById('theme-toggle');
        if (button) button.classList.remove('is-hint-glow');
    }

    /** @param container 시계를 그릴 자리 (room.html #meta-clock) @param list 둘레 단어 (RoomResponse.words) */
    function init(container, list) {
        box = container;
        words = list || [];
        loadAngles();
        svgRoot = face();
        box.replaceChildren(svgRoot);
        if (picker) picker.remove();
        picker = handPicker();
        box.after(picker); // 시계 영역은 정사각형이라 그 밖(바로 아래)에 둔다
        HANDS.forEach(({ key }) => setAngle(key, angles[key]));
        select(selected);
        box.hidden = false;
        renderWords();
        document.addEventListener('themechange', renderWords);
        startThemeHint();
    }

    /** 7단계를 깨면 시계와 단어를 치운다 */
    function clear() {
        document.removeEventListener('themechange', renderWords);
        stopThemeHint();
        if (box) {
            box.replaceChildren();
            box.hidden = true;
        }
        if (picker) picker.remove();
        picker = null;
        svgRoot = null;
        wordLayer = null;
    }

    return { init, clear };
})();
