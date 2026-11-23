/**
 * 게시판 (피드).
 * - 탭: 전체 게시판(첫 탭, 로그인 후 첫 화면) + 내가 가진 동물의 게시판 (지금은 메인 하나, 해금하면 서브가 늘어남)
 * - 게시판 키: 전체 = 'all', 동물 게시판 = 동물 id 문자열. API 경로 /api/boards/{키}/posts 에 그대로 들어간다
 * - 피드: 커서 방식. 화면 끝에 닿으면 자동으로 다음 묶음, 안 되는 환경을 위해 "더보기" 버튼도 둔다
 * - 사용자 입력(글·댓글·닉네임)은 모두 textContent 로 넣는다 (XSS 방지)
 */
(async () => {
    const $ = (id) => document.getElementById(id);

    const ALL_BOARD = 'all';
    const state = {
        boards: [],
        boardKey: null,
        cursor: null,
        hasNext: false,
        loading: false,
    };

    // ---------- 로그인·상태 확인 ----------
    const session = await Api.restoreSession();
    if (!session) {
        location.replace('/login');
        return;
    }
    if (session.status === 'ONBOARDING') {
        location.replace('/onboarding/test');
        return;
    }

    // ---------- 공통 ----------
    function showError(text) {
        $('form-error').textContent = text;
        $('form-error').hidden = !text;
    }

    /** 서버 시각(LocalDateTime, 한국 시간, 시간대 표기 없음) → "3분 전" */
    function timeAgo(serverTime) {
        const date = new Date(serverTime.slice(0, 19) + '+09:00');
        const seconds = Math.floor((Date.now() - date.getTime()) / 1000);
        if (seconds < 60) return '방금';
        if (seconds < 3600) return `${Math.floor(seconds / 60)}분 전`;
        if (seconds < 86400) return `${Math.floor(seconds / 3600)}시간 전`;
        if (seconds < 86400 * 7) return `${Math.floor(seconds / 86400)}일 전`;
        return date.toLocaleDateString('ko-KR');
    }

    function role(root, name) {
        return root.querySelector(`[data-role="${name}"]`);
    }

    function action(root, name) {
        return root.querySelector(`[data-action="${name}"]`);
    }

    function renderAuthor(root, author) {
        role(root, 'avatar').textContent = author.mainAnimalCode ? AnimalEmoji.of(author.mainAnimalCode) : '👤';
        role(root, 'author').textContent = author.nickname;
    }

    // ---------- 게시판 탭 ----------
    function boardKey(board) {
        return board.type === 'ALL' ? ALL_BOARD : String(board.animal.id);
    }

    /** 탭·머리말에 쓸 이모지와 이름 */
    function boardLabel(board) {
        if (board.type === 'ALL') {
            return { emoji: '🐾', name: '전체', title: '전체 게시판', desc: '모든 동물 친구들이 함께 쓰는 게시판이에요.' };
        }
        return {
            emoji: AnimalEmoji.of(board.animal.code),
            name: board.animal.name,
            title: `${board.animal.name} 게시판`,
            desc: board.animal.description,
        };
    }

    async function loadBoards() {
        state.boards = await Api.get('/api/boards');
        const tabs = $('board-tabs');
        tabs.replaceChildren();
        state.boards.forEach((board) => {
            const label = boardLabel(board);
            const tab = document.createElement('button');
            tab.type = 'button';
            tab.className = 'board-tab';
            tab.dataset.board = boardKey(board);
            tab.textContent = `${label.emoji} ${label.name}`;
            if (board.main) {
                const badge = document.createElement('span');
                badge.className = 'board-tab-badge';
                badge.textContent = '메인';
                tab.append(badge);
            }
            tab.addEventListener('click', () => selectBoard(boardKey(board)));
            tabs.append(tab);
        });

        // ?board=all | ?board=5 (예전 주소 ?animal=5 도 받아준다). 없으면 첫 탭 = 전체 게시판
        const params = new URLSearchParams(location.search);
        const fromUrl = params.get('board') || params.get('animal');
        const initial = state.boards.find((b) => boardKey(b) === fromUrl) || state.boards[0];
        if (initial) await selectBoard(boardKey(initial));
    }

    async function selectBoard(key) {
        const board = state.boards.find((b) => boardKey(b) === key);
        const label = boardLabel(board);
        state.boardKey = key;
        state.cursor = null;
        state.hasNext = false;
        history.replaceState(null, '', `/boards?board=${key}`);

        document.querySelectorAll('.board-tab').forEach((tab) => {
            const selected = tab.dataset.board === key;
            tab.classList.toggle('is-selected', selected);
            tab.setAttribute('aria-current', selected ? 'page' : 'false');
        });
        $('board-emoji').textContent = label.emoji;
        $('board-title').textContent = label.title;
        $('board-desc').textContent = label.desc;
        $('board-header').hidden = false;
        $('composer').hidden = false;
        $('feed').replaceChildren();
        showError('');
        await loadMore();
    }

    // ---------- 피드 ----------
    async function loadMore() {
        if (state.loading || state.boardKey === null) return;
        state.loading = true;
        $('feed-loading').hidden = false;
        $('feed-more').hidden = true;
        const key = state.boardKey;
        try {
            const query = state.cursor ? `?cursor=${state.cursor}` : '';
            const res = await Api.get(`/api/boards/${key}/posts${query}`);
            if (key !== state.boardKey) return; // 그 사이 다른 탭으로 바뀜
            res.posts.forEach((post) => $('feed').append(renderPost(post)));
            state.cursor = res.nextCursor;
            state.hasNext = res.hasNext;
        } catch (e) {
            showError(e.message);
        } finally {
            state.loading = false;
            $('feed-loading').hidden = true;
            $('feed-more').hidden = !state.hasNext;
            $('feed-empty').hidden = $('feed').children.length > 0;
        }
    }

    $('feed-more').addEventListener('click', loadMore);
    // 화면 끝(sentinel)이 보이면 다음 묶음
    new IntersectionObserver((entries) => {
        if (entries.some((e) => e.isIntersecting) && state.hasNext) loadMore();
    }, { rootMargin: '200px' }).observe($('feed-sentinel'));

    // ---------- 글 카드 ----------
    function renderPost(post) {
        const card = $('post-template').content.firstElementChild.cloneNode(true);
        card.dataset.postId = post.id;
        renderAuthor(card, post.author);

        // 메인/서브 표시는 동물 게시판에서만. 전체 게시판은 작성자 아바타(메인 동물 이모지)로 충분하다
        const badge = role(card, 'badge');
        badge.hidden = post.badge === 'ALL';
        badge.textContent = post.badge === 'MAIN' ? '메인' : '서브';
        badge.classList.toggle('is-sub', post.badge === 'SUB');

        role(card, 'time').textContent = timeAgo(post.createdAt) + (post.editedAt ? ' · 수정됨' : '');
        role(card, 'content').textContent = post.content;
        role(card, 'owner-actions').hidden = !post.mine;
        renderLike(card, post.likedByMe, post.likeCount);
        role(card, 'comment-count').textContent = post.commentCount;

        bindPostActions(card, post);
        return card;
    }

    function renderLike(card, liked, count) {
        const button = action(card, 'like');
        button.classList.toggle('is-liked', liked);
        button.setAttribute('aria-pressed', String(liked));
        button.setAttribute('aria-label', liked ? '좋아요 취소' : '좋아요');
        role(card, 'like-icon').textContent = liked ? '♥' : '♡';
        role(card, 'like-count').textContent = count;
    }

    function bindPostActions(card, post) {
        // 좋아요: PUT(누르기) / DELETE(취소)
        action(card, 'like').addEventListener('click', async (event) => {
            const button = event.currentTarget;
            button.disabled = true;
            try {
                const liked = button.classList.contains('is-liked');
                const res = await Api.request(liked ? 'DELETE' : 'PUT', `/api/posts/${post.id}/like`);
                renderLike(card, res.liked, res.likeCount);
            } catch (e) {
                showError(e.message);
            } finally {
                button.disabled = false;
            }
        });

        // 수정
        action(card, 'edit').addEventListener('click', () => {
            role(card, 'edit-text').value = role(card, 'content').textContent;
            role(card, 'content').hidden = true;
            role(card, 'edit-box').hidden = false;
            role(card, 'edit-text').focus();
        });
        action(card, 'edit-cancel').addEventListener('click', () => {
            role(card, 'content').hidden = false;
            role(card, 'edit-box').hidden = true;
        });
        action(card, 'edit-save').addEventListener('click', async (event) => {
            const content = role(card, 'edit-text').value.trim();
            if (!content) return;
            event.currentTarget.disabled = true;
            try {
                const updated = await Api.request('PATCH', `/api/posts/${post.id}`, { content });
                card.replaceWith(renderPost(updated));
            } catch (e) {
                showError(e.message);
                event.currentTarget.disabled = false;
            }
        });

        // 삭제
        action(card, 'delete').addEventListener('click', async () => {
            if (!confirm('이 글을 삭제할까요?')) return;
            try {
                await Api.request('DELETE', `/api/posts/${post.id}`);
                card.remove();
                $('feed-empty').hidden = $('feed').children.length > 0;
            } catch (e) {
                showError(e.message);
            }
        });

        // 댓글 열기·닫기
        const comments = { cursor: null, hasNext: false, loaded: false };
        action(card, 'comments').addEventListener('click', async (event) => {
            const section = role(card, 'comments');
            section.hidden = !section.hidden;
            event.currentTarget.setAttribute('aria-expanded', String(!section.hidden));
            if (!section.hidden && !comments.loaded) {
                comments.loaded = true;
                await loadComments(card, post, comments);
            }
            if (!section.hidden) role(card, 'comment-input').focus();
        });
        action(card, 'comments-more').addEventListener('click', () => loadComments(card, post, comments));

        role(card, 'comment-form').addEventListener('submit', async (event) => {
            event.preventDefault();
            const input = role(card, 'comment-input');
            const content = input.value.trim();
            if (!content) return;
            input.disabled = true;
            try {
                const created = await Api.post(`/api/posts/${post.id}/comments`, { content });
                // 오래된 순 목록이라, 아직 안 불러온 댓글이 남아 있으면 끝에 붙이지 않는다 (더보기로 나중에 보임)
                if (!comments.hasNext) role(card, 'comment-list').append(renderComment(card, created));
                const count = role(card, 'comment-count');
                count.textContent = Number(count.textContent) + 1;
                input.value = '';
            } catch (e) {
                showError(e.message);
            } finally {
                input.disabled = false;
                input.focus();
            }
        });
    }

    // ---------- 댓글 ----------
    async function loadComments(card, post, comments) {
        try {
            const query = comments.cursor ? `?cursor=${comments.cursor}` : '';
            const res = await Api.get(`/api/posts/${post.id}/comments${query}`);
            res.comments.forEach((c) => role(card, 'comment-list').append(renderComment(card, c)));
            comments.cursor = res.nextCursor;
            comments.hasNext = res.hasNext;
            action(card, 'comments-more').hidden = !res.hasNext;
        } catch (e) {
            showError(e.message);
        }
    }

    function renderComment(card, comment) {
        const item = $('comment-template').content.firstElementChild.cloneNode(true);
        renderAuthor(item, comment.author);
        role(item, 'time').textContent = timeAgo(comment.createdAt);
        role(item, 'content').textContent = comment.content;
        const deleteButton = action(item, 'delete-comment');
        deleteButton.hidden = !comment.mine;
        deleteButton.addEventListener('click', async () => {
            if (!confirm('댓글을 삭제할까요?')) return;
            try {
                await Api.request('DELETE', `/api/comments/${comment.id}`);
                item.remove();
                const count = role(card, 'comment-count');
                count.textContent = Math.max(0, Number(count.textContent) - 1);
            } catch (e) {
                showError(e.message);
            }
        });
        return item;
    }

    // ---------- 글쓰기 ----------
    const composerText = $('composer-text');
    composerText.addEventListener('input', () => {
        const length = composerText.value.length;
        $('composer-count').textContent = `${length} / 500`;
        $('composer-submit').disabled = composerText.value.trim() === '';
    });

    $('composer').addEventListener('submit', async (event) => {
        event.preventDefault();
        const content = composerText.value.trim();
        if (!content) return;
        $('composer-submit').disabled = true;
        try {
            const post = await Api.post(`/api/boards/${state.boardKey}/posts`, { content });
            $('feed').prepend(renderPost(post));
            $('feed-empty').hidden = true;
            composerText.value = '';
            $('composer-count').textContent = '0 / 500';
            showError('');
        } catch (e) {
            showError(e.message);
            $('composer-submit').disabled = false;
        }
    });

    // ---------- 시작 ----------
    try {
        await loadBoards();
    } catch (e) {
        showError(e.message);
    }
})();
