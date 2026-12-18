/**
 * 테마 관리 · 체험 (/admin/themes, 관리자). 관리자가 아니면 첫 화면으로 보낸다 (서버도 /api/admin/** 를 관리자만 통과시킨다).
 * - 테마 정보 · 부 정보 저장: 비밀번호 재확인(ADMIN_014)이 필요하면 물어본 뒤 다시 보낸다 (admin-reauth.js)
 * - 단계 표: 콘텐츠가 있는지 · 몇 개인지만 (정답 · 진상 값은 오지 않는다)
 * - 체험하기: 관리자의 그림자 계정을 그 방으로 보내고 (POST /api/admin/preview/start) 체험 화면으로 간다
 * - 머더 미스터리 테마: 부 대신 사건 하나 — 준비 정도(개수) · JSON 으로 내용 넣기 · 공개 · 체험하기 (/admin/themes/mystery-preview/{caseId})
 * - 새 테마 만들기 (목록 맨 뒤)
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
        if (theme.kind === 'PUZZLE') {
            // 퍼즐은 부 대신 묶음 하나 (몇 부작은 늘 1 — 칸은 숨기고 값은 그대로 보낸다)
            form.elements.plannedParts.closest('.field').hidden = true;
            node.querySelector('.theme-admin-title').textContent += ' · 퍼즐';
            node.querySelector('.theme-parts').replaceChildren(puzzleSection(theme));
            return node;
        }
        if (theme.kind === 'MYSTERY') {
            // 머더 미스터리는 부 대신 사건 하나 (몇 부작은 늘 1 — 칸은 숨기고 값은 그대로 보낸다)
            form.elements.plannedParts.closest('.field').hidden = true;
            node.querySelector('.theme-admin-title').textContent += ' · 머더 미스터리';
            node.querySelector('.theme-parts').replaceChildren(mysterySection(theme));
            return node;
        }
        node.querySelector('.theme-parts').replaceChildren(...theme.parts.map((part) => partSection(theme, part)));
        return node;
    }

    // ---------- 머더 미스터리 사건 ----------

    /** 사건 준비 정도: 개수만 (정답 · 대사 값은 오지 않는다) */
    function mysteryStatus(m) {
        if (!m) return '아직 사건 내용이 없어요. 아래에서 JSON 으로 넣으세요.';
        return `「${m.title}」 · ${m.released ? '✅ 공개' : '🛠 비공개'} · 단계 ${m.stages} · 인물 ${m.npcs} · 단서 ${m.clues}`
            + ` · 질문 ${m.questions} · 대화 ${m.dialogues} · 엔딩 ${m.endings} · 시작한 판 ${m.plays}`;
    }

    function mysterySection(theme) {
        const m = theme.mystery;
        const node = $('mystery-template').content.firstElementChild.cloneNode(true);
        linkLabels(node);
        node.querySelector('.theme-mystery-status').textContent = mysteryStatus(m);

        const play = node.querySelector('.theme-mystery-play');
        const release = node.querySelector('.theme-mystery-release');
        play.hidden = !m || m.stages === 0;
        release.hidden = !m;
        node.querySelector('.theme-mystery-actions').hidden = !m;
        if (m) {
            play.href = `/admin/themes/mystery-preview/${m.caseId}`;
            release.textContent = m.released ? '비공개로 돌리기' : '공개하기';
            release.addEventListener('click', async () => {
                const text = m.released
                    ? '비공개로 돌리면 일반 회원은 이 사건을 시작할 수 없어요. 돌릴까요?'
                    : '공개하면 일반 회원이 이 사건을 시작할 수 있고, 공개 중에는 내용을 바꿀 수 없어요. 공개할까요?';
                if (!confirm(text)) return;
                release.disabled = true;
                try {
                    await AdminReauth.write(() => Api.request('PUT', `/api/admin/mystery/cases/${m.caseId}/release`, { released: !m.released }));
                    message(m.released ? '사건을 비공개로 돌렸어요.' : '사건을 공개했어요.');
                    await load();
                } catch (e) {
                    message(e.message, 'error');
                    release.disabled = false;
                }
            });
        }

        const form = node.querySelector('.theme-mystery-form');
        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            const file = form.elements.file.files[0];
            const text = file ? await file.text() : form.elements.json.value;
            let content;
            try {
                content = JSON.parse(text);
            } catch (e) {
                message(`JSON 을 읽지 못했어요: ${e.message}`, 'error');
                return;
            }
            if (m && m.plays > 0 && !confirm(`이 사건의 플레이 기록 ${m.plays}판(체험 포함)이 지워져요. 넣을까요?`)) return;
            const button = form.querySelector('button[type="submit"]');
            button.disabled = true;
            try {
                const result = await AdminReauth.write(() => Api.request('PUT', `/api/admin/mystery/themes/${theme.id}/content`, content));
                message(`사건 내용을 넣었어요.${result.deletedPlays ? ` (플레이 기록 ${result.deletedPlays}판을 지웠어요)` : ''}`);
                await load();
            } catch (e) {
                message(e.message, 'error');
                button.disabled = false;
            }
        });
        return node;
    }

    // ---------- 퍼즐 묶음 ----------

    /** 묶음 상태: 개수 · 공개만 (판 · 정답 값은 오지 않는다) */
    function puzzleStatus(p) {
        if (!p) return '아직 퍼즐 내용이 없어요. 아래에서 JSON 으로 넣으세요.';
        return `「${p.title}」 · ${p.released ? '✅ 공개' : '🛠 비공개'} · 수식 문제 ${p.problems} · 시작한 진행 ${p.plays}`;
    }

    function puzzleSection(theme) {
        const p = theme.puzzle;
        const node = $('puzzle-template').content.firstElementChild.cloneNode(true);
        linkLabels(node);
        node.querySelector('.theme-mystery-status').textContent = puzzleStatus(p);
        const play = node.querySelector('.theme-mystery-play');
        const release = node.querySelector('.theme-mystery-release');
        node.querySelector('.theme-mystery-actions').hidden = !p;
        if (p) {
            play.href = `/puzzle/${p.setId}`;
            release.textContent = p.released ? '비공개로 돌리기' : '공개하기';
            release.addEventListener('click', async () => {
                const text = p.released
                    ? '비공개로 돌리면 일반 회원은 이 퍼즐을 시작할 수 없어요. 돌릴까요?'
                    : '공개하면 일반 회원이 이 퍼즐을 시작할 수 있고, 공개 중에는 내용을 바꿀 수 없어요. 공개할까요?';
                if (!confirm(text)) return;
                release.disabled = true;
                try {
                    await AdminReauth.write(() => Api.request('PUT', `/api/admin/puzzle/sets/${p.setId}/release`, { released: !p.released }));
                    message(p.released ? '퍼즐을 비공개로 돌렸어요.' : '퍼즐을 공개했어요.');
                    await load();
                } catch (e) {
                    message(e.message, 'error');
                    release.disabled = false;
                }
            });
        }

        const form = node.querySelector('.theme-mystery-form');
        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            const file = form.elements.file.files[0];
            const text = file ? await file.text() : form.elements.json.value;
            let content;
            try {
                content = JSON.parse(text);
            } catch (e) {
                message(`JSON 을 읽지 못했어요: ${e.message}`, 'error');
                return;
            }
            if (p && p.plays > 0 && !confirm(`이 퍼즐의 진행 ${p.plays}개(4단계 기록 포함)가 지워져요. 넣을까요?`)) return;
            const button = form.querySelector('button[type="submit"]');
            button.disabled = true;
            try {
                const result = await AdminReauth.write(() => Api.request('PUT', `/api/admin/puzzle/themes/${theme.id}/content`, content));
                message(`퍼즐 내용을 넣었어요.${result.deletedPlays ? ` (진행 ${result.deletedPlays}개를 지웠어요)` : ''}`);
                await load();
            } catch (e) {
                message(e.message, 'error');
                button.disabled = false;
            }
        });
        return node;
    }

    // ---------- 새 테마 ----------

    $('theme-new-form').addEventListener('submit', async (event) => {
        event.preventDefault();
        const form = event.target;
        if (!form.reportValidity()) return;
        const button = form.querySelector('button[type="submit"]');
        button.disabled = true;
        try {
            await AdminReauth.write(() => Api.post('/api/admin/themes', {
                kind: form.elements.kind.value,
                slug: form.elements.slug.value.trim(),
                title: form.elements.title.value,
                genre: form.elements.genre.value,
                difficulty: Number(form.elements.difficulty.value),
                description: form.elements.description.value,
            }));
            message('새 테마를 만들었어요.');
            form.reset();
            form.closest('details').open = false;
            await load();
        } catch (e) {
            message(e.message, 'error');
        } finally {
            button.disabled = false;
        }
    });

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
