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
        renderIntro();
        cover($('mys-hero-art'), s.themeSlug);
        $('mys-map').hidden = s.themeSlug !== 'dark-lighthouse';
        $('mys-rule-report').textContent = `📍 ${s.reporterName}의 현장 보고는 언제나 사실이에요.`;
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

    // ---------------------------------------------------------------- 테마 표지 · 엔딩 장면

    /** 테마 표지 이미지 (/img/{slug}.webp, 좁은 화면은 -mobile). 없거나 못 불러오면 그러데이션만 남긴다 */
    function cover(container, slug) {
        if (!slug || !/^[a-z0-9-]+$/.test(slug)) {
            container.replaceChildren();
            container.dataset.slug = '';
            return;
        }
        if (container.dataset.slug === slug) return; // 다시 그릴 때마다 새로 받지 않게
        container.dataset.slug = slug;
        const img = new Image();
        img.alt = '';
        img.srcset = `/img/${slug}-mobile.webp 960w, /img/${slug}.webp 1942w`;
        img.sizes = '(max-width: 960px) 100vw, 1100px';
        img.src = `/img/${slug}.webp`;
        img.addEventListener('error', () => img.remove(), { once: true });
        container.replaceChildren(img);
    }

    const calm = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    /** 막 지목했을 때만: 엔딩 장면과 글을 짧게 차례로 보여 준다. 건너뛰기 · 동작 줄이기면 바로 다 */
    function playEnding() {
        const box = $('mys-ending');
        if (calm()) return;
        box.querySelectorAll('.mys-ending-body p').forEach((p, i) => p.style.setProperty('--d', `${0.9 + i * 0.7}s`));
        box.classList.add('is-animating');
        $('mys-ending-skip').hidden = false;
        const last = box.querySelector('.mys-ending-body p:last-child');
        const done = () => skipEnding();
        if (last) last.addEventListener('animationend', done, { once: true });
        else setTimeout(done, 2000);
    }

    function skipEnding() {
        $('mys-ending').classList.remove('is-animating');
        $('mys-ending-skip').hidden = true;
    }

    $('mys-ending-skip').addEventListener('click', () => {
        skipEnding();
        $('mys-ending').focus({ preventScroll: true });
    });

    /**
     * 사건 개요: '인물이름: 말' 줄은 무전 교신 말풍선으로, 나머지는 설명 문단으로 (사건 글 형식은 그대로).
     * 맨 끝에 놀이 규칙 (현장 보고 = 사실, 인물의 말 = 진술)
     */
    function renderIntro() {
        const names = new Set([...s.npcs.map((n) => n.name), s.reporterName]);
        const parts = s.intro.map((line) => {
            const m = /^([^:：]{1,12})\s*[:：]\s*(.+)$/.exec(line.trim());
            if (m && names.has(m[1].trim())) {
                const box = el('div', 'mys-radio');
                box.append(el('span', 'mys-radio-mark', '📻 교신'), say(m[1].trim(), m[2]));
                return box;
            }
            return el('p', 'mys-intro-text', line);
        });
        const rules = el('ul', 'mys-rules');
        rules.append(el('li', '', `📍 ${s.reporterName}의 현장 보고는 언제나 사실이에요.`),
            el('li', '', '💬 인물의 말(진술)은 거짓일 수 있어요. 수첩에 적어 두고 다른 증거와 맞춰 보세요.'));
        $('mys-intro').replaceChildren(...parts, rules);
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
        list.replaceChildren(...s.log.map((e, i) => logItem(e, i)));
        $('mys-log-empty').hidden = s.log.length > 0;
        list.scrollTop = list.scrollHeight;
    }

    const isTalk = (e) => e.kind === 'QUESTION' || e.kind === 'EVIDENCE';

    /**
     * 기록 한 줄. 대화는 앞의 기록과 비교해 표시만 한다 (거짓말인지는 알리지 않는다):
     * - 같은 질문에 앞서와 다른 대답 → '대답이 달라졌어요'
     * - 따로 할 말이 없는 기본 말(plain)은 흐리게, 같은 인물이 이미 한 말이면 '앞서와 같은 대답' 으로 짧게
     */
    function logItem(e, index = s.log.length) {
        const li = el('li', `mys-entry mys-entry-${e.kind.toLowerCase()}`);
        li.dataset.id = e.id;
        if (e.kind === 'REPORT') {
            li.append(el('p', 'mys-entry-act', `📍 ${e.prompt} 살펴보기`));
            li.append(say(e.speaker, e.line, 'report'));
        } else if (isTalk(e)) {
            li.dataset.speaker = e.speaker || '';
            const before = s.log.slice(0, index).filter((x) => isTalk(x) && x.speaker === e.speaker);
            const act = el('p', 'mys-entry-act', e.kind === 'QUESTION' ? `❓ ${e.speaker}에게: ${e.prompt}` : `🔎 ${e.speaker}에게 보여 줌: ${e.prompt}`);
            const asked = e.kind === 'QUESTION' ? before.filter((x) => x.kind === 'QUESTION' && x.prompt === e.prompt).pop() : null;
            if (asked && asked.line !== e.line) act.append(' ', el('span', 'mys-tag is-changed', '대답이 달라졌어요'));
            li.append(act);
            if (e.plain) {
                li.classList.add('is-plain');
                if (before.some((x) => x.line === e.line)) {
                    li.classList.add('is-repeat');
                    const p = say(e.speaker, '앞서와 같은 대답 (따로 할 말이 없는 것 같아요)', 'talk');
                    p.classList.add('mys-repeat');
                    li.append(p);
                } else {
                    li.append(say(e.speaker, e.line, 'talk'));
                }
            } else {
                li.append(say(e.speaker, e.line, 'talk'));
            }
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

    /**
     * 인물 표식: 이름 첫 글자 동그라미. 인물 순서마다 다른 테두리 색(is-c0~5)이지만 색은 보조이고
     * 늘 이름 글자와 함께 나온다 (색을 못 봐도 화자가 구분된다). 모르는 이름이면 중립 표식
     */
    function avatar(name) {
        const i = s ? s.npcs.findIndex((n) => n.name === name) : -1;
        const a = el('span', `mys-ava${i >= 0 ? ` is-c${i % 6}` : ''}`, (name || '?').trim().charAt(0));
        a.setAttribute('aria-hidden', 'true');
        return a;
    }

    /** 기록 종류 글자 표식 (색이 아니라 글로): 현장 보고는 사실, 인물의 말은 진술 */
    const SAY_TAG = { report: '현장 보고 · 사실', talk: '진술' };

    function say(speaker, line, kind) {
        const p = el('p', `mys-say${kind ? ` is-${kind}` : ''}`);
        if (speaker) {
            const who = el('span', 'mys-who');
            who.append(avatar(speaker), el('b', '', speaker));
            if (kind && SAY_TAG[kind]) who.append(el('span', 'mys-kind', SAY_TAG[kind]));
            p.append(who);
        }
        p.append(el('span', 'mys-line', line || '…'));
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
            const who = el('span', 'mys-who');
            who.append(avatar(n.speaker), el('b', '', n.speaker || ''), el('span', 'mys-kind', SAY_TAG.talk));
            li.append(who, el('p', '', `“${n.line || ''}”`));
            return li;
        }));
        $('nb-notes-empty').hidden = s.notes.length > 0;
        $('nb-npcs').replaceChildren(...s.npcs.map((n) => {
            const li = el('li', 'mys-person');
            li.append(avatar(n.name), el('b', '', n.name));
            if (n.name === s.reporterName) li.append(el('span', 'mys-kind', '현장 보고'));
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
        const animating = box.classList.contains('is-animating');
        box.className = `mys-ending is-${s.ending.kind.toLowerCase()}${animating ? ' is-animating' : ''}`;
        cover($('mys-ending-scene'), s.themeSlug);
        // 마지막 단계부터 시작한 판 · 재도전한 판은 앞에 붙인다 (예: '3단계부터 · 재도전 · 진실')
        $('mys-ending-kind').textContent = [s.startStage > 1 ? `${s.startStage}단계부터` : null,
            s.ending.retried ? '재도전' : null, kind.label].filter(Boolean).join(' · ');
        $('mys-retry').hidden = !s.ending.canRetry;
        $('mys-retry-hint').hidden = !s.ending.canRetry;
        // 재도전할 수 있으면 그게 먼저 (처음부터 다시는 버금 버튼으로)
        $('mys-again').className = `btn ${s.ending.canRetry ? 'btn-secondary' : 'btn-primary'}`;
        $('mys-ending-title').textContent = s.ending.title || kind.title;
        $('mys-ending-body').replaceChildren(...(s.ending.body || '').split(/\r?\n/).filter((p) => p.trim()).map((p) => el('p', '', p)));
        renderVerdicts(s.ending);
        loadCollection();
        $('mys-ending-time').textContent = `걸린 시간 ${format(s.elapsedMs)}`;
        box.hidden = false;
    }

    // 엔딩 모음: 엔딩이 바뀔 때만 다시 받는다 (같은 판을 다시 그릴 때마다 부르지 않게)
    let collectionKey = '';

    async function loadCollection() {
        const key = `${s.sessionId}:${s.ending.kind}:${s.ending.title}:${s.ending.retried}`;
        if (key === collectionKey) return;
        collectionKey = key;
        try {
            const c = await Api.request('GET', `${API}/cases/${caseId}/endings`);
            if (collectionKey === key) renderCollection(c);
        } catch (e) {
            $('mys-collection').hidden = true; // 모음은 덤이라 못 받아도 엔딩은 그대로
            collectionKey = '';
        }
    }

    // ---------------------------------------------------------------- 결과 공유

    let lastCollection = null; // 공유 문구의 '엔딩 n / 전체' (못 받았으면 빼고 만든다)

    /**
     * 공유 문구: 사건 제목 · 결과 종류(재도전 표시) · 걸린 시간 · 엔딩 수 · 방탈출 목록 주소.
     * 범인 · 증거 · 엔딩 제목은 넣지 않는다 (다른 사람에게 답의 실마리가 되므로). 주소는 사건이 아니라 목록 (공개 전 사건 주소가 퍼지지 않게)
     */
    function shareText() {
        const kind = (KIND_TEXT[s.ending.kind] || {}).label || '';
        const tags = [s.startStage > 1 ? `${s.startStage}단계부터` : null, s.ending.retried ? '재도전' : null].filter(Boolean);
        const parts = [`결과: ${kind}${tags.length ? ` (${tags.join(' · ')})` : ''}`, `걸린 시간 ${format(s.elapsedMs)}`];
        if (lastCollection && lastCollection.total) parts.push(`엔딩 ${lastCollection.collected} / ${lastCollection.total}`);
        return `${s.title} · 머더 미스터리\n${parts.join(' · ')}\n${location.origin}/escape`;
    }

    async function copyText(text) {
        try {
            await navigator.clipboard.writeText(text);
            return true;
        } catch (e) {
            // 클립보드 권한이 없을 때: 숨긴 입력칸으로 복사
            const ta = el('textarea');
            ta.value = text;
            ta.setAttribute('readonly', '');
            ta.style.cssText = 'position:fixed;top:-1000px;opacity:0';
            document.body.append(ta);
            ta.select();
            let ok = false;
            try { ok = document.execCommand('copy'); } catch (err) { ok = false; }
            ta.remove();
            return ok;
        }
    }

    $('mys-copy').addEventListener('click', async () => {
        if (!s || !s.ending) return;
        Toast.show(await copyText(shareText()) ? '결과를 복사했어요 (범인 · 증거는 빼고)' : '복사하지 못했어요. 다시 눌러 주세요.');
    });

    $('mys-share').hidden = typeof navigator.share !== 'function';
    $('mys-share').addEventListener('click', async () => {
        if (!s || !s.ending) return;
        try {
            await navigator.share({ title: s.title, text: shareText() });
        } catch (e) {
            // 공유 창을 닫은 것 — 알릴 것 없음
        }
    });

    const lastStageNo = () => Math.max(...s.stages.map((x) => x.stageNo));

    function renderCollection(c) {
        lastCollection = c;
        // 진실을 본 적이 있으면 '마지막 단계부터 다시' (재도전할 수 있는 판이면 그게 먼저라 감춘다)
        const sawTruth = !!(c && c.endings && c.endings.some((e) => e.kind === 'TRUE' && e.got));
        $('mys-final-start').hidden = !sawTruth || !!(s.ending && s.ending.canRetry);
        $('mys-final-start').textContent = `${lastStageNo()}단계부터 다시`;
        const box = $('mys-collection');
        if (!c || !c.total) {
            box.hidden = true;
            return;
        }
        $('mys-collection-count').textContent = `${c.collected} / ${c.total}`;
        $('mys-collection-list').replaceChildren(...c.endings.map((e) => {
            const li = el('li', `mys-collect${e.got ? ' is-got' : ''}`);
            li.append(el('span', 'mys-collect-kind', (KIND_TEXT[e.kind] || {}).label || e.kind),
                el('b', 'mys-collect-title', e.got ? e.title : '???'));
            if (e.got && s.ending && e.kind === s.ending.kind && e.title === s.ending.title) li.append(el('span', 'mys-tag is-changed', '이번 엔딩'));
            if (e.retryOnly) li.append(el('span', 'mys-tag', '재도전'));
            return li;
        }));
        const left = c.total - c.collected;
        $('mys-collection-hint').textContent = left > 0
            ? `아직 못 본 엔딩이 ${left}개 있어요. 처음부터 다시 해서 다른 결말을 찾아보세요.`
            : '모든 엔딩을 모았어요.';
        box.hidden = false;
    }

    /** 범인을 맞혔을 때 낸 증거마다 인정됐는지. 증거 부족이면 무엇이 모자랐는지 한 줄 */
    function renderVerdicts(ending) {
        const list = ending.evidence || [];
        $('mys-ending-evidence').hidden = list.length === 0;
        $('mys-ending-verdicts').replaceChildren(...list.map((v) => {
            const li = el('li', v.accepted ? 'is-accepted' : 'is-rejected');
            li.append(el('span', 'mys-verdict-mark', v.accepted ? '✓ 인정' : '✗ 인정 안 됨'), el('span', '', v.label));
            return li;
        }));
        const rejected = list.filter((v) => !v.accepted).length;
        $('mys-ending-advice').textContent = ending.kind === 'INSUFFICIENT' && rejected
            ? `증거 ${rejected}개가 범행을 뒷받침하지 못했어요. 이 사람만 할 수 있었던 일, 또는 범인만 알 수 있었던 사실을 보여 주는 증거가 필요해요.`
            : '';
    }

    // ---------------------------------------------------------------- 현장 보고

    // 살펴볼 곳의 상태 (서버가 계산한다. 남은 단서 수는 모른다)
    const PLACE_TEXT = { UNVISITED: '안 살펴봄', MORE: '더 볼 게 있어요', DONE: '다 살펴봄' };

    function renderReport() {
        const places = s.places || s.locations.map((name) => ({ name, state: 'UNVISITED', fresh: false }));
        $('report-hint').textContent = places.length
            ? `${s.reporterName}에게 살펴볼 곳을 알려 주세요. 한 곳을 여러 번 살펴야 할 때도 있어요.`
            : '지금 살펴볼 곳이 없어요.';
        $('report-places').replaceChildren(...places.map((p) => {
            const b = el('button', `btn btn-secondary mys-chip mys-place is-${p.state.toLowerCase()}${p.fresh ? ' is-fresh' : ''}`);
            b.type = 'button';
            b.dataset.place = p.name;
            b.append(el('span', 'mys-place-name', p.name),
                el('small', 'mys-place-state', p.fresh ? '새로 열림' : PLACE_TEXT[p.state] || ''));
            return b;
        }));
        $('tab-report-new').hidden = !places.some((p) => p.fresh);
    }

    /** 단계를 맞혔을 때: 결과와 새로 열린 곳 (다른 알림과 섞이지 않게 따로) */
    function stageNotice(stageNo) {
        const fresh = (s.places || []).filter((p) => p.fresh).map((p) => p.name);
        $('mys-notice-text').textContent = `${stageNo}단계 추리가 맞았어요. 다음 단계가 열렸어요.`
            + (fresh.length ? ` 새로 살펴볼 곳: ${fresh.join(', ')}` : '');
        $('mys-notice-go').hidden = fresh.length === 0;
        $('mys-notice').hidden = false;
    }

    $('mys-notice-close').addEventListener('click', () => { $('mys-notice').hidden = true; });
    $('mys-notice-go').addEventListener('click', () => {
        $('mys-notice').hidden = true;
        selectTab('report', true);
        $('mys-actions').scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    });

    // ---------------------------------------------------------------- 심문

    function renderTalk() {
        if (npcId != null && !s.npcs.some((n) => n.id === npcId)) npcId = null;
        $('talk-npcs').replaceChildren(...s.npcs.map((n) => {
            const b = el('button', `btn btn-secondary mys-chip mys-npc-chip${n.id === npcId ? ' is-selected' : ''}`);
            b.append(avatar(n.name), el('span', '', n.name));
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
        // 이 인물에게 이미 보여 준 것은 '보여 줌' (마지막 반응이 기본 말이었으면 '반응 없음'도)
        const shownMark = (label) => {
            const last = talkedTo(npc, 'EVIDENCE', label);
            return last ? (last.plain ? ' · 보여 줌, 반응 없음' : ' · 보여 줌') : '';
        };
        s.clues.forEach((c) => opts.push(option(`c:${c.id}`, `단서 · ${c.name}${shownMark(c.name)}`)));
        s.notes.forEach((n) => opts.push(option(`n:${n.id}`, `적은 말 · ${n.speaker || ''} “${short(n.line)}”${shownMark(n.line)}`)));
        select.replaceChildren(...opts);
        if ([...select.options].some((o) => o.value === keep)) select.value = keep;
        $('show-submit').disabled = opts.length === 1;
        showPreview();

        const talks = s.log.filter((x) => isTalk(x) && x.speaker === npc.name);
        const qn = new Set(talks.filter((x) => x.kind === 'QUESTION').map((x) => x.prompt)).size;
        const en = new Set(talks.filter((x) => x.kind === 'EVIDENCE').map((x) => x.prompt)).size;
        $('talk-history').hidden = talks.length === 0;
        $('talk-history-text').textContent = `${npc.name}에게 물어본 질문 ${qn}개 · 보여 준 것 ${en}개`;
    }

    /** 이 인물과의 그 대화 중 마지막 기록 (kind QUESTION: prompt = 질문, EVIDENCE: prompt = 보여 준 것). 없으면 undefined */
    function talkedTo(npc, kind, prompt) {
        return s.log.filter((x) => x.kind === kind && x.speaker === npc.name && x.prompt === prompt).pop();
    }

    // 이 인물과 나눈 말을 교신 기록에서 강조해 보여 준다 (다음에 다시 그릴 때 풀린다)
    $('talk-history-go').addEventListener('click', () => {
        const npc = s.npcs.find((n) => n.id === npcId);
        if (!npc) return;
        const list = $('mys-log');
        const mine = [...list.children].filter((li) => li.dataset.speaker === npc.name);
        [...list.children].forEach((li) => li.classList.toggle('is-focus', mine.includes(li)));
        if (!mine.length) return;
        const target = mine[mine.length - 1];
        list.scrollTop += target.getBoundingClientRect().top - list.getBoundingClientRect().top - 8;
        list.closest('.mys-panel').scrollIntoView({ behavior: 'smooth', block: 'start' });
    });

    /** 수첩 항목('c:단서id' / 'n:메모id')의 전체 내용 { title, body } */
    function evidenceInfo(value) {
        const [type, raw] = String(value || '').split(':');
        const id = Number(raw);
        if (type === 'c') {
            const c = s.clues.find((x) => x.id === id);
            return c && { title: `단서 · ${c.name}${c.location ? ` (${c.location})` : ''}`, body: c.body };
        }
        if (type === 'n') {
            const n = s.notes.find((x) => x.id === id);
            return n && { title: `적은 말 · ${n.speaker || ''}`, body: `“${n.line || ''}”` };
        }
        if (type === 'p') { // 모순 묶음 'p:a+b'
            const [a, b] = String(raw).split('+').map(Number).map((nid) => s.notes.find((x) => x.id === nid));
            return a && b && { title: `모순 · ${a.speaker || ''}`, body: `“${a.line || ''}”\n↔ “${b.line || ''}”` };
        }
        return null;
    }

    function infoBlock(info) {
        const frag = document.createDocumentFragment();
        frag.append(el('b', '', info.title));
        (info.body || '').split(/\r?\n/).forEach((line) => frag.append(el('p', '', line)));
        return frag;
    }

    function showPreview() {
        const box = $('show-preview');
        const info = evidenceInfo($('show-select').value);
        box.hidden = !info;
        box.replaceChildren(...(info ? [infoBlock(info)] : []));
    }

    $('show-select').addEventListener('change', showPreview);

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
        // 한 글자 낱말('비')은 낱말 그대로이거나 조사만 붙었을 때만 (비밀 · 예비 에 날씨 질문이 뜨지 않게)
        suggestions = Keywords.match(typed, s.questions, { strictShort: true });
        active = suggestions.length ? 0 : -1;
        const npc = s.npcs.find((n) => n.id === npcId);
        const items = suggestions.map((q, i) => {
            const li = el('li', 'chat-suggest-item', q.text);
            // 이미 물어본 질문 (단계가 바뀌면 대답이 달라질 수 있어 다시 물을 수는 있다)
            if (npc && talkedTo(npc, 'QUESTION', q.text)) li.append(' ', el('span', 'mys-tag', '물어봄'));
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
        const same = form.dataset.stage === String(st.stageNo);
        if (!same) pairs = []; // 묶음은 그 단계에서만
        const keep = same
            ? new Set([...form.querySelectorAll('input:checked')].map((i) => `${i.name}=${i.value}`)) : new Set();
        const opened = same
            ? new Set([...form.querySelectorAll('.mys-ev details[open]')].map((d) => d.closest('.mys-ev').querySelector('input').value))
            : new Set();
        form.dataset.stage = st.stageNo;
        $('deduce-question').textContent = `${st.stageNo}단계 · ${st.title}${st.question ? ` — ${st.question}` : ''}`;
        $('deduce-options-label').textContent = st.multiple ? '고르기 (여럿 고를 수 있어요)' : '고르기 (하나)';
        $('deduce-options').replaceChildren(...st.options.map((o) =>
            choice(st.multiple ? 'checkbox' : 'radio', 'deduce-option', String(o.id), o.label)));

        const need = st.evidenceCount;
        $('deduce-evidence-box').hidden = need === 0;
        $('deduce-evidence-label').textContent = `증거 ${need}개 고르기 (수첩에서)`;
        // 고르는 줄은 짧게, 전체 내용은 '내용 보기' 로 펼친다 (펼쳐도 고른 것은 바뀌지 않는다)
        const ev = [
            ...s.clues.map((c) => evidenceChoice(`c:${c.id}`, `단서 · ${c.name}`)),
            ...s.notes.map((n) => evidenceChoice(`n:${n.id}`, `적은 말 · ${n.speaker || ''} “${short(n.line, 40)}”`)),
            ...pairs.map(([a, b]) => pairChoice(a, b)),
        ];
        $('deduce-evidence').replaceChildren(...(ev.length ? ev : [el('p', 'hint', '수첩이 비어 있어요.')]));
        $('deduce-final').hidden = !isFinal(st);
        $('deduce-final-warn').textContent = s.retried
            ? '⚠ 재도전 중이에요. 이번 지목이 정말 마지막이에요.'
            : '⚠ 마지막 지목은 한 번만 할 수 있어요. 증거 부족이면 한 번 더 할 수 있어요.';
        $('deduce-confirm-warn').textContent = s.retried
            ? '재도전한 지목이라 이번이 마지막이에요. 내면 바로 엔딩이에요.'
            : '지목은 한 번만 할 수 있고, 내면 바로 엔딩이에요.';
        $('deduce-submit').textContent = isFinal(st) ? '범인 지목하기' : '추리 내기';
        form.querySelectorAll('input').forEach((i) => { i.checked = keep.has(`${i.name}=${i.value}`); });
        form.querySelectorAll('.mys-ev').forEach((b) => {
            if (opened.has(b.querySelector('input').value)) b.querySelector('details').open = true;
        });
        renderPairBox();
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

    /** 증거 고르기 한 줄 + 펼쳐 보는 전체 내용 (details 는 label 밖이라 눌러도 체크가 바뀌지 않는다) */
    function evidenceChoice(value, text) {
        const box = el('div', 'mys-ev');
        const more = el('details', 'mys-ev-more');
        more.append(el('summary', '', '내용 보기'));
        const info = evidenceInfo(value);
        const body = el('div', 'mys-ev-body');
        if (info) body.append(infoBlock(info));
        more.append(body);
        box.append(choice('checkbox', 'deduce-evidence', value, text), more);
        return box;
    }

    // ---------------------------------------------------------------- 모순 묶기 (같은 인물의 적은 말 두 개 = 증거 한 칸)

    let pairs = []; // [[메모 id, 메모 id]] — 이 화면에서만 (서버는 낼 때 묶음을 받는다)

    /** 묶음 한 칸: 고르는 줄 + 내용 보기 + 풀기 (새로 묶으면 바로 골라 둔다) */
    function pairChoice(a, b) {
        const na = s.notes.find((x) => x.id === a);
        const nb = s.notes.find((x) => x.id === b);
        const box = evidenceChoice(`p:${a}+${b}`, `모순 · ${na ? na.speaker : ''} “${short(na && na.line, 18)}” ↔ “${short(nb && nb.line, 18)}”`);
        box.classList.add('is-pair');
        const undo = el('button', 'btn-text mys-pair-undo', '풀기');
        undo.type = 'button';
        undo.dataset.unpair = `${a}+${b}`;
        box.append(undo);
        return box;
    }

    /** 같은 인물의 말이 둘 이상일 때만 묶기 칸. 두 번째 칸은 첫 번째 말과 같은 인물의 다른 말만 */
    function renderPairBox() {
        const bySpeaker = {};
        s.notes.forEach((n) => { (bySpeaker[n.speaker] = bySpeaker[n.speaker] || []).push(n); });
        const candidates = s.notes.filter((n) => bySpeaker[n.speaker].length >= 2);
        $('pair-box').hidden = candidates.length === 0;
        if (!candidates.length) return;
        const selA = $('pair-a');
        const keepA = selA.value;
        selA.replaceChildren(...candidates.map((n) => option(String(n.id), `${n.speaker} “${short(n.line, 20)}”`)));
        if ([...selA.options].some((o) => o.value === keepA)) selA.value = keepA;
        fillPairB();
    }

    function fillPairB() {
        const a = s.notes.find((n) => n.id === Number($('pair-a').value));
        const selB = $('pair-b');
        const keepB = selB.value;
        const others = a ? s.notes.filter((n) => n.speaker === a.speaker && n.id !== a.id) : [];
        selB.replaceChildren(...others.map((n) => option(String(n.id), `${n.speaker} “${short(n.line, 20)}”`)));
        if ([...selB.options].some((o) => o.value === keepB)) selB.value = keepB;
        $('pair-add').disabled = others.length === 0;
    }

    $('pair-a').addEventListener('change', fillPairB);

    $('pair-add').addEventListener('click', () => {
        const a = Number($('pair-a').value);
        const b = Number($('pair-b').value);
        if (!a || !b || a === b) return;
        const key = [a, b].sort((x, y) => x - y);
        if (pairs.some((p) => p[0] === key[0] && p[1] === key[1])) {
            message('이미 묶은 말이에요.', true);
            return;
        }
        pairs.push(key);
        const kept = new Set([...document.querySelectorAll('input[name="deduce-evidence"]:checked')].map((i) => i.value));
        renderDeduce();
        // 새 묶음은 자리가 있으면 바로 골라 둔다
        const st = currentStage();
        const input = document.querySelector(`input[name="deduce-evidence"][value="p:${key[0]}+${key[1]}"]`);
        if (input && st && kept.size < st.evidenceCount) input.checked = true;
        limitEvidence();
        message('');
    });

    $('deduce-evidence').addEventListener('click', (e) => {
        const b = e.target.closest('[data-unpair]');
        if (!b) return;
        pairs = pairs.filter((p) => `${p[0]}+${p[1]}` !== b.dataset.unpair);
        renderDeduce();
    });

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

    let submitting = false; // 확인창 · 시간 저장을 기다리는 동안 다시 눌러도 한 번만 낸다
    $('deduce-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        if (submitting || busy) return;
        submitting = true;
        try {
            await submitDeduction();
        } finally {
            submitting = false;
        }
    });

    async function submitDeduction() {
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
        // 같은 말을 묶음과 낱개로 겹쳐 낼 수 없다 (서버도 막는다)
        const usedNotes = evidence.flatMap((v) => (v.startsWith('n:') ? [v.slice(2)] : v.startsWith('p:') ? v.slice(2).split('+') : []));
        if (new Set(usedNotes).size !== usedNotes.length) {
            message('같은 말을 묶음과 따로 함께 낼 수는 없어요.', true);
            return;
        }
        const final = isFinal(st);
        if (final && !(await confirmAccusation(st, optionIds, evidence))) return; // 취소하면 아무것도 보내지 않는다
        if (final) await Timer.save(); // 엔딩에 걸린 시간이 맞게 나오도록 먼저 저장
        const body = {
            optionIds,
            clueIds: evidence.filter((v) => v.startsWith('c:')).map((v) => Number(v.slice(2))),
            noteIds: evidence.filter((v) => v.startsWith('n:')).map((v) => Number(v.slice(2))),
            notePairs: evidence.filter((v) => v.startsWith('p:')).map((v) => v.slice(2).split('+').map(Number)),
        };
        const res = await act(() => Api.post(sessionUrl('/deductions'), body));
        if (!res || final) {
            if (res) {
                scrollToEnding();
                playEnding();
                // 새 업적(모든 결말 등)을 토스트로 (관리자 체험은 그림자 계정이 얻으므로 부르지 않는다)
                if (typeof Achievements !== 'undefined' && !document.body.dataset.mysteryApi) Achievements.check();
            }
            return;
        }
        if (res.entry && res.entry.correct) {
            stageNotice(st.stageNo);
        } else {
            message('틀렸어요. 벌점 없이 다시 낼 수 있어요.', true);
        }
    }

    /**
     * 마지막 지목 확인: 고른 사람과 증거의 전체 내용을 보여 주고 '지목하기' 를 눌러야 true.
     * 닫기 · Esc · '다시 볼게요' 는 false (고른 것은 그대로 남는다)
     */
    function confirmAccusation(st, optionIds, evidence) {
        const dialog = $('deduce-confirm');
        const who = st.options.filter((o) => optionIds.includes(o.id)).map((o) => o.label).join(', ');
        $('deduce-confirm-who').textContent = who;
        $('deduce-confirm-evidence').replaceChildren(...evidence.map((v) => {
            const li = el('li');
            const info = evidenceInfo(v);
            if (info) li.append(infoBlock(info));
            return li;
        }));
        if (typeof dialog.showModal !== 'function') {
            return Promise.resolve(confirm(`${who}을(를) 지목할까요? 지목은 한 번만 할 수 있어요.`));
        }
        dialog.returnValue = '';
        dialog.showModal();
        // 누른 버튼(submit) · Esc(cancel) · 그 밖의 닫힘(close) 중 먼저 온 것 하나로 정한다
        return new Promise((resolve) => {
            const form = dialog.querySelector('form');
            let done = false;
            const finish = (ok) => {
                if (done) return;
                done = true;
                form.removeEventListener('submit', onSubmit);
                dialog.removeEventListener('cancel', onCancel);
                dialog.removeEventListener('close', onClose);
                if (dialog.open) dialog.close(ok ? 'ok' : 'cancel');
                $('deduce-submit').focus();
                resolve(ok);
            };
            const onSubmit = (e) => finish(e.submitter ? e.submitter.value === 'ok' : false);
            const onCancel = () => finish(false);
            const onClose = () => finish(dialog.returnValue === 'ok');
            form.addEventListener('submit', onSubmit);
            dialog.addEventListener('cancel', onCancel);
            dialog.addEventListener('close', onClose);
        });
    }

    /** 엔딩으로: 위에 붙은 머리 막대에 제목이 가리지 않게 그 높이만큼 덜 내린다 */
    function scrollToEnding() {
        const box = $('mys-ending');
        const header = document.querySelector('.site-header');
        const offset = (header ? header.getBoundingClientRect().height : 0) + 12;
        const calm = window.matchMedia('(prefers-reduced-motion: reduce)').matches; // 동작 줄이기면 바로 이동
        window.scrollTo({ top: box.getBoundingClientRect().top + window.scrollY - offset, behavior: calm ? 'auto' : 'smooth' });
        box.focus({ preventScroll: true });
    }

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

    // 좁은 화면의 수첩: 아래 버튼으로 여는 패널. 위에 덮기만 하니 닫으면 보던 자리 · 고르던 것 · 치던 말이 그대로다.
    // 뒤로 가기도 패널만 닫는다 (열 때 기록을 하나 넣어 둔다)
    const Notebook = (() => {
        const panel = $('mys-notebook');
        const opener = $('mys-nb-open');
        let pushed = false;

        const isOpen = () => panel.classList.contains('is-sheet');

        function open() {
            if (isOpen()) return;
            panel.classList.add('is-sheet');
            panel.setAttribute('role', 'dialog');
            panel.setAttribute('aria-modal', 'true');
            document.body.classList.add('mys-sheet-open');
            opener.setAttribute('aria-expanded', 'true');
            history.pushState({ mysNotebook: true }, '');
            pushed = true;
            $('mys-nb-close').focus();
        }

        /** fromHistory: 뒤로 가기로 닫힘 (기록은 이미 빠졌다) */
        function close(fromHistory = false) {
            if (!isOpen()) return;
            panel.classList.remove('is-sheet');
            panel.removeAttribute('role');
            panel.removeAttribute('aria-modal');
            document.body.classList.remove('mys-sheet-open');
            opener.setAttribute('aria-expanded', 'false');
            if (pushed && !fromHistory) history.back();
            pushed = false;
            opener.focus({ preventScroll: true });
        }

        opener.addEventListener('click', open);
        $('mys-nb-close').addEventListener('click', () => close());
        panel.addEventListener('keydown', (e) => {
            if (e.key === 'Escape' && isOpen()) {
                e.preventDefault();
                close();
            }
        });
        window.addEventListener('popstate', () => { if (isOpen()) close(true); });
        // 넓어지면 (가로로 돌리기 등) 패널을 풀어 오른쪽 수첩으로
        window.matchMedia('(min-width: 861px)').addEventListener('change', (m) => { if (m.matches) close(); });
        return { close };
    })();

    // 사건 개요 펼치기
    function showIntro(open) {
        $('mys-intro').hidden = !open;
        $('mys-intro-toggle').setAttribute('aria-expanded', String(open));
    }
    $('mys-intro-toggle').addEventListener('click', () => showIntro($('mys-intro').hidden));
    $('mys-map').addEventListener('click', () => {
        ImageViewer.show([{
            url: '/img/dark-lighthouse-map.webp',
            name: '꺼진 등대 · 현장 지도',
            alt: '등대 1층에 창고와 거실이 있고 위로 손님방, 등대장 방, 등대실이 있다. 본토 무선국과 교신하는 섬의 무선실에서 등대실까지 왕복 20분이다. 선착장에는 보급선이 있다.'
        }], 0);
    });

    // 처음부터
    async function restart() {
        if (!confirm('지금까지의 기록을 지우고 처음부터 시작할까요?')) return;
        await load(true);
    }
    $('mys-restart').addEventListener('click', restart);
    $('mys-again').addEventListener('click', restart);

    // 진실을 본 뒤 '마지막 단계부터 다시': 진실을 본 판의 수사 기록을 이어받은 새 판 (서버가 옮긴다)
    let finalStarting = false;
    $('mys-final-start').addEventListener('click', async () => {
        if (finalStarting || !s) return;
        const last = lastStageNo();
        if (!confirm(`진실을 본 판의 단서 · 수첩 · 앞 단계 결론을 그대로 가져와 ${last}단계(범인 지목)부터 새로 시작해요. 다른 결말을 찾아볼까요?`)) return;
        finalStarting = true;
        message('');
        try {
            s = await Api.post(`${API}/cases/${caseId}/sessions/final`);
            npcId = null;
            pairs = [];
            $('deduce-form').dataset.stage = '';
            skipEnding();
            render();
            Timer.reset(s.elapsedMs);
            selectTab('deduce');
            $('mys-notice-text').textContent = `${s.startStage}단계부터 다시 시작했어요. 지난 판의 단서와 수첩을 그대로 가져왔어요. 다른 사람을 지목해 보거나 다른 증거로 다른 결말을 찾아보세요.`;
            $('mys-notice-go').hidden = true;
            $('mys-notice').hidden = false;
            $('mys-actions').scrollIntoView({ behavior: 'smooth', block: 'start' });
        } catch (e) {
            message(e.message, true);
        } finally {
            finalStarting = false;
        }
    });

    // 증거 부족 뒤 재도전: 같은 판을 다시 진행 중으로 (끝난 판이라 act() 대신 따로 부른다. 연타해도 한 번)
    let retrying = false;
    $('mys-retry').addEventListener('click', async () => {
        if (retrying || !s || !s.ending || !s.ending.canRetry) return;
        retrying = true;
        $('mys-retry').disabled = true;
        message('');
        try {
            const res = await Api.post(sessionUrl('/retry'));
            s = res.session;
            render();
            selectTab('report');
            $('mys-notice-text').textContent = '재도전이에요. 단서를 더 모으거나 수첩을 다시 보고, 준비되면 추리 탭에서 마지막으로 지목하세요.';
            $('mys-notice-go').hidden = true;
            $('mys-notice').hidden = false;
            $('mys-actions').scrollIntoView({ behavior: 'smooth', block: 'start' });
        } catch (e) {
            if (e.code === 'MYSTERY_008' || e.code === 'MYSTERY_004') await load(false); // 다른 탭에서 이미 함
            message(e.message, true);
        } finally {
            retrying = false;
            $('mys-retry').disabled = false;
        }
    });

    // ---------------------------------------------------------------- 시작

    async function load(restartGame) {
        try {
            s = await Api.post(`${API}/cases/${caseId}/sessions${restartGame ? '?restart=true' : ''}`);
            if (s.chatMode && typeof MysteryChat !== 'undefined') { // 1대1 대화 방식 (V28, 열세 시 2부)
                $('mys').hidden = true;
                $('mys-error').hidden = true;
                MysteryChat.start(s, { api: API, caseId });
                return;
            }
            npcId = null;
            $('deduce-form').dataset.stage = ''; // 지난 판에서 고르던 것을 남기지 않게
            $('mys-notice').hidden = true;       // 단계 알림은 맞힌 그때만 (다시 열면 반복하지 않는다)
            skipEnding();                        // 엔딩 연출도 막 지목한 그때만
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
