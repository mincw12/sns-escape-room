/**
 * 상단 메뉴 (메뉴 자체는 서버가 fragments/layout.html 로 그린다). api.js 다음에 불러온다.
 * - 계정 메뉴: 닉네임 버튼을 누르면 내 정보 · 관리자 · 로그아웃이 펼쳐진다. 바깥을 누르거나 Esc 로 닫는다
 * - 로그아웃 버튼 동작
 * - 1단계(튜토리얼)를 깬 회원에게만 소통 메뉴(게시판 · 1부 채팅방)를 보여 준다 (PLAN.md 5-4-1). 실제 차단은 서버 API 가 한다
 * 로그인 전 화면(로그인·가입)에는 이 메뉴가 없어서 아무것도 하지 않는다.
 */
(() => {
    const logout = document.getElementById('nav-logout');
    if (!logout) return;

    // ---------- 계정 메뉴 ----------
    const button = document.getElementById('nav-account');
    const menu = document.getElementById('nav-account-menu');

    function setOpen(open) {
        menu.hidden = !open;
        button.setAttribute('aria-expanded', String(open));
    }

    button.addEventListener('click', (event) => {
        event.stopPropagation();
        setOpen(menu.hidden);
        if (!menu.hidden) menu.querySelector('a:not([hidden]), button')?.focus();
    });
    document.addEventListener('click', (event) => {
        if (!menu.hidden && !menu.contains(event.target)) setOpen(false);
    });
    document.addEventListener('keydown', (event) => {
        if (event.key === 'Escape' && !menu.hidden) {
            setOpen(false);
            button.focus();
        }
    });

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
        // 버튼에 닉네임과 첫 글자 (글자로만 넣는다)
        document.getElementById('nav-account-name').textContent = me.nickname;
        document.getElementById('nav-account-avatar').textContent = Array.from(me.nickname)[0];
        button.setAttribute('aria-label', `${me.nickname} 계정 메뉴`);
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
