/**
 * 머더 미스터리 한 판 (/mystery/{caseId}, PLAN.md 6-5). mystery.html 을 채운다.
 * - 열면 판을 시작하거나 이어 한다 (POST /api/mystery/cases/{id}/sessions). 행동마다 서버가 바뀐 판 전체를 돌려주니
 *   화면은 늘 그 판 하나로 다시 그린다 (정답 · 안 들은 대사는 서버가 보내지 않는다)
 * - 직접 묻기: 친 말에 열쇠 낱말이 들어 있는 준비된 질문만 뜬다 (keywords.js, AI 없음)
 * - 수첩에 적기: 대화 한 줄을 적는다. 어떤 말이 증거인지는 화면이 모른다 (서버가 채점할 때 바꾼다)
 * - 걸린 시간: 화면이 잰다. 다른 탭을 보는 동안 멈추고, 30초마다 · 탭을 떠날 때 · 마지막 지목 전에 서버에 저장
 * 서버 글은 모두 textContent 로만 넣는다
 */
(() => {
    const $ = (id) => document.getElementById(id);
    const caseId = Number(document.body.dataset.caseId);
    // 관리자 체험이면 체험 API (관리자의 그림자 계정으로, 내 판과 분리)
    const API = document.body.dataset.mysteryApi || '/api/mystery';
    const SAVE_EVERY_MS = 30_000;
    const KIND_TEXT = {
        TRUE: { label: '진실', title: '사건의 진실에 닿았어요' },
        INSUFFICIENT: { label: '증거 부족', title: '범인은 맞혔지만, 증거가 모자랐어요' },
        WRONGFUL: { label: '누명', title: '다른 사람에게 누명을 씌웠어요' },
    };

    let s = null;          // 지금 판 (MysterySessionResponse)
    let npcId = null;      // 심문 중인 인물
    let busy = false;      // 행동 하나가 끝나기 전에는 다른 행동을 막는다

    function el(tag, cls, text) {
        const n = document.createElement(tag);
        if (cls) n.className = cls;
        if (text != null) n.textContent = text;
        return n;
    }

    const playing = () => s && s.status === 'PLAYING';
    const sessionUrl = (path = '') => `${API}/sessions/${s.sessionId}${path}`;

    function message(text, error = false) {
        const m = $('mys-message');
        m.textContent = text || '';
        m.classList.toggle('message-error', !!error);
    }

    // ---------------------------------------------------------------- 걸린 시간

    const Timer = (() => {
        let base = 0;       // 저장된(또는 멈췄을 때까지) 시간
        let runFrom = null; // 흐르기 시작한 때 (performance.now), 멈췄으면 null
        let saved = 0;      // 서버에 마지막으로 저장한 값

        const now = () => base + (runFrom == null ? 0 : performance.now() - runFrom);

        function sync() {
            const run = playing() && !document.hidden;
            if (run && runFrom == null) runFrom = performance.now();
            if (!run && runFrom != null) {
                base = now();
                runFrom = null;
            }
            draw();
        }

        function draw() {
            $('mys-timer').textContent = format(now());
        }

        /** 새 판 · 새로고침: 서버 값에서 다시. 행동 응답으로는 줄이지 않는다 */
        function reset(ms) {
            base = ms || 0;
            saved = base;
            runFrom = null;
            sync();
        }

        async function save() {
            if (!s || !playing()) return;
            const ms = Math.floor(now());
            if (ms <= saved) return;
            try {
                await Api.request('PUT', sessionUrl('/elapsed'), { elapsedMs: ms });
                saved = ms;
            } catch (e) {
                // 다음 저장 때 다시 (시간 저장이 실패해도 플레이는 이어 간다)
            }
        }

        setInterval(draw, 1000);
        setInterval(save, SAVE_EVERY_MS);
        document.addEventListener('visibilitychange', () => {
            sync();
            if (document.hidden) save();
        });
        window.addEventListener('pagehide', save);
        return { reset, sync, save, now };
    })();

    function format(ms) {
        const sec = Math.floor(ms / 1000);
        const h = Math.floor(sec / 3600);
        const mm = String(Math.floor((sec % 3600) / 60)).padStart(2, '0');
        const ss = String(sec % 60).padStart(2, '0');
        return h ? `${h}:${mm}:${ss}` : `${mm}:${ss}`;
    }

    // ---------------------------------------------------------------- 그리기

    function render() {
        $('mys-title').textContent = s.title;
        document.title = `${s.title} · 머더 미스터리`;
        $('mys-intro').replaceChildren(...s.intro.map((p) => el('p', '', p)));
        renderStages();
        renderLog();
        renderNotebook();
        renderEnding();
        $('mys-actions').hidden = !playing();
        $('mys-restart').hidden = !playing(); // 끝난 판은 엔딩의 '처음부터 다시'
        if (playing()) {
            renderReport();
            renderTalk();
            renderDeduce();
        }
        Timer.sync();
    }

    function renderStages() {
        $('mys-stages').replaceChildren(...s.stages.map((st) => {
            const here = st.stageNo === s.currentStage;
            const now = here && playing();
            const accused = here && s.status === 'FINISHED'; // 마지막 지목을 낸 단계 (맞았는지는 엔딩이 말한다)
            const state = st.solved ? 'is-solved' : now ? 'is-now' : accused ? 'is-accused' : 'is-locked';
            const li = el('li', `mys-stage ${state}`);
            const head = el('div', 'mys-stage-head');
            head.append(el('b', '', `${st.stageNo}단계`),
                el('span', '', st.solved ? `✓ ${st.title}` : now ? `지금 · ${st.title}` : accused ? `지목함 · ${st.title}` : `🔒 ${st.title}`));
            li.append(head);
            if (st.solved && st.conclusion.length) li.append(el('p', 'mys-stage-conclusion', st.conclusion.join(' · ')));
            if (now) li.setAttribute('aria-current', 'step');
            return li;
        }));
    }

    function renderLog() {
        const list = $('mys-log');
        list.replaceChildren(...s.log.map(logItem));
        $('mys-log-empty').hidden = s.log.length > 0;
        list.scrollTop = list.scrollHeight;
    }

    function logItem(e) {
        const li = el('li', `mys-entry mys-entry-${e.kind.toLowerCase()}`);
        li.dataset.id = e.id;
        if (e.kind === 'REPORT') {
            li.append(el('p', 'mys-entry-act', `📍 ${e.prompt} 살펴보기`));
            li.append(say(e.speaker, e.line));
        } else if (e.kind === 'QUESTION' || e.kind === 'EVIDENCE') {
            li.append(el('p', 'mys-entry-act', e.kind === 'QUESTION' ? `❓ ${e.speaker}에게: ${e.prompt}` : `🔎 ${e.speaker}에게 보여 줌: ${e.prompt}`));
            li.append(say(e.speaker, e.line));
            if (e.noted) {
                li.append(el('p', 'mys-noted', '✎ 수첩에 적음'));
            } else if (playing()) {
                const b = el('button', 'btn-text mys-note-btn', '✎ 수첩에 적기');
                b.type = 'button';
                b.dataset.note = e.id;
                li.append(b);
            }
        } else if (e.kind === 'DEDUCTION') {
            const verdict = e.correct == null ? '지목했어요' : e.correct ? '맞았어요' : '틀렸어요 · 다시 낼 수 있어요';
            li.classList.add(e.correct ? 'is-correct' : e.correct === false ? 'is-wrong' : 'is-final');
            li.append(el('p', 'mys-entry-act', `🧩 ${e.stageNo}단계 추리 「${e.prompt || ''}」 — ${verdict}`));
            if (e.line) li.append(say(e.speaker, e.line));
        }
        return li;
    }

    function say(speaker, line) {
        const p = el('p', 'mys-say');
        if (speaker) p.append(el('b', '', speaker), document.createTextNode(' '));
        p.append(document.createTextNode(line || '…'));
        return p;
    }

    function renderNotebook() {
        $('nb-clues').replaceChildren(...s.clues.map((c) => {
            const li = el('li', 'mys-note');
            li.append(el('b', '', c.name));
            if (c.location) li.append(el('span', 'mys-note-where', ` · ${c.location}`));
            li.append(el('p', '', c.body));
            return li;
        }));
        $('nb-clues-empty').hidden = s.clues.length > 0;
        $('nb-notes').replaceChildren(...s.notes.map((n) => {
            const li = el('li', 'mys-note');
            li.append(el('b', '', n.speaker || ''), el('p', '', `“${n.line || ''}”`));
            return li;
        }));
        $('nb-notes-empty').hidden = s.notes.length > 0;
        $('nb-npcs').replaceChildren(...s.npcs.map((n) => {
            const li = el('li');
            li.append(el('b', '', n.name));
            if (n.role) li.append(el('span', 'muted', ` · ${n.role}`));
            return li;
        }));
    }

    function renderEnding() {
        const box = $('mys-ending');
        if (s.status !== 'FINISHED' || !s.ending) {
            box.hidden = true;
            return;
        }
        const kind = KIND_TEXT[s.ending.kind] || { label: '', title: '' };
        box.className = `mys-ending is-${s.ending.kind.toLowerCase()}`;
        $('mys-ending-kind').textContent = kind.label;
        $('mys-ending-title').textContent = s.ending.title || kind.title;
        $('mys-ending-body').replaceChildren(...(s.ending.body || '').split(/\r?\n/).filter((p) => p.trim()).map((p) => el('p', '', p)));
        $('mys-ending-time').textContent = `걸린 시간 ${format(s.elapsedMs)}`;
        box.hidden = false;
    }

    // ---------------------------------------------------------------- 현장 보고

    function renderReport() {
        $('report-hint').textContent = s.locations.length
            ? `${s.reporterName}에게 살펴볼 곳을 알려 주세요.`
            : '지금 살펴볼 곳이 없어요.';
        $('report-places').replaceChildren(...s.locations.map((loc) => {
            const b = el('button', 'btn btn-secondary mys-chip', loc);
            b.type = 'button';
            b.dataset.place = loc;
            return b;
        }));
    }

    // ---------------------------------------------------------------- 심문

    function renderTalk() {
        if (npcId != null && !s.npcs.some((n) => n.id === npcId)) npcId = null;
        $('talk-npcs').replaceChildren(...s.npcs.map((n) => {
            const b = el('button', `btn btn-secondary mys-chip${n.id === npcId ? ' is-selected' : ''}`, n.name);
            b.type = 'button';
            b.dataset.npc = n.id;
            b.setAttribute('aria-pressed', String(n.id === npcId));
            return b;
        }));
        const npc = s.npcs.find((n) => n.id === npcId);
        $('talk-box').hidden = !npc;
        if (!npc) return;
        $('ask-who').textContent = npc.name;

        const select = $('show-select');
        const keep = select.value;
        const opts = [el('option', '', '보여 줄 것을 고르세요')];
        opts[0].value = '';
        s.clues.forEach((c) => opts.push(option(`c:${c.id}`, `단서 · ${c.name}`)));
        s.notes.forEach((n) => opts.push(option(`n:${n.id}`, `적은 말 · ${n.speaker || ''} “${short(n.line)}”`)));
        select.replaceChildren(...opts);
        if ([...select.options].some((o) => o.value === keep)) select.value = keep;
        $('show-submit').disabled = opts.length === 1;
    }

    function option(value, text) {
        const o = el('option', '', text);
        o.value = value;
        return o;
    }

    const short = (t, n = 24) => (t || '').length > n ? `${t.slice(0, n)}…` : (t || '');

    // 직접 묻기: 열쇠 낱말 자동완성 (방탈출 대화와 같은 방식)
    let suggestions = [];
    let active = -1;

    function updateSuggest() {
        const typed = $('ask-input').value;
        const list = $('ask-suggest');
        suggestions = Keywords.match(typed, s.questions);
        active = suggestions.length ? 0 : -1;
        const items = suggestions.map((q, i) => {
            const li = el('li', 'chat-suggest-item', q.text);
            li.id = `ask-opt-${i}`;
            li.setAttribute('role', 'option');
            li.setAttribute('aria-selected', String(i === active));
            li.dataset.index = i;
            return li;
        });
        if (Keywords.showEmpty(typed, suggestions)) items.push(Keywords.emptyItem('그 말로 물어볼 수 있는 게 없어요. 다른 낱말로 쳐 보세요.'));
        list.replaceChildren(...items);
        list.hidden = items.length === 0;
        $('ask-input').setAttribute('aria-expanded', String(!list.hidden));
        $('ask-input').setAttribute('aria-activedescendant', active >= 0 ? `ask-opt-${active}` : '');
    }

    function moveActive(d) {
        if (!suggestions.length) return;
        active = (active + d + suggestions.length) % suggestions.length;
        [...$('ask-suggest').children].forEach((li, i) => li.setAttribute('aria-selected', String(i === active)));
        $('ask-input').setAttribute('aria-activedescendant', `ask-opt-${active}`);
    }

    function closeSuggest() {
        $('ask-suggest').hidden = true;
        $('ask-input').setAttribute('aria-expanded', 'false');
        suggestions = [];
        active = -1;
    }

    // ---------------------------------------------------------------- 추리

    function currentStage() {
        return s.stages.find((st) => st.stageNo === s.currentStage);
    }

    const isFinal = (st) => st && st.stageNo === Math.max(...s.stages.map((x) => x.stageNo));

    function renderDeduce() {
        const st = currentStage();
        const form = $('deduce-form');
        if (!st) {
            form.hidden = true;
            return;
        }
        form.hidden = false;
        // 다른 행동(질문 · 보고)으로 다시 그려도 고르던 것은 남긴다. 단계가 바뀌면 비운다
        const keep = form.dataset.stage === String(st.stageNo)
            ? new Set([...form.querySelectorAll('input:checked')].map((i) => `${i.name}=${i.value}`)) : new Set();
        form.dataset.stage = st.stageNo;
        $('deduce-question').textContent = `${st.stageNo}단계 · ${st.title}${st.question ? ` — ${st.question}` : ''}`;
        $('deduce-options-label').textContent = st.multiple ? '고르기 (여럿 고를 수 있어요)' : '고르기 (하나)';
        $('deduce-options').replaceChildren(...st.options.map((o) =>
            choice(st.multiple ? 'checkbox' : 'radio', 'deduce-option', String(o.id), o.label)));

        const need = st.evidenceCount;
        $('deduce-evidence-box').hidden = need === 0;
        $('deduce-evidence-label').textContent = `증거 ${need}개 고르기 (수첩에서)`;
        const ev = [
            ...s.clues.map((c) => choice('checkbox', 'deduce-evidence', `c:${c.id}`, `단서 · ${c.name}`)),
            ...s.notes.map((n) => choice('checkbox', 'deduce-evidence', `n:${n.id}`, `적은 말 · ${n.speaker || ''} “${short(n.line, 40)}”`)),
        ];
        $('deduce-evidence').replaceChildren(...(ev.length ? ev : [el('p', 'hint', '수첩이 비어 있어요.')]));
        $('deduce-final').hidden = !isFinal(st);
        $('deduce-submit').textContent = isFinal(st) ? '범인 지목하기' : '추리 내기';
        form.querySelectorAll('input').forEach((i) => { i.checked = keep.has(`${i.name}=${i.value}`); });
        limitEvidence();
    }

    function choice(type, name, value, text) {
        const label = el('label', 'mys-choice');
        const input = el('input');
        input.type = type;
        input.name = name;
        input.value = value;
        label.append(input, el('span', '', text));
        return label;
    }

    /** 증거는 단계 수만큼만 고를 수 있게 */
    function limitEvidence() {
        const st = currentStage();
        if (!st) return;
        const boxes = [...document.querySelectorAll('input[name="deduce-evidence"]')];
        const picked = boxes.filter((b) => b.checked).length;
        boxes.forEach((b) => { b.disabled = !b.checked && picked >= st.evidenceCount; });
    }

    // ---------------------------------------------------------------- 행동

    async function act(fn) {
        if (busy || !playing()) return null;
        busy = true;
        message('');
        try {
            const res = await fn();
            s = res.session;
            render();
            return res;
        } catch (e) {
            if (e.code === 'MYSTERY_004' || e.code === 'MYSTERY_003') {
                await load(false); // 다른 탭에서 끝냈거나 새로 시작한 판
            }
            message(e.message, true);
            return null;
        } finally {
            busy = false;
        }
    }

    $('report-places').addEventListener('click', async (e) => {
        const b = e.target.closest('[data-place]');
        if (!b) return;
        const before = s.clues.length;
        const res = await act(() => Api.post(sessionUrl('/reports'), { location: b.dataset.place }));
        if (res && s.clues.length > before) Toast.show('수첩에 새 단서가 들어왔어요');
    });

    $('talk-npcs').addEventListener('click', (e) => {
        const b = e.target.closest('[data-npc]');
        if (!b) return;
        npcId = Number(b.dataset.npc);
        renderTalk();
        $('ask-input').focus();
    });

    async function ask(q) {
        closeSuggest();
        if (!q || npcId == null) return;
        const res = await act(() => Api.post(sessionUrl('/questions'), { npcId, questionId: q.id }));
        if (res) $('ask-input').value = '';
    }

    $('ask-input').addEventListener('input', updateSuggest);
    $('ask-input').addEventListener('keydown', (e) => {
        if (e.key === 'ArrowDown') { e.preventDefault(); moveActive(1); }
        else if (e.key === 'ArrowUp') { e.preventDefault(); moveActive(-1); }
        else if (e.key === 'Escape') closeSuggest();
        else if (e.key === 'Enter') {
            e.preventDefault();
            if (active >= 0) ask(suggestions[active]);
        }
    });
    $('ask-input').addEventListener('blur', () => setTimeout(closeSuggest, 150));
    $('ask-suggest').addEventListener('mousedown', (e) => {
        const li = e.target.closest('[data-index]');
        if (!li) return;
        e.preventDefault();
        ask(suggestions[Number(li.dataset.index)]);
    });
    $('ask-form').addEventListener('submit', (e) => e.preventDefault());

    $('show-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const v = $('show-select').value;
        if (!v || npcId == null) {
            message('보여 줄 것을 골라 주세요.', true);
            return;
        }
        const [type, id] = v.split(':');
        const body = { npcId, clueId: type === 'c' ? Number(id) : null, noteId: type === 'n' ? Number(id) : null };
        const res = await act(() => Api.post(sessionUrl('/evidence'), body));
        if (res) $('show-select').value = '';
    });

    $('mys-log').addEventListener('click', async (e) => {
        const b = e.target.closest('[data-note]');
        if (!b) return;
        const res = await act(() => Api.post(sessionUrl('/notes'), { eventId: Number(b.dataset.note) }));
        if (res) Toast.show('수첩에 적었어요');
    });

    $('deduce-evidence').addEventListener('change', limitEvidence);

    $('deduce-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        const st = currentStage();
        if (!st) return;
        const optionIds = [...document.querySelectorAll('input[name="deduce-option"]:checked')].map((i) => Number(i.value));
        const evidence = [...document.querySelectorAll('input[name="deduce-evidence"]:checked')].map((i) => i.value);
        if (!optionIds.length) {
            message('고를 것을 골라 주세요.', true);
            return;
        }
        if (evidence.length !== st.evidenceCount) {
            message(`증거를 ${st.evidenceCount}개 골라 주세요.`, true);
            return;
        }
        const final = isFinal(st);
        if (final && !confirm('범인 지목은 한 번만 할 수 있어요. 이대로 낼까요?')) return;
        if (final) await Timer.save(); // 엔딩에 걸린 시간이 맞게 나오도록 먼저 저장
        const body = {
            optionIds,
            clueIds: evidence.filter((v) => v.startsWith('c:')).map((v) => Number(v.slice(2))),
            noteIds: evidence.filter((v) => v.startsWith('n:')).map((v) => Number(v.slice(2))),
        };
        const res = await act(() => Api.post(sessionUrl('/deductions'), body));
        if (!res || final) {
            if (res) $('mys-ending').scrollIntoView({ behavior: 'smooth', block: 'start' });
            return;
        }
        if (res.entry && res.entry.correct) {
            Toast.show(`${st.stageNo}단계 추리가 맞았어요. 다음 단계가 열렸어요`);
        } else {
            message('틀렸어요. 벌점 없이 다시 낼 수 있어요.', true);
        }
    });

    // 탭 (현장 보고 · 심문 · 추리)
    const tabs = ['report', 'talk', 'deduce'];
    function selectTab(name, focus) {
        tabs.forEach((t) => {
            const on = t === name;
            $(`tab-${t}`).setAttribute('aria-selected', String(on));
            $(`tab-${t}`).tabIndex = on ? 0 : -1;
            $(`pane-${t}`).hidden = !on;
        });
        if (focus) $(`tab-${name}`).focus();
        message('');
    }
    tabs.forEach((t) => $(`tab-${t}`).addEventListener('click', () => selectTab(t)));
    document.querySelector('.mys-tabs').addEventListener('keydown', (e) => {
        const i = tabs.findIndex((t) => $(`tab-${t}`).getAttribute('aria-selected') === 'true');
        if (e.key === 'ArrowRight') selectTab(tabs[(i + 1) % tabs.length], true);
        if (e.key === 'ArrowLeft') selectTab(tabs[(i + tabs.length - 1) % tabs.length], true);
    });

    // 사건 개요 펼치기
    function showIntro(open) {
        $('mys-intro').hidden = !open;
        $('mys-intro-toggle').setAttribute('aria-expanded', String(open));
    }
    $('mys-intro-toggle').addEventListener('click', () => showIntro($('mys-intro').hidden));

    // 처음부터
    async function restart() {
        if (!confirm('지금까지의 기록을 지우고 처음부터 시작할까요?')) return;
        await load(true);
    }
    $('mys-restart').addEventListener('click', restart);
    $('mys-again').addEventListener('click', restart);

    // ---------------------------------------------------------------- 시작

    async function load(restartGame) {
        try {
            s = await Api.post(`${API}/cases/${caseId}/sessions${restartGame ? '?restart=true' : ''}`);
            npcId = null;
            $('deduce-form').dataset.stage = ''; // 지난 판에서 고르던 것을 남기지 않게
            $('mys-error').hidden = true;
            $('mys').hidden = false;
            render();
            Timer.reset(s.elapsedMs);
            showIntro(s.log.length === 0);
            if (restartGame) {
                selectTab('report');
                window.scrollTo({ top: 0, behavior: 'smooth' });
            }
        } catch (e) {
            $('mys').hidden = true;
            $('mys-error').textContent = e.message;
            $('mys-error').hidden = false;
        }
    }

    (async () => {
        const me = await Api.me();
        if (!me) {
            location.replace('/login');
            return;
        }
        if (!Number.isFinite(caseId)) {
            $('mys-error').textContent = '사건을 찾을 수 없어요.';
            $('mys-error').hidden = false;
        } else {
            await load(false);
        }
        $('mys-loading').hidden = true;
    })();
})();
