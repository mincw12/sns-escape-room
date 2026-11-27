/**
 * 아이디·비밀번호 찾기 (비밀 질문).
 * 1단계: (아이디 +) 이메일 → POST /api/auth/recovery/question 으로 내 비밀 질문을 받는다
 * 2단계: 답 → 아이디 찾기는 POST /api/auth/recovery/login-id (아이디를 화면에 보여 준다)
 *             비밀번호 찾기는 POST /api/auth/recovery/password (성공하면 로그인 화면으로)
 * 답은 서버에서만 비교한다. 연속 5번 틀리면 30분 막힌다 (서버가 센다).
 */
(() => {
    const $ = (id) => document.getElementById(id);
    const mode = $('find-account').dataset.mode; // 'id' | 'password'
    const lookupForm = $('lookup-form');
    const answerForm = $('answer-form');

    /** 1단계에서 확인한 회원 정보. 2단계 요청에 다시 실어 보낸다 (서버는 상태를 들고 있지 않는다) */
    let who = null;

    function showError(id, text) {
        $(id).textContent = text;
        $(id).hidden = !text;
    }

    async function withBusy(form, busyText, task) {
        const button = form.querySelector('button[type="submit"]');
        const original = button.textContent;
        button.disabled = true;
        button.textContent = busyText;
        try {
            await task();
        } finally {
            button.disabled = false;
            button.textContent = original;
        }
    }

    function showStep(step) {
        lookupForm.hidden = step !== 'lookup';
        answerForm.hidden = step !== 'answer';
        $('result').hidden = step !== 'result';
    }

    lookupForm.addEventListener('submit', async (event) => {
        event.preventDefault();
        const email = lookupForm.email.value.trim();
        const loginId = mode === 'password' ? lookupForm.loginId.value.trim() : null;
        if (mode === 'password' && !loginId) {
            showError('lookup-error', '아이디를 입력해주세요.');
            return;
        }
        if (!email) {
            showError('lookup-error', '이메일을 입력해주세요.');
            return;
        }
        showError('lookup-error', '');
        await withBusy(lookupForm, '확인 중…', async () => {
            try {
                const question = await Api.post('/api/auth/recovery/question', { email, loginId });
                who = { email, loginId };
                $('question-text').textContent = question.text;
                showStep('answer');
                answerForm.answer.focus();
            } catch (e) {
                showError('lookup-error', e.message);
            }
        });
    });

    answerForm.addEventListener('submit', async (event) => {
        event.preventDefault();
        const answer = answerForm.answer.value;
        if (!answer.trim()) {
            showError('answer-error', '비밀 질문의 답을 입력해주세요.');
            return;
        }
        let newPassword = null;
        let newPasswordConfirm = null;
        if (mode === 'password') {
            newPassword = answerForm.newPassword.value;
            newPasswordConfirm = answerForm.newPasswordConfirm.value;
            const pattern = new RegExp(answerForm.newPassword.dataset.pattern);
            if (!pattern.test(newPassword)) {
                showError('answer-error', '비밀번호는 8~20자, 영문·숫자·특수문자를 각각 1개 이상 포함하고 공백이 없어야 합니다.');
                return;
            }
            if (newPassword.toLowerCase().includes(who.loginId.toLowerCase())) {
                showError('answer-error', '비밀번호에 아이디를 포함할 수 없습니다.');
                return;
            }
            if (newPassword !== newPasswordConfirm) {
                showError('answer-error', '비밀번호 확인이 일치하지 않습니다.');
                return;
            }
        }
        showError('answer-error', '');
        await withBusy(answerForm, '확인 중…', async () => {
            try {
                if (mode === 'id') {
                    const found = await Api.post('/api/auth/recovery/login-id', { email: who.email, answer });
                    $('found-login-id').textContent = found.loginId;
                    showStep('result');
                } else {
                    await Api.post('/api/auth/recovery/password',
                        { loginId: who.loginId, email: who.email, answer, newPassword, newPasswordConfirm });
                    location.replace('/login?reset');
                }
            } catch (e) {
                showError('answer-error', e.message);
                answerForm.answer.select();
            }
        });
    });

    $('back').addEventListener('click', () => {
        answerForm.reset();
        showError('answer-error', '');
        who = null;
        showStep('lookup');
    });
})();
