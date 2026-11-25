/**
 * 상단 메뉴 (메뉴 자체는 서버가 fragments/layout.html 로 그린다). api.js 다음에 불러온다.
 * - 로그아웃 버튼 동작
 * - 1단계(튜토리얼)를 깬 회원에게만 게시판 메뉴를 보여 준다 (PLAN.md 5-4-1). 실제 차단은 서버 API 가 한다
 * 로그인 전 화면(로그인·가입)에는 이 메뉴가 없어서 아무것도 하지 않는다.
 */
(() => {
    const logout = document.getElementById('nav-logout');
    if (!logout) return;
    logout.addEventListener('click', async () => {
        logout.disabled = true;
        try {
            await Api.logout();
        } finally {
            location.replace('/login');
        }
    });

    Api.me().then((me) => {
        if (!me) return;
        if (me.role === 'ADMIN') {
            document.querySelectorAll('[data-requires-admin]').forEach((el) => {
                el.hidden = false;
            });
        }
        if (!me.snsUnlocked) return;
        document.querySelectorAll('[data-requires-sns]').forEach((el) => {
            el.hidden = false;
        });
    });
})();
