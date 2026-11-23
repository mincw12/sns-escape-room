/**
 * 홈 (임시): 로그인 상태 복구 → 내 정보 표시 → 로그아웃.
 * 로그인 상태가 아니면 로그인 화면으로 보낸다.
 */
(async () => {
    const $ = (id) => document.getElementById(id);
    const STATUS_TEXT = {
        ACTIVE: '활동 중',
    };

    const tokens = await Api.restoreSession();
    if (!tokens) {
        location.replace('/login');
        return;
    }

    try {
        const me = await Api.get('/api/members/me');

        $('nickname').textContent = me.nickname;
        $('loginId').textContent = me.loginId;
        $('email').textContent = me.email;
        $('status').textContent = STATUS_TEXT[me.status] || me.status;
        $('status-desc').textContent = '오늘도 같은 방 친구들과 이야기해 봐요.';

        if (me.currentStage) {
            $('animal-emoji').textContent = AnimalEmoji.of(me.currentStage.animalCode);
            $('animal-name').textContent = `${me.currentStage.stageNo}단계 · ${me.currentStage.animalName}`;
            $('animal-desc').textContent = me.currentStage.title;
            $('my-animal').hidden = false;
        }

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
