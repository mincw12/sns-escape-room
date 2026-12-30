/**
 * 피드 (글쓰기 · 글 목록 · 좋아요 · 수정/삭제 · 댓글). 채팅방 화면이 쓴다 (전체 게시판은 목록 → 상세 형식이라 board.js).
 * 화면에 templates/fragments/feed.html 조각이 있어야 하고, 각 화면의 JS 가 Feed.start(API 경로, 옵션) 를 호출한다.
 * - API 경로: 채팅방 = /api/chat-rooms/{방 id}. 글 목록 · 쓰기는 {경로}/posts
 * - 스포글(깬 사람이 쓴 글)은 서버가 masked 로 알려 주면 파랗게 가리고, 누르면 보여 준다 (PLAN.md 6-2)
 * - 내 글이 다른 사람에게 숨겨졌으면(hiddenFromOthers) '숨김 · 나만 보여요' 표시
 * - 커서 방식. 화면 끝에 닿으면 자동으로 다음 묶음, 안 되는 환경을 위해 "더보기" 버튼도 둔다
 * - 사용자 입력(글·댓글·닉네임)은 모두 textContent 로 넣는다 (XSS 방지)
 */
const Feed = (() => {
    const $ = (id) => document.getElementById(id);

    const state = {
        base: null,
        hideSpoilers: false,
        cursor: null,
        hasNext: false,
        loading: false,
        /** 목록을 새로 시작할 때마다 +1. 그 전에 보낸 요청이 늦게 와도 새 목록에 섞지 않는다 */
        generation: 0,
    };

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
        // 아바타 = 닉네임 첫 글자 (탈퇴한 회원은 👤). 동물은 쓰지 않는다 (PLAN.md 5-1)
        Community.avatar(role(root, 'avatar'), author);
        role(root, 'author').textContent = author.nickname;
        const stage = role(root, 'author-stage');
        stage.textContent = author.stageNo ? `${author.stageNo}단계` : '';
        stage.hidden = !author.stageNo;
        // 작성자 칭호 (고른 업적 이름, 없으면 숨김)
        const title = role(root, 'author-title');
        if (title) {
            title.textContent = author.title || '';
            title.hidden = !author.title;
        }
    }

    /**
     * 스포글 가림 · 숨김 표시 (글과 댓글 공통).
     * masked 면 내용 대신 파란 가림막을 보여 주고, 누르면 내용이 보인다.
     */
    function renderSpoiler(root, item) {
        const content = role(root, 'content');
        const mask = role(root, 'spoiler-mask');
        role(root, 'spoiler-badge').hidden = !item.spoiler || item.masked;
        role(root, 'hidden-badge').hidden = !item.hiddenFromOthers;
        mask.hidden = !item.masked;
        content.hidden = item.masked;
        if (item.masked) {
            const label = [...mask.childNodes];
            mask.setAttribute('aria-expanded', 'false');
            mask.addEventListener('click', () => {
                content.hidden = !content.hidden;
                mask.setAttribute('aria-expanded', String(!content.hidden));
                if (content.hidden) mask.replaceChildren(...label);
                else mask.replaceChildren(Community.icon('eye'), '다시 가리기');
            });
        }
    }

    // ---------- 피드 ----------
    async function loadMore() {
        if (state.loading || state.base === null) return;
        state.loading = true;
        const generation = state.generation;
        $('feed-loading').hidden = false;
        $('feed-more').hidden = true;
        try {
            const params = new URLSearchParams();
            if (state.cursor) params.set('cursor', state.cursor);
            if (state.hideSpoilers) params.set('hideSpoilers', 'true');
            const query = params.toString() ? `?${params}` : '';
            const res = await Api.get(`${state.base}/posts${query}`);
            if (generation !== state.generation) return; // 그 사이 목록을 새로 시작함 (필터를 바꿈)
            res.posts.forEach((post) => $('feed').append(renderPost(post)));
            state.cursor = res.nextCursor;
            state.hasNext = res.hasNext;
        } catch (e) {
            if (generation === state.generation) showError(e.message);
        } finally {
            if (generation === state.generation) {
                state.loading = false;
                $('feed-loading').hidden = true;
                $('feed-more').hidden = !state.hasNext;
                $('feed-empty').hidden = $('feed').children.length > 0;
            }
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

        role(card, 'time').textContent = timeAgo(post.createdAt) + (post.editedAt ? ' · 수정됨' : '');
        role(card, 'content').textContent = post.content;
        renderSpoiler(card, post);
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
        // loaded 는 첫 묶음을 받아 온 뒤에만 true (실패하면 다시 열 때 또 받는다). loading 은 같은 요청이 겹치지 않게
        const comments = { cursor: null, hasNext: false, loaded: false, loading: false };
        action(card, 'comments').addEventListener('click', async (event) => {
            const section = role(card, 'comments');
            section.hidden = !section.hidden;
            event.currentTarget.setAttribute('aria-expanded', String(!section.hidden));
            if (!section.hidden && !comments.loaded) {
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
                if (typeof Achievements !== 'undefined') Achievements.check();
                // 오래된 순 목록이라, 아직 안 불러온 댓글이 남아 있으면 끝에 붙이지 않는다 (더보기로 나중에 보임)
                if (!comments.hasNext) CommentThread.place(role(card, 'comment-list'), renderComment(card, created), created);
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
    /** 댓글 다음 묶음. 이미 받는 중이면 아무것도 하지 않는다. 성공했을 때만 loaded · 커서를 바꾼다 (CLAUDE_REVIEW P1-2) */
    async function loadComments(card, post, comments) {
        if (comments.loading) return;
        comments.loading = true;
        const more = action(card, 'comments-more');
        more.disabled = true;
        try {
            const params = new URLSearchParams();
            if (comments.cursor) params.set('cursor', comments.cursor);
            if (state.hideSpoilers) params.set('hideSpoilers', 'true'); // 스포글 숨기기면 스포 댓글도 뺀다
            const query = params.toString() ? `?${params}` : '';
            const res = await Api.get(`/api/posts/${post.id}/comments${query}`);
            res.comments.forEach((c) => CommentThread.place(role(card, 'comment-list'), renderComment(card, c), c));
            comments.cursor = res.nextCursor;
            comments.hasNext = res.hasNext;
            comments.loaded = true;
            more.hidden = !res.hasNext;
        } catch (e) {
            showError(e.message);
        } finally {
            comments.loading = false;
            more.disabled = false;
        }
    }

    function renderComment(card, comment) {
        const item = $('comment-template').content.firstElementChild.cloneNode(true);
        renderAuthor(item, comment.author);
        role(item, 'time').textContent = timeAgo(comment.createdAt);
        role(item, 'content').textContent = comment.content;
        renderSpoiler(item, comment);
        const deleteButton = action(item, 'delete-comment');
        deleteButton.hidden = !comment.mine;
        deleteButton.addEventListener('click', async () => {
            if (!confirm('댓글을 삭제할까요?')) return;
            try {
                await Api.request('DELETE', `/api/comments/${comment.id}`);
                CommentThread.removeItem(item);
                const count = role(card, 'comment-count');
                count.textContent = Math.max(0, Number(count.textContent) - 1);
            } catch (e) {
                showError(e.message);
            }
        });
        // 답글: 부모 밑에 바로 놓는다 (글 카드의 댓글 목록 안에서)
        CommentThread.attachReply(item, comment, async (content, parentId) => {
            try {
                const postId = card.dataset.postId;
                const reply = await Api.post(`/api/posts/${postId}/comments`, { content, parentId });
                CommentThread.place(role(card, 'comment-list'), renderComment(card, reply), reply);
                const count = role(card, 'comment-count');
                count.textContent = Number(count.textContent) + 1;
                if (typeof Achievements !== 'undefined') Achievements.check();
            } catch (e) {
                showError(e.message);
                throw e;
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
            const spoiler = $('composer-spoiler').checked;
            const post = await Api.post(`${state.base}/posts`, { content, spoiler });
            if (typeof Achievements !== 'undefined') Achievements.check();
            $('feed').prepend(renderPost(post));
            $('feed-empty').hidden = true;
            composerText.value = '';
            $('composer-spoiler').checked = false;
            $('composer-count').textContent = '0 / 500';
            showError('');
        } catch (e) {
            showError(e.message);
            $('composer-submit').disabled = false;
        }
    });

    /**
     * 이 화면의 게시판을 시작한다 (한 화면에 한 번)
     * @param base 게시판 API 경로 (채팅방 = /api/chat-rooms/{방 id}). 글 목록 · 쓰기는 {base}/posts
     * @param options.hideSpoilers 단계 방에서 스포글을 아예 뺄지
     */
    async function start(base, options = {}) {
        state.base = String(base);
        state.hideSpoilers = Boolean(options.hideSpoilers);
        await loadMore();
    }

    /**
     * 같은 게시판의 목록만 처음부터 다시 받는다 (스포글 숨기기를 바꿨을 때, CLAUDE_REVIEW P0-1).
     * 글쓰기 칸(쓰던 글 · 글자 수 · 등록 버튼)은 건드리지 않는다. 그 전에 보낸 목록 요청의 응답은 버린다
     */
    async function reload(options = {}) {
        state.generation += 1;
        state.hideSpoilers = Boolean(options.hideSpoilers);
        state.cursor = null;
        state.hasNext = false;
        state.loading = false;
        $('feed').replaceChildren();
        $('feed-empty').hidden = true;
        showError('');
        await loadMore();
    }

    return { start, reload, showError };
})();
