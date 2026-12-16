/**
 * 전체 게시판 글 상세 (/board/{id}). board-post.html 의 요소를 채운다.
 * - 여는 순간 서버가 조회 기록을 남긴다 (GET /api/posts/{id}, 한 사람당 한 번, 작성자 본인 제외)
 * - 좋아요 PUT/DELETE, 내 글이면 수정(제목+본문)·삭제 (삭제하면 목록으로)
 * - 댓글: 오래된 순, 커서로 "댓글 더보기". 전체 게시판에는 스포글·숨김이 없어서 가림 처리는 하지 않는다
 * - ?page=N 으로 들어왔으면 "← 목록" 이 그 쪽으로 돌아간다
 */
(() => {
    const $ = (id) => document.getElementById(id);
    const postId = Number(location.pathname.split('/').pop());
    const backPage = Number(new URLSearchParams(location.search).get('page'));
    const listUrl = Number.isInteger(backPage) && backPage > 1 ? `/?page=${backPage}` : '/';
    let post = null;
    let viewCount = 0;
    let commentCursor = null;

    $('back-link').href = listUrl;

    function showError(text) {
        $('form-error').textContent = text;
        $('form-error').hidden = !text;
    }

    // ---------- 글 ----------

    function render(detail) {
        post = detail.post;
        viewCount = detail.viewCount;
        document.title = `${post.title ?? '글'} · 열세 시`;
        $('post-title').textContent = post.title ?? '';
        $('post-avatar').textContent = BoardFormat.avatar(post.author);
        $('post-author').textContent = post.author.nickname;
        $('post-author-title').textContent = post.author.title || '';
        $('post-author-title').hidden = !post.author.title;
        $('post-time').textContent = BoardFormat.fullDate(post.createdAt) + (post.editedAt ? ' · 수정됨' : '');
        $('post-views').textContent = `조회 ${detail.viewCount}`;
        $('post-content').textContent = post.content;
        $('owner-actions').hidden = !post.mine;
        $('comment-count').textContent = post.commentCount;
        renderLike(post.likedByMe, post.likeCount);
    }

    function renderLike(liked, count) {
        const button = $('like');
        button.classList.toggle('is-liked', liked);
        button.setAttribute('aria-pressed', String(liked));
        button.setAttribute('aria-label', liked ? '좋아요 취소' : '좋아요');
        $('like-icon').textContent = liked ? '♥' : '♡';
        $('like-count').textContent = count;
    }

    $('like').addEventListener('click', async (event) => {
        const button = event.currentTarget;
        button.disabled = true;
        try {
            const liked = button.classList.contains('is-liked');
            const res = await Api.request(liked ? 'DELETE' : 'PUT', `/api/posts/${postId}/like`);
            renderLike(res.liked, res.likeCount);
        } catch (e) {
            showError(e.message);
        } finally {
            button.disabled = false;
        }
    });

    // 수정: 제목 + 본문 (전체 게시판 글은 제목 필수, BOARD_008)
    function toggleEdit(open) {
        $('edit-form').hidden = !open;
        $('post-content').hidden = open;
        $('owner-actions').hidden = open || !post.mine;
        if (open) {
            $('edit-title').value = post.title ?? '';
            $('edit-content').value = post.content;
            $('edit-title').focus();
        }
    }

    $('edit-open').addEventListener('click', () => toggleEdit(true));
    $('edit-cancel').addEventListener('click', () => toggleEdit(false));
    $('edit-form').addEventListener('submit', async (event) => {
        event.preventDefault();
        const title = $('edit-title').value.trim();
        const content = $('edit-content').value.trim();
        if (!title || !content) {
            showError(!title ? '제목을 입력해주세요.' : '내용을 입력해주세요.');
            return;
        }
        $('edit-save').disabled = true;
        try {
            const updated = await Api.request('PATCH', `/api/posts/${postId}`, { title, content });
            render({ post: updated, viewCount });
            toggleEdit(false);
            showError('');
        } catch (e) {
            showError(e.message);
        } finally {
            $('edit-save').disabled = false;
        }
    });

    $('post-delete').addEventListener('click', async () => {
        if (!confirm('글을 삭제할까요?')) return;
        try {
            await Api.request('DELETE', `/api/posts/${postId}`);
            location.replace(listUrl);
        } catch (e) {
            showError(e.message);
        }
    });

    // ---------- 댓글 ----------

    function renderComment(comment) {
        const item = $('comment-template').content.firstElementChild.cloneNode(true);
        const role = (name) => item.querySelector(`[data-role="${name}"]`);
        role('avatar').textContent = BoardFormat.avatar(comment.author);
        role('author').textContent = comment.author.nickname;
        role('author-title').textContent = comment.author.title || '';
        role('author-title').hidden = !comment.author.title;
        role('time').textContent = BoardFormat.fullDate(comment.createdAt);
        role('content').textContent = comment.content;
        const del = role('delete');
        del.hidden = !comment.mine;
        del.addEventListener('click', async () => {
            if (!confirm('댓글을 삭제할까요?')) return;
            try {
                await Api.request('DELETE', `/api/comments/${comment.id}`);
                CommentThread.removeItem(item);
                $('comment-count').textContent = Math.max(0, Number($('comment-count').textContent) - 1);
            } catch (e) {
                showError(e.message);
            }
        });
        CommentThread.attachReply(item, comment, sendReply);
        return item;
    }

    /** 답글 보내기: 부모 밑에 바로 놓는다 */
    async function sendReply(content, parentId) {
        try {
            const reply = await Api.post(`/api/posts/${postId}/comments`, { content, parentId });
            CommentThread.place($('comment-list'), renderComment(reply), reply);
            $('comment-count').textContent = Number($('comment-count').textContent) + 1;
            Achievements.check();
            showError('');
        } catch (e) {
            showError(e.message);
            throw e;
        }
    }

    /**
     * 댓글 다음 묶음. 받는 중이면 겹쳐 보내지 않는다. 실패하면 더보기 버튼을 띄워 같은 커서로 다시 받게 한다
     * (CLAUDE_REVIEW P1-2)
     */
    let commentsLoading = false;
    async function loadComments() {
        if (commentsLoading) return;
        commentsLoading = true;
        $('comments-more').disabled = true;
        try {
            const query = commentCursor ? `?cursor=${commentCursor}` : '';
            const res = await Api.get(`/api/posts/${postId}/comments${query}`);
            res.comments.forEach((c) => CommentThread.place($('comment-list'), renderComment(c), c));
            commentCursor = res.nextCursor;
            $('comments-more').hidden = !res.hasNext;
        } catch (e) {
            showError(e.message);
            $('comments-more').hidden = false;
        } finally {
            commentsLoading = false;
            $('comments-more').disabled = false;
        }
    }

    $('comments-more').addEventListener('click', loadComments);

    $('comment-form').addEventListener('submit', async (event) => {
        event.preventDefault();
        const input = $('comment-input');
        const content = input.value.trim();
        if (!content) return;
        try {
            const comment = await Api.post(`/api/posts/${postId}/comments`, { content });
            CommentThread.place($('comment-list'), renderComment(comment), comment);
            $('comment-count').textContent = Number($('comment-count').textContent) + 1;
            Achievements.check();
            input.value = '';
            showError('');
        } catch (e) {
            showError(e.message);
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
        try {
            render(await Api.get(`/api/posts/${postId}`));
            $('post').hidden = false;
            await loadComments();
        } catch (e) {
            showError(e.message); // BOARD_002 없는 글 · 지워진 글
        } finally {
            $('post-loading').hidden = true;
        }
    })();
})();
