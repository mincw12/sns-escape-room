/**
 * 전체 게시판 목록 (첫 화면 "/"). 글 게시판 형식: 제목 [댓글 수] · 작성자 · 작성일 · 조회수.
 * - 번호 페이지. 주소의 ?page=N (1부터) 와 맞춰서 뒤로 가기·새로고침해도 같은 쪽이 보인다. 서버 API 는 0부터
 * - 제목을 누르면 글 상세 (/board/{id}?page=N, 목록으로 돌아올 쪽을 넘긴다)
 * - 글쓰기: 제목(필수) + 본문. 올리면 그 글 상세로 간다
 * - 작성자 칭호는 나중에 (PLAN.md 6-1, 예정)
 * 1단계(튜토리얼)를 깨기 전이면 방탈출(/room)로 보낸다 (서버도 게시판 API 를 막는다).
 */
(() => {
    const $ = (id) => document.getElementById(id);
    const PAGES_PER_GROUP = 10;
    let current = 1;

    function showError(text) {
        $('form-error').textContent = text;
        $('form-error').hidden = !text;
    }

    function pageFromUrl() {
        const n = Number(new URLSearchParams(location.search).get('page'));
        return Number.isInteger(n) && n >= 1 ? n : 1;
    }

    // ---------- 목록 ----------

    function row(post) {
        const tr = document.createElement('tr');
        if (post.mine) tr.classList.add('is-mine');

        const title = document.createElement('td');
        title.className = 'col-title';
        const link = document.createElement('a');
        link.href = `/board/${post.id}?page=${current}`;
        link.textContent = post.title;
        title.append(link);
        if (post.commentCount > 0) {
            const count = document.createElement('span');
            count.className = 'board-comment-count';
            count.append(Community.icon('chat'), String(post.commentCount));
            count.setAttribute('aria-label', `댓글 ${post.commentCount}개`);
            title.append(' ', count);
        }

        const author = document.createElement('td');
        author.className = 'col-author';
        const face = document.createElement('span');
        face.className = 'post-avatar';
        face.setAttribute('aria-hidden', 'true');
        Community.avatar(face, post.author);
        author.append(face, post.author.nickname);
        const badge = BoardFormat.titleBadge(post.author.title);
        if (badge) author.append(' ', badge);

        const date = document.createElement('td');
        date.className = 'col-date';
        date.textContent = BoardFormat.listDate(post.createdAt);
        date.title = BoardFormat.fullDate(post.createdAt);

        const views = document.createElement('td');
        views.className = 'col-views';
        views.textContent = post.viewCount;
        views.dataset.label = '조회';

        tr.append(title, author, date, views);
        return tr;
    }

    async function load(page, { push = false } = {}) {
        $('board-loading').hidden = false;
        try {
            const res = await Api.get(`/api/boards/all/posts?page=${page - 1}`);
            if (res.totalPages > 0 && page > res.totalPages) {
                // 마지막 쪽 글이 지워졌거나 주소를 직접 고친 경우 → 마지막 쪽
                await load(res.totalPages, { push: false });
                return;
            }
            current = page;
            if (push) history.pushState({ page }, '', page === 1 ? '/' : `/?page=${page}`);
            else if (page !== pageFromUrl()) history.replaceState({ page }, '', page === 1 ? '/' : `/?page=${page}`);
            $('board-rows').replaceChildren(...res.content.map(row));
            $('board-empty').hidden = res.content.length > 0;
            $('board-table').hidden = res.content.length === 0;
            renderPager(res.totalPages);
            showError('');
        } catch (e) {
            showError(e.message);
        } finally {
            $('board-loading').hidden = true;
        }
    }

    /** « ‹ 1 2 … 10 › » — 10쪽씩 묶어서 보여 준다 */
    function renderPager(totalPages) {
        const pager = $('pager');
        if (totalPages <= 1) {
            pager.replaceChildren();
            return;
        }
        const start = Math.floor((current - 1) / PAGES_PER_GROUP) * PAGES_PER_GROUP + 1;
        const end = Math.min(start + PAGES_PER_GROUP - 1, totalPages);
        const buttons = [];
        const add = (label, page, { aria, active = false, disabled = false } = {}) => {
            const b = document.createElement('button');
            b.type = 'button';
            b.className = 'pager-btn';
            b.textContent = label;
            if (aria) b.setAttribute('aria-label', aria);
            if (active) b.setAttribute('aria-current', 'page');
            b.disabled = disabled || active;
            b.addEventListener('click', () => {
                load(page, { push: true });
                window.scrollTo({ top: 0 });
            });
            buttons.push(b);
        };
        add('«', 1, { aria: '첫 쪽', disabled: current === 1 });
        add('‹', Math.max(1, start - 1), { aria: '앞 10쪽', disabled: start === 1 });
        for (let p = start; p <= end; p++) add(String(p), p, { aria: `${p}쪽`, active: p === current });
        add('›', Math.min(totalPages, end + 1), { aria: '다음 10쪽', disabled: end === totalPages });
        add('»', totalPages, { aria: '마지막 쪽', disabled: current === totalPages });
        pager.replaceChildren(...buttons);
    }

    window.addEventListener('popstate', () => load(pageFromUrl()));

    // ---------- 글쓰기 ----------

    const form = $('write-form');
    const titleInput = $('write-title');
    const contentInput = $('write-content');

    function updateSubmit() {
        $('write-count').textContent = `${contentInput.value.length} / 500`;
        $('write-submit').disabled = !titleInput.value.trim() || !contentInput.value.trim();
    }

    $('write-toggle').addEventListener('click', () => {
        $('write-error').hidden = true;
        $('write-dialog').showModal();
        titleInput.focus();
    });
    $('write-cancel').addEventListener('click', () => $('write-dialog').close());
    titleInput.addEventListener('input', updateSubmit);
    contentInput.addEventListener('input', updateSubmit);

    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        const title = titleInput.value.trim();
        const content = contentInput.value.trim();
        if (!title || !content) return;
        $('write-submit').disabled = true;
        try {
            const post = await Api.post('/api/boards/all/posts', { title, content });
            location.href = `/board/${post.id}`;
        } catch (e) {
            // BOARD_006 정답이 들어 있음 / BOARD_007 제재 / BOARD_008 제목 없음
            $('write-error').textContent = e.message;
            $('write-error').hidden = false;
            $('write-submit').disabled = false;
        }
    });

    // ---------- 시작 ----------

    (async () => {
        const me = await Api.me();
        if (!me) {
            location.replace('/login');
            return;
        }
        if (!me.snsUnlocked) {
            location.replace('/room');
            return;
        }
        await load(pageFromUrl());
    })();
})();
