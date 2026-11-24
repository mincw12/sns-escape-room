/**
 * 다크모드 전환.
 * <head> 에서 바로 불러온다 (defer 없이). 화면을 그리기 전에 테마를 정해야 밝은 화면이 잠깐 번쩍이지 않는다.
 *
 * - 처음 온 사람: 컴퓨터(OS) 설정을 따른다.
 * - 상단 메뉴의 🌙/☀️ 버튼을 누르면 바뀌고, 고른 값은 이 브라우저에 기억한다 (localStorage 'theme').
 * - 실제 색은 app.css 의 :root[data-theme="dark"] 가 바꾼다. 여기서는 <html data-theme> 만 정한다.
 */
(() => {
    const KEY = 'theme';
    const root = document.documentElement;

    function saved() {
        try {
            const value = localStorage.getItem(KEY);
            return value === 'dark' || value === 'light' ? value : null;
        } catch (e) {
            return null; // 사생활 보호 모드 등에서 저장소를 못 쓰면 OS 설정을 따른다
        }
    }

    function system() {
        return window.matchMedia && matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
    }

    function apply(theme) {
        root.dataset.theme = theme;
        const button = document.getElementById('theme-toggle');
        if (!button) return;
        const dark = theme === 'dark';
        button.textContent = dark ? '☀️' : '🌙';
        button.setAttribute('aria-label', dark ? '밝은 화면으로 바꾸기' : '어두운 화면으로 바꾸기');
        button.setAttribute('aria-pressed', String(dark));
    }

    apply(saved() || system());

    document.addEventListener('DOMContentLoaded', () => {
        apply(root.dataset.theme); // 버튼이 이제 생겼으니 아이콘을 맞춘다
        const button = document.getElementById('theme-toggle');
        if (!button) return;
        button.addEventListener('click', () => {
            const next = root.dataset.theme === 'dark' ? 'light' : 'dark';
            apply(next);
            try {
                localStorage.setItem(KEY, next);
            } catch (e) {
                // 저장을 못 해도 이번 화면에서는 바뀐다
            }
        });
    });
})();
