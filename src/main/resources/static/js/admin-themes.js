/**
 * 테마 관리 · 체험 (/admin/themes, 관리자). 관리자가 아니면 첫 화면으로 보낸다 (서버도 /api/admin/** 를 관리자만 통과시킨다).
 * - 테마 정보 · 부 정보 저장: 비밀번호 재확인(ADMIN_014)이 필요하면 물어본 뒤 다시 보낸다 (admin-reauth.js)
 * - 단계 표: 콘텐츠가 있는지 · 몇 개인지만 (정답 · 진상 값은 오지 않는다)
 * - 체험하기: 관리자의 그림자 계정을 그 방으로 보내고 (POST /api/admin/preview/start) 체험 화면으로 간다
 * 값은 textContent · value 로만 넣는다
 */
(async () => {
    const $ = (id) => document.getElementById(id);
    const REWARD_LABEL = { CARD: '바늘 카드', PICTURE: '그림' };
    let fieldSeq = 0;

    const me = await Api.me();
    if (!me || me.role !== 'ADMIN') {
        location.replace('/');
        return;
    }
    $('themes-loading').hidden = true;
    $('themes-body').hidden = false;

    function message(text, kind = 'success') {
        $('themes-message').textContent = text;
        $('themes-message').className = `message message-${kind}`;
    }

    /** 복사한 틀의 label 과 입력칸을 id 로 잇는다 (스크린리더가 이름을 읽게) */
    function linkLabels(root) {
        root.querySelectorAll('.field').forEach((field) => {
            const label = field.querySelector('label');
            const input = field.querySelector('input:not([type="checkbox"]), textarea');
            if (!label || !input) return;
            input.id = `theme-field-${++fieldSeq}`;
            label.htmlFor = input.id;
        });
    }

    function cell(content) {
        const td = document.createElement('td');
        if (content instanceof Node) td.append(content);
        else td.textContent = content;
        return td;
    }

    /** 폼 제출: 버튼을 잠그고 저장, 성공하면 새 값으로 다시 그린다 */
    function onSave(form, save, done) {
        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            if (!form.reportValidity()) return;
            const button = form.querySelector('button[type="submit"]');
            button.disabled = true;
            try {
                const theme = await AdminReauth.write(save);
                message(done);
                render(theme);
            } catch (e) {
                message(e.message, 'error');
            } finally {
                button.disabled = false;
            }
        });
    }

    /** 단계 하나의 콘텐츠 준비 정도: "문제 ✓ · 정답 2 · 힌트 3 · 그림 1 · 대화 ✓ · 질문 40 · 보상 그림(그림 있음)" */
    function readiness(s) {
        const parts = [
            s.puzzle ? '문제 ✓' : '문제 없음',
            `정답 ${s.answers}`,
            `힌트 ${s.hints}`,
        ];
        if (s.images) parts.push(`그림 ${s.images}`);
        if (s.dialogue) parts.push('대화 ✓');
        if (s.stageType === 'TURTLE_SOUP') parts.push(`질문 ${s.questions}`);
        if (s.reward) {
            const picture = s.reward === 'PICTURE' ? (s.rewardImage ? ' (그림 있음)' : ' (그림 없음)') : '';
            parts.push(`보상 ${REWARD_LABEL[s.reward] || s.reward}${picture}`);
        } else {
            parts.push('보상 없음');
        }
        const span = document.createElement('span');
        span.textContent = parts.join(' · ');
        // 풀 수 없는 방 (문제나 정답이 없음) 은 눈에 띄게
        if (!s.puzzle || !s.answers) span.className = 'theme-missing';
        return span;
    }

    function stageRow(s) {
        const tr = document.createElement('tr');
        const state = document.createElement('span');
        state.className = s.preparing ? 'stage-state is-preparing' : 'stage-state is-open';
        state.textContent = s.preparing ? '🛠 준비 중' : '✅ 공개';
        const play = document.createElement('button');
        play.type = 'button';
        play.className = 'btn btn-secondary btn-sm';
        play.textContent = '체험하기';
        play.setAttribute('aria-label', `${s.stageNo}단계 체험하기`);
        play.addEventListener('click', async () => {
            play.disabled = true;
            try {
                await Api.post('/api/admin/preview/start', { stageId: s.stageId });
                location.href = '/admin/themes/preview';
            } catch (e) {
                message(e.message, 'error');
                play.disabled = false;
            }
        });
        tr.append(cell(`${s.stageNo}단계`), cell(Stages.TYPE_LABEL[s.stageType] || s.stageType), cell(state),
            cell(readiness(s)), cell(play));
        if (s.preparing) tr.classList.add('is-preparing');
        return tr;
    }

    function partSection(theme, part) {
        const node = $('part-template').content.firstElementChild.cloneNode(true);
        linkLabels(node);
        const subtitle = part.subtitle ? ` · ${part.subtitle}` : '';
        node.querySelector('.theme-part-title').textContent = `${part.partNo}부${subtitle}${part.released ? '' : ' (비공개)'}`;
        const form = node.querySelector('form');
        form.elements.subtitle.value = part.subtitle || '';
        form.elements.description.value = part.description || '';
        form.elements.released.checked = part.released;
        onSave(form, () => Api.request('PUT', `/api/admin/themes/${theme.id}/parts/${part.partNo}`, {
            subtitle: form.elements.subtitle.value,
            description: form.elements.description.value,
            released: form.elements.released.checked,
        }), `${part.partNo}부 정보를 저장했어요.`);
        node.querySelector('tbody').replaceChildren(...part.stages.map(stageRow));
        node.querySelector('.admin-table-wrap').hidden = part.stages.length === 0;
        node.querySelector('.theme-part-empty').hidden = part.stages.length > 0;
        return node;
    }

    function themeSection(theme) {
        const node = $('theme-template').content.firstElementChild.cloneNode(true);
        node.dataset.themeId = theme.id;
        linkLabels(node);
        node.querySelector('.theme-admin-title').textContent = `${theme.title}${theme.featured ? ' · 대표' : ''}`;
        const form = node.querySelector('form');
        for (const name of ['title', 'genre', 'difficulty', 'plannedParts', 'displayOrder', 'description']) {
            form.elements[name].value = theme[name];
        }
        form.elements.featured.checked = theme.featured;
        onSave(form, () => Api.request('PUT', `/api/admin/themes/${theme.id}`, {
            title: form.elements.title.value,
            genre: form.elements.genre.value,
            difficulty: Number(form.elements.difficulty.value),
            plannedParts: Number(form.elements.plannedParts.value),
            displayOrder: Number(form.elements.displayOrder.value),
            description: form.elements.description.value,
            featured: form.elements.featured.checked,
        }), '테마 정보를 저장했어요.');
        node.querySelector('.theme-parts').replaceChildren(...theme.parts.map((part) => partSection(theme, part)));
        return node;
    }

    /** 저장한 테마 하나만 다시 그린다. 대표를 바꾸면 다른 테마도 바뀌므로 전부 다시 받는다 */
    async function render(theme) {
        if (theme.featured) {
            await load();
            return;
        }
        const old = document.querySelector(`.theme-admin[data-theme-id="${theme.id}"]`);
        if (old) old.replaceWith(themeSection(theme));
    }

    async function load() {
        try {
            const themes = await Api.get('/api/admin/themes');
            $('themes').replaceChildren(...themes.map(themeSection));
        } catch (e) {
            message(e.message, 'error');
        }
    }

    await load();
})();
