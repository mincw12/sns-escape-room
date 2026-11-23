/**
 * 상단 메뉴의 로그아웃 버튼 (메뉴 자체는 서버가 fragments/layout.html 로 그린다).
 * api.js 다음에 불러온다. 로그아웃 버튼이 없는 화면(로그인·가입)에서는 아무것도 하지 않는다.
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
})();
