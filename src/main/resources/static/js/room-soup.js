/**
 * 바다거북 스프 (2·4·6단계, PLAN.md 5-6). room.html 의 #soup 영역. room.js 가 RoomSoup.start() 를 부른다.
 * 뮤즈는 예 / 아니오 / 상관없음 (/ 그건 답할 수 없어요) 중 하나로만 답한다. 진상은 서버에만 있다.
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

        $('soup').hidden = false;
        try {
            const history = await Api.get('/api/rooms/current/questions');
            list.replaceChildren(...history.map(row));
        } catch (e) {
            message.textContent = e.message;
            message.className = 'message message-error';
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
                const answer = await Api.post('/api/rooms/current/questions', { question });
                list.append(row(answer));
                input.value = '';
            } catch (e) {
                message.textContent = e.message; // ROOM_005: 판정하지 못함 → 다른 말로
                message.className = 'message message-error';
            } finally {
                submit.disabled = false;
                input.focus();
            }
        });
    }

    return { start };
})();
