/**
 * 회원가입 화면.
 * - 형식 검사는 화면에서 먼저 (서버 DTO와 같은 정규식을 form 의 data-* 로 받음)
 * - 중복·예약어·금칙어는 /api/members/check-* 로 실시간 확인
 * - 이메일은 인증번호 받기 → 확인까지 끝나야 가입 가능
 * - 최종 판단은 항상 서버 (화면 검사를 통과해도 서버가 거절하면 그 에러를 해당 칸에 표시)
 */
(() => {
    const form = document.getElementById('signup-form');
    const patterns = {
        loginId: new RegExp(form.dataset.loginIdPattern),
        password: new RegExp(form.dataset.passwordPattern),
        nickname: new RegExp(form.dataset.nicknamePattern),
        email: /^[^\s@]+@[^\s@]+\.[^\s@]+$/,
        code: /^\d{6}$/,
    };

    const $ = (id) => document.getElementById(id);
    const inputs = {
        loginId: $('loginId'),
        email: $('email'),
        password: $('password'),
        passwordConfirm: $('passwordConfirm'),
        nickname: $('nickname'),
        recoveryQuestion: $('recoveryQuestion'),
        recoveryAnswer: $('recoveryAnswer'),
    };
    const codeBox = $('code-box');
    const codeInput = $('code');
    const codeValue = $('code-value');
    const codeTimer = $('code-timer');
    const codeMessage = $('code-message');
    const sendCodeButton = $('send-code');
    const verifyCodeButton = $('verify-code');
    const submitButton = $('submit');
    const formError = $('form-error');

    // 서버에서 확인이 끝난 값. 입력이 바뀌면 다시 확인해야 한다.
    const state = {
        checkedLoginId: null,
        checkedNickname: null,
        verifiedEmail: null,
        timerId: null,
    };

    // 서버 에러 코드 → 어느 칸에 표시할지
    const ERROR_FIELD = {
        MEMBER_001: 'loginId', MEMBER_004: 'loginId',
        MEMBER_003: 'passwordConfirm', MEMBER_005: 'password',
        MEMBER_002: 'nickname', MEMBER_006: 'nickname',
        MEMBER_007: 'email', EMAIL_005: 'email',
    };

    // ---------- 표시 ----------
    function fieldOf(name) {
        return form.querySelector(`[data-field="${name}"]`);
    }

    function setMessage(name, text, type) {
        const field = fieldOf(name);
        const message = field.querySelector(':scope > .message');
        message.textContent = text || '';
        field.classList.toggle('is-error', type === 'error');
        field.classList.toggle('is-success', type === 'success');
    }

    function setCodeMessage(text, type) {
        codeMessage.textContent = text || '';
        codeMessage.className = 'message' + (type ? ` message-${type}` : '');
    }

    function showFormError(text) {
        formError.textContent = text;
        formError.hidden = !text;
    }

    // ---------- 아이디 ----------
    async function checkLoginId() {
        const value = inputs.loginId.value.trim();
        if (!value) return setMessage('loginId', '아이디를 입력해주세요.', 'error'), false;
        if (!patterns.loginId.test(value)) {
            return setMessage('loginId', '영문으로 시작하는 4~20자의 영문·숫자만 사용할 수 있어요.', 'error'), false;
        }
        const normalized = value.toLowerCase();
        if (state.checkedLoginId === normalized) return true;
        try {
            const { available } = await Api.get(`/api/members/check-login-id?loginId=${encodeURIComponent(value)}`);
            if (!available) return setMessage('loginId', '이미 사용 중인 아이디예요.', 'error'), false;
            state.checkedLoginId = normalized;
            setMessage('loginId', '사용할 수 있는 아이디예요.', 'success');
            checkPassword(); // 비밀번호에 아이디 포함 여부 다시 검사
            return true;
        } catch (e) {
            setMessage('loginId', e.message, 'error');
            return false;
        }
    }

    // ---------- 닉네임 ----------
    async function checkNickname() {
        const value = inputs.nickname.value.trim();
        if (!value) return setMessage('nickname', '닉네임을 입력해주세요.', 'error'), false;
        if (!patterns.nickname.test(value)) {
            return setMessage('nickname', '한글·영문·숫자 2~10자만 사용할 수 있어요.', 'error'), false;
        }
        if (state.checkedNickname === value) return true;
        try {
            const { available } = await Api.get(`/api/members/check-nickname?nickname=${encodeURIComponent(value)}`);
            if (!available) return setMessage('nickname', '이미 사용 중인 닉네임이에요.', 'error'), false;
            state.checkedNickname = value;
            setMessage('nickname', '사용할 수 있는 닉네임이에요.', 'success');
            return true;
        } catch (e) {
            setMessage('nickname', e.message, 'error');
            return false;
        }
    }

    // ---------- 비밀번호 ----------
    function checkPassword() {
        const value = inputs.password.value;
        if (!value) return setMessage('password', '', null), false;
        if (!patterns.password.test(value)) {
            return setMessage('password', '8~20자, 영문·숫자·특수문자를 각각 1개 이상 넣고 공백은 빼주세요.', 'error'), false;
        }
        const loginId = inputs.loginId.value.trim().toLowerCase();
        if (loginId && value.toLowerCase().includes(loginId)) {
            return setMessage('password', '비밀번호에 아이디를 넣을 수 없어요.', 'error'), false;
        }
        setMessage('password', '사용할 수 있는 비밀번호예요.', 'success');
        return true;
    }

    function checkPasswordConfirm() {
        const value = inputs.passwordConfirm.value;
        if (!value) return setMessage('passwordConfirm', '', null), false;
        if (value !== inputs.password.value) {
            return setMessage('passwordConfirm', '비밀번호가 일치하지 않아요.', 'error'), false;
        }
        setMessage('passwordConfirm', '비밀번호가 일치해요.', 'success');
        return true;
    }

    // ---------- 이메일 인증 ----------
    function normalizedEmail() {
        return inputs.email.value.trim().toLowerCase();
    }

    function isEmailVerified() {
        return state.verifiedEmail !== null && state.verifiedEmail === normalizedEmail();
    }

    function stopTimer() {
        clearInterval(state.timerId);
        state.timerId = null;
    }

    function startTimer(seconds) {
        stopTimer();
        const endsAt = Date.now() + seconds * 1000;
        const tick = () => {
            const left = Math.max(0, Math.round((endsAt - Date.now()) / 1000));
            const mm = String(Math.floor(left / 60)).padStart(2, '0');
            const ss = String(left % 60).padStart(2, '0');
            codeTimer.textContent = `${mm}:${ss}`;
            if (left === 0) {
                stopTimer();
                verifyCodeButton.disabled = true;
                setCodeMessage('인증번호가 만료됐어요. 다시 받아주세요.', 'error');
            }
        };
        tick();
        state.timerId = setInterval(tick, 1000);
    }

    async function sendCode() {
        const email = inputs.email.value.trim();
        if (!patterns.email.test(email)) {
            setMessage('email', '이메일 형식이 올바르지 않아요.', 'error');
            return;
        }
        sendCodeButton.disabled = true;
        try {
            const res = await Api.post('/api/auth/email-verifications', { email });
            state.verifiedEmail = null;
            codeBox.hidden = false;
            // 로컬 데모만 번호가 온다. 운영은 메일로 보내고 code 가 없다 (CLAUDE_REVIEW P0-3)
            const demo = Boolean(res.code);
            codeValue.textContent = demo ? res.code : '';
            $('code-shown').hidden = !demo;
            codeInput.value = '';
            verifyCodeButton.disabled = false;
            setCodeMessage(demo
                ? '데모 버전이라 메일 대신 화면에 인증번호를 보여드려요.'
                : `${email} 으로 인증번호를 보냈어요. 메일이 안 보이면 스팸함도 확인해 주세요.`, null);
            setMessage('email', '', null);
            sendCodeButton.textContent = '다시 받기';
            startTimer(res.expiresInSeconds);
            codeInput.focus();
        } catch (e) {
            setMessage('email', e.message, 'error');
        } finally {
            sendCodeButton.disabled = false;
        }
    }

    async function verifyCode() {
        const code = codeInput.value.trim();
        if (!patterns.code.test(code)) {
            setCodeMessage('인증번호는 숫자 6자리예요.', 'error');
            return;
        }
        verifyCodeButton.disabled = true;
        try {
            await Api.post('/api/auth/email-verifications/verify', { email: inputs.email.value.trim(), code });
            state.verifiedEmail = normalizedEmail();
            stopTimer();
            codeBox.hidden = true;
            sendCodeButton.textContent = '인증번호 받기';
            setMessage('email', '이메일 인증이 완료됐어요.', 'success');
        } catch (e) {
            setCodeMessage(e.message, 'error');
            // 시도 초과·만료면 새 번호를 받아야 하므로 확인 버튼을 막아 둔다
            verifyCodeButton.disabled = e.code === 'EMAIL_002' || e.code === 'EMAIL_004';
            if (!verifyCodeButton.disabled) codeInput.select();
        }
    }

    // ---------- 비밀 질문 ----------
    function checkRecovery() {
        let ok = true;
        if (!inputs.recoveryQuestion.value) {
            setMessage('recoveryQuestion', '질문을 선택해주세요.', 'error');
            ok = false;
        } else {
            setMessage('recoveryQuestion', '', null);
        }
        if (!inputs.recoveryAnswer.value.trim()) {
            setMessage('recoveryAnswer', '답변을 입력해주세요.', 'error');
            ok = false;
        } else {
            setMessage('recoveryAnswer', '', null);
        }
        return ok;
    }

    // ---------- 가입 ----------
    async function submit(event) {
        event.preventDefault();
        showFormError('');

        const [loginIdOk, nicknameOk] = await Promise.all([checkLoginId(), checkNickname()]);

        // 빈 칸은 입력 중 검사(input 이벤트)에서 메시지를 비워 두므로, 제출 시점에 "입력해주세요" 를 띄운다
        if (!inputs.password.value) setMessage('password', '비밀번호를 입력해주세요.', 'error');
        if (!inputs.passwordConfirm.value) setMessage('passwordConfirm', '비밀번호를 한 번 더 입력해주세요.', 'error');
        const passwordOk = inputs.password.value !== '' && checkPassword();
        const confirmOk = inputs.passwordConfirm.value !== '' && checkPasswordConfirm();

        const emailOk = isEmailVerified();
        if (!emailOk) setMessage('email', '이메일 인증을 완료해주세요.', 'error');

        const recoveryOk = checkRecovery();

        if (!(loginIdOk && nicknameOk && passwordOk && confirmOk && emailOk && recoveryOk)) {
            focusFirstError();
            return;
        }

        submitButton.disabled = true;
        submitButton.textContent = '가입하는 중…';
        try {
            await Api.post('/api/auth/signup', {
                loginId: inputs.loginId.value.trim(),
                email: inputs.email.value.trim(),
                password: inputs.password.value,
                passwordConfirm: inputs.passwordConfirm.value,
                nickname: inputs.nickname.value.trim(),
                recoveryQuestion: inputs.recoveryQuestion.value,
                recoveryAnswer: inputs.recoveryAnswer.value,
            });
            location.href = '/login?joined';
        } catch (e) {
            const field = ERROR_FIELD[e.code];
            if (field) {
                setMessage(field, e.message, 'error');
                if (field === 'loginId') state.checkedLoginId = null;
                if (field === 'nickname') state.checkedNickname = null;
                if (field === 'email') state.verifiedEmail = null;
                focusFirstError();
            } else {
                showFormError(e.message);
            }
            submitButton.disabled = false;
            submitButton.textContent = '가입하기';
        }
    }

    function focusFirstError() {
        const field = form.querySelector('.is-error');
        if (field) field.querySelector('input, select').focus();
    }

    // ---------- 이벤트 ----------
    inputs.loginId.addEventListener('input', () => {
        state.checkedLoginId = null;
        setMessage('loginId', '', null);
    });
    inputs.loginId.addEventListener('blur', () => inputs.loginId.value.trim() && checkLoginId());

    inputs.nickname.addEventListener('input', () => {
        state.checkedNickname = null;
        setMessage('nickname', '', null);
    });
    inputs.nickname.addEventListener('blur', () => inputs.nickname.value.trim() && checkNickname());

    inputs.password.addEventListener('input', () => {
        checkPassword();
        if (inputs.passwordConfirm.value) checkPasswordConfirm();
    });
    inputs.passwordConfirm.addEventListener('input', checkPasswordConfirm);

    inputs.email.addEventListener('input', () => {
        // 인증 후 이메일을 바꾸면 다시 인증해야 한다
        if (state.verifiedEmail !== null && !isEmailVerified()) {
            state.verifiedEmail = null;
        }
        if (!isEmailVerified()) {
            setMessage('email', '', null);
            if (!codeBox.hidden && state.timerId === null) codeBox.hidden = true;
        }
    });

    sendCodeButton.addEventListener('click', sendCode);
    verifyCodeButton.addEventListener('click', verifyCode);
    codeInput.addEventListener('keydown', (e) => {
        if (e.key === 'Enter') {
            e.preventDefault();
            verifyCode();
        }
    });
    inputs.recoveryQuestion.addEventListener('change', () => setMessage('recoveryQuestion', '', null));
    inputs.recoveryAnswer.addEventListener('input', () => setMessage('recoveryAnswer', '', null));

    form.addEventListener('submit', submit);
})();
