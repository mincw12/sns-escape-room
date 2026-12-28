/**
 * 퍼즐 테마 한 판 (/puzzle/{setId}, PLAN.md 6-6). puzzle.html 을 채운다.
 * - 열면 시작 · 이어 하기 (POST /api/puzzles/{id}/play). 서버는 지금 단계의 판과 열린 문양만 준다 (정답 · 문양 값 없음)
 * - 문양: 서버가 준 SVG 속 내용에서 허용한 요소(path · circle …)와 숫자 속성만 골라 <symbol> 로 만들고 <use> 로 그린다
 * - 1 문양 스도쿠: 칸을 고르고 문양을 누르면 후보로 쌓인다 (최대 4개, 다섯 번째는 가장 먼저 넣은 것을 밀어냄,
 *   같은 문양을 다시 누르면 빠짐, 하나만 남으면 그 칸의 답). 81칸이 다 정해지면 판 전체 제출
 * - 2 문양 합: 문양 9개를 작은 값부터 순서대로 눌러 줄 세우기 (숫자 입력 없음)
 * - 3 문양 로직: 누를 때마다 빈칸 → 검정 → 세모 → × → 빈칸, 끌어서 여러 칸. 제출은 검정만 true
 * - 4 수식 신호등: 문양 · 기호 자판, 초록 · 노랑 · 회색 신호. 키보드는 기호 · Backspace · Enter 만 (숫자는 문양 값을 모르므로)
 * - 단계 이름 · 설명은 풀이 방식을 드러내지 않고, 그 단계를 처음 본 지 3분이 지나면 '힌트 보기' 버튼이 빛나며 나타나 방식을 알려 준다
 * - 스도쿠 후보 · 로직 표시 · 단계를 처음 본 때는 이 브라우저에 기억한다 (localStorage, 못 쓰면 그냥 잊는다)
 * 서버 글은 모두 textContent 로만 넣는다
 */
(() => {
    const $ = (id) => document.getElementById(id);
    const NS = 'http://www.w3.org/2000/svg';
    const setId = Number(document.body.dataset.setId);
    const API = document.body.dataset.puzzleApi || `/api/puzzles/${setId}`; // 관리자 체험이면 그림자 계정 API
    const STORE = `${document.body.dataset.puzzleApi ? 'preview-' : ''}puzzle-${setId}`; // 체험 기억은 내 판과 따로

    let v = null;      // 지금 판 (PuzzleView)
    let busy = false;

    function el(tag, cls, text) {
        const n = document.createElement(tag);
        if (cls) n.className = cls;
        if (text != null) n.textContent = text;
        return n;
    }

    function message(text, error = false) {
        $('pz-message').textContent = text || '';
        $('pz-message').classList.toggle('message-error', !!error);
    }

    // ---------------------------------------------------------------- 기억 (이 브라우저)

    function remember(key, value) {
        try {
            localStorage.setItem(`${STORE}-${key}`, JSON.stringify(value));
        } catch (e) {
            // 기억하지 못해도 이번 화면에서는 이어진다
        }
    }

    function recall(key) {
        try {
            return JSON.parse(localStorage.getItem(`${STORE}-${key}`));
        } catch (e) {
            return null;
        }
    }

    // ---------------------------------------------------------------- 문양

    /** 서버가 준 SVG 속 내용 중 그려도 되는 것: 요소 → 속성. 값은 숫자 · 경로 글자만 */
    const SHAPES = {
        path: ['d'], circle: ['cx', 'cy', 'r'], ellipse: ['cx', 'cy', 'rx', 'ry'],
        line: ['x1', 'y1', 'x2', 'y2'], polyline: ['points'], polygon: ['points'],
        rect: ['x', 'y', 'width', 'height', 'rx', 'ry'],
    };
    const SAFE_VALUE = /^[0-9a-zA-Z\s.,-]*$/;

    function shapes(svgText) {
        const doc = new DOMParser().parseFromString(`<svg xmlns="${NS}">${svgText || ''}</svg>`, 'image/svg+xml');
        if (doc.getElementsByTagName('parsererror').length) return [];
        const list = [];
        [...doc.documentElement.children].forEach((node) => {
            const allowed = SHAPES[node.localName];
            if (!allowed) return;
            const shape = document.createElementNS(NS, node.localName);
            [...allowed, 'stroke-width'].forEach((a) => {
                const value = node.getAttribute(a);
                if (value != null && SAFE_VALUE.test(value)) shape.setAttribute(a, value);
            });
            const fill = node.getAttribute('fill');
            if (fill === 'currentColor' || fill === 'none') shape.setAttribute('fill', fill);
            list.push(shape);
        });
        return list;
    }

    /** 문양 모음 (<symbol id="pz-glyph-KEY">). 판이 바뀔 때마다 다시 만든다 (0 문양은 3단계부터 온다) */
    function buildSprite(glyphs) {
        let sprite = $('pz-sprite');
        if (!sprite) {
            sprite = document.createElementNS(NS, 'svg');
            sprite.id = 'pz-sprite';
            sprite.setAttribute('aria-hidden', 'true');
            sprite.setAttribute('width', '0');
            sprite.setAttribute('height', '0');
            sprite.style.position = 'absolute';
            document.body.prepend(sprite);
        }
        const symbols = glyphs.filter((g) => /^[A-Z]$/.test(g.key)).map((g) => {
            const s = document.createElementNS(NS, 'symbol');
            s.id = `pz-glyph-${g.key}`;
            s.setAttribute('viewBox', '0 0 24 24');
            s.setAttribute('fill', 'none');
            s.setAttribute('stroke', 'currentColor');
            s.setAttribute('stroke-width', '2.2');
            s.setAttribute('stroke-linecap', 'round');
            s.setAttribute('stroke-linejoin', 'round');
            s.append(...shapes(g.svg));
            return s;
        });
        sprite.replaceChildren(...symbols);
    }

    /** 문양 하나 (낭독기에는 '문양 E' — 값은 알려 주지 않는다) */
    function glyph(key, cls = '') {
        const svg = document.createElementNS(NS, 'svg');
        svg.setAttribute('viewBox', '0 0 24 24');
        svg.setAttribute('class', `pz-glyph ${cls}`.trim());
        svg.setAttribute('role', 'img');
        svg.setAttribute('aria-label', `문양 ${key}`);
        const use = document.createElementNS(NS, 'use');
        use.setAttribute('href', `#pz-glyph-${key}`);
        svg.append(use);
        return svg;
    }

    /** 문양 키 문자열 (예 'EA') → 문양들 */
    function glyphRun(keys, cls) {
        const box = el('span', 'pz-run');
        [...(keys || '')].forEach((k) => box.append(glyph(k, cls)));
        return box;
    }

    // ---------------------------------------------------------------- 풀이 방식 힌트 (3분 뒤)

    /** 단계 이름 · 설명은 방식을 드러내지 않는다. 그 단계를 처음 본 지 3분이 지나면 힌트 버튼이 빛나며 나타난다 */
    const HELP_AFTER_MS = 3 * 60 * 1000;
    const HELP = {
        1: '스도쿠예요. 가로줄 · 세로줄 · 굵은 선으로 나눈 3×3 묶음 안에서 같은 문양은 한 번씩만 들어가요.',
        2: '문양마다 1~9 중 하나의 값이 있어요. 판에는 문양 9개가 한 번씩 있고, 줄 끝에 적힌 문양은 그 줄(가로 · 세로)의 합이에요.',
        3: '네모 로직(노노그램)이에요. 줄 옆 · 위에 적힌 문양은 그 줄에서 이어서 칠할 칸 수예요. 여러 개면 그 순서로 덩어리가 있고, 덩어리 사이에는 빈칸이 하나 이상 있어요.',
        4: '숨은 참인 수식을 맞히는 문제예요. 초록 = 자리까지 맞음, 노랑 = 식에 있지만 다른 자리, 회색 = 더는 없음. 내는 식이 참이 아니어도 괜찮아요.',
    };
    let helpStage = 0;
    let helpTimer = null;

    function setupHelp(stageNo) {
        if (helpStage === stageNo) return; // 같은 단계를 다시 그릴 때(신호 · 후보)는 그대로
        helpStage = stageNo;
        clearTimeout(helpTimer);
        const box = $('pz-help');
        const button = $('pz-help-btn');
        const text = $('pz-help-text');
        box.hidden = true;
        text.hidden = true;
        button.setAttribute('aria-expanded', 'false');
        button.classList.remove('is-hint-glow');
        text.textContent = HELP[stageNo] || '';
        if (!HELP[stageNo]) return;

        // 처음 본 때는 이 브라우저에 기억한다 (새로 고쳐도 3분이 다시 시작되지 않게, 못 쓰면 이번 화면부터)
        let seen = Number(recall(`seen-${stageNo}`));
        if (!seen || seen > Date.now()) {
            seen = Date.now();
            remember(`seen-${stageNo}`, seen);
        }
        const show = () => {
            if (helpStage !== stageNo) return;
            box.hidden = false;
            if (text.hidden) button.classList.add('is-hint-glow');
        };
        const left = seen + HELP_AFTER_MS - Date.now();
        if (left <= 0) show();
        else helpTimer = setTimeout(show, left);
    }

    $('pz-help-btn').addEventListener('click', () => {
        const text = $('pz-help-text');
        const button = $('pz-help-btn');
        text.hidden = !text.hidden;
        button.setAttribute('aria-expanded', String(!text.hidden));
        button.textContent = text.hidden ? '💡 힌트 보기' : '💡 힌트 접기';
        button.classList.remove('is-hint-glow');
    });

    // ---------------------------------------------------------------- 처음부터 (1~3단계)

    /** 막혔을 때 지금 단계의 판을 처음 상태로 (넣은 후보 · 순서 · 표시를 지운다). 잘못 누르지 않게 한 번 묻는다 */
    $('pz-reset').addEventListener('click', () => {
        if (!(v.sudoku || v.sums || v.nonogram)) return;
        if (!confirm('이 단계를 처음 상태로 되돌릴까요?\n지금까지 넣은 것이 모두 지워지고 되돌릴 수 없어요.')) return;
        if (v.sudoku) {
            sudoku = null;
            remember('sudoku', null);
            renderSudoku();
        } else if (v.sums) {
            order = [];
            remember('order', order);
            paintOrder();
        } else if (v.nonogram) {
            marks = marks.map((row) => row.map(() => ''));
            remember('nonogram', marks);
            paintNonogram();
        }
        message('처음 상태로 되돌렸어요.');
    });

    // ---------------------------------------------------------------- 그리기

    function render() {
        boardResize?.disconnect();
        $('pz-title').textContent = v.title;
        document.title = `${v.title} · 퍼즐`;
        buildSprite(v.glyphs);
        $('pz-stages').replaceChildren(...v.stages.map((s) => {
            const li = el('li', `pz-stage is-${s.state.toLowerCase()}`);
            const state = s.state === 'SOLVED' ? '완료' : s.state === 'NOW' ? '진행 중' : '잠김';
            li.textContent = `${s.state === 'SOLVED' ? '✓ ' : ''}${s.stageNo}단계`;
            li.setAttribute('aria-label', `${li.textContent} ${state}`);
            if (s.state === 'NOW') li.setAttribute('aria-current', 'step');
            return li;
        }));
        $('pz-clear').hidden = !v.cleared;
        $('pz-panel').hidden = v.cleared;
        if (v.cleared) {
            clearTimeout(helpTimer);
            $('pz-board').replaceChildren();
            renderEnding();
            return;
        }
        const now = v.stages.find((s) => s.stageNo === v.currentStage);
        $('pz-stage-title').textContent = `${now.stageNo}단계`;
        setupHelp(now.stageNo);
        // 처음부터: 1~3단계는 판 표시가 이 브라우저에만 있어 되돌릴 수 있다. 4단계 기록은 서버에 남으므로 없음
        $('pz-reset').hidden = !(v.sudoku || v.sums || v.nonogram);
        if (v.sudoku) renderSudoku();
        else if (v.sums) renderSums();
        else if (v.nonogram) renderNonogram();
        else if (v.equation) renderEquation();
    }

    async function act(fn) {
        if (busy) return null;
        busy = true;
        message('');
        try {
            return await fn();
        } catch (e) {
            message(e.message, true);
            return null;
        } finally {
            busy = false;
        }
    }

    /** 1~3단계 제출 결과: 맞히면 다음 단계, 틀리면 그대로 */
    async function submitStage(stageNo, body) {
        const res = await act(() => Api.post(`${API}/stages/${stageNo}`, body));
        if (!res) return;
        if (res.correct) {
            v = res.view;
            render();
            $('pz-progress').textContent = `✓ ${stageNo}단계 완료`;
            window.scrollTo({ top: 0, behavior: 'smooth' });
        } else {
            message('아직 맞지 않아요. 다시 살펴보세요.', true);
        }
    }

    // ---------------------------------------------------------------- 1 문양 스도쿠

    const QUEUE_MAX = 4;
    let sudoku = null; // { givens: string, cells: string[][] (칸마다 후보 키), selected: number }

    function renderSudoku() {
        const puzzle = v.sudoku.puzzle;
        const saved = recall('sudoku');
        if (!sudoku || sudoku.givens !== puzzle) {
            sudoku = {
                givens: puzzle,
                cells: saved && saved.givens === puzzle ? saved.cells : [...puzzle].map((c) => (c === '.' ? [] : [c])),
                selected: [...puzzle].findIndex((c) => c === '.'),
            };
        }
        $('pz-stage-hint').textContent = '빈칸을 골라 후보를 최대 4개까지 넣으세요. 다시 누르면 빠지고, 하나만 남으면 답이 됩니다.';
        const keys = v.glyphs.map((g) => g.key);
        const board = el('div', 'pz-sudoku');
        board.setAttribute('role', 'grid');
        board.setAttribute('aria-label', '9×9 문양 판');
        for (let b = 0; b < 9; b++) {
            const box = el('div', 'pz-box');
            for (let k = 0; k < 9; k++) {
                const r = Math.floor(b / 3) * 3 + Math.floor(k / 3);
                const c = (b % 3) * 3 + (k % 3);
                box.append(sudokuCell(r * 9 + c));
            }
            board.append(box);
        }
        const pad = el('div', 'pz-pad');
        keys.forEach((k) => {
            const btn = el('button', 'pz-key');
            btn.type = 'button';
            btn.dataset.key = k;
            btn.append(glyph(k));
            pad.append(btn);
        });
        const clearBtn = el('button', 'btn btn-secondary', '칸 비우기');
        clearBtn.type = 'button';
        clearBtn.dataset.clear = '1';
        const submit = el('button', 'btn btn-primary', '판 제출하기');
        submit.type = 'button';
        submit.id = 'pz-sudoku-submit';
        const actions = el('div', 'pz-actions');
        actions.append(clearBtn, submit);
        const controls = el('div', 'pz-controls');
        controls.append(pad, actions);
        $('pz-board').replaceChildren(board, controls);
        paintSudoku();

        board.addEventListener('click', (e) => {
            const cell = e.target.closest('[data-index]');
            if (!cell) return;
            sudoku.selected = Number(cell.dataset.index);
            paintSudoku();
        });
        board.addEventListener('keydown', (e) => {
            const moves = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -9, ArrowDown: 9 };
            if (moves[e.key] != null) {
                e.preventDefault();
                sudoku.selected = Math.min(80, Math.max(0, sudoku.selected + moves[e.key]));
                paintSudoku();
                board.querySelector(`[data-index="${sudoku.selected}"]`).focus();
            } else if (e.key === 'Backspace' || e.key === 'Delete') {
                e.preventDefault();
                setCell(sudoku.selected, []);
            }
        });
        pad.addEventListener('click', (e) => {
            const btn = e.target.closest('[data-key]');
            if (btn) toggleCandidate(btn.dataset.key);
        });
        clearBtn.addEventListener('click', () => setCell(sudoku.selected, []));
        submit.addEventListener('click', () => {
            const cells = sudoku.cells.map((list) => (list.length === 1 ? list[0] : ''));
            if (cells.some((c) => !c)) {
                message('아직 문양이 하나로 정해지지 않은 칸이 있어요.', true);
                return;
            }
            submitStage(1, { cells });
        });
    }

    function sudokuCell(index) {
        const cell = el('div', 'pz-cell');
        cell.dataset.index = index;
        cell.setAttribute('role', 'gridcell');
        cell.tabIndex = -1;
        return cell;
    }

    const isGiven = (i) => sudoku.givens[i] !== '.';

    function toggleCandidate(key) {
        const i = sudoku.selected;
        if (i < 0 || isGiven(i)) return;
        const list = [...sudoku.cells[i]];
        const at = list.indexOf(key);
        if (at >= 0) list.splice(at, 1);
        else {
            list.push(key);
            if (list.length > QUEUE_MAX) list.shift(); // 가장 먼저 넣은 것을 밀어낸다
        }
        setCell(i, list);
    }

    function setCell(i, list) {
        if (i < 0 || isGiven(i)) return;
        sudoku.cells[i] = list;
        remember('sudoku', { givens: sudoku.givens, cells: sudoku.cells });
        paintSudoku();
    }

    function paintSudoku() {
        const chosen = sudoku.selected >= 0 && sudoku.cells[sudoku.selected].length === 1 ? sudoku.cells[sudoku.selected][0] : null;
        document.querySelectorAll('.pz-sudoku [data-index]').forEach((cell) => {
            const i = Number(cell.dataset.index);
            const list = sudoku.cells[i];
            cell.className = 'pz-cell';
            if (isGiven(i)) cell.classList.add('is-given');
            if (i === sudoku.selected) cell.classList.add('is-selected');
            if (chosen && list.length === 1 && list[0] === chosen) cell.classList.add('is-same');
            cell.tabIndex = i === sudoku.selected ? 0 : -1;
            if (list.length === 1) {
                cell.replaceChildren(glyph(list[0], 'is-big'));
                cell.setAttribute('aria-label', `${Math.floor(i / 9) + 1}행 ${i % 9 + 1}열, 문양 ${list[0]}${isGiven(i) ? ' (처음부터)' : ''}`);
            } else {
                const mini = el('span', 'pz-candidates');
                list.forEach((k) => mini.append(glyph(k, 'is-mini')));
                cell.replaceChildren(mini);
                cell.setAttribute('aria-label', `${Math.floor(i / 9) + 1}행 ${i % 9 + 1}열, ${list.length ? `후보 ${list.join(' ')}` : '빈칸'}`);
            }
        });
        const filled = sudoku.cells.filter((l) => l.length === 1).length;
        $('pz-sudoku-submit').textContent = `판 제출 (${filled}/81)`;
        document.querySelectorAll('.pz-pad [data-key]').forEach((key) => {
            key.setAttribute('aria-pressed', String(sudoku.cells[sudoku.selected]?.includes(key.dataset.key) ?? false));
        });
    }

    // ---------------------------------------------------------------- 2 문양 합

    let order = [];

    function renderSums() {
        const s = v.sums;
        $('pz-stage-hint').textContent = '문양 9개를 작은 것부터 순서대로 눌러 줄을 세우세요.';
        const saved = recall('order');
        order = Array.isArray(saved) ? saved.filter((k) => s.keys.includes(k)) : [];
        const table = el('div', 'pz-sums');
        s.grid.forEach((row, r) => {
            [...row].forEach((k) => {
                const cell = el('span', 'pz-sum-cell');
                cell.append(glyph(k, 'is-big'));
                table.append(cell);
            });
            const eq = el('span', 'pz-sum-total');
            eq.append(el('span', 'pz-sum-sign', '='), glyphRun(s.rowSums[r]));
            table.append(eq);
        });
        s.colSums.forEach((sum) => {
            const down = el('span', 'pz-sum-total is-col');
            down.append(el('span', 'pz-sum-sign', '↓'), glyphRun(sum));
            table.append(down);
        });
        table.append(el('span', 'pz-sum-empty'));

        const slots = el('ol', 'pz-order');
        slots.setAttribute('aria-label', '작은 값부터 줄 세우기');
        const pad = el('div', 'pz-pad');
        s.keys.forEach((k) => {
            const btn = el('button', 'pz-key');
            btn.type = 'button';
            btn.dataset.key = k;
            btn.append(glyph(k));
            pad.append(btn);
        });
        const submit = el('button', 'btn btn-primary', '순서 제출하기');
        submit.type = 'button';
        const actions = el('div', 'pz-actions');
        actions.append(submit);
        const label = el('p', 'pz-order-label', '작은 값 → 큰 값');
        const answer = el('div', 'pz-answer');
        answer.append(label, slots);
        const controls = el('div', 'pz-controls');
        controls.append(answer, pad, actions);
        $('pz-board').replaceChildren(table, controls);
        paintOrder();

        pad.addEventListener('click', (e) => {
            const btn = e.target.closest('[data-key]');
            if (!btn || order.includes(btn.dataset.key) || order.length >= 9) return;
            order.push(btn.dataset.key);
            remember('order', order);
            paintOrder();
        });
        slots.addEventListener('click', (e) => {
            const slot = e.target.closest('[data-at]');
            if (!slot || slot.dataset.at >= order.length) return;
            order.splice(Number(slot.dataset.at), 1);
            remember('order', order);
            paintOrder();
        });
        submit.addEventListener('click', () => {
            if (order.length !== 9) {
                message('문양 9개를 모두 줄 세워 주세요.', true);
                return;
            }
            submitStage(2, { order });
        });
    }

    function paintOrder() {
        const slots = document.querySelector('.pz-order');
        slots.replaceChildren(...Array.from({ length: 9 }, (_, i) => {
            const li = el('li', `pz-slot${order[i] ? ' is-filled' : ''}`);
            li.dataset.at = i;
            if (order[i]) {
                li.append(glyph(order[i]));
                li.setAttribute('aria-label', `${i + 1}번째, 문양 ${order[i]} (누르면 빼기)`);
                li.tabIndex = 0;
            } else {
                li.setAttribute('aria-label', `${i + 1}번째, 비어 있음`);
            }
            return li;
        }));
        document.querySelectorAll('.pz-pad [data-key]').forEach((btn) => {
            btn.disabled = order.includes(btn.dataset.key);
        });
    }

    // ---------------------------------------------------------------- 3 문양 로직

    let boardResize;
    const MARKS = ['', 'fill', 'tri', 'x']; // 빈칸 → 검정 → 세모 → × → 빈칸
    let marks = null;

    function renderNonogram() {
        const n = v.nonogram;
        const rows = n.rows.length;
        const cols = n.cols.length;
        $('pz-stage-hint').textContent = '칸을 누를 때마다 검정 → 세모 → × → 빈칸으로 바뀌고, 끌면 여러 칸을 한 번에 바꿔요. 낼 때는 검정 칸만 셉니다.';
        const saved = recall('nonogram');
        marks = saved && saved.length === rows && saved.every((r) => r.length === cols)
            ? saved : Array.from({ length: rows }, () => Array(cols).fill(''));

        const board = el('div', 'pz-nono');
        board.style.setProperty('--cols', cols);
        board.style.setProperty('--rows', rows);
        board.append(el('div', 'pz-nono-corner'));
        n.cols.forEach((clues) => {
            const head = el('div', 'pz-nono-colclue');
            clues.forEach((c) => head.append(glyphRun(c, 'is-clue')));
            board.append(head);
        });
        for (let r = 0; r < rows; r++) {
            const side = el('div', 'pz-nono-rowclue');
            n.rows[r].forEach((c) => side.append(glyphRun(c, 'is-clue')));
            board.append(side);
            for (let c = 0; c < cols; c++) {
                const cell = el('div', 'pz-nono-cell');
                cell.dataset.r = r;
                cell.dataset.c = c;
                board.append(cell);
            }
        }
        const submit = el('button', 'btn btn-primary', '그림 제출하기');
        submit.type = 'button';
        const actions = el('div', 'pz-actions');
        actions.append(submit);
        const viewport = el('div', 'pz-viewport');
        viewport.append(board);
        const tools = el('div', 'pz-tools');
        const zoom = el('button', 'btn btn-secondary', '판 확대');
        const pan = el('button', 'btn btn-secondary', '판 이동');
        zoom.type = pan.type = 'button';
        pan.hidden = true;
        pan.setAttribute('aria-pressed', 'false');
        function updatePan() {
            pan.hidden = !viewport.classList.contains('is-large') || viewport.scrollWidth <= viewport.clientWidth;
            viewport.classList.remove('is-pan');
            pan.setAttribute('aria-pressed', 'false');
            pan.textContent = '판 이동';
        }
        zoom.onclick = () => {
            const large = viewport.classList.toggle('is-large');
            zoom.textContent = large ? '원래 크기' : '판 확대';
            updatePan();
            viewport.scrollTo(0, 0);
        };
        pan.onclick = () => {
            const moving = viewport.classList.toggle('is-pan');
            pan.setAttribute('aria-pressed', String(moving));
            pan.textContent = moving ? '칸 칠하기' : '판 이동';
        };
        tools.append(zoom, pan);
        $('pz-board').replaceChildren(tools, viewport, actions);
        boardResize = new ResizeObserver(updatePan);
        boardResize.observe(viewport);
        paintNonogram();

        // 누르면 그 칸의 다음 표시, 끌면 지나가는 칸을 같은 표시로 (마우스 · 손가락 모두)
        let dragMark = null;
        const cellAt = (x, y) => {
            const target = document.elementFromPoint(x, y);
            return target && target.closest ? target.closest('.pz-nono-cell') : null;
        };
        let active;
        function highlight(cell) {
            if (!cell || cell === active) return;
            active = cell;
            const { r, c } = cell.dataset;
            board.querySelectorAll('.pz-nono-cell').forEach((item) => {
                item.classList.toggle('is-axis', item.dataset.r === r || item.dataset.c === c);
            });
            board.querySelectorAll('.pz-nono-rowclue').forEach((item, i) => item.classList.toggle('is-axis', i === Number(r)));
            board.querySelectorAll('.pz-nono-colclue').forEach((item, i) => item.classList.toggle('is-axis', i === Number(c)));
        }
        const apply = (cell) => {
            if (!cell) return;
            highlight(cell);
            const r = Number(cell.dataset.r);
            const c = Number(cell.dataset.c);
            if (marks[r][c] === dragMark) return;
            marks[r][c] = dragMark;
            paintCell(cell);
        };
        board.addEventListener('pointerdown', (e) => {
            if (viewport.classList.contains('is-pan') || !e.isPrimary) return;
            const cell = e.target.closest('.pz-nono-cell');
            if (!cell) return;
            e.preventDefault();
            const r = Number(cell.dataset.r);
            const c = Number(cell.dataset.c);
            dragMark = MARKS[(MARKS.indexOf(marks[r][c]) + 1) % MARKS.length];
            apply(cell);
            try {
                board.setPointerCapture(e.pointerId); // 판 밖으로 끌어도 놓을 때까지 받는다
            } catch (err) {
                // 붙잡지 못해도 판 안에서는 그대로 칠해진다
            }
        });
        board.addEventListener('pointermove', (e) => {
            if (!e.isPrimary || viewport.classList.contains('is-pan')) return;
            if (dragMark == null) return highlight(e.target.closest('.pz-nono-cell'));
            apply(cellAt(e.clientX, e.clientY));
        });
        const end = () => {
            if (dragMark == null) return;
            dragMark = null;
            remember('nonogram', marks);
        };
        board.addEventListener('pointerup', end);
        board.addEventListener('pointercancel', end);
        submit.addEventListener('click', () => {
            submitStage(3, { cells: marks.map((row) => row.map((m) => m === 'fill')) });
        });
    }

    function paintCell(cell) {
        const m = marks[Number(cell.dataset.r)][Number(cell.dataset.c)];
        for (const mark of MARKS.slice(1)) cell.classList.toggle('is-' + mark, m === mark);
        cell.textContent = m === 'tri' ? '△' : m === 'x' ? '×' : '';
    }

    function paintNonogram() {
        document.querySelectorAll('.pz-nono-cell').forEach(paintCell);
    }

    // ---------------------------------------------------------------- 4 수식 신호등

    const SIGNAL = { G: '초록 · 자리까지 맞음', Y: '노랑 · 다른 자리에 있음', X: '회색 · 없음' };
    const KEY_SYMBOL = { '+': '+', '-': '−', '*': '×', '/': '÷', '^': '^', '=': '=' };
    let typed = [];

    function renderEquation() {
        const q = v.equation;
        $('pz-stage-hint').textContent = '문양과 기호로 칸을 다 채워 내면, 칸마다 초록 · 노랑 · 회색 신호가 와요.';
        if (q.status !== 'PLAYING') typed = [];
        const head = el('p', 'pz-eq-left', `남은 도전 ${q.attemptsLeft}회`);
        const rows = el('div', 'pz-eq-rows');
        q.guesses.forEach((g) => rows.append(eqRow(g.tokens, g.result)));
        if (q.status === 'PLAYING') {
            const current = eqRow(Array.from({ length: q.length }, (_, i) => typed[i] || ''), null);
            current.classList.add('is-current');
            current.id = 'pz-eq-current';
            rows.append(current);
        }
        const nodes = [head, rows];
        if (q.status === 'FAILED') {
            const fail = el('div', 'pz-eq-fail');
            fail.append(el('p', '', '이 문제의 기회를 다 썼어요. 새 문제로 다시 도전해 보세요.'));
            const next = el('button', 'btn btn-primary', '새 문제로 다시 도전');
            next.type = 'button';
            next.addEventListener('click', async () => {
                const res = await act(() => Api.post(`${API}/equation/next`));
                if (res) {
                    v = res;
                    typed = [];
                    render();
                }
            });
            fail.append(next);
            nodes.push(fail);
        } else {
            nodes.push(eqKeypad(q));
        }
        $('pz-board').replaceChildren(...nodes);
    }

    function eqToken(token) {
        if (/^[A-Z]$/.test(token)) return glyph(token);
        return el('span', 'pz-eq-symbol', token);
    }

    function eqRow(tokens, result) {
        const row = el('div', 'pz-eq-row');
        tokens.forEach((t, i) => {
            const cell = el('span', `pz-eq-cell${result ? ` is-${result[i].toLowerCase()}` : ''}`);
            if (t) cell.append(eqToken(t));
            if (result) cell.setAttribute('aria-label', `${/^[A-Z]$/.test(t) ? `문양 ${t}` : t}, ${SIGNAL[result[i]]}`);
            row.append(cell);
        });
        return row;
    }

    /** 써 본 문자마다 가장 좋은 신호 (G > Y > X) */
    function bestSignals(q) {
        const rank = { G: 3, Y: 2, X: 1 };
        const best = {};
        q.guesses.forEach((g) => g.tokens.forEach((t, i) => {
            if (!best[t] || rank[g.result[i]] > rank[best[t]]) best[t] = g.result[i];
        }));
        return best;
    }

    function eqKeypad(q) {
        const best = bestSignals(q);
        const pad = el('div', 'pz-eq-pad');
        const key = (token, content, label) => {
            const btn = el('button', `pz-key${best[token] ? ` is-${best[token].toLowerCase()}` : ''}`);
            btn.type = 'button';
            btn.dataset.token = token;
            btn.append(content);
            btn.setAttribute('aria-label', label + (best[token] ? `, ${SIGNAL[best[token]]}` : ''));
            return btn;
        };
        const glyphRow = el('div', 'pz-eq-keys');
        q.keyboard.forEach((k) => glyphRow.append(key(k, glyph(k), `문양 ${k}`)));
        const symbolRow = el('div', 'pz-eq-keys');
        q.symbols.forEach((s) => symbolRow.append(key(s, el('span', 'pz-eq-symbol', s), s)));
        const back = el('button', 'btn btn-secondary', '⌫ 지우기');
        back.type = 'button';
        back.dataset.back = '1';
        const submit = el('button', 'btn btn-primary', '수식 제출');
        submit.type = 'button';
        submit.dataset.submit = '1';
        const actions = el('div', 'pz-actions');
        actions.append(back, submit);
        pad.append(glyphRow, symbolRow, actions);
        pad.addEventListener('click', (e) => {
            const btn = e.target.closest('button');
            if (!btn) return;
            if (btn.dataset.token) typeToken(btn.dataset.token);
            else if (btn.dataset.back) backspace();
            else if (btn.dataset.submit) submitGuess();
        });
        return pad;
    }

    function paintCurrent() {
        const row = $('pz-eq-current');
        if (!row) return;
        [...row.children].forEach((cell, i) => cell.replaceChildren(...(typed[i] ? [eqToken(typed[i])] : [])));
    }

    function typeToken(token) {
        if (!v.equation || v.equation.status !== 'PLAYING' || typed.length >= v.equation.length) return;
        typed.push(token);
        paintCurrent();
    }

    function backspace() {
        typed.pop();
        paintCurrent();
    }

    async function submitGuess() {
        const q = v.equation;
        if (!q || q.status !== 'PLAYING') return;
        if (typed.length !== q.length) {
            message(`칸을 모두 채워 주세요 (${typed.length} / ${q.length}).`, true);
            return;
        }
        const res = await act(() => Api.post(`${API}/equation/guesses`, { tokens: typed }));
        if (!res) return;
        typed = [];
        v = res.view;
        render();
        if (v.cleared) {
            Toast.show('수식을 맞혔어요. 테마 클리어!');
            if (typeof Achievements !== 'undefined') Achievements.check();
        }
    }

    // 키보드: 기호 · Backspace · Enter 만 (숫자는 문양 값을 모르므로 막는다)
    document.addEventListener('keydown', (e) => {
        if (!v || !v.equation || v.cleared || e.ctrlKey || e.metaKey || e.altKey) return;
        if (e.target.closest && e.target.closest('input, textarea, select')) return;
        if (KEY_SYMBOL[e.key]) {
            e.preventDefault();
            typeToken(KEY_SYMBOL[e.key]);
        } else if (e.key === 'Backspace') {
            e.preventDefault();
            backspace();
        } else if (e.key === 'Enter') {
            e.preventDefault();
            submitGuess();
        }
    });

    // ---------------------------------------------------------------- 클리어 후 자물쇠
    const code = $('pz-code');
    const unlock = $('pz-unlock');
    const keypad = $('pz-digits');
    const lockState = $('pz-lock-state');
    let submitting = false;
    let midnight;

    function updateCode() {
        const digits = code.value.replace(/[^0-9]/g, '').slice(0, 4);
        if (code.value !== digits) code.value = digits;
        document.querySelectorAll('.pz-tumblers span').forEach((slot, i) => {
            slot.textContent = digits[i] || '';
            slot.classList.toggle('is-next', i === digits.length);
        });
        unlock.disabled = submitting || code.value.length !== 4 || !v.ending.remainingToday;
    }
    code.addEventListener('input', updateCode);
    for (const key of [...'123456789', '지우기', '0', '한 칸 삭제']) {
        const btn = el('button', 'pz-key', key);
        btn.type = 'button';
        btn.addEventListener('click', () => {
            if (key === '지우기') code.value = '';
            else if (key === '한 칸 삭제') code.value = code.value.slice(0, -1);
            else if (code.value.length < 4) code.value += key;
            updateCode();
        });
        keypad.append(btn);
    }

    function revealEnding() {
        const tiles = v.ending.letters.map((letter, index) => {
            const tile = el('div', 'pz-letter');
            tile.style.setProperty('--delay', (index < 4 ? index * 130 : 1600) + 'ms');
            const symbol = glyph(letter.key);
            symbol.setAttribute('aria-hidden', 'true');
            tile.append(symbol, el('strong', '', String(letter.digit)));
            return tile;
        });
        $('pz-phrase').replaceChildren(...tiles.slice(0, 4));
        $('pz-alphabet').replaceChildren(...tiles.slice(4));
    }
    $('pz-replay').addEventListener('click', revealEnding);

    function renderEnding(failed = false) {
        clearTimeout(midnight);
        const state = v.ending;
        $('pz-normal').hidden = !!state?.opened;
        $('pz-lock').hidden = !state || state.opened;
        $('pz-secret').hidden = !state?.opened;
        if (!state) return;
        if (state.opened) {
            revealEnding();
            $('pz-secret').querySelector('h2').focus();
            return;
        }
        const left = state.remainingToday;
        $('pz-combination').hidden = left === 0;
        lockState.textContent = (failed ? '열리지 않았어요. ' : '') + (left
            ? `오늘 남은 기회 ${left}회`
            : '오늘의 기회를 모두 썼어요. 서울 시간 자정부터 다시 도전할 수 있어요.');
        updateCode();
        // 열린 화면에서도 서울 자정에 서버의 남은 횟수를 다시 읽는다.
        const day = 86400000;
        midnight = setTimeout(async () => {
            if (submitting || v.ending.opened) return;
            try {
                v = await Api.post(`${API}/play`);
                renderEnding();
            } catch {
                lockState.textContent = '새로고침하면 오늘의 기회를 확인할 수 있어요.';
            }
        }, day - (Date.now() + 9 * 3600000) % day + 1000);
    }

    $('pz-combination').addEventListener('submit', async (event) => {
        event.preventDefault();
        if (submitting || unlock.disabled || !v.ending || v.ending.opened) return;
        submitting = true;
        unlock.disabled = true;
        code.readOnly = true;
        keypad.querySelectorAll('button').forEach(btn => btn.disabled = true);
        try {
            v.ending = await Api.post(`${API}/ending`, { code: code.value });
            code.value = '';
            renderEnding(!v.ending.opened);
            if (v.ending.opened) Achievements.check();
        } catch (error) {
            lockState.textContent = error.message;
        } finally {
            submitting = false;
            code.readOnly = false;
            keypad.querySelectorAll('button').forEach(btn => btn.disabled = false);
            updateCode();
        }
    });

    // ---------------------------------------------------------------- 시작

    (async () => {
        const me = await Api.me();
        if (!me) {
            location.replace('/login');
            return;
        }
        try {
            if (!Number.isFinite(setId)) throw new Error('퍼즐을 찾을 수 없어요.');
            v = await Api.post(`${API}/play`);
            $('pz').hidden = false;
            render();
        } catch (e) {
            $('pz-error').textContent = e.message;
            $('pz-error').hidden = false;
        } finally {
            $('pz-loading').hidden = true;
        }
    })();
})();
