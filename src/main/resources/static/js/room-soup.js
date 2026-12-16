/**
 * 바다거북 스프 (2·4·6단계, PLAN.md 5-6). room.html 의 #soup 영역. room.js 가 RoomSoup.start() 를 부른다.
 * 예 / 아니요 / 상관없습니다 / 답할 수 없습니다 중 하나로만 답한다. 진상은 서버에만 있다.
 * 답하는 이(judge)는 서버가 정한다: 2단계(질문 연습 방) = 뮤즈, 4·6단계 = 판정관 ver.3
 * - 보통 방 (4·6단계): 자유롭게 질문한다. 단계마다 하루 30번 (자정에 초기화). 판정하지 못한 질문은 세지 않는다
 * - 질문 자동완성 방 (2단계 = 질문 연습 방): 서버가 준 '열린' 질문(availableQuestions) 중에서만 고른다.
 *   친 말에 그 질문의 열쇠 낱말이 들어 있을 때만 뜬다 (keywords.js). 아무것도 안 치면 안 뜬다.
 *   질문을 하면 서버가 새로 열린 질문까지 담은 목록을 돌려준다 (연쇄 해금). 하루 제한 없음
 */
const RoomSoup = (() => {
    const $ = (id) => document.getElementById(id);

    function row(item) {
        const li = document.createElement('li');
        li.className = 'soup-item';
        const q = document.createElement('span');
        q.className = 'soup-question';
        q.textContent = item.question;
        const a = document.createElement('span');
        a.className = `soup-verdict soup-verdict-${item.verdict.toLowerCase()}`;
        a.textContent = item.verdictText;
        li.append(q, a);
        return li;
    }

    async function start() {
        const form = $('soup-form');
        const input = $('soup-input');
        const submit = $('soup-submit');
        const message = $('soup-message');
        const list = $('soup-list');
        const suggest = $('soup-suggest');
        let autocomplete = false;
        let available = []; // 자동완성 방: 지금 물을 수 있는 질문 { text, keywords }
        let active = -1;    // 키보드로 고르는 중인 후보

        function renderLimit(limit) {
            const box = $('soup-limit');
            if (!limit) { // 자동완성 방: 하루 제한 없음
                box.textContent = '';
                return;
            }
            const used = limit.remaining <= 0;
            box.textContent = used
                ? `오늘 질문을 모두 썼어요 (${limit.max}번). 내일 다시 물어봐 주세요.`
                : `오늘 남은 질문 ${limit.remaining}/${limit.max}`;
            input.disabled = used;
            submit.disabled = used;
        }

        function showError(text) {
            message.textContent = text;
            message.className = 'message message-error';
        }

        // ---------- 자동완성 (2단계) ----------

        /** 친 말에 열쇠 낱말이 들어 있는 열린 질문만 (아무것도 안 치면 없음) */
        function candidates() {
            return Keywords.match(input.value, available);
        }

        function openSuggest() {
            if (!autocomplete) return;
            const items = candidates();
            if (Keywords.showEmpty(input.value, items)) {
                suggest.replaceChildren(Keywords.emptyItem('그 낱말로 물어볼 수 있는 질문이 아직 없어요.'));
                suggest.hidden = false;
                input.setAttribute('aria-expanded', 'true');
                return;
            }
            suggest.replaceChildren(...items.map(({ text }, i) => {
                const li = document.createElement('li');
                li.className = 'chat-suggest-item';
                li.setAttribute('role', 'option');
                li.setAttribute('aria-selected', String(i === active));
                li.textContent = text; // textContent 로만 넣는다 (XSS 방지)
                li.addEventListener('mousedown', (e) => {
                    e.preventDefault(); // 입력칸 포커스를 잃기 전에 고른다
                    ask(text);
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

        function setAvailable(questions) {
            available = questions || [];
            if (autocomplete && available.length === 0) {
                input.placeholder = '더 물어볼 질문이 없어요. 정답을 내 보세요.';
            }
        }

        /**
         * 질문하기 전 목록에 없던 질문 수 (CLAUDE_REVIEW P1-4). 방금 쓴 질문이 빠져 전체 수가 같아도 새 질문을 센다.
         * 처음 불러올 때 · 다시 들어올 때는 부르지 않으므로 알림이 반복되지 않는다
         */
        function newlyOpened(before, after) {
            const known = new Set(before.map((q) => q.text));
            return (after || []).filter((q) => !known.has(q.text)).length;
        }

        /** 무엇이 열렸는지는 알려 주지 않는다 (낱말로 찾는 재미). 몇 개가 열렸는지와 찾는 방법만 */
        function showOpened(count) {
            message.textContent = `✨ 새 질문이 ${count}개 열렸어요. 방금 들은 답에서 떠오르는 낱말을 쳐 보세요.`;
            message.className = 'message message-success';
        }

        // ---------- 질문 ----------

        async function ask(question) {
            if (!question || submit.disabled) return;
            submit.disabled = true;
            message.textContent = '';
            closeSuggest();
            try {
                const result = await Api.post('/api/rooms/current/questions', { question });
                list.append(row(result.answer));
                Achievements.check();
                renderLimit(result.limit);
                if (autocomplete) {
                    const opened = newlyOpened(available, result.availableQuestions);
                    setAvailable(result.availableQuestions);
                    if (opened > 0) showOpened(opened);
                }
                input.value = '';
            } catch (e) {
                // ROOM_005 판정하지 못함 → 다른 말로 / ROOM_010 오늘 횟수를 다 씀 / ROOM_011 목록에 없는 질문
                showError(e.message);
                if (e.code === 'ROOM_010') renderLimit({ max: 30, remaining: 0 });
            } finally {
                if (!input.disabled) {
                    submit.disabled = false;
                    input.focus();
                }
            }
        }

        $('soup').hidden = false;
        try {
            const history = await Api.get('/api/rooms/current/questions');
            autocomplete = history.autocomplete;
            $('soup-title').textContent = `${history.judge}에게 질문하기`;
            list.replaceChildren(...history.questions.map(row));
            renderLimit(history.limit);
            if (autocomplete) {
                $('soup-mode').hidden = false;
                input.setAttribute('role', 'combobox');
                input.placeholder = '문제에 나온 낱말을 쳐 보세요';
                setAvailable(history.availableQuestions);
            }
        } catch (e) {
            showError(e.message);
        }

        input.addEventListener('input', () => {
            active = -1;
            openSuggest();
        });
        input.addEventListener('focus', openSuggest);
        input.addEventListener('blur', closeSuggest);
        input.addEventListener('keydown', (e) => {
            if (!autocomplete) return;
            const items = candidates();
            if ((e.key === 'ArrowDown' || e.key === 'ArrowUp') && items.length) {
                e.preventDefault();
                active = (active + (e.key === 'ArrowDown' ? 1 : -1) + items.length) % items.length;
                openSuggest();
            } else if (e.key === 'Escape') {
                closeSuggest();
            }
        });

        // Enter / 질문 버튼: 자동완성 방은 고르는 중인 후보(없으면 맨 위 후보)를, 보통 방은 친 글을 묻는다
        form.addEventListener('submit', (event) => {
            event.preventDefault();
            if (autocomplete) {
                const items = candidates();
                const pick = items[active] || items[0];
                if (pick) ask(pick.text);
                else showError('뜨는 질문 중에서만 고를 수 있어요. 문제에 나온 낱말을 쳐 보세요.');
                return;
            }
            const question = input.value.trim();
            if (!question) {
                input.focus();
                return;
            }
            ask(question);
        });
    }

    return { start };
})();
