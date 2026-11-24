/**
 * 바다거북 스프 (2·4·6단계, PLAN.md 5-6). room.html 의 #soup 영역. room.js 가 RoomSoup.start() 를 부른다.
 * 뮤즈는 예 / 아니오 / 상관없음 / 그건 답할 수 없어요 중 하나로만 답한다. 진상은 서버에만 있다.
 * 질문은 단계마다 하루 30번 (자정에 초기화). 판정하지 못한 질문은 세지 않는다.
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

        function renderLimit(limit) {
            const used = limit.remaining <= 0;
            $('soup-limit').textContent = used
                ? `오늘 질문을 모두 썼어요 (${limit.max}번). 내일 다시 물어봐 주세요.`
                : `오늘 남은 질문 ${limit.remaining}/${limit.max}`;
            input.disabled = used;
            submit.disabled = used;
        }

        function showError(text) {
            message.textContent = text;
            message.className = 'message message-error';
        }

        $('soup').hidden = false;
        try {
            const history = await Api.get('/api/rooms/current/questions');
            list.replaceChildren(...history.questions.map(row));
            renderLimit(history.limit);
        } catch (e) {
            showError(e.message);
        }

        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            const question = input.value.trim();
            if (!question) {
                input.focus();
                return;
            }
            submit.disabled = true;
            message.textContent = '';
            try {
                const result = await Api.post('/api/rooms/current/questions', { question });
                list.append(row(result.answer));
                renderLimit(result.limit);
                input.value = '';
            } catch (e) {
                showError(e.message); // ROOM_005: 판정하지 못함 → 다른 말로 / ROOM_010: 오늘 횟수를 다 씀
                if (e.code === 'ROOM_010') renderLimit({ max: 30, remaining: 0 });
                else submit.disabled = false;
            } finally {
                if (!input.disabled) input.focus();
            }
        });
    }

    return { start };
})();
