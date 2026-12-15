/**
 * 방탈출 관리 (/admin/rooms, 관리자). 관리자가 아니면 첫 화면으로 보낸다 (서버도 /api/admin/** · /api/dev/** 를 관리자만 통과시킨다).
 * 1) 공개 상태 (운영에도 있음): 단계별 준비 중 · 공개. 콘텐츠를 고치면 저절로 준비 중, 여기서 '공개'를 눌러 연다.
 *    바꾸는 요청은 비밀번호 재확인(ADMIN_014)이 필요하면 물어본 뒤 다시 보낸다
 * 2) 테스트 계정 (개발에서만): /api/dev/rooms 가 없으면(운영, 404) 이 칸을 숨긴다
 * 값은 textContent 로만 넣는다
 */
(async () => {
    const $ = (id) => document.getElementById(id);
    const CLEARED = 8;
    let accounts = [];

    const me = await Api.me();
    if (!me || me.role !== 'ADMIN') {
        location.replace('/');
        return;
    }
    $('rooms-loading').hidden = true;
    $('rooms-body').hidden = false;

    function message(text, kind = 'success') {
        $('rooms-message').textContent = text;
        $('rooms-message').className = `message message-${kind}`;
    }

    function cell(content) {
        const td = document.createElement('td');
        if (content instanceof Node) td.append(content);
        else td.textContent = content;
        return td;
    }

    function button(label, className, onClick) {
        const b = document.createElement('button');
        b.type = 'button';
        b.className = className;
        b.textContent = label;
        b.addEventListener('click', () => onClick(b));
        return b;
    }

    /** 버튼을 잠그고 실행, 끝나면 표를 다시 받는다. 실패하면 문구 */
    async function run(b, action, reload) {
        b.disabled = true;
        try {
            await action();
            await reload();
        } catch (e) {
            message(e.message, 'error');
            b.disabled = false;
        }
    }

    // ---------- 비밀번호 재확인 (admin.js 와 같은 흐름) ----------

    async function write(send) {
        try {
            return await send();
        } catch (e) {
            if (e.code !== 'ADMIN_014') throw e;
            if (!(await askReauth())) throw new Error('비밀번호 확인을 취소해서 하지 않았어요.');
            return send();
        }
    }

    function askReauth() {
        const dialog = $('reauth-dialog');
        const password = $('reauth-password');
        const notice = $('reauth-message');
        notice.textContent = '';
        return new Promise((resolve) => {
            const ask = () => {
                password.value = '';
                dialog.showModal();
                password.focus();
            };
            const onClose = async () => {
                const value = password.value;
                password.value = ''; // 비밀번호는 화면에 남겨 두지 않는다
                if (dialog.returnValue !== 'ok') {
                    dialog.removeEventListener('close', onClose);
                    resolve(false);
                    return;
                }
                try {
                    await Api.post('/api/admin/reauth', { password: value });
                    dialog.removeEventListener('close', onClose);
                    resolve(true);
                } catch (e) {
                    notice.textContent = e.message;
                    ask();
                }
            };
            dialog.addEventListener('close', onClose);
            ask();
        });
    }

    $('reauth-form').addEventListener('submit', (e) => {
        if (e.submitter && e.submitter.value === 'ok' && !$('reauth-password').value) {
            e.preventDefault();
            $('reauth-password').focus();
        }
    });

    // ---------- 1) 공개 상태 ----------

    function since(dateTime) {
        return dateTime ? `${dateTime.slice(5, 10).replace('-', '.')} ${dateTime.slice(11, 16)}부터` : '';
    }

    function statusRow(s) {
        const tr = document.createElement('tr');
        const state = document.createElement('span');
        state.className = s.preparing ? 'stage-state is-preparing' : 'stage-state is-open';
        state.textContent = s.preparing ? `🛠 준비 중 ${since(s.preparingSince)}` : '✅ 공개';
        const action = s.preparing
            ? button('공개', 'btn btn-primary btn-sm', (b) => run(b, async () => {
                await write(() => Api.post(`/api/admin/stages/${s.stageId}/publish`));
                message(`${s.stageNo}단계를 공개했어요. 일반 회원에게 다시 열렸어요.`);
            }, loadStatus))
            : button('준비 중으로', 'btn btn-secondary btn-sm', (b) => run(b, async () => {
                await write(() => Api.post(`/api/admin/stages/${s.stageId}/prepare`));
                message(`${s.stageNo}단계를 준비 중으로 바꿨어요. 일반 회원은 들어갈 수 없어요.`);
            }, loadStatus));
        tr.append(cell(`${s.partNo}부 ${s.stageNo}단계`), cell(Stages.TYPE_LABEL[s.stageType] || s.stageType), cell(state), cell(action));
        if (s.preparing) tr.classList.add('is-preparing');
        return tr;
    }

    async function loadStatus() {
        try {
            const statuses = await Api.get('/api/admin/stages/status');
            $('stage-status').replaceChildren(...statuses.map(statusRow));
        } catch (e) {
            message(e.message, 'error');
        }
    }

    // ---------- 2) 테스트 계정 (개발에서만) ----------

    function stageLabel(no) {
        return no >= CLEARED ? '1부 클리어' : `${no}단계`;
    }

    function accountRow(account) {
        const tr = document.createElement('tr');
        const select = document.createElement('select');
        select.setAttribute('aria-label', `${account.loginId} 보낼 단계`);
        for (let no = 1; no <= CLEARED; no++) {
            const option = document.createElement('option');
            option.value = String(no);
            option.textContent = stageLabel(no);
            option.selected = no === account.stageNo;
            select.append(option);
        }
        const move = button('보내기', 'btn btn-secondary btn-sm', (b) => run(b, async () => {
            const to = Number(select.value);
            await Api.post(`/api/dev/rooms/accounts/${account.memberId}/move`, { stageNo: to });
            message(`${account.loginId} → ${stageLabel(to)}${to < CLEARED ? ' (처음부터)' : ''}`);
        }, loadAccounts));
        const moveBox = document.createElement('div');
        moveBox.className = 'dev-move';
        moveBox.append(select, move);

        const reset = button('처음부터', 'btn-text', (b) => run(b, async () => {
            await Api.post(`/api/dev/rooms/accounts/${account.memberId}/reset`);
            message(`${account.loginId}: ${stageLabel(account.stageNo)} 시도 · 힌트 · 대화 · 질문 기록을 초기화했어요`);
        }, loadAccounts));
        reset.disabled = account.stageNo >= CLEARED;

        const id = account.admin ? `${account.loginId} (관리자)` : account.loginId;
        tr.append(cell(id), cell(account.nickname), cell(stageLabel(account.stageNo)), cell(moveBox), cell(reset));
        if (account.memberId === me.memberId) tr.classList.add('dev-me');
        return tr;
    }

    function renderAccounts() {
        const q = $('dev-search').value.trim().toLowerCase();
        const shown = accounts.filter((a) => !q || a.loginId.toLowerCase().includes(q) || a.nickname.toLowerCase().includes(q));
        $('dev-accounts').replaceChildren(...shown.map(accountRow));
    }

    async function loadAccounts() {
        try {
            accounts = await Api.get('/api/dev/rooms/accounts');
            $('dev-section').hidden = false;
            renderAccounts();
        } catch (e) {
            // 운영에는 개발용 API 가 없다 (404) → 이 칸을 숨긴 채로 둔다
            $('dev-section').hidden = true;
        }
    }

    $('dev-search').addEventListener('input', renderAccounts);
    await Promise.all([loadStatus(), loadAccounts()]);
})();
