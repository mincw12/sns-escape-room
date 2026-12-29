/**
 * 테마 관리 (/admin/themes, 관리자, PLAN.md 6-7). 관리자가 아니면 첫 화면으로 보낸다 (서버도 /api/admin/** 를 관리자만 통과시킨다).
 * 위: 테마 탭 (+ 새 테마) / 아래: 정보 · 콘텐츠 · 공개 · 채팅방 · 체험 탭. 고른 테마 · 탭은 주소의 #{테마 id}/{탭} 에 둔다.
 * - 콘텐츠: 세 테마 모두 JSON 통째로 (/api/admin/content/{stage|mystery|puzzle}/{id}) — 검사만 · 넣기 · 버전 · 되돌리기.
 *   내려받기(불러와 고치기 · 파일로 받기)는 정답이 들어 있어서 매번 비밀번호를 묻는다. 넣으면 저절로 준비 중
 * - 바꾸는 요청은 비밀번호 재확인(ADMIN_014)이 필요하면 물어본 뒤 다시 보낸다 (admin-reauth.js)
 * 값은 textContent · value 로만 넣는다
 */
(async () => {
    const $ = (id) => document.getElementById(id);
    const KIND = { ESCAPE: '방탈출', MYSTERY: '머더 미스터리', PUZZLE: '퍼즐' };
    const SECTIONS = { info: '정보', content: '콘텐츠', publish: '공개', chat: '채팅방', preview: '체험' };
    const ROOM_KIND = { STAGE: '단계 방', PLAYING: '함께 푸는 방', CUSTOM: '관리자 방', REVIEW: '후기 방' };
    const ACCESS = { STARTED: '시작한 사람', FINISHED: '끝낸 사람', ANYONE: '튜토리얼을 깬 누구나' };
    const REWARD_LABEL = { CARD: '바늘 카드', PICTURE: '그림' };
    const CLEARED = 8; // 테스트 계정: 1부 클리어

    let themes = [];
    let current = null;   // 테마 id 또는 'new'
    let tab = 'info';
    let fieldSeq = 0;

    const me = await Api.me();
    if (!me || me.role !== 'ADMIN') {
        location.replace('/');
        return;
    }
    $('themes-loading').hidden = true;
    $('themes-body').hidden = false;

    // ---------------------------------------------------------------- 공통

    function message(text, kind = 'success') {
        $('themes-message').textContent = text;
        $('themes-message').className = `message message-${kind}`;
    }

    function el(tag, text, className) {
        const node = document.createElement(tag);
        if (text != null) node.textContent = text;
        if (className) node.className = className;
        return node;
    }

    function button(text, onClick, className = 'btn btn-secondary btn-sm') {
        const b = el('button', text, className);
        b.type = 'button';
        b.addEventListener('click', async () => {
            b.disabled = true;
            try {
                await onClick(b);
            } catch (e) {
                message(e.message, 'error');
            } finally {
                b.disabled = false;
            }
        });
        return b;
    }

    function cell(content) {
        const td = el('td');
        if (content instanceof Node) td.append(content);
        else td.textContent = content;
        return td;
    }

    function table(headers, rows) {
        const wrap = el('div', null, 'admin-table-wrap');
        const t = el('table', null, 'admin-table');
        const tr = el('tr');
        headers.forEach((h) => {
            const th = el('th', h);
            th.scope = 'col';
            tr.append(th);
        });
        const thead = el('thead');
        thead.append(tr);
        const tbody = el('tbody');
        tbody.append(...rows);
        t.append(thead, tbody);
        wrap.append(t);
        return wrap;
    }

    /** 라벨 + 입력칸 (스크린리더가 이름을 읽게 id 로 잇는다) */
    function field(label, input, wide = false) {
        const box = el('div', null, wide ? 'field theme-wide' : 'field');
        const l = el('label', label);
        input.id = `theme-field-${++fieldSeq}`;
        l.htmlFor = input.id;
        box.append(l, input);
        return box;
    }

    function input(name, value, attrs = {}) {
        const i = el(attrs.textarea ? 'textarea' : 'input');
        i.name = name;
        if (attrs.type) i.type = attrs.type;
        Object.entries(attrs).forEach(([k, v]) => {
            if (!['textarea', 'type'].includes(k)) i.setAttribute(k, v);
        });
        i.value = value == null ? '' : value;
        return i;
    }

    function section(title, ...children) {
        const s = el('section', null, 'theme-part');
        s.append(el('h3', title, 'theme-part-title'), ...children);
        return s;
    }

    function themeOf(id) {
        return themes.find((t) => t.id === id);
    }

    /** 내려받기 비밀번호: 확인을 누르면 비밀번호, 취소하면 null */
    function askPassword() {
        return new Promise((resolve) => {
            const dialog = $('export-dialog');
            $('export-password').value = '';
            $('export-message').textContent = '';
            dialog.addEventListener('close', () => {
                resolve(dialog.returnValue === 'ok' && $('export-password').value ? $('export-password').value : null);
            }, { once: true });
            dialog.showModal();
            $('export-password').focus();
        });
    }

    // ---------------------------------------------------------------- 탭

    function readHash() {
        const [id, t] = location.hash.replace('#', '').split('/');
        current = id === 'new' ? 'new' : (Number(id) || null);
        tab = SECTIONS[t] ? t : 'info';
        if (current !== 'new' && !themeOf(current)) current = themes.length ? themes[0].id : 'new';
    }

    function go(id, next = tab) {
        history.replaceState(null, '', `#${id}/${next}`);
        readHash();
        render();
    }

    function render() {
        $('theme-tabs').replaceChildren(...themes.map((t) => {
            const b = el('button', `${t.title}${t.hidden ? ' 🙈' : ''}`, 'chat-tab');
            b.type = 'button';
            b.title = `${KIND[t.kind]}${t.featured ? ' · 대표' : ''}${t.hidden ? ' · 숨김' : ''}`;
            if (t.id === current) b.setAttribute('aria-current', 'page');
            b.addEventListener('click', () => go(t.id));
            return b;
        }), (() => {
            const b = el('button', '+ 새 테마', 'chat-tab');
            b.type = 'button';
            if (current === 'new') b.setAttribute('aria-current', 'page');
            b.addEventListener('click', () => go('new', 'info'));
            return b;
        })());
        $('section-tabs').hidden = current === 'new';
        $('section-tabs').replaceChildren(...Object.entries(SECTIONS).map(([key, label]) => {
            const b = el('button', label, 'chat-tab');
            b.type = 'button';
            if (key === tab) b.setAttribute('aria-current', 'page');
            b.addEventListener('click', () => go(current, key));
            return b;
        }));
        $('image-panel').hidden = true;
        const theme = themeOf(current);
        const panel = current === 'new' ? newThemePanel()
            : tab === 'content' ? contentPanel(theme)
                : tab === 'publish' ? publishPanel(theme)
                    : tab === 'chat' ? chatPanel(theme)
                        : tab === 'preview' ? previewPanel(theme)
                            : infoPanel(theme);
        $('theme-panel').replaceChildren(panel);
    }

    async function load(keep = true) {
        themes = await Api.get('/api/admin/themes');
        if (!keep || current == null) readHash();
        render();
    }

    // ---------------------------------------------------------------- 정보

    function infoPanel(t) {
        const form = el('form', null, 'theme-form');
        form.noValidate = true;
        const grid = el('div', null, 'theme-grid');
        const title = input('title', t.title, { maxlength: 100, required: '' });
        const genre = input('genre', t.genre, { maxlength: 50, required: '' });
        const difficulty = input('difficulty', t.difficulty, { type: 'number', min: 1, max: 4, required: '' });
        const parts = input('plannedParts', t.plannedParts, { type: 'number', min: 1, max: 20, required: '' });
        const order = input('displayOrder', t.displayOrder, { type: 'number', min: 0, max: 1000, required: '' });
        const featured = input('featured', '', { type: 'checkbox' });
        featured.checked = t.featured;
        const description = input('description', t.description, { textarea: true, maxlength: 300, rows: 3, required: '' });
        grid.append(field('제목', title), field('장르', genre), field('난이도 (★ 1~4)', difficulty));
        if (t.kind === 'ESCAPE') grid.append(field('몇 부작', parts));
        grid.append(field('목록 순서', order), field('대표 테마 (목록 맨 위 큰 자리)', featured), field('소개 (스포일러 없이)', description, true));
        const save = el('button', '테마 정보 저장', 'btn btn-primary');
        save.type = 'submit';
        const actions = el('p', null, 'theme-form-actions');
        actions.append(save);
        form.append(el('p', '방탈출 목록(/escape)에 보이는 값이에요.', 'hint'), grid, actions);
        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            if (!form.reportValidity()) return;
            save.disabled = true;
            try {
                await AdminReauth.write(() => Api.request('PUT', `/api/admin/themes/${t.id}`, {
                    title: title.value, genre: genre.value, difficulty: Number(difficulty.value),
                    plannedParts: Number(parts.value), displayOrder: Number(order.value),
                    description: description.value, featured: featured.checked,
                }));
                message('테마 정보를 저장했어요.');
                await load();
            } catch (e) {
                message(e.message, 'error');
            } finally {
                save.disabled = false;
            }
        });

        // 숨기기
        const hide = button(t.hidden ? '다시 보이기' : '숨기기', async () => {
            const text = t.hidden ? '다시 보이게 할까요?'
                : '숨기면 방탈출 목록 · 채팅방에서 빠지고 일반 회원은 플레이 · 입장할 수 없어요 (기록 · 글은 남아요). 숨길까요?';
            if (!confirm(text)) return;
            await AdminReauth.write(() => Api.request('PUT', `/api/admin/themes/${t.id}/hidden`, { hidden: !t.hidden }));
            message(t.hidden ? '테마를 다시 보이게 했어요.' : '테마를 숨겼어요.');
            await load();
        });

        // 표지
        const coverBox = el('div', null, 'theme-mystery-actions');
        if (t.coverUrl) {
            const img = el('img');
            img.src = t.coverUrl;
            img.alt = `${t.title} 표지`;
            img.style.maxWidth = '320px';
            coverBox.append(img);
        } else {
            coverBox.append(el('p', '표지가 없어요 — 방탈출 목록은 기본 그림을 보여 줘요.', 'hint'));
        }
        const file = input('cover', '', { type: 'file', accept: 'image/png,image/jpeg,image/webp' });
        const upload = button('표지 올리기', async () => {
            if (!file.files[0]) {
                message('그림 파일을 골라 주세요.', 'error');
                return;
            }
            const body = new FormData();
            body.append('file', file.files[0]);
            await AdminReauth.write(() => Api.request('POST', `/api/admin/themes/${t.id}/cover`, body));
            message('표지를 바꿨어요.');
            await load();
        });
        const remove = button('표지 지우기', async () => {
            if (!confirm('표지를 지울까요?')) return;
            await AdminReauth.write(() => Api.request('DELETE', `/api/admin/themes/${t.id}/cover`));
            message('표지를 지웠어요.');
            await load();
        });
        remove.hidden = !t.coverUrl;

        const wrap = el('div');
        wrap.append(section(`${t.title} · ${KIND[t.kind]}`, form),
            section('숨기기', el('p', t.hidden ? '🙈 숨긴 테마예요. 관리자 · 테스트 계정에게만 보여요.' : '모두에게 보이는 테마예요.', 'hint'), hide),
            section('표지 그림', coverBox, field('그림 (PNG · JPEG · WebP, 2MB)', file), upload, remove));
        return wrap;
    }

    // ---------------------------------------------------------------- 콘텐츠

    /** 단계 하나의 준비 정도: "문제 ✓ · 정답 2 · 힌트 3 …" (값은 없다) */
    function readiness(s) {
        const parts = [s.puzzle ? '문제 ✓' : '문제 없음', `정답 ${s.answers}`, `힌트 ${s.hints}`];
        if (s.images) parts.push(`그림 ${s.images}`);
        if (s.dialogue) parts.push('대화 ✓');
        if (s.stageType === 'TURTLE_SOUP') parts.push(`질문 ${s.questions}`);
        parts.push(s.reward ? `보상 ${REWARD_LABEL[s.reward] || s.reward}${s.reward === 'PICTURE' ? (s.rewardImage ? ' (그림 있음)' : ' (그림 없음)') : ''}` : '보상 없음');
        const span = el('span', parts.join(' · '));
        if (!s.puzzle || !s.answers) span.className = 'theme-missing';
        return span;
    }

    function contentPanel(t) {
        const wrap = el('div');
        const editorBox = el('div');
        if (t.kind === 'ESCAPE') {
            t.parts.forEach((part) => wrap.append(partContent(t, part, editorBox)));
            wrap.append(editorBox);
            return wrap;
        }
        const target = t.kind === 'MYSTERY' ? 'mystery' : 'puzzle';
        const status = t.kind === 'MYSTERY' ? mysteryStatus(t.mystery) : puzzleStatus(t.puzzle);
        wrap.append(section('지금 상태', el('p', status)));
        wrap.append(editor(target, t.id, t.kind === 'MYSTERY' ? '사건 내용 (JSON)' : '퍼즐 내용 (JSON)',
            t.kind === 'MYSTERY'
                ? '형식은 docs/mystery-content-example.json (가짜 예시). 같은 key(인물 · 단서 · 질문 · 고를 것)는 고쳐서 판 기록을 살리고, 사라진 key 를 가리키는 판만 처음부터가 돼요.'
                : '문양 · 스도쿠 · 합 · 로직 · 수식. 넣으면 서버가 규칙을 검사해요. 진행은 그대로, 4단계의 지금 문제만 새로 골라요.'));
        return wrap;
    }

    function mysteryStatus(m) {
        if (!m) return '아직 사건 내용이 없어요. 아래에서 JSON 으로 넣으세요.';
        return `「${m.title}」 · ${m.released ? '✅ 공개' : '🛠 준비 중'} · 단계 ${m.stages} · 인물 ${m.npcs} · 단서 ${m.clues}`
            + ` · 질문 ${m.questions} · 대화 ${m.dialogues} · 엔딩 ${m.endings} · 시작한 판 ${m.plays}`;
    }

    function puzzleStatus(p) {
        if (!p) return '아직 퍼즐 내용이 없어요. 아래에서 JSON 으로 넣으세요.';
        return `「${p.title}」 · ${p.released ? '✅ 공개' : '🛠 준비 중'} · 수식 문제 ${p.problems} · 시작한 진행 ${p.plays}`;
    }

    function partContent(t, part, editorBox) {
        const form = el('form', null, 'theme-part-form');
        form.noValidate = true;
        const subtitle = input('subtitle', part.subtitle, { maxlength: 30 });
        const description = input('description', part.description, { textarea: true, maxlength: 300, rows: 2 });
        const grid = el('div', null, 'theme-grid');
        grid.append(field('이름표 (30자)', subtitle), field('소개 (300자, 스포일러 없이)', description, true));
        const save = el('button', `${part.partNo}부 정보 저장`, 'btn btn-secondary');
        save.type = 'submit';
        form.append(grid, save);
        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            save.disabled = true;
            try {
                await AdminReauth.write(() => Api.request('PUT', `/api/admin/themes/${t.id}/parts/${part.partNo}`,
                    { subtitle: subtitle.value, description: description.value, released: part.released }));
                message(`${part.partNo}부 정보를 저장했어요.`);
                await load();
            } catch (e) {
                message(e.message, 'error');
            } finally {
                save.disabled = false;
            }
        });
        const rows = part.stages.map((s) => {
            const tr = el('tr');
            const edit = button('JSON 편집', async () => {
                editorBox.replaceChildren(editor('stage', s.stageId, `${part.partNo}부 ${s.stageNo}단계 콘텐츠 (JSON)`,
                    '문제 · 안내 · 힌트 · 정답(answers) · 필터 단어(filterWords) · 빈칸 · 스프 질문표 · 대본 · 보상 · 단어 · 새김글을 한 덩어리로. '
                    + '빠진 칸은 \'없음\' 으로 바뀌어요. 먼저 \'불러와 고치기\' 로 지금 내용을 받아 고치세요.'));
                editorBox.scrollIntoView({ behavior: 'smooth' });
            });
            const images = button('이미지', async () => {
                await AdminImages.init(AdminReauth.write);
                $('image-stage').value = String(s.stageId);
                $('image-panel').hidden = false;
                $('image-load').click();
                $('image-panel').scrollIntoView({ behavior: 'smooth' });
            });
            const actions = el('div', null, 'admin-actions');
            actions.append(edit, images);
            tr.append(cell(`${s.stageNo}단계`), cell(Stages.TYPE_LABEL[s.stageType] || s.stageType),
                cell(s.preparing ? '🛠 준비 중' : '✅ 공개'), cell(readiness(s)), cell(actions));
            return tr;
        });
        let body;
        if (part.mystery) { // 사건이 붙은 부 (V29, 열세 시 2부)
            const m = part.mystery;
            const edit = button('사건 JSON 편집', () => {
                editorBox.replaceChildren(editor('case', m.caseId, `${part.partNo}부 사건 내용 (JSON)`,
                    '형식은 docs/mystery-chat-content-example.json (가짜 예시) — 1대1 대화 방식 · 맞대 보기 · 칸 나눈 지목 · 히든 문제. '
                    + '같은 key 는 고쳐서 판 기록을 살려요.'));
                editorBox.scrollIntoView({ behavior: 'smooth' });
            });
            const pics = button('사건 그림', () => {
                editorBox.replaceChildren(caseImages(m.caseId, `${part.partNo}부 사건 그림`));
                editorBox.scrollIntoView({ behavior: 'smooth' });
            });
            const actions = el('p', null, 'admin-actions');
            actions.append(edit, pics);
            body = el('div');
            body.append(el('p', `🕵️ 머더 미스터리 사건 · ${mysteryStatus(m)}`), actions);
        } else if (part.stages.length) {
            body = table(['단계', '종류', '상태', '준비 정도', '편집'], rows);
        } else {
            body = el('div');
            const make = button('이 부를 머더 미스터리 사건으로', async () => {
                if (!confirm(`${part.partNo}부를 머더 미스터리 사건으로 만들까요? 비어 있는 비공개 사건과 함께 푸는 방 · 후기 방이 생겨요.`)) return;
                try {
                    await AdminReauth.write(() => Api.post(`/api/admin/mystery/themes/${t.id}/parts/${part.partNo}/case`));
                    message(`${part.partNo}부를 사건으로 만들었어요. 사건 JSON 을 넣으세요.`);
                    await load();
                } catch (e) {
                    message(e.message, 'error');
                }
            });
            body.append(el('p', '아직 방이 없는 부예요 (방은 마이그레이션으로 만들어요). 또는 이 부를 머더 미스터리 사건으로 만들 수 있어요.', 'hint'), make);
        }
        return section(`${part.partNo}부${part.subtitle ? ` · ${part.subtitle}` : ''}`, form, body);
    }

    /**
     * 사건 그림 (V30): 목록 · 올리기 · 지우기. 시각 · 이름표 같은 글자는 그림에 그리지 말고 overlays 의 TEXT 로,
     * 히든 문제를 여는 자리는 ENDING 그림의 HOTSPOT 으로 (좌표는 그림 크기 대비 0~1)
     */
    function caseImages(caseId, title) {
        const box = el('section', null, 'theme-section');
        box.append(el('h2', title, 'section-title'));
        const list = el('div');
        const base = `/api/admin/mystery/cases/${caseId}/images`;
        async function refresh() {
            try {
                const images = await Api.get(base);
                const rows = images.map((i) => {
                    const tr = el('tr');
                    const view = button('보기', async () => {
                        const blob = await Api.blob(`${base}/${i.id}`);
                        const u = URL.createObjectURL(blob);
                        window.open(u, '_blank', 'noopener');
                        setTimeout(() => URL.revokeObjectURL(u), 60_000);
                    });
                    const del = button('지우기', async () => {
                        if (!confirm(`그림 ${i.key} 를 지울까요?`)) return;
                        await AdminReauth.write(() => Api.request('DELETE', `${base}/${encodeURIComponent(i.key)}`));
                        message(`그림 ${i.key} 를 지웠어요.`);
                        refresh();
                    });
                    const actions = el('div', null, 'admin-actions');
                    actions.append(view, del);
                    tr.append(cell(i.key), cell(i.reveal + (i.clue ? ` (${i.clue})` : '')), cell(i.alt),
                        cell(`${i.overlays.length}개`), cell(`${Math.round(i.size / 1024)}KB`), cell(actions));
                    return tr;
                });
                list.replaceChildren(rows.length ? table(['key', '보이는 때', '설명', '겹치는 것', '크기', ''], rows)
                    : el('p', '아직 올린 그림이 없어요.', 'hint'));
            } catch (e) {
                list.replaceChildren(el('p', e.message, 'form-error'));
            }
        }
        const form = el('form', null, 'theme-part-form');
        form.noValidate = true;
        const file = input('file', '', { type: 'file', accept: 'image/png,image/jpeg,image/webp' });
        const key = input('key', '', { maxlength: 30, placeholder: '예: G-04' });
        const reveal = el('select');
        ['ALWAYS', 'CLUE', 'ENDING', 'HIDDEN', 'SOLVED', 'COVER', 'AVATAR'].forEach((v) => {
            const o = el('option', { COVER: '사건 표지', AVATAR: '인물 그림', ALWAYS: '처음부터', CLUE: '단서를 얻으면', ENDING: '진실 엔딩 뒤', HIDDEN: '히든 문제를 연 뒤', SOLVED: '히든을 푼 뒤' }[v]);
            o.value = v;
            reveal.append(o);
        });
        const clue = input('clue', '', { maxlength: 30, placeholder: '단서 key (단서 그림) · 인물 key (인물 그림, 뮤즈는 muse)' });
        const alt = input('alt', '', { maxlength: 200, placeholder: '그림 설명 (화면 읽기용, 정답을 쓰지 않기)' });
        const overlays = input('overlays', '', { textarea: true, rows: 3,
            placeholder: '[{"kind":"TEXT","x":0.9,"y":0.06,"text":"05:11","size":0.04}, {"kind":"HOTSPOT","x":0.4,"y":0.5,"w":0.1,"h":0.1}]' });
        const grid = el('div', null, 'theme-grid');
        grid.append(field('그림 (PNG · JPEG · WebP, 2MB)', file), field('key (같은 key 면 바꾸기)', key), field('보이는 때', reveal),
            field('단서 · 인물 key', clue), field('설명', alt, true), field('겹치는 것 (JSON, 비워도 됨)', overlays, true));
        const send = el('button', '올리기', 'btn btn-primary');
        send.type = 'submit';
        form.append(grid, send);
        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            if (!file.files[0]) {
                message('그림 파일을 고르세요.', 'error');
                return;
            }
            let parsed = null;
            if (overlays.value.trim()) {
                try {
                    parsed = JSON.parse(overlays.value);
                } catch {
                    message('겹치는 것 JSON 을 읽을 수 없어요.', 'error');
                    return;
                }
            }
            const body = new FormData();
            body.append('file', file.files[0]);
            body.append('meta', new Blob([JSON.stringify({ key: key.value.trim(), reveal: reveal.value,
                clue: clue.value.trim() || null, alt: alt.value.trim(), overlays: parsed })], { type: 'application/json' }));
            send.disabled = true;
            try {
                await AdminReauth.write(() => Api.post(base, body));
                message(`그림 ${key.value.trim()} 를 올렸어요.`);
                form.reset();
                refresh();
            } catch (e) {
                message(e.message, 'error');
            } finally {
                send.disabled = false;
            }
        });
        box.append(list, form);
        refresh();
        return box;
    }

    /** 콘텐츠 JSON 편집기 (단계 · 사건 · 퍼즐 공통) */
    function editor(target, id, title, hint) {
        const node = $('editor-template').content.firstElementChild.cloneNode(true);
        node.querySelectorAll('.field').forEach((f) => {
            const control = f.querySelector('input, textarea');
            control.id = `theme-field-${++fieldSeq}`;
            f.querySelector('label').htmlFor = control.id;
        });
        node.querySelector('.theme-part-title').textContent = title;
        node.querySelector('.editor-hint').textContent = hint;
        const json = node.querySelector('.editor-json');
        const result = node.querySelector('.editor-result');
        const base = `/api/admin/content/${target}/${id}`;

        function show(text, kind) {
            result.textContent = text;
            result.className = `message editor-result message-${kind}`;
        }

        function parsed() {
            try {
                return JSON.parse(json.value);
            } catch (e) {
                show(`JSON 을 읽지 못했어요: ${e.message}`, 'error');
                return null;
            }
        }

        async function exported() {
            const password = await askPassword();
            if (!password) return null;
            const content = await Api.post(`${base}/export`, { password });
            return JSON.stringify(content, null, 2);
        }

        node.querySelector('.editor-load').textContent = '불러와 고치기';
        node.querySelector('.editor-load').addEventListener('click', async () => {
            try {
                const text = await exported();
                if (text == null) return;
                json.value = text;
                show('지금 내용을 불러왔어요. 고친 뒤 \'검사만 하기\' → \'넣기\'.', 'success');
            } catch (e) {
                show(e.message, 'error');
            }
        });
        node.querySelector('.editor-export').textContent = '파일로 받기';
        node.querySelector('.editor-export').addEventListener('click', async () => {
            try {
                const text = await exported();
                if (text == null) return;
                const a = el('a');
                a.href = URL.createObjectURL(new Blob([text], { type: 'application/json' }));
                a.download = `${target}-${id}.json`;
                a.click();
                URL.revokeObjectURL(a.href);
                show('파일로 받았어요. 정답이 들어 있으니 공개된 곳에 두지 마세요.', 'success');
            } catch (e) {
                show(e.message, 'error');
            }
        });
        node.querySelector('.editor-file').addEventListener('change', async (event) => {
            const file = event.target.files[0];
            if (file) json.value = await file.text();
        });
        node.querySelector('.editor-check').addEventListener('click', async () => {
            const content = parsed();
            if (!content) return;
            try {
                const r = await Api.post(`${base}/check`, content);
                show(r.ok ? `✅ 넣을 수 있어요 · ${r.summary}` : `❌ ${r.message}`, r.ok ? 'success' : 'error');
            } catch (e) {
                show(e.message, 'error');
            }
        });
        node.querySelector('.editor-save').addEventListener('click', async (event) => {
            const content = parsed();
            if (!content) return;
            if (!confirm('이 내용으로 바꿀까요? 넣으면 준비 중이 되고, 확인한 뒤 \'공개\' 탭에서 공개해야 일반 회원에게 열려요.')) return;
            event.target.disabled = true;
            try {
                const r = await AdminReauth.write(() => Api.request('PUT', base, content));
                show(`넣었어요 · ${r.summary}${r.resetPlays ? ` · 처음부터가 된 판 ${r.resetPlays}` : ''} (버전 #${r.versionId})`, 'success');
                await refreshVersions();
                themes = await Api.get('/api/admin/themes');
            } catch (e) {
                show(e.message, 'error');
            } finally {
                event.target.disabled = false;
            }
        });

        const tbody = node.querySelector('.editor-versions');
        async function refreshVersions() {
            try {
                const versions = await Api.get(`${base}/versions`);
                tbody.replaceChildren(...versions.map((v) => {
                    const tr = el('tr');
                    const restore = button('되돌리기', async () => {
                        if (!confirm(`#${v.id} 버전으로 되돌릴까요? 그 내용을 다시 넣어요 (준비 중이 돼요).`)) return;
                        const r = await AdminReauth.write(() => Api.post(`${base}/versions/${v.id}/restore`));
                        show(`#${v.id} 로 되돌렸어요 · ${r.summary} (버전 #${r.versionId})`, 'success');
                        await refreshVersions();
                    });
                    tr.append(cell(`#${v.id}`), cell(v.createdAt.slice(0, 16).replace('T', ' ')), cell(v.adminNickname),
                        cell(v.note), cell(`${v.size.toLocaleString()}자`), cell(restore));
                    return tr;
                }));
                if (versions.length === 0) {
                    const tr = el('tr');
                    const td = cell('아직 버전이 없어요 (처음 넣을 때 지금 내용이 \'처음 기록\' 으로 남아요).');
                    td.colSpan = 6;
                    tr.append(td);
                    tbody.replaceChildren(tr);
                }
            } catch (e) {
                show(e.message, 'error');
            }
        }
        refreshVersions();
        return node;
    }

    // ---------------------------------------------------------------- 공개

    function publishPanel(t) {
        const wrap = el('div');
        wrap.append(el('p', '콘텐츠를 넣거나 이미지를 바꾸면 저절로 준비 중이 돼요. 체험으로 확인한 뒤 공개하세요. 준비 중에는 관리자 · 테스트 계정만 플레이해요.', 'hint'));
        if (t.kind === 'ESCAPE') {
            t.parts.forEach((part) => {
                const toggle = button(part.released ? '부 비공개로' : '부 공개하기', async () => {
                    await AdminReauth.write(() => Api.request('PUT', `/api/admin/themes/${t.id}/parts/${part.partNo}`,
                        { subtitle: part.subtitle || '', description: part.description || '', released: !part.released }));
                    message(`${part.partNo}부를 ${part.released ? '비공개로 돌렸어요' : '공개했어요'}.`);
                    await load();
                });
                const rows = part.stages.map((s) => {
                    const tr = el('tr');
                    const b = button(s.preparing ? '공개' : '준비 중으로', async () => {
                        await AdminReauth.write(() => Api.post(`/api/admin/stages/${s.stageId}/${s.preparing ? 'publish' : 'prepare'}`));
                        message(`${s.stageNo}단계를 ${s.preparing ? '공개했어요' : '준비 중으로 돌렸어요'}.`);
                        await load();
                    }, s.preparing ? 'btn btn-primary btn-sm' : 'btn btn-secondary btn-sm');
                    tr.append(cell(`${s.stageNo}단계`), cell(Stages.TYPE_LABEL[s.stageType] || s.stageType),
                        cell(s.preparing ? '🛠 준비 중' : '✅ 공개'), cell(b));
                    return tr;
                });
                let body = part.stages.length ? table(['단계', '종류', '상태', '바꾸기'], rows) : el('p', '방이 없는 부예요.', 'hint');
                if (part.mystery) { // 사건이 붙은 부 (V29): 부 공개 + 사건 공개 둘 다 있어야 열린다
                    const m = part.mystery;
                    const caseToggle = button(m.released ? '사건 준비 중으로' : '사건 공개하기', async () => {
                        if (!confirm(m.released ? '사건을 준비 중으로 돌릴까요?' : '사건을 공개할까요? (부도 공개돼 있어야 열려요)')) return;
                        await AdminReauth.write(() => Api.request('PUT', `/api/admin/mystery/cases/${m.caseId}/release`, { released: !m.released }));
                        message(m.released ? '사건을 준비 중으로 돌렸어요.' : '사건을 공개했어요.');
                        await load();
                    }, m.released ? 'btn btn-secondary btn-sm' : 'btn btn-primary btn-sm');
                    body = el('div');
                    body.append(el('p', `🕵️ 사건 · ${mysteryStatus(m)}`), caseToggle);
                }
                wrap.append(section(`${part.partNo}부 · ${part.released ? '✅ 공개' : '🔒 비공개 (목록에 \'준비 중\')'}`, toggle, body));
            });
            return wrap;
        }
        const item = t.kind === 'MYSTERY' ? t.mystery : t.puzzle;
        if (!item) {
            wrap.append(el('p', '먼저 \'콘텐츠\' 탭에서 내용을 넣으세요.', 'hint'));
            return wrap;
        }
        const url = t.kind === 'MYSTERY' ? `/api/admin/mystery/cases/${item.caseId}/release` : `/api/admin/puzzle/sets/${item.setId}/release`;
        const toggle = button(item.released ? '준비 중으로 돌리기' : '공개하기', async () => {
            const text = item.released ? '준비 중으로 돌리면 일반 회원은 플레이할 수 없어요. 돌릴까요?' : '공개하면 일반 회원이 플레이할 수 있어요. 공개할까요?';
            if (!confirm(text)) return;
            await AdminReauth.write(() => Api.request('PUT', url, { released: !item.released }));
            message(item.released ? '준비 중으로 돌렸어요.' : '공개했어요.');
            await load();
        }, item.released ? 'btn btn-secondary' : 'btn btn-primary');
        wrap.append(section(item.released ? '✅ 공개' : '🛠 준비 중', el('p', t.kind === 'MYSTERY' ? mysteryStatus(item) : puzzleStatus(item)), toggle));
        return wrap;
    }

    // ---------------------------------------------------------------- 채팅방

    function chatPanel(t) {
        const wrap = el('div');
        const list = el('div');
        wrap.append(el('p', '단계 방 · 함께 푸는 방 · 후기 방은 내용을 만들 때 저절로 생겨요 (숨기기만 돼요). 관리자 방은 이름과 입장 조건을 골라 만들어요. 시작한 사람 · 누구나 방에 테마를 끝낸 사람이 쓴 글은 스포글로 가려져요.', 'hint'), list);

        async function refresh() {
            const rooms = (await Api.get('/api/admin/chat-rooms')).filter((r) => r.themeId === t.id);
            list.replaceChildren(rooms.length ? table(['방', '종류', '입장 조건', '글', '상태', '관리'], rooms.map(row))
                : el('p', '아직 방이 없어요.', 'hint'));
        }

        function accessSelect(value) {
            const select = el('select');
            Object.entries(ACCESS).forEach(([key, label]) => {
                const o = el('option', label);
                o.value = key;
                o.selected = key === value;
                select.append(o);
            });
            return select;
        }

        function row(room) {
            const tr = el('tr');
            const actions = el('div', null, 'admin-actions');
            actions.append(button(room.hidden ? '보이기' : '숨기기', async () => {
                await AdminReauth.write(() => Api.request('PATCH', `/api/admin/chat-rooms/${room.id}`, { hidden: !room.hidden }));
                message(room.hidden ? '채팅방을 다시 보이게 했어요.' : '채팅방을 숨겼어요. 글은 남아 있어요.');
                await refresh();
            }));
            if (room.kind === 'CUSTOM') {
                actions.append(button('고치기', async () => {
                    const name = input('name', room.name, { maxlength: 30 });
                    name.setAttribute('aria-label', '방 이름');
                    const access = accessSelect(room.access);
                    access.setAttribute('aria-label', '입장 조건');
                    tr.children[0].replaceChildren(name);
                    tr.children[2].replaceChildren(access);
                    tr.children[5].replaceChildren(button('저장', async () => {
                        await AdminReauth.write(() => Api.request('PATCH', `/api/admin/chat-rooms/${room.id}`,
                            { name: name.value, access: access.value }));
                        message('채팅방을 바꿨어요.');
                        await refresh();
                    }), button('취소', refresh));
                    name.focus();
                }));
                const del = button('지우기', async () => {
                    if (!confirm(`'${room.name}' 방을 지울까요? 되돌릴 수 없어요.`)) return;
                    await AdminReauth.write(() => Api.request('DELETE', `/api/admin/chat-rooms/${room.id}`));
                    message('채팅방을 지웠어요.');
                    await refresh();
                });
                del.disabled = room.posts > 0;
                if (room.posts > 0) del.title = '글이 있는 방은 지울 수 없어요. 숨기기를 쓰세요.';
                actions.append(del);
            }
            tr.append(cell(room.name), cell(ROOM_KIND[room.kind] || room.kind),
                cell(room.access ? ACCESS[room.access] : '그 단계에 들어간 사람'), cell(String(room.posts)),
                cell(room.hidden ? '숨김' : '보임'), cell(actions));
            return tr;
        }

        const form = el('form');
        form.noValidate = true;
        const name = input('name', '', { maxlength: 30, required: '' });
        const access = accessSelect('STARTED');
        const grid = el('div', null, 'theme-grid');
        grid.append(field('방 이름 (30자)', name), field('입장 조건', access));
        const create = el('button', '채팅방 만들기', 'btn btn-primary');
        create.type = 'submit';
        form.append(grid, create);
        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            if (!form.reportValidity()) return;
            create.disabled = true;
            try {
                await AdminReauth.write(() => Api.post('/api/admin/chat-rooms', { themeId: t.id, name: name.value, access: access.value }));
                message('채팅방을 만들었어요.');
                name.value = '';
                await refresh();
            } catch (e) {
                message(e.message, 'error');
            } finally {
                create.disabled = false;
            }
        });
        wrap.append(section('관리자 방 만들기', form));
        refresh().catch((e) => message(e.message, 'error'));
        return wrap;
    }

    // ---------------------------------------------------------------- 체험

    function previewPanel(t) {
        const wrap = el('div');
        wrap.append(el('p', '체험은 관리자마다 하나 있는 그림자 계정으로 실제와 똑같이 풀어요. 내 진행에는 기록되지 않고, 준비 중인 콘텐츠도 풀 수 있어요.', 'hint'));
        if (t.kind === 'ESCAPE') {
            t.parts.forEach((part) => {
                if (part.mystery) { // 사건이 붙은 부 (V29): 머더 미스터리 체험 그대로
                    const page = `/admin/themes/mystery-preview/${part.mystery.caseId}`;
                    const play = el('a', '사건 체험하기 (이어서)', 'btn btn-primary');
                    play.href = page;
                    const restart = button('처음부터 체험', async () => {
                        if (!confirm('그림자 계정의 체험 기록을 지우고 처음부터 시작할까요?')) return;
                        await Api.post(`/api/admin/preview/mystery/cases/${part.mystery.caseId}/sessions?restart=true`);
                        location.href = page;
                    }, 'btn btn-secondary');
                    const actions = el('p', null, 'theme-form-actions');
                    actions.append(play, restart);
                    wrap.append(section(`${part.partNo}부 · 사건`, el('p', mysteryStatus(part.mystery)), actions));
                    return;
                }
                if (!part.stages.length) return;
                const rows = part.stages.map((s) => {
                    const tr = el('tr');
                    const play = button('이 단계부터 체험', async () => {
                        await Api.post('/api/admin/preview/start', { stageId: s.stageId });
                        location.href = '/admin/themes/preview';
                    });
                    tr.append(cell(`${s.stageNo}단계`), cell(Stages.TYPE_LABEL[s.stageType] || s.stageType), cell(play));
                    return tr;
                });
                wrap.append(section(`${part.partNo}부`, el('p', '고른 단계는 처음부터, 앞 단계는 탈출한 상태로 시작해요.', 'hint'),
                    table(['단계', '종류', '체험'], rows)));
            });
            const resume = el('a', '하던 체험 이어 하기', 'btn btn-secondary');
            resume.href = '/admin/themes/preview';
            wrap.append(resume, devAccounts());
            return wrap;
        }
        const item = t.kind === 'MYSTERY' ? t.mystery : t.puzzle;
        if (!item) {
            wrap.append(el('p', '먼저 \'콘텐츠\' 탭에서 내용을 넣으세요.', 'hint'));
            return wrap;
        }
        const page = t.kind === 'MYSTERY' ? `/admin/themes/mystery-preview/${item.caseId}` : `/admin/themes/puzzle-preview/${item.setId}`;
        const play = el('a', '체험하기 (이어서)', 'btn btn-primary');
        play.href = page;
        const restart = button('처음부터 체험', async () => {
            if (!confirm('그림자 계정의 체험 기록을 지우고 처음부터 시작할까요?')) return;
            if (t.kind === 'MYSTERY') {
                await Api.post(`/api/admin/preview/mystery/cases/${item.caseId}/sessions?restart=true`);
            } else {
                await Api.post(`/api/admin/preview/puzzles/${item.setId}/reset`);
            }
            location.href = page;
        }, 'btn btn-secondary');
        const actions = el('p', null, 'theme-form-actions');
        actions.append(play, restart);
        wrap.append(section(t.kind === 'MYSTERY' ? '사건 체험' : '퍼즐 체험', el('p', t.kind === 'MYSTERY' ? mysteryStatus(item) : puzzleStatus(item)), actions));
        return wrap;
    }

    /** 테스트 계정 단계 옮기기 (개발에서만, /api/dev/** 가 없으면 숨긴다) */
    function devAccounts() {
        const box = section('테스트 계정 (개발에서만)');
        box.hidden = true;
        const search = input('dev-search', '', { type: 'search', placeholder: '아이디 · 닉네임으로 찾기', autocomplete: 'off' });
        search.setAttribute('aria-label', '계정 찾기');
        const list = el('div');
        box.append(el('p', '테스트 계정(test.local · demo.local)의 1부 진행만 바꿔요. 앞 단계는 탈출로, 고른 단계는 처음부터, 뒤 단계 기록은 지워져요.', 'hint'), search, list);
        let accounts = [];
        const label = (no) => (no >= CLEARED ? '1부 클리어' : `${no}단계`);

        function row(a) {
            const tr = el('tr');
            const select = el('select');
            select.setAttribute('aria-label', `${a.loginId} 보낼 단계`);
            for (let no = 1; no <= CLEARED; no++) {
                const o = el('option', label(no));
                o.value = String(no);
                o.selected = no === a.stageNo;
                select.append(o);
            }
            const move = button('보내기', async () => {
                await Api.post(`/api/dev/rooms/accounts/${a.memberId}/move`, { stageNo: Number(select.value) });
                message(`${a.loginId} → ${label(Number(select.value))}`);
                await refresh();
            });
            const reset = button('처음부터', async () => {
                await Api.post(`/api/dev/rooms/accounts/${a.memberId}/reset`);
                message(`${a.loginId}: ${label(a.stageNo)} 기록을 초기화했어요`);
                await refresh();
            }, 'btn-text');
            reset.disabled = a.stageNo >= CLEARED;
            const moveBox = el('div', null, 'dev-move');
            moveBox.append(select, move);
            tr.append(cell(a.admin ? `${a.loginId} (관리자)` : a.loginId), cell(a.nickname), cell(label(a.stageNo)), cell(moveBox), cell(reset));
            return tr;
        }

        function draw() {
            const q = search.value.trim().toLowerCase();
            const shown = accounts.filter((a) => !q || a.loginId.toLowerCase().includes(q) || a.nickname.toLowerCase().includes(q));
            list.replaceChildren(table(['아이디', '닉네임', '지금', '보내기', '다시'], shown.map(row)));
        }

        async function refresh() {
            try {
                accounts = await Api.get('/api/dev/rooms/accounts');
                box.hidden = false;
                draw();
            } catch (e) {
                box.hidden = true; // 운영에는 개발용 API 가 없다
            }
        }
        search.addEventListener('input', draw);
        refresh();
        return box;
    }

    // ---------------------------------------------------------------- 새 테마

    function newThemePanel() {
        const form = el('form', null, 'theme-form');
        form.noValidate = true;
        const kind = el('select');
        Object.entries(KIND).forEach(([key, label]) => {
            const o = el('option', label);
            o.value = key;
            kind.append(o);
        });
        const slug = input('slug', '', { maxlength: 50, pattern: '[a-z0-9-]+', required: '' });
        const title = input('title', '', { maxlength: 100, required: '' });
        const genre = input('genre', '', { maxlength: 50, required: '' });
        const difficulty = input('difficulty', 2, { type: 'number', min: 1, max: 4, required: '' });
        const description = input('description', '', { textarea: true, maxlength: 300, rows: 2, required: '' });
        const grid = el('div', null, 'theme-grid');
        grid.append(field('종류', kind), field('주소 이름 (영문 소문자 · 숫자 · -)', slug), field('제목', title),
            field('장르', genre), field('난이도 (★ 1~4)', difficulty), field('소개 (스포일러 없이)', description, true));
        const create = el('button', '테마 만들기', 'btn btn-primary');
        create.type = 'submit';
        form.append(el('p', '목록 맨 뒤에 생겨요. 머더 미스터리 · 퍼즐은 만든 뒤 \'콘텐츠\' 탭에서 내용을 넣고, \'공개\' 탭에서 공개해요.', 'hint'), grid, create);
        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            if (!form.reportValidity()) return;
            create.disabled = true;
            try {
                const theme = await AdminReauth.write(() => Api.post('/api/admin/themes', {
                    kind: kind.value, slug: slug.value.trim(), title: title.value, genre: genre.value,
                    difficulty: Number(difficulty.value), description: description.value,
                }));
                message('새 테마를 만들었어요.');
                themes = await Api.get('/api/admin/themes');
                go(theme.id, 'content');
            } catch (e) {
                message(e.message, 'error');
            } finally {
                create.disabled = false;
            }
        });
        return section('새 테마', form);
    }

    window.addEventListener('hashchange', () => {
        readHash();
        render();
    });
    try {
        await load(false);
    } catch (e) {
        message(e.message, 'error');
    }
})();
