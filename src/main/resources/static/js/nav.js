/**
 * 로그인한 화면의 공통 헤더 메뉴 (게시판 · 내 정보 · 로그아웃).
 * api.js 다음에 불러오고, 각 화면의 JS 가 로그인 상태를 확인한 뒤 SiteNav.show('board' | 'home') 를 호출한다.
 */
const SiteNav = {
    /** @param current 지금 화면에 해당하는 메뉴 (data-nav 값). 없으면 표시 안 함 */
    show(current) {
        const nav = document.getElementById('site-nav');
        if (!nav) return;
        nav.hidden = false;
        nav.querySelectorAll('[data-nav]').forEach((link) => {
            if (link.dataset.nav === current) link.setAttribute('aria-current', 'page');
        });
        document.getElementById('nav-logout').addEventListener('click', async (event) => {
            event.currentTarget.disabled = true;
            try {
                await Api.logout();
            } finally {
                location.replace('/login');
            }
        });
    },
};
