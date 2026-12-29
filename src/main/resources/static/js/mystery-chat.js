/**
 * 1대1 대화 방식 머더 미스터리 (V28, PLAN.md 6-8 — 열세 시 2부). mystery.js 가 판을 받아 chatMode 면 여기로 넘긴다.
 * - 대화: 인물마다 1대1. 지금 물을 수 있는 질문(npc.questionIds)만 버튼으로, 수첩의 단서를 보여 줄 수 있다. 질문 횟수 제한 없음
 * - 말을 들으면 단서가 바로 수첩에 들어간다 (entry.gained). '모두에게 보낸 질문' 은 단서를 얻으면 생기는 대화방
 * - 수첩: 단서 · 그 단서의 그림, 맞대 보기 (두 단서 → 새 단서), 최종 지목 (칸마다, 틀리면 맞은 칸 수만 · 하루 횟수)
 * - 의심 메모: 열리면 한 번 묻는다. 엔딩 뒤 그림의 숨은 자리(HOTSPOT)를 누르면 히든 문제
 * 그림은 로그인한 판 API 로만 받는다 (Api.blob). 그림 위 글자 · 누르는 자리는 서버가 준 좌표(0~1)로 겹친다.
 * 서버 글은 모두 textContent 로만 넣는다
 */
const MysteryChat = (() => {
    const $ = (id) => document.getElementById(id);
    let s = null;          // 지금 판 (MysterySessionResponse)
    let API = '/api/mystery';
    let caseId = null;
    let current = null;    // 대화 상대: 인물 id 또는 'all' (모두에게 보낸 질문)
    let busy = false;
    let bound = false;
    const seen = new Map(); // 대화 상대 → 본 대화 수 (새 대화 표시)

    function el(tag, cls, text) {
        const n = document.createElement(tag);
        if (cls) n.className = cls;
        if (text != null) n.textContent = text;
        return n;
    }

    const playing = () => s && s.status === 'PLAYING';
    const url = (path = '') => `${API}/sessions/${s.sessionId}${path}`;
    const npcById = (id) => s.npcs.find((n) => n.id === id);
    const clueName = (id) => (s.clues.find((c) => c.id === id) || {}).name || '';

    function message(text, error = false) {
        const m = $('mc-message');
        m.textContent = text || '';
        m.classList.toggle('message-error', !!error);
    }

    /** 같은 판에서 대화 · 수첩을 다시 그리거나 확대해도 그림은 한 번만 받는다. */
    const kept = new Map();
    function keptSrc(image) {
        const key = url(`/images/${image.id}`);
        if (!kept.has(key)) {
            const request = Api.blob(key).then((b) => URL.createObjectURL(b));
            kept.set(key, request);
            request.catch(() => kept.delete(key)); // 일시적인 실패는 다음에 다시 시도
        }
        return kept.get(key);
    }

    function clearImages() {
        kept.forEach((request) => request.then((src) => URL.revokeObjectURL(src), () => {}));
        kept.clear();
    }

    /** 인물 표시: 인물 그림(AVATAR)이 있으면 그 그림, 없으면 이름 첫 글자 */
    function avatar(name) {
        const i = s.npcs.findIndex((n) => n.name === name);
        const a = el('span', `mys-ava${i >= 0 ? ` is-c${i % 6}` : ''}`, (name || '?').trim().charAt(0));
        a.setAttribute('aria-hidden', 'true');
        const pic = (s.images || []).find((im) => im.reveal === 'AVATAR' && im.speaker === name);
        if (pic) {
            a.classList.add('has-pic');
            keptSrc(pic).then((src) => {
                const img = new Image();
                img.alt = '';
                img.src = src;
                a.replaceChildren(img);
            }).catch(() => { /* 첫 글자 그대로 */ });
        }
        return a;
    }

    /** 말풍선 한 줄 (speaker 가 없으면 내 말) */
    function bubble(speaker, line, mine = false) {
        const li = el('li', `mc-msg${mine ? ' is-mine' : ''}`);
        if (!mine) li.append(avatar(speaker));
        const box = el('div', 'mc-msg-box');
        if (!mine && speaker) box.append(el('b', 'mc-msg-who', speaker));
        box.append(el('p', 'mc-msg-line', line));
        li.append(box);
        return li;
    }

    function gainedNote(name) {
        return el('li', 'mc-gained', `수첩에 기록됨 · ${name}`);
    }

    /** '이름: 말' 줄은 말풍선, 아니면 문단 (시작 글 · 엔딩 글) */
    function storyLines(lines) {
        const names = new Set(s.npcs.map((n) => n.name).concat(['뮤즈', s.reporterName]));
        const list = el('ol', 'mc-messages mc-story');
        lines.forEach((raw) => {
            const line = raw.trim();
            if (!line) return;
            const m = /^\*{0,2}([^:：*]{1,12})\*{0,2}\s*[:：]\s*(.+)$/.exec(line);
            if (m && names.has(m[1].trim())) list.append(bubble(m[1].trim(), m[2].replace(/^[“"]|[”"]$/g, '')));
            else list.append(el('li', 'mc-narration', line.replace(/^>\s?/, '')));
        });
        return list;
    }

    // ---------------------------------------------------------------- 그림 (V30)

    /**
     * 그림 하나: 판 API 로 받아 그리고, 글자(TEXT)를 겹친다. hotspot = 숨은 자리를 누를 수 있게 할지 (엔딩 뒤 히든 입구).
     * 그림을 누르면 크게 (겹친 글자 그대로)
     */
    function figure(image, { hotspot = false, group = [image], viewer = false } = {}) {
        const fig = el('figure', 'mc-figure is-loading');
        const img = new Image();
        img.alt = image.alt;
        img.draggable = false;
        fig.append(img);
        const failed = () => {
            fig.classList.remove('is-loading');
            fig.replaceChildren(el('p', 'hint', '그림을 불러오지 못했어요.'));
        };
        img.onload = () => {
            if (viewer) fig.style.setProperty('--ratio', img.naturalWidth / img.naturalHeight);
            fig.classList.remove('is-loading');
        };
        img.onerror = failed;
        keptSrc(image).then((src) => { img.src = src; }, failed);
        if (hotspot) fig.classList.add('has-hotspot'); // 그림 전체가 같은 손가락 — 누를 자리를 드러내지 않는다
        if (!viewer) {
            // 확대와 숨은 자리는 겹치지 않는 별개의 키보드 조작 대상이다.
            const open = el('button', 'mc-open-photo');
            open.type = 'button';
            open.setAttribute('aria-label', `${image.alt} 크게 보기`);
            fig.append(open);
            fig.addEventListener('click', () => openGallery(group, group.indexOf(image)));
        }
        (image.overlays || []).forEach((o) => {
            if (o.kind === 'TEXT' && o.w && o.h) { // 글자 상자 (V32): 켜진 화면 같은 밝은 자리
                const t = el('div', 'mc-overlay-box', o.text);
                Object.assign(t.style, { left: `${o.x * 100}%`, top: `${o.y * 100}%`, width: `${o.w * 100}%`, height: `${o.h * 100}%` });
                if (o.size) t.style.setProperty('--size', String(o.size));
                fig.append(t);
            } else if (o.kind === 'CLOCK') {
                fig.append(clockFace(o));
            } else if (o.kind === 'TEXT') {
                const t = el('span', 'mc-overlay', o.text);
                if (image.reveal === 'ALWAYS') t.classList.add('is-label');
                else if (/^\d{1,2}:\d{2}$/.test(o.text)) t.classList.add('is-time');
                else if (/^\d{1,2}\.\s*\d{1,2}\./.test(o.text)) t.classList.add('is-date');
                t.style.left = `${o.x * 100}%`;
                t.style.top = `${o.y * 100}%`;
                if (o.size) t.style.setProperty('--size', String(o.size));
                fig.append(t);
            } else if (o.kind === 'MUSE') {
                fig.append(museRow(o));
            } else if (o.kind === 'HOTSPOT' && hotspot) {
                const b = el('button', 'mc-hotspot');
                b.type = 'button';
                b.setAttribute('aria-label', '자세히 보기');
                Object.assign(b.style, { left: `${o.x * 100}%`, top: `${o.y * 100}%`, width: `${o.w * 100}%`, height: `${o.h * 100}%` });
                b.addEventListener('click', (e) => {
                    e.stopPropagation();
                    fig.closest('dialog')?.close();
                    openHidden();
                });
                fig.append(b);
            }
        });
        return fig;
    }

    /** 같은 단서의 사진을 한 창에서 비교한다. 확대할 때도 그림과 그 위의 표시는 함께 커진다. */
    function openGallery(group, index = 0) {
        const dialog = el('dialog', 'mc-zoom');
        dialog.setAttribute('aria-label', '사건 자료');
        const bar = el('div', 'mc-zoom-bar');
        const title = el('strong');
        title.setAttribute('aria-live', 'polite');
        const stage = el('div', 'mc-zoom-stage');
        const control = (label, action) => {
            const b = el('button', 'btn-text', label);
            b.type = 'button';
            b.addEventListener('click', action);
            return b;
        };
        const zoom = control('확대', () => {
            const enlarged = stage.classList.toggle('is-large');
            zoom.textContent = enlarged ? '맞춤' : '확대';
            stage.scrollLeft = (stage.scrollWidth - stage.clientWidth) / 2;
            stage.scrollTop = (stage.scrollHeight - stage.clientHeight) / 2;
        });
        const show = (i) => {
            index = (i + group.length) % group.length;
            const pic = group[index];
            title.textContent = pic.alt;
            stage.classList.remove('is-large');
            zoom.textContent = '확대';
            const hotspot = s.hidden && !s.hidden.opened && hasHotspot(pic);
            stage.replaceChildren(figure(pic, { viewer: true, hotspot }));
            count.textContent = `${index + 1} / ${group.length}`;
        };
        const count = el('span');
        bar.append(title, zoom, control('닫기', () => dialog.close()));
        dialog.append(bar, stage);
        if (group.length > 1) {
            const nav = el('div', 'mc-zoom-nav');
            nav.append(control('‹ 이전', () => show(index - 1)), count, control('다음 ›', () => show(index + 1)));
            dialog.append(nav);
            dialog.addEventListener('keydown', (e) => {
                if (!stage.classList.contains('is-large') && ['ArrowLeft', 'ArrowRight'].includes(e.key)) {
                    e.preventDefault();
                    show(index + (e.key === 'ArrowLeft' ? -1 : 1));
                }
            });
        }
        dialog.addEventListener('close', () => dialog.remove());
        document.body.append(dialog);
        show(index);
        dialog.showModal();
    }

    /**
     * 바늘 시계 (V32): 그림에는 바늘 · 숫자 없는 시계판만 있어 사이트가 그린다. text = '3:00' (+ ' 15' = 그 시 자리에 흐리게 겹칠 숫자).
     * (x, y) 가운데, size = 반지름 / 그림 너비
     */
    function clockFace(o) {
        const [hm, extra] = (o.text || '').trim().split(/\s+/);
        const [h, m] = (hm || '0:00').split(':').map(Number);
        const svg = document.createElementNS(NS, 'svg');
        svg.setAttribute('class', 'mc-clock');
        svg.setAttribute('viewBox', '-100 -100 200 200');
        svg.setAttribute('aria-hidden', 'true');
        Object.assign(svg.style, { left: `${o.x * 100}%`, top: `${o.y * 100}%` });
        svg.style.setProperty('--size', String(o.size || 0.08));
        const at = (hour, r) => [Math.sin(hour * Math.PI / 6) * r, -Math.cos(hour * Math.PI / 6) * r];
        const text = (str, hour, cls) => {
            const [x, y] = at(hour, 72);
            const t = document.createElementNS(NS, 'text');
            t.setAttribute('x', x.toFixed(1));
            t.setAttribute('y', y.toFixed(1));
            t.setAttribute('class', cls);
            t.textContent = str;
            return t;
        };
        const hour = ((h % 12) || 12);
        if (extra && /^\d{1,2}$/.test(extra)) svg.append(text(extra, hour, 'mc-clock-ghost')); // 숫자 뒤에 가려져 있던 수
        for (let n = 1; n <= 12; n++) svg.append(text(String(n), n, 'mc-clock-num'));
        const hand = (angleHour, len, cls) => {
            const [x, y] = at(angleHour, len);
            const l = document.createElementNS(NS, 'line');
            [['x1', 0], ['y1', 0], ['x2', x.toFixed(1)], ['y2', y.toFixed(1)], ['class', cls]].forEach(([k, v]) => l.setAttribute(k, String(v)));
            return l;
        };
        svg.append(hand((h % 12) + m / 60, 42, 'mc-clock-hour'), hand(m / 5, 62, 'mc-clock-min'));
        const dot = document.createElementNS(NS, 'circle');
        dot.setAttribute('r', '5');
        dot.setAttribute('class', 'mc-clock-dot');
        svg.append(dot);
        return svg;
    }

    const images = (reveal) => (s.images || []).filter((i) => i.reveal === reveal);

    // ---------------------------------------------------------------- 그리기

    // ---------------------------------------------------------------- 뮤즈어 (V31)

    const NS = 'http://www.w3.org/2000/svg';
    const SHAPES = {
        path: ['d'], circle: ['cx', 'cy', 'r'], ellipse: ['cx', 'cy', 'rx', 'ry'], line: ['x1', 'y1', 'x2', 'y2'],
        polyline: ['points'], polygon: ['points'], rect: ['x', 'y', 'width', 'height', 'rx', 'ry'],
    };
    const SAFE_VALUE = /^[0-9a-zA-Z\s.,#-]*$/; // 색은 #RGB(A) · none (석판 그림과 같은 색 그림)

    /** 서버가 허용한 도형만 다시 골라 만든다 (퍼즐 문양과 같은 방식) */
    function shapes(svgText) {
        const doc = new DOMParser().parseFromString(`<svg xmlns="${NS}">${svgText || ''}</svg>`, 'image/svg+xml');
        if (doc.getElementsByTagName('parsererror').length) return [];
        return [...doc.documentElement.children].flatMap((node) => {
            const allowed = SHAPES[node.localName];
            if (!allowed) return [];
            const shape = document.createElementNS(NS, node.localName);
            [...allowed, 'stroke-width', 'fill', 'stroke', 'stroke-linecap', 'stroke-linejoin'].forEach((a) => {
                const v = node.getAttribute(a);
                if (v != null && SAFE_VALUE.test(v)) shape.setAttribute(a, v);
            });
            return [shape];
        });
    }

    /** 사건 아이콘 모음 (<symbol id="mc-icon-ID">). 도형에 색(fill · stroke)이 있으면 석판 그림처럼 그 색, 없으면 금빛 선 */
    function buildIcons() {
        let sprite = $('mc-icons');
        if (!sprite) {
            sprite = document.createElementNS(NS, 'svg');
            sprite.id = 'mc-icons';
            sprite.setAttribute('aria-hidden', 'true');
            sprite.setAttribute('width', '0');
            sprite.setAttribute('height', '0');
            sprite.style.position = 'absolute';
            document.body.prepend(sprite);
        }
        sprite.replaceChildren(...(s.icons || []).filter((i) => /^[a-z_]{1,20}$/.test(i.id)).map((i) => {
            const symbol = document.createElementNS(NS, 'symbol');
            symbol.id = `mc-icon-${i.id}`;
            symbol.setAttribute('viewBox', '0 0 64 64');
            const g = document.createElementNS(NS, 'g');
            [['fill', 'none'], ['stroke', 'currentColor'], ['stroke-width', '3.6'], ['stroke-linecap', 'round'], ['stroke-linejoin', 'round']]
                .forEach(([k, v]) => g.setAttribute(k, v));
            g.append(...shapes(i.svg));
            symbol.append(g);
            return symbol;
        }));
    }

    /** 그림 위 뮤즈어 한 줄: 'cat sleep:past' → 타일 (1부 석판과 같은 색 그림 · 모서리 표시). 사건 아이콘이 있으면 그것 */
    function museRow(o) {
        const row = el('div', 'mc-muse');
        row.style.left = `${o.x * 100}%`;
        row.style.top = `${o.y * 100}%`;
        if (o.size) row.style.setProperty('--size', String(o.size));
        const own = new Set((s.icons || []).map((i) => i.id));
        (o.text || '').trim().split(/\s+/).forEach((token, i) => {
            const [icon, mark] = token.split(':');
            row.append(InscriptionTablet.tile({ icon, mark }, i + 1, own.has(icon) ? `#mc-icon-${icon}` : undefined));
        });
        return row;
    }

    function render() {
        buildIcons();
        $('mc-title').textContent = s.title;
        document.title = `${s.title} · 머더 미스터리`;
        renderIntro();
        renderFiles();
        renderPeople();
        renderTalk();
        renderNotebook();
        renderCompare();
        renderAccusation();
        renderEnding();
        renderHidden();
        $('mc-restart').hidden = false; // 엔딩 뒤에도 그 판으로 돌아오므로 (V28) 새로 하려면 여기서
        if (s.memo && s.memo.open && playing() && !$('mc-memo').open) openMemo();
    }

    function renderIntro() {
        $('mc-intro').replaceChildren(storyLines(s.intro));
    }

    /** 처음부터 보이는 사건 자료 (약도 같은 것) */
    function renderFiles() {
        const files = images('ALWAYS');
        const open = $('mc-files-open');
        open.hidden = files.length === 0;
        open.textContent = files.length === 1 && files[0].alt?.endsWith('약도') ? '약도' : '자료';
        open.onclick = () => openGallery(files);
        $('mc-files').hidden = files.length === 0;
        $('mc-files').replaceChildren(...files.map((i, index) => {
            const box = el('div', 'mc-file');
            const name = el('button', 'mc-file-name', i.alt);
            name.type = 'button';
            name.onclick = () => openGallery(files, index);
            box.append(figure(i, { group: files }), name);
            return box;
        }));
    }

    /** 대화 상대: 인물마다 대화 수 · 새 대화 표시, 모두에게 보낸 질문은 생겼을 때만 */
    function renderPeople() {
        const list = $('mc-people');
        const items = s.npcs.map((n) => person(n.id, n.name, n.role, talks(n.id).length));
        if (s.broadcasts && s.broadcasts.length) {
            items.unshift(person('all', '모두에게 보낸 질문', '관계자 전원', s.broadcasts.length));
        }
        list.replaceChildren(...items);
    }

    function person(id, name, role, count) {
        const li = el('li');
        const b = el('button', `mc-person${current === id ? ' is-active' : ''}`);
        b.type = 'button';
        b.dataset.person = String(id);
        if (current === id) b.setAttribute('aria-current', 'true');
        b.append(id === 'all' ? el('span', 'mys-ava mc-all', '✉') : avatar(name));
        const txt = el('span', 'mc-person-text');
        txt.append(el('b', '', name));
        if (role) txt.append(el('small', '', role));
        b.append(txt);
        const tags = el('span', 'mc-person-tags'); // 표시는 이름 아래 한 줄 (좁은 칸에서 이름이 찌그러지지 않게)
        const unseen = count - (seen.get(id) || 0);
        if (unseen > 0 && current !== id) tags.append(el('span', 'mc-badge', '새 말'));
        const npc = id === 'all' ? null : npcById(id);
        const open = npc && playing() && hints ? unasked(npc) : 0;
        if (open > 0) {
            const q = el('span', 'mc-badge is-ask', `질문 ${open}`);
            q.title = `아직 안 물은 질문 ${open}개`;
            tags.append(q);
        }
        const changed = npc && playing() && hints ? changedCount(npc) : 0;
        if (changed > 0) {
            const c = el('span', 'mc-badge is-changed', `새 답 ${changed}`);
            c.title = `다시 물으면 답이 달라질 질문 · 단서 ${changed}개`;
            tags.append(c);
        }
        if (tags.childElementCount) txt.append(tags);
        li.append(b);
        return li;
    }

    /** 이 인물과 나눈 대화 (질문 · 단서 보여 주기) */
    function talks(id) {
        const npc = npcById(id);
        return npc ? s.log.filter((e) => (e.kind === 'QUESTION' || e.kind === 'EVIDENCE') && e.speaker === npc.name) : [];
    }

    /** 이 인물에게 이미 물은 질문 · 보여 준 단서 (글로 맞춘다 — 기록에는 질문 글 · 단서 이름이 남는다) */
    const asked = (id, q) => talks(id).some((e) => e.kind === 'QUESTION' && e.prompt === q.text);
    const shown = (id, c) => talks(id).some((e) => e.kind === 'EVIDENCE' && e.prompt === c.name);

    /**
     * 도움 표시 (질문 N · 새 답, 새 질문을 앞으로): 누가 반응할지 스스로 추리하고 싶은 사람은 끈다. 브라우저에 기억 (판과 상관없이)
     */
    const HINTS_KEY = 'mc-hints';
    let hints = (() => {
        try {
            return localStorage.getItem(HINTS_KEY) !== 'off';
        } catch {
            return true;
        }
    })();

    /** 다시 물으면 · 보여 주면 답이 달라질 질문 · 단서 수 (서버가 마지막에 들은 말과 비교) */
    const changedCount = (npc) => (npc.changedQuestionIds || []).length + (npc.changedClueIds || []).length;

    /** 아직 안 물은 질문 수 — 새 질문이 열리면 늘어난다 (14명을 돌며 확인하지 않게) */
    function unasked(npc) {
        return (npc.questionIds || []).map((qid) => s.questions.find((q) => q.id === qid))
            .filter((q) => q && !asked(npc.id, q)).length;
    }

    function renderTalk() {
        const box = $('mc-messages');
        const ask = $('mc-ask');
        if (current === 'all') {
            $('mc-talk-title').textContent = '모두에게 보낸 질문';
            const items = [];
            (s.broadcasts || []).forEach((b) => {
                items.push(bubble('뮤즈', b.question));
                b.replies.forEach((r) => items.push(bubble(r.speaker, r.line)));
            });
            box.replaceChildren(...items);
            ask.hidden = true;
            seen.set('all', (s.broadcasts || []).length);
            return;
        }
        const npc = current == null ? null : npcById(current);
        if (!npc) {
            $('mc-talk-title').textContent = s.status === 'PLAYING' ? '대화 상대를 고르세요' : '대화 기록';
            box.replaceChildren(el('li', 'mc-narration', '이야기를 들을 사람을 고르세요. 질문 횟수에는 제한이 없어요.'));
            ask.hidden = true;
            return;
        }
        $('mc-talk-title').textContent = `${npc.name}${npc.role ? ` · ${npc.role}` : ''}`;
        const items = [];
        talks(npc.id).forEach((e) => {
            items.push(bubble(null, e.kind === 'EVIDENCE' ? `단서 제시 · ${e.prompt}` : e.prompt, true));
            const reply = bubble(npc.name, e.line);
            if (e.plain) reply.classList.add('is-plain');
            items.push(reply);
            if (e.gained) items.push(gainedNote(e.gained));
        });
        if (!items.length) items.push(el('li', 'mc-narration', `${npc.name} 씨와 연결됐어요.`));
        box.replaceChildren(...items);
        box.scrollTop = box.scrollHeight;
        seen.set(npc.id, talks(npc.id).length);

        ask.hidden = !playing();
        if (!playing()) return;
        const qs = (npc.questionIds || []).map((id) => s.questions.find((q) => q.id === id)).filter(Boolean);
        // 답이 바뀐 질문 → 안 물은 질문 → 물은 질문(✓, 흐리게) 순서. 다시 물을 수는 늘 있다
        const changedQs = new Set(hints ? npc.changedQuestionIds || [] : []); // 도움 표시를 끄면 '새 답' 도 숨긴다
        const state = (q) => (changedQs.has(q.id) ? 'changed' : asked(npc.id, q) ? 'done' : 'new');
        const order = { changed: 0, new: 1, done: 2 };
        const label = { changed: (t) => `↻ ${t} · 새 답`, new: (t) => t, done: (t) => `✓ ${t}` };
        $('mc-questions').replaceChildren(...(hints ? [...qs].sort((x, y) => order[state(x)] - order[state(y)]) : qs).map((q) => { // 도움 표시를 끄면 원래 순서 (새 질문을 앞으로 올리지 않는다)
            const st = state(q);
            const b = el('button', `btn btn-secondary btn-sm mc-question${st === 'done' ? ' is-asked' : st === 'changed' ? ' is-changed' : ''}`,
                label[st](q.text));
            b.type = 'button';
            b.dataset.question = String(q.id);
            return b;
        }));
        $('mc-questions-empty').hidden = qs.length > 0;
        const sel = $('mc-show-clue');
        const keep = sel.value;
        const changedCs = new Set(hints ? npc.changedClueIds || [] : []);
        sel.replaceChildren(...s.clues.map((c) => option(c.id, changedCs.has(c.id) ? `↻ ${c.name} (새 답)`
            : shown(npc.id, c) ? `✓ ${c.name} (보여 줌)` : c.name)));
        if (keep && s.clues.some((c) => String(c.id) === keep)) sel.value = keep;
        $('mc-show-btn').disabled = s.clues.length === 0;
    }

    function option(value, text) {
        const o = el('option', '', text);
        o.value = String(value);
        return o;
    }

    function renderNotebook() {
        $('mc-clues').replaceChildren(...s.clues.map((c) => {
            const li = el('li', 'mc-clue');
            li.append(el('b', '', c.name), el('p', '', c.body));
            const pics = (s.images || []).filter((i) => i.reveal === 'CLUE' && i.clueId === c.id);
            if (pics.length) {
                const row = el('div', 'mc-clue-pics');
                pics.forEach((p) => row.append(figure(p, { group: pics })));
                li.append(row);
            }
            li.dataset.find = `${c.name} ${c.body}`.toLowerCase();
            return li;
        }));
        filterClues();
    }

    /** 수첩 찾기: 이름 · 내용에 낱말이 든 단서만 (띄어 쓴 낱말은 모두 들어 있어야) */
    function filterClues() {
        const words = ($('mc-clue-search').value || '').toLowerCase().split(/\s+/).filter(Boolean);
        const items = [...$('mc-clues').children];
        let shownCount = 0;
        items.forEach((li) => {
            const hit = words.every((w) => li.dataset.find.includes(w));
            li.hidden = !hit;
            if (hit) shownCount++;
        });
        $('mc-clue-count').textContent = words.length ? `${items.length}개 중 ${shownCount}개` : `단서 ${items.length}개`;
    }

    function renderCompare() {
        $('mc-compare').hidden = !playing() && !s.log.some((e) => e.kind === 'COMPARE');
        ['mc-compare-a', 'mc-compare-b'].forEach((id, i) => {
            const sel = $(id);
            const keep = sel.value;
            sel.replaceChildren(...s.clues.map((c) => option(c.id, c.name)));
            if (keep && s.clues.some((c) => String(c.id) === keep)) sel.value = keep;
            else if (s.clues[i]) sel.value = String(s.clues[i].id);
            sel.disabled = !playing();
        });
        $('mc-compare-btn').disabled = !playing() || s.clues.length < 2;
        $('mc-compare-log').replaceChildren(...s.log.filter((e) => e.kind === 'COMPARE').slice(-5).reverse().map((e) => {
            const li = el('li', `mc-compare-item${e.correct ? ' is-hit' : ''}`);
            li.append(el('b', '', e.prompt), el('p', '', e.line));
            if (e.gained) li.append(el('p', 'mc-gained', `수첩에 기록됨 · ${e.gained}`));
            return li;
        }));
    }

    function renderAccusation() {
        const a = s.accusation;
        $('mc-accuse').hidden = !a || (!playing() && !s.ending);
        if (!a) return;
        const last = [...s.log].reverse().find((e) => e.kind === 'DEDUCTION' && e.score != null);
        const memo = s.memo && s.memo.done && s.memo.npcId ? npcById(s.memo.npcId) : null;
        $('mc-accuse-memo').hidden = !memo || !a.open;
        if (memo) $('mc-accuse-memo').textContent = `의심 메모: ${memo.name} 씨를 적어 두었어요. 지금도 같은 생각인가요?`;
        if (!playing()) {
            $('mc-accuse-state').textContent = s.ending ? '지목을 마쳤어요.' : '';
            $('mc-accuse-form').hidden = true;
            return;
        }
        if (!a.open) {
            $('mc-accuse-state').textContent = '아직 지목할 때가 아니에요. 이야기를 더 들어 보세요.';
            $('mc-accuse-form').hidden = true;
            return;
        }
        const parts = [`오늘 남은 지목 ${a.remainingToday}번 (하루 ${a.dailyAttempts}번)`];
        if (last) parts.push(`지난 지목: ${last.total}칸 중 ${last.score}칸이 맞았어요`);
        $('mc-accuse-form').hidden = false;
        const locked = a.slots.filter((x) => x.locked).length;
        if (locked) parts.push(`아직 고를 수 없는 칸 ${locked}개 — 단서를 더 모아 보세요`);
        $('mc-accuse-state').textContent = parts.join(' · ');
        $('mc-accuse-btn').disabled = a.remainingToday <= 0 || locked > 0;
        const tip = $('mc-accuse-hint');
        tip.hidden = a.remainingToday > 0;
        if (a.remainingToday <= 0) tip.textContent = exhaustedTip();
        renderSlots(a.slots);
    }

    /**
     * 오늘 지목을 다 쓴 뒤의 귀띔: 어디를 더 볼지만 (아직 안 물은 질문 · 답이 바뀐 사람). 어느 칸이 틀렸는지는 알리지 않는다.
     * 도움 표시를 꺼도 보인다 — 내일까지 막힌 사람에게 할 일을 남긴다
     */
    function exhaustedTip() {
        const head = '오늘 지목은 다 썼어요. 내일(서울 시각 0시 뒤) 다시 낼 수 있어요.';
        const open = s.npcs.filter((n) => unasked(n) > 0).map((n) => n.name);
        const changed = s.npcs.filter((n) => changedCount(n) > 0).map((n) => n.name);
        const parts = [];
        if (open.length) parts.push(`아직 묻지 않은 질문이 있는 사람: ${open.join(' · ')}`);
        if (changed.length) parts.push(`다시 물으면 답이 달라질 사람: ${changed.join(' · ')}`);
        if (!parts.length) parts.push('물어볼 것은 다 물었어요. 수첩의 단서를 다른 사람에게 보여 주거나 두 단서를 맞대 보세요.');
        return `${head} 그 사이 — ${parts.join(' / ')}`;
    }

    // 잠금이 풀린 칸만 교체해 다른 칸의 선택과 증거를 유지한다.
    function renderSlots(slots) {
        const list = $('mc-slots');
        slots.forEach((slot, i) => {
            const previous = list.children[i];
            const signature = JSON.stringify(slot);
            if (previous?.dataset.built === signature) return;
            const li = el('li', 'mc-slot');
            li.dataset.built = signature;
            const fs = el('fieldset');
            fs.append(el('legend', '', slot.question));
            if (slot.locked) { // 이 칸을 여는 단서를 아직 못 얻음 (V33): 보기를 미리 보이지 않는다
                li.classList.add('is-locked');
                fs.append(el('p', 'hint', '🔒 아직 고를 수 없어요. 단서를 더 모으면 열려요.'));
            }
            slot.options.forEach((o) => {
                const label = el('label', 'mys-choice mc-choice');
                const input = el('input');
                input.type = slot.multiple ? 'checkbox' : 'radio';
                input.name = `slot-${i}`;
                input.value = String(o.id);
                label.append(input, el('span', '', o.label));
                fs.append(label);
            });
            for (let k = 0; k < slot.evidenceCount; k++) {
                const sel = el('select', 'mc-evidence');
                sel.dataset.slot = String(i);
                sel.setAttribute('aria-label', `${slot.question} — 수첩의 단서${slot.evidenceCount > 1 ? ` ${k + 1}` : ''}`);
                fs.append(sel);
            }
            li.append(fs);
            if (previous) previous.replaceWith(li);
            else list.append(li);
        });
        while (list.children.length > slots.length) list.lastElementChild.remove();
        refreshEvidence();
    }

    function refreshEvidence() {
        document.querySelectorAll('#mc-slots .mc-evidence').forEach((sel) => {
            const keep = sel.value;
            sel.replaceChildren(option('', '— 단서 고르기 —'), ...s.clues.map((c) => option(c.id, c.name)));
            if (keep && s.clues.some((c) => String(c.id) === keep)) sel.value = keep;
        });
    }

    function renderEnding() {
        const e = s.ending;
        $('mc-ending').hidden = !e;
        if (!e) return;
        $('mc-ending-title').textContent = e.title || '사건을 마쳤어요';
        $('mc-ending-body').replaceChildren(storyLines((e.body || '').split(/\r?\n/)));
        const canOpen = !!(s.hidden && !s.hidden.opened);
        const scenes = images('ENDING');
        $('mc-ending-images').replaceChildren(...scenes.map((i) => figure(i, { group: scenes, hotspot: canOpen && hasHotspot(i) })));
        hiddenNudge(canOpen && scenes.some(hasHotspot));
        const review = $('mc-review');
        review.hidden = !!document.body.dataset.mysteryApi; // 관리자 체험에서는 후기 방을 감춘다
        review.href = `/mystery/${caseId}/review`;
    }

    const hasHotspot = (i) => (i.overlays || []).some((o) => o.kind === 'HOTSPOT');

    /**
     * 히든 입구 귀띔: 엔딩을 본 지 3분이 지나도 숨은 자리를 안 눌렀으면 "그림을 눌러 볼 수 있다" 는 것만 알린다
     * (어느 자리인지는 알리지 않는다 — 퍼즐의 3분 풀이 힌트와 같은 방식). 누르면 · 화면을 떠나면 끝
     */
    let nudgeTimer = null;
    const NUDGE_MS = 3 * 60 * 1000;
    function hiddenNudge(on) {
        const hint = $('mc-ending-nudge');
        if (!on) {
            clearTimeout(nudgeTimer);
            nudgeTimer = null;
            hint.hidden = true;
            return;
        }
        if (nudgeTimer || !hint.hidden) return;
        nudgeTimer = setTimeout(() => {
            hint.hidden = false;
            document.querySelectorAll('#mc-ending-images .mc-figure.has-hotspot').forEach((f) => f.classList.add('is-nudged'));
        }, NUDGE_MS);
    }

    function renderHidden() {
        const h = s.hidden;
        $('mc-hidden').hidden = !h || !h.opened;
        if (!h || !h.opened) return;
        const hiddenImages = images('HIDDEN');
        $('mc-hidden-images').replaceChildren(...hiddenImages.map((i) => figure(i, { group: hiddenImages })));
        $('mc-hidden-question').textContent = h.question || '';
        $('mc-hidden-form').hidden = h.solved;
        $('mc-hidden-ending').hidden = !h.solved;
        if (h.solved) {
            $('mc-hidden-ending-title').textContent = h.endingTitle || '';
            $('mc-hidden-ending-body').replaceChildren(storyLines((h.endingBody || '').split(/\r?\n/)));
            $('mc-solved-images').replaceChildren(...images('SOLVED').map((i) => figure(i)));
        }
    }

    // ---------------------------------------------------------------- 행동

    async function act(fn, { finished = false } = {}) {
        if (busy || (!playing() && !finished)) return null;
        busy = true;
        message('');
        try {
            const res = await fn();
            s = res.session;
            render();
            return res;
        } catch (e) {
            message(e.message, true);
            return null;
        } finally {
            busy = false;
        }
    }

    function openMemo() {
        $('mc-memo-people').replaceChildren(...s.npcs.map((n) => {
            const b = el('button', 'btn btn-secondary btn-sm', n.name);
            b.type = 'button';
            b.dataset.memo = String(n.id);
            return b;
        }));
        $('mc-memo').showModal();
    }

    async function memo(npcId) {
        $('mc-memo').close();
        await act(() => Api.post(url('/memo'), { npcId }));
    }

    async function openHidden() {
        const res = await act(() => Api.post(url('/hidden')), { finished: true });
        if (res) $('mc-hidden-title').scrollIntoView({ behavior: 'smooth', block: 'start' });
    }

    function bind() {
        if (bound) return;
        bound = true;
        $('mc-clue-search').addEventListener('input', filterClues);
        $('mc-hints').checked = hints;
        $('mc-hints').addEventListener('change', (e) => {
            hints = e.target.checked;
            try {
                localStorage.setItem(HINTS_KEY, hints ? 'on' : 'off');
            } catch {
                // 기억하지 못해도 이번 화면에는 반영한다
            }
            renderPeople();
            renderTalk();
        });
        $('mc-people').addEventListener('click', (e) => {
            const b = e.target.closest('[data-person]');
            if (!b) return;
            current = b.dataset.person === 'all' ? 'all' : Number(b.dataset.person);
            renderPeople();
            renderTalk();
        });
        $('mc-questions').addEventListener('click', async (e) => {
            const b = e.target.closest('[data-question]');
            if (!b) return;
            const res = await act(() => Api.post(url('/questions'), { npcId: current, questionId: Number(b.dataset.question) }));
            if (res?.entry?.gained) Toast.show(`수첩에 기록했어요 · ${res.entry.gained}`);
        });
        $('mc-show-btn').addEventListener('click', async () => {
            const clueId = Number($('mc-show-clue').value);
            if (!clueId) return;
            const res = await act(() => Api.post(url('/evidence'), { npcId: current, clueId }));
            if (res?.entry?.gained) Toast.show(`수첩에 기록했어요 · ${res.entry.gained}`);
        });
        $('mc-compare-btn').addEventListener('click', async () => {
            const a = Number($('mc-compare-a').value);
            const b = Number($('mc-compare-b').value);
            if (!a || !b || a === b) {
                message('서로 다른 단서 두 개를 고르세요.', true);
                return;
            }
            const res = await act(() => Api.post(url('/comparisons'), { clueA: a, clueB: b }));
            if (res?.entry) Toast.show(res.entry.gained ? `수첩에 기록했어요 · ${res.entry.gained}` : res.entry.line);
        });
        $('mc-accuse-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            const slots = s.accusation.slots.map((slot, i) => ({
                optionIds: [...document.querySelectorAll(`#mc-slots input[name="slot-${i}"]:checked`)].map((x) => Number(x.value)),
                clueIds: [...document.querySelectorAll(`#mc-slots .mc-evidence[data-slot="${i}"]`)].map((x) => Number(x.value)).filter(Boolean),
            }));
            const incomplete = s.accusation.slots.some((slot, i) =>
                (slot.options.length && !slots[i].optionIds.length) || slots[i].clueIds.length !== slot.evidenceCount);
            if (incomplete) {
                message('모든 칸을 채워 주세요.', true);
                return;
            }
            if (!confirm(`지목할까요? 오늘 남은 지목 ${s.accusation.remainingToday}번 중 한 번을 써요.`)) return;
            const res = await act(() => Api.post(url('/accusations'), { slots }));
            if (!res || !res.entry) return;
            if (res.session.ending) {
                $('mc-ending-title').focus();
                $('mc-ending').scrollIntoView({ behavior: 'smooth', block: 'start' });
                if (typeof Achievements !== 'undefined' && !document.body.dataset.mysteryApi) Achievements.check();
            } else {
                message(`${res.entry.total}칸 중 ${res.entry.score}칸이 맞아요. 이대로 물으면 빠져나갈 구멍이 있어요.`);
            }
        });
        $('mc-memo-people').addEventListener('click', (e) => {
            const b = e.target.closest('[data-memo]');
            if (b) memo(Number(b.dataset.memo));
        });
        $('mc-memo-skip').addEventListener('click', () => memo(null));
        $('mc-hidden-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            const answer = $('mc-hidden-input').value.trim();
            if (!answer) return;
            const res = await act(() => Api.post(url('/hidden/answers'), { answer }), { finished: true });
            if (!res) return;
            $('mc-hidden-result').textContent = res.entry && res.entry.correct ? '' : '아직 아닌 것 같아요. 다시 생각해 보세요.';
            if (res.session.hidden && res.session.hidden.solved) $('mc-hidden-ending-title').focus();
        });
        $('mc-intro-toggle').addEventListener('click', () => {
            const open = $('mc-intro').hidden;
            $('mc-intro').hidden = !open;
            $('mc-intro-toggle').setAttribute('aria-expanded', String(open));
        });
        $('mc-restart').addEventListener('click', async () => {
            if (busy || !confirm('처음부터 다시 할까요? 지금까지의 대화와 수첩이 사라져요.')) return;
            busy = true;
            try {
                s = await Api.post(`${API}/cases/${caseId}/sessions?restart=true`);
                clearImages();
                cover(s.themeSlug);
                $('mc-clue-search').value = '';
                current = null;
                seen.clear();
                $('mc-slots').replaceChildren();
                // 새 판은 처음 들어온 것처럼: 시작 글 · 약도를 다시 펼친다 (접혀 있으면 약도도 같이 안 보인다)
                $('mc-intro').hidden = false;
                $('mc-intro-toggle').setAttribute('aria-expanded', 'true');
                render();
                window.scrollTo({ top: 0, behavior: 'smooth' });
            } catch (err) {
                message(err.message, true);
            } finally {
                busy = false;
            }
        });
    }

    function cover(slug) {
        const host = $('mc-hero-art');
        host.replaceChildren();
        const pic = (s.images || []).find((i) => i.reveal === 'COVER'); // 사건 표지 (V32)가 있으면 테마 표지 대신
        if (pic) {
            const own = new Image();
            own.alt = '';
            own.style.objectPosition = '50% 62%'; // 사건 표지는 가운데 (테마 표지의 오른쪽 위 기준 대신)
            keptSrc(pic).then((src) => { own.src = src; }).catch(() => own.remove());
            host.append(own);
            return;
        }
        if (!slug || !/^[a-z0-9-]+$/.test(slug)) return;
        const img = new Image();
        img.alt = '';
        img.src = `/img/${slug}.webp`;
        img.onerror = () => img.remove();
        host.append(img);
    }

    /** mystery.js 가 판을 받은 뒤 부른다 */
    function start(session, opts) {
        s = session;
        API = opts.api;
        caseId = opts.caseId;
        bind();
        seen.clear(); // 지난 대화는 본 것으로 (새 말 표시는 이번에 생긴 대화만)
        s.npcs.forEach((n) => seen.set(n.id, talks(n.id).length));
        seen.set('all', (s.broadcasts || []).length);
        $('mc').hidden = false;
        cover(s.themeSlug);
        $('mc-intro').hidden = s.log.length > 0;
        $('mc-intro-toggle').setAttribute('aria-expanded', String(s.log.length === 0));
        render();
    }

    return { start };
})();
