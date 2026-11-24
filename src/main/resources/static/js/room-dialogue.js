/**
 * 뮤즈와의 대화 (PLAN.md 5-7). room.html 의 #dialogue 영역을 채운다. room.js 가 RoomDialogue.start() 를 부른다.
 * - 서버는 지금 단계까지의 뮤즈 대사와, 지금 고를 수 있는 문장(replies)만 준다
 * - 플레이어가 글자를 치면 replies 중 맞는 문장을 자동완성으로 제안한다 ("제가 설계한 대화라서, 하실 말씀을 미리 알아요")
 *   아무것도 안 맞아도 뮤즈는 자기 문장을 제안한다 (대본 밖의 말은 할 수 없다)
 * - 고른 문장은 서버에 번호로 보내고 다음 단계를 받는다. 고른 문장 자체는 서버에 저장하지 않으므로 브라우저에 기억해 둔다
 */
const RoomDialogue = (() => {
    const $ = (id) => document.getElementById(id);

    /** 비교용: 공백·대소문자 무시 */
    function plain(text) {
        return text.replace(/\s+/g, '').toLowerCase();
    }

    function bubble(text, who) {
        const li = document.createElement('li');
        li.className = `chat-line chat-${who}`;
        li.textContent = text; // textContent 로만 넣는다 (XSS 방지)
        return li;
    }

    /**
     * @param stageId  방 id (고른 문장을 방마다 기억)
     * @param onFinished 대화가 끝나면 한 번 불린다 (튜토리얼: 정답칸 열기)
     */
    async function start(stageId, onFinished) {
        const storageKey = `dialogue-replies:${stageId}`;
        const chat = $('chat');
        const input = $('chat-input');
        const suggest = $('chat-suggest');
        let state;
        let sending = false;
        let active = -1; // 키보드로 고르는 중인 후보

        function chosenReplies() {
            try {
                return JSON.parse(localStorage.getItem(storageKey)) || [];
            } catch (e) {
                return [];
            }
        }

        function remember(replies) {
            try {
                localStorage.setItem(storageKey, JSON.stringify(replies));
            } catch (e) {
                // 기억하지 못해도 대화 진행에는 문제없다 (지난 내 말만 안 보인다)
            }
        }

        function render() {
            const mine = chosenReplies();
            chat.replaceChildren();
            state.museLines.forEach((lines, step) => {
                lines.forEach((line) => chat.append(bubble(line, 'muse')));
                if (step < state.step && mine[step]) chat.append(bubble(mine[step], 'me'));
            });
            $('chat-form').hidden = state.finished;
            closeSuggest();
            chat.lastElementChild?.scrollIntoView({ block: 'nearest' });
        }

        function candidates() {
            const typed = plain(input.value);
            const matched = state.replies
                .map((text, index) => ({ text, index }))
                .filter(({ text }) => typed && plain(text).includes(typed));
            // 글자가 하나도 안 맞으면 뮤즈가 준비한 문장을 전부 제안한다
            return matched.length ? matched : state.replies.map((text, index) => ({ text, index }));
        }

        function openSuggest() {
            const items = candidates();
            suggest.replaceChildren(...items.map(({ text, index }, i) => {
                const li = document.createElement('li');
                li.className = 'chat-suggest-item';
                li.setAttribute('role', 'option');
                li.dataset.index = String(index);
                li.textContent = text;
                li.setAttribute('aria-selected', String(i === active));
                li.addEventListener('mousedown', (e) => {
                    e.preventDefault(); // 입력칸 포커스를 잃기 전에 고른다
                    choose(index);
                });
                return li;
            }));
            suggest.hidden = items.length === 0;
            input.setAttribute('aria-expanded', String(!suggest.hidden));
        }

        function closeSuggest() {
            suggest.hidden = true;
            active = -1;
            input.setAttribute('aria-expanded', 'false');
        }

        async function choose(index) {
            if (sending) return;
            sending = true;
            const text = state.replies[index];
            try {
                const next = await Api.post('/api/rooms/current/dialogue', { replyIndex: index });
                const mine = chosenReplies();
                mine[state.step] = text;
                remember(mine);
                state = next;
                input.value = '';
                render();
                if (state.finished) onFinished();
                else input.focus();
            } catch (e) {
                chat.append(bubble(e.message, 'system'));
            } finally {
                sending = false;
            }
        }

        input.addEventListener('input', () => {
            active = -1;
            openSuggest();
        });
        input.addEventListener('focus', openSuggest);
        input.addEventListener('blur', closeSuggest);
        input.addEventListener('keydown', (e) => {
            const items = [...suggest.children];
            if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
                e.preventDefault();
                if (suggest.hidden) openSuggest();
                active = (active + (e.key === 'ArrowDown' ? 1 : -1) + items.length) % items.length;
                openSuggest();
            } else if (e.key === 'Escape') {
                closeSuggest();
            }
        });
        // Enter: 고르는 중인 후보, 없으면 맨 위 후보를 말한다
        $('chat-form').addEventListener('submit', (e) => {
            e.preventDefault();
            const items = candidates();
            const pick = items[active] || items[0];
            if (pick) choose(pick.index);
        });

        state = await Api.get('/api/rooms/current/dialogue');
        if (state.totalSteps === 0) {
            onFinished(); // 대본이 없는 방
            return;
        }
        $('dialogue').hidden = false;
        render();
        if (state.finished) onFinished();
    }

    return { start };
})();
