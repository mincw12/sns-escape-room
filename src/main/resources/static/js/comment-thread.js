/**
 * 답글 (V15): 전체 게시판 글 상세(board-post.js)와 1부 채팅방 피드(feed.js)가 같이 쓴다.
 * - 답글은 한 단계만. 답글에 답글을 달면 같은 맨 위 댓글 아래로 간다 (서버도 그렇게 저장한다)
 * - 댓글 목록은 오래된 순이라 부모가 늘 먼저 그려진다 → 답글은 부모 밑 .comment-replies 에 붙인다
 * - 부모가 지워졌거나 숨겨져 목록에 없으면 답글 혼자 '↳' 표시를 달고 보여 준다
 * 글자는 textContent 로만 넣는다 (XSS 방지)
 */
const CommentThread = (() => {

    /** list(ul) 에 댓글 칸(item)을 놓는다. 답글이면 부모 밑에 */
    function place(list, item, comment) {
        item.dataset.commentId = String(comment.id);
        if (comment.parentId) {
            item.classList.add('comment-reply');
            const parent = list.querySelector(`:scope > li[data-comment-id="${comment.parentId}"]`);
            if (parent) {
                let replies = parent.querySelector(':scope > .comment-replies');
                if (!replies) {
                    replies = document.createElement('ul');
                    replies.className = 'comment-replies';
                    parent.append(replies);
                }
                replies.append(item);
                return;
            }
            item.classList.add('comment-reply-orphan');
        }
        list.append(item);
    }

    /**
     * '답글' 버튼과 펼치는 입력칸을 댓글 칸에 붙인다.
     * send(content, parentId) 는 답글을 보내고 화면에 놓는 일을 한다 (실패하면 예외를 던진다)
     */
    function attachReply(item, comment, send) {
        const parentId = comment.parentId || comment.id;
        const button = document.createElement('button');
        button.type = 'button';
        button.className = 'btn-text comment-reply-button';
        button.textContent = '답글';
        button.setAttribute('aria-expanded', 'false');

        const form = document.createElement('form');
        form.className = 'comment-reply-form';
        form.noValidate = true;
        form.hidden = true;
        const input = document.createElement('input');
        input.type = 'text';
        input.maxLength = 300;
        input.placeholder = `${comment.author.nickname}님에게 답글`;
        input.setAttribute('aria-label', `${comment.author.nickname}님에게 답글`);
        const submit = document.createElement('button');
        submit.type = 'submit';
        submit.className = 'btn btn-secondary btn-sm';
        submit.textContent = '등록';
        form.append(input, submit);

        button.addEventListener('click', () => {
            form.hidden = !form.hidden;
            button.setAttribute('aria-expanded', String(!form.hidden));
            if (!form.hidden) input.focus();
        });
        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            const content = input.value.trim();
            if (!content) return;
            input.disabled = true;
            submit.disabled = true;
            try {
                await send(content, parentId);
                input.value = '';
                form.hidden = true;
                button.setAttribute('aria-expanded', 'false');
            } catch (e) {
                // 오류 문구는 send 를 부른 화면이 보여 준다
            } finally {
                input.disabled = false;
                submit.disabled = false;
            }
        });

        const body = item.querySelector('.comment-body') || item;
        body.append(button, form);
    }

    /** 댓글을 지운 뒤: 답글이 달려 있으면 자리를 남기고 '삭제된 댓글이에요'로, 아니면 칸을 없앤다 */
    function removeItem(item) {
        const replies = item.querySelector(':scope > .comment-replies');
        if (!replies || replies.children.length === 0) {
            item.remove();
            return;
        }
        const notice = document.createElement('p');
        notice.className = 'comment-content comment-deleted';
        notice.textContent = '삭제된 댓글이에요';
        Array.from(item.children).forEach((child) => {
            if (child !== replies) child.remove();
        });
        item.prepend(notice);
    }

    return { place, attachReply, removeItem };
})();
