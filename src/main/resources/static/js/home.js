/**
 * 홈 (임시): 로그인 상태 복구 → 내 정보 표시 → 로그아웃.
 * 로그인 상태가 아니면 로그인 화면으로 보낸다.
 */
(async () => {
    const $ = (id) => document.getElementById(id);
    const STATUS_TEXT = {
        ONBOARDING: '성향 테스트 전',
        ACTIVE: '활동 중',
    };

    const tokens = await Api.restoreSession();
    if (!tokens) {
        location.replace('/login');
        return;
    }

    try {
        const me = await Api.get('/api/members/me');
        const onboarding = me.status === 'ONBOARDING';

        $('nickname').textContent = me.nickname;
        $('loginId').textContent = me.loginId;
        $('email').textContent = me.email;
        $('status').textContent = STATUS_TEXT[me.status] || me.status;
        $('status-desc').textContent = onboarding
            ? '가입을 환영해요. 이제 성향 테스트로 나의 동물을 찾아볼까요?'
            : '오늘도 같은 동물 친구들과 이야기해 봐요.';

        if (me.mainAnimal) {
            $('animal-emoji').textContent = AnimalEmoji.of(me.mainAnimal.code);
            $('animal-name').textContent = me.mainAnimal.name;
            $('animal-desc').textContent = me.mainAnimal.description;
            $('my-animal').hidden = false;
        }
        $('board-link').hidden = onboarding;
        $('test-link').textContent = onboarding ? '성향 테스트 시작하기' : '재미로 다시 해보기';
        $('test-link').classList.toggle('btn-secondary', !onboarding);
        $('test-link').classList.toggle('btn-primary', onboarding);

        $('loading').hidden = true;
        $('content').hidden = false;
    } catch (e) {
        $('loading').hidden = true;
        $('form-error').textContent = e.message;
        $('form-error').hidden = false;
    } finally {
        $('home-card').removeAttribute('aria-busy');
    }

    $('logout').addEventListener('click', async () => {
        $('logout').disabled = true;
        try {
            await Api.logout();
        } finally {
            location.replace('/login');
        }
    });
})();
