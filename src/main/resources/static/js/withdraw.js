/**
 * 회원 탈퇴: 비밀번호 재확인 + 안내 동의 → POST /api/members/me/withdraw
 * 성공하면 서버가 Refresh 쿠키를 지우므로 로그인 화면으로 보내기만 하면 된다.
 */
(async () => {
    const $ = (id) => document.getElementById(id);
    const form = $('withdraw-form');
    const submit = $('submit');

    if (!await Api.restoreSession()) {
        location.replace('/login');
        return;
    }
    SiteNav.show('home');

    function showError(text) {
        $('form-error').textContent = text;
        $('form-error').hidden = !text;
    }

    $('agree').addEventListener('change', () => {
        submit.disabled = !$('agree').checked;
    });

    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        const password = form.password.value;
        if (!password) {
            showError('비밀번호를 입력해주세요.');
            form.password.focus();
            return;
        }
        if (!confirm('정말 탈퇴할까요? 되돌릴 수 없어요.')) {
            return;
        }
        showError('');
        submit.disabled = true;
        submit.textContent = '탈퇴 처리 중…';
        try {
            await Api.post('/api/members/me/withdraw', { password });
            location.replace('/login?withdrawn');
        } catch (e) {
            showError(e.message);
            form.password.value = '';
            form.password.focus();
            submit.disabled = !$('agree').checked;
            submit.textContent = '탈퇴하기';
        }
    });
})();
