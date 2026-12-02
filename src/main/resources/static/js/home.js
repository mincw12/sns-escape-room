/**
 * 내 정보: 로그인 상태 복구 → 내 정보·지금 있는 방 표시.
 * 로그인 상태가 아니면 로그인 화면으로 보낸다. 로그아웃은 상단 메뉴에 있다.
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
        $('status-desc').textContent = me.snsUnlocked
            ? '오늘도 방을 하나 풀어 볼까요?'
            : '1단계에서 뮤즈와 대화를 마치면 전체 게시판이 열려요.';

        if (me.currentStage) {
            $('stage-name').textContent = Stages.name(me.currentStage);
            $('stage-desc').textContent = Stages.caption(me.currentStage);
            $('my-stage').hidden = false;
        }

        $('loading').hidden = true;
        $('content').hidden = false;

        // 업적 창 (실패해도 내 정보는 그대로 보인다)
        Achievements.render($('achievements'), $('achievements-count'), (title) => {
            $('my-title-name').textContent = title || '';
            $('my-title').hidden = !title;
        })
            .then(() => { $('achievements-card').hidden = false; })
            .catch(() => {});
    } catch (e) {
        $('loading').hidden = true;
        $('form-error').textContent = e.message;
        $('form-error').hidden = false;
    } finally {
        $('home-card').removeAttribute('aria-busy');
    }
})();
