/**
 * 로그인 화면.
 * 성공하면 Refresh 토큰은 쿠키에 저장되고(서버가 처리), 성향 테스트 전이면 테스트 화면, 아니면 게시판으로 이동한다.
 * 페이지를 옮기면 메모리의 Access 토큰은 사라지지만, 홈 화면이 열릴 때 쿠키로 다시 받는다.
 */
(() => {
    const form = document.getElementById('login-form');
    const formError = document.getElementById('form-error');
    const submitButton = form.querySelector('button[type="submit"]');

    function showError(text) {
        formError.textContent = text;
        formError.hidden = !text;
    }

    /** 성향 테스트 전이면 테스트 화면, 아니면 게시판 (첫 탭 = 전체 게시판) (설계서 3.2) */
    function landingPage(status) {
        return status === 'ONBOARDING' ? '/onboarding/test' : '/boards';
    }

    // 이미 로그인된 상태(쿠키가 살아 있음)로 들어오면 바로 이동
    Api.restoreSession().then((tokens) => {
        if (tokens) location.replace(landingPage(tokens.status));
    });

    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        const loginId = form.loginId.value.trim();
        const password = form.password.value;

        if (!loginId || !password) {
            showError('아이디와 비밀번호를 입력해주세요.');
            return;
        }
        showError('');
        submitButton.disabled = true;
        submitButton.textContent = '로그인 중…';
        try {
            const tokens = await Api.post('/api/auth/login', { loginId, password });
            Api.setSession(tokens);
            location.href = landingPage(tokens.status);
        } catch (e) {
            showError(e.message);
            form.password.value = '';
            form.password.focus();
            submitButton.disabled = false;
            submitButton.textContent = '로그인';
        }
    });
})();
