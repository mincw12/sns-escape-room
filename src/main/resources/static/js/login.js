/**
 * 로그인 화면 (틀만 있음).
 * TODO(JWT 로그인 작업): POST /api/auth/login 호출 → 토큰 저장 → status 가 ONBOARDING 이면 성향 테스트 화면으로 이동
 */
(() => {
    const form = document.getElementById('login-form');
    const formError = document.getElementById('form-error');

    form.addEventListener('submit', (event) => {
        event.preventDefault();
        const loginId = form.loginId.value.trim();
        const password = form.password.value;

        formError.classList.remove('form-info');
        if (!loginId || !password) {
            formError.textContent = '아이디와 비밀번호를 입력해주세요.';
            formError.hidden = false;
            return;
        }
        formError.textContent = '로그인 기능은 준비 중이에요. (JWT 로그인 작업 후 연결됩니다)';
        formError.classList.add('form-info');
        formError.hidden = false;
    });
})();
