/**
 * 방탈출 목록 (/escape, PLAN.md 6-4). escape.html 을 채운다.
 * - 맨 위 큰 자리: 대표 테마 (featuredThemeId). 아래 카드를 누르면 그 테마가 올라온다
 * - 부 버튼: OPEN 이면 부 상세(1~7단계 진행 + 이어서 하기)를 펼치고, 잠긴 부는 토스트로 이유만
 *   (COMING_SOON '준비 중' / NEED_PREVIOUS 'N부를 깨면 열려요'). 들어갈 수 있는 첫 부는 처음부터 펼쳐 둔다
 * - 단계 칸: 깬 방 ✓ · 지금 방 · 못 간 방 🔒 (못 간 방은 서버가 종류도 보내지 않는다). 방은 'N단계' 로만 부른다
 * - 전체 테마 가로 목록 + 끝에 '다음 테마 · 준비 중' 카드
 * - 전용 표지가 없는 테마에는 기본 SVG를 보여 준다.
 * - 머더 미스터리는 본 엔딩 수를 '엔딩 n / 전체' 로 (머리글 · 카드)
 * 서버 글은 모두 textContent 로만 넣는다
 */
(() => {
    const $ = (id) => document.getElementById(id);
    let data = null;
    let current = null; // 지금 큰 자리에 있는 테마

    function el(tag, cls, text) {
        const n = document.createElement(tag);
        if (cls) n.className = cls;
        if (text != null) n.textContent = text;
        return n;
    }

    function renderCover(container, theme, thumbnail = false) {
        const fallback = () => { container.innerHTML = art(); };
        if (theme.coverUrl) { // 관리자가 올린 표지 (테마 관리, V27) 가 있으면 그것을 먼저
            const cover = new Image();
            cover.alt = '';
            if (thumbnail) cover.loading = 'lazy';
            cover.addEventListener('error', () => {
                if (cover.parentNode === container) cover.outerHTML = art();
            }, { once: true });
            cover.src = theme.coverUrl;
            container.replaceChildren(cover);
            return;
        }
        if (!['thirteen-oclock', 'dark-lighthouse', 'nameless-number'].includes(theme.slug)) {
            fallback();
            return;
        }
        const base = `/img/${theme.slug}`;
        const img = new Image();
        if (theme.slug === 'dark-lighthouse') img.style.objectPosition = '84% 10%';
        if (theme.slug === 'nameless-number') {
            img.className = 'nameless-cover';
            img.style.objectPosition = '84% 82%';
        }
        img.alt = '';
        img.addEventListener('error', () => {
            if (img.parentNode === container) img.outerHTML = art();
        }, { once: true });
        if (thumbnail) {
            img.loading = 'lazy';
            img.src = `${base}-card.webp`;
        } else {
            img.fetchPriority = 'high';
            img.srcset = `${base}-mobile.webp 960w, ${base}.webp 1942w`;
            img.sizes = '(max-width: 600px) 100vw, (max-width: 960px) 1152px, 100vw';
            img.src = `${base}.webp`;
        }
        container.replaceChildren(img);
    }

    let artCount = 0;

    /**
     * 기본 그림: 시계가 걸린 어두운 방 (정답과 상관없는 장식).
     * 큰 자리와 카드에 여러 번 그리므로 그라데이션 id 를 그릴 때마다 다르게 한다 (한 화면에 같은 id 가 두 개면
     * 먼저 나온 것을 가리켜서, 그쪽이 숨겨지면 다른 그림의 빛도 사라진다)
     */
    function art() {
        artCount += 1;
        const glow = `escGlow${artCount}`;
        const door = `escDoor${artCount}`;
        let ticks = '';
        for (let i = 0; i < 60; i++) {
            const major = i % 5 === 0;
            ticks += `<line x1="0" y1="-92" x2="0" y2="${major ? -80 : -86}" stroke="#d8cbb6" stroke-width="${major ? 3 : 1.4}" transform="rotate(${i * 6})"/>`;
        }
        return `<svg viewBox="0 0 800 500" preserveAspectRatio="xMidYMid slice"><defs>
          <radialGradient id="${glow}" cx="66%" cy="42%" r="48%"><stop offset="0" stop-color="#e2452b" stop-opacity=".42"/><stop offset="1" stop-color="#e2452b" stop-opacity="0"/></radialGradient>
          <linearGradient id="${door}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffe2b8" stop-opacity=".55"/><stop offset="1" stop-color="#ffe2b8" stop-opacity="0"/></linearGradient></defs>
          <rect width="800" height="500" fill="#121014"/><rect width="800" height="500" fill="url(#${glow})"/>
          <rect x="0" y="380" width="800" height="120" fill="#0c0b0d"/>
          <g transform="translate(520 200)">
            <circle r="104" fill="#221c1a" stroke="#5a4636" stroke-width="6"/><circle r="96" fill="#2c2420"/>
            ${ticks}
            <line x1="0" y1="0" x2="-34" y2="-44" stroke="#efe2cc" stroke-width="7" stroke-linecap="round"/>
            <line x1="0" y1="0" x2="56" y2="-50" stroke="#efe2cc" stroke-width="4" stroke-linecap="round"/>
            <circle r="7" fill="#e2452b"/>
          </g>
          <rect x="664" y="230" width="92" height="160" rx="4" fill="#1b1614" stroke="#3a2d25" stroke-width="3"/>
          <polygon points="664,390 756,390 800,500 610,500" fill="url(#${door})" opacity=".5"/>
          <rect x="704" y="300" width="12" height="18" rx="5" fill="#ffd9a0" opacity=".9"/>
          <rect x="380" y="352" width="210" height="14" rx="4" fill="#3b2e26"/>
          <rect x="398" y="366" width="10" height="40" fill="#2b221c"/><rect x="562" y="366" width="10" height="40" fill="#2b221c"/>
        </svg>`;
    }

    const stars = (n) => '★'.repeat(n) + '☆'.repeat(Math.max(0, 4 - n));

    /** 잠긴 부의 이유 (버튼 아래 작은 글씨 · 토스트) */
    function lockedText(part) {
        return part.status === 'NEED_PREVIOUS' ? `${part.partNo - 1}부를 깨면 열려요` : '준비 중';
    }

    // ---------- 큰 자리 ----------

    function renderHero(theme) {
        current = theme;
        renderCover($('esc-art'), theme);
        $('esc-kick').textContent = theme.id === data.featuredThemeId ? '대표 테마' : '선택한 테마';
        $('esc-title').textContent = theme.title;
        const mystery = theme.kind === 'MYSTERY';
        const puzzle = theme.kind === 'PUZZLE';
        const open = theme.parts.find((p) => p.status === 'OPEN');
        const meta = puzzle
            ? [...new Set([theme.genre, '퍼즐'].filter(Boolean)), '문양 퍼즐 4단계', `난이도 ${stars(theme.difficulty)}`]
            : mystery
            ? [...new Set([theme.genre, '머더 미스터리'].filter(Boolean)), `난이도 ${stars(theme.difficulty)}`]
            : [theme.genre, `난이도 ${stars(theme.difficulty)}`, `${theme.plannedParts}부작`];
        if (open) meta.splice(1, 0, open.mysteryCaseId ? `${open.partNo}부 머더 미스터리` : `${open.partNo}부 ${open.stages.length}단계`);
        if (mystery && theme.mysteryEndingsTotal) meta.push(`엔딩 ${theme.mysteryEndingsCollected} / ${theme.mysteryEndingsTotal}`);
        $('esc-meta').replaceChildren(...meta.flatMap((m, i) => (i ? [el('span', 'esc-sep', '·'), el('span', '', m)] : [el('span', '', m)])));
        $('esc-desc').textContent = theme.description;
        $('esc-part').replaceChildren();
        if (puzzle) {
            // 퍼즐 (PLAN.md 6-6): 부 없이 묶음 하나, 화면에서 이어 한다
            $('esc-parts').replaceChildren(puzzleButton(theme));
            $('esc-hero').hidden = false;
            return;
        }
        if (mystery) {
            // 머더 미스터리 (PLAN.md 6-5): 부 없이 사건 하나. 진행 중인 판이 있으면 그 화면에서 이어 한다
            $('esc-parts').replaceChildren(mysteryButton(theme));
            $('esc-hero').hidden = false;
            return;
        }
        $('esc-parts').replaceChildren(...theme.parts.map((p) => {
            const b = el('button', `esc-part-btn ${p.status === 'OPEN' ? 'is-open' : 'is-locked'}`);
            b.type = 'button';
            b.dataset.part = p.partNo;
            b.append(el('strong', '', `${p.partNo}부`), el('small', '', p.status === 'OPEN' ? (p.subtitle || '') : lockedText(p)));
            if (p.status !== 'OPEN') b.setAttribute('aria-label', `${p.partNo}부, ${lockedText(p)}`);
            return b;
        }));
        $('esc-part').replaceChildren();
        if (open) showPart(open.partNo, true);
        $('esc-hero').hidden = false;
    }

    /** 퍼즐 시작 · 이어 하기 (묶음이 없거나 공개 전이면 '준비 중') */
    function puzzleButton(theme) {
        const box = el('div', 'esc-mystery-start');
        if (theme.puzzleSetId == null) {
            const b = el('button', 'btn btn-primary esc-enter', '준비 중');
            b.type = 'button';
            b.disabled = true;
            box.append(b);
            return box;
        }
        const a = el('a', 'btn btn-primary esc-enter', '도전 시작 · 이어 하기');
        a.href = `/puzzle/${theme.puzzleSetId}`;
        box.append(a, el('small', 'muted', '숫자 없이, 문양만으로'));
        return box;
    }

    /** 머더 미스터리 시작 · 이어 하기 (사건이 아직 없으면 '준비 중') */
    function mysteryButton(theme) {
        const box = el('div', 'esc-mystery-start');
        if (theme.mysteryCaseId == null) {
            const b = el('button', 'btn btn-primary esc-enter', '준비 중');
            b.type = 'button';
            b.disabled = true;
            box.append(b);
            return box;
        }
        const a = el('a', 'btn btn-primary esc-enter', '수사 시작 · 이어 하기');
        a.href = `/mystery/${theme.mysteryCaseId}`;
        box.append(a);
        // 한 번이라도 끝냈으면 (엔딩을 하나라도 봤으면) 사건 후기 방
        if (theme.mysteryEndingsCollected > 0) {
            const review = el('a', 'btn btn-secondary esc-enter', '후기 방');
            review.href = `/mystery/${theme.mysteryCaseId}/review`;
            box.append(review);
        }
        box.append(el('small', 'muted', '시간 제한 없이, 걸린 시간만 재요'));
        return box;
    }

    // ---------- 부 상세 ----------

    function showPart(partNo, quiet) {
        const part = current.parts.find((p) => p.partNo === partNo);
        if (part.status !== 'OPEN') {
            Toast.show(`${current.title} ${part.partNo}부는 ${part.status === 'NEED_PREVIOUS' ? lockedText(part) : '아직 준비 중이에요'}`);
            return;
        }
        document.querySelectorAll('.esc-part-btn').forEach((b) => b.classList.toggle('is-selected', +b.dataset.part === partNo));

        const box = el('section', 'esc-detail');
        box.setAttribute('aria-label', `${part.partNo}부 진행`);
        const top = el('div', 'esc-detail-top');
        const txt = el('div', 'esc-detail-text');
        txt.append(el('h2', 'esc-detail-title', `${current.title} · ${part.partNo}부${part.subtitle ? ` 「${part.subtitle}」` : ''}`));
        if (part.description) txt.append(el('p', '', part.description));
        top.append(txt, actionButton(part));
        box.append(top);
        if (part.mysteryCaseId) { // 사건이 붙은 부 (V29, 열세 시 2부): 단계 칸 없이 사건으로
            const art = el('div', 'esc-part-cover');
            art.hidden = true;
            box.prepend(art);
            Api.blob(`/api/mystery/cases/${part.mysteryCaseId}/cover`).then((blob) => { // 사건 표지 (V32), 없으면 그대로
                const img = new Image();
                img.alt = '';
                img.onload = () => URL.revokeObjectURL(img.src);
                img.src = URL.createObjectURL(blob);
                art.replaceChildren(img);
                art.hidden = false;
            }).catch(() => { /* 표지 없음 */ });
            $('esc-part').replaceChildren(box);
            if (!quiet) box.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
            return;
        }

        const list = el('ol', 'esc-stages');
        part.stages.forEach((s) => {
            const li = el('li', `esc-stage is-${s.state.toLowerCase()}`);
            const type = s.stageType ? Stages.TYPE_LABEL[s.stageType] : '';
            let label = s.state === 'DONE' ? `✓ ${type}` : s.state === 'NOW' ? `지금 · ${type}` : '🔒';
            // 관리자가 고치는 중인 방 (V16): 지금 방이면 들어가도 막히고, 잠긴 방은 '준비 중'으로만
            if (s.preparing && s.state !== 'DONE') {
                label = s.state === 'NOW' ? '지금 · 🛠 준비 중' : '🔒 준비 중';
                li.classList.add('is-preparing');
            }
            li.append(el('b', '', `${s.stageNo}단계`), el('span', '', label));
            if (s.state === 'NOW') li.setAttribute('aria-current', 'step');
            list.append(li);
        });
        box.append(list);
        box.append(el('p', 'esc-detail-foot', `깬 방 ${part.escapedCount} / ${part.stages.length}`));

        $('esc-part').replaceChildren(box);
        if (!quiet) box.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    }

    function actionButton(part) {
        if (part.mysteryCaseId && part.action === 'CONTINUE') { // 사건이 붙은 부 (V29)
            const a = el('a', 'btn btn-primary esc-enter', part.playing ? '사건 이어서 하기' : '사건 시작하기');
            a.href = `/mystery/${part.mysteryCaseId}`;
            return a;
        }
        if (part.action === 'CONTINUE') {
            // 지금 방이 준비 중이라 들어가도 막히면 (일반 회원) 시작 버튼 대신 '준비 중' (CLAUDE_REVIEW P0-2)
            const now = part.stages.find((s) => s.state === 'NOW');
            if (now && now.closed) {
                const b = el('button', 'btn btn-primary esc-enter', `${part.currentStageNo}단계 준비 중`);
                b.type = 'button';
                b.disabled = true;
                b.title = '준비가 끝나면 다시 열려요';
                return b;
            }
            const a = el('a', 'btn btn-primary esc-enter',
                part.escapedCount === 0 && part.currentStageNo === 1 ? '1단계 시작하기' : `${part.currentStageNo}단계 이어서 하기`);
            a.href = '/room';
            return a;
        }
        if (part.action === 'REVIEW') {
            const a = el('a', 'btn btn-primary esc-enter', `${part.partNo}부 후기 채팅방`);
            a.href = `/chat?theme=${current.id}&review=${part.partNo}`;
            return a;
        }
        const b = el('button', 'btn btn-primary esc-enter', '들어갈 방이 없어요');
        b.type = 'button';
        b.disabled = true;
        return b;
    }

    // ---------- 전체 테마 ----------

    function renderTrack() {
        const cards = data.themes.map((t) => {
            const c = el('button', `esc-card${t === current ? ' is-current' : ''}`);
            c.type = 'button';
            c.dataset.theme = t.id;
            const thumb = el('div', 'esc-thumb');
            renderCover(thumb, t, true);
            if (t === current) thumb.append(el('span', 'esc-now', '지금 보는 중'));
            const body = el('div', 'esc-card-body');
            body.append(el('h3', '', t.title));
            const chips = el('div', 'esc-chips');
            if (t.kind === 'PUZZLE') {
                chips.append(el('span', `esc-chip${t.puzzleSetId != null ? ' is-open' : ''}`,
                    t.puzzleSetId != null ? '퍼즐' : '퍼즐 · 준비 중'));
            }
            if (t.kind === 'MYSTERY') {
                chips.append(el('span', `esc-chip${t.mysteryCaseId != null ? ' is-open' : ''}`,
                    t.mysteryCaseId != null ? '머더 미스터리' : '머더 미스터리 · 준비 중'));
                if (t.mysteryEndingsTotal) chips.append(el('span', 'esc-chip', `엔딩 ${t.mysteryEndingsCollected}/${t.mysteryEndingsTotal}`));
            }
            t.parts.forEach((p) => chips.append(el('span', `esc-chip${p.status === 'OPEN' ? ' is-open' : ''}`, `${p.partNo}부${p.status === 'OPEN' ? '' : ' 🔒'}`)));
            body.append(chips);
            const open = t.parts.find((p) => p.status === 'OPEN');
            if (open && open.stages.length) {
                const mini = el('div', 'esc-mini');
                const bar = el('progress');
                bar.max = open.stages.length;
                bar.value = open.escapedCount;
                bar.setAttribute('aria-label', `${open.partNo}부 진행`);
                mini.append(el('span', '', `${open.partNo}부`), bar, el('span', '', `${open.escapedCount} / ${open.stages.length}`));
                body.append(mini);
            }
            c.append(thumb, body);
            return c;
        });
        // 다음 테마 자리 (아직 테마가 하나뿐)
        const soon = el('button', 'esc-card is-soon');
        soon.type = 'button';
        soon.dataset.soon = '1';
        const thumb = el('div', 'esc-thumb esc-thumb-soon');
        thumb.append(el('span', 'esc-soon-mark', '?'));
        const body = el('div', 'esc-card-body');
        body.append(el('h3', '', '다음 테마'));
        const chips = el('div', 'esc-chips');
        chips.append(el('span', 'esc-chip', '준비 중'));
        body.append(chips, el('p', 'esc-soon-text', '새 테마가 열리면 여기에 나와요.'));
        soon.append(thumb, body);
        $('esc-track').replaceChildren(...cards, soon);
        $('esc-row').hidden = false;
    }

    // ---------- 이벤트 ----------

    $('esc-parts').addEventListener('click', (e) => {
        const b = e.target.closest('.esc-part-btn');
        if (b) showPart(+b.dataset.part);
    });
    $('esc-track').addEventListener('click', (e) => {
        const c = e.target.closest('.esc-card');
        if (!c) return;
        if (c.dataset.soon) {
            Toast.show('다음 테마는 준비 중이에요');
            return;
        }
        const theme = data.themes.find((t) => String(t.id) === c.dataset.theme);
        if (theme && theme !== current) {
            renderHero(theme);
            renderTrack();
            $('esc-track').querySelector('.is-current')?.scrollIntoView({
                block: 'nearest', inline: 'start', behavior: 'instant'
            });
        }
        window.scrollTo({ top: 0, behavior: 'smooth' });
    });
    const step = (d) => {
        const tr = $('esc-track');
        tr.scrollBy({ left: d * tr.clientWidth * 0.8, behavior: 'smooth' });
    };
    $('esc-prev').addEventListener('click', () => step(-1));
    $('esc-next').addEventListener('click', () => step(1));
    $('esc-track').addEventListener('keydown', (e) => {
        if (e.key === 'ArrowRight') step(1);
        if (e.key === 'ArrowLeft') step(-1);
    });

    // ---------- 시작 ----------

    (async () => {
        const me = await Api.me();
        if (!me) {
            location.replace('/login');
            return;
        }
        try {
            data = await Api.get('/api/escape/themes');
            const featured = data.themes.find((t) => t.id === data.featuredThemeId) || data.themes[0];
            if (featured) {
                renderHero(featured);
                renderTrack();
            } else {
                $('form-error').textContent = '아직 열린 테마가 없어요.';
                $('form-error').hidden = false;
            }
        } catch (e) {
            $('form-error').textContent = e.message;
            $('form-error').hidden = false;
        } finally {
            $('esc-loading').hidden = true;
        }
    })();
})();
