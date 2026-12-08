/**
 * 밝은 모드 / 다크 모드. 1부 작업 명세 1-3
 * <head> 에서 바로 불러온다 (defer 없이). 화면을 그리기 전에 테마를 정해야 밝은 화면이 잠깐 번쩍이지 않는다.
 *
 * - 테마는 사이트 자체 상태값 <html data-theme="light|dark"> 이다. 실제 색은 app.css 가 바꾼다.
 * - 처음 온 사람만 기기 설정(prefers-color-scheme)을 기본값으로 쓴다. 그 뒤로는 기기 설정이 바뀌어도 따라가지 않는다.
 * - 상단 🌙/☀️ 버튼을 누르면 바뀌고, 고른 값은 이 브라우저에 기억한다 (localStorage 'theme').
 * - 모드별로 숨기는 요소는 display:none (app.css 의 .only-light / .only-dark) 이나 렌더링하지 않는 것으로 숨긴다.
 *   글자색을 배경색과 같게 하는 방식은 쓰지 않는다 (드래그·복사·고대비 모드에서 드러남).
 *
 * 방탈출 화면 (목록 /escape · 방 /room, PLAN.md 6-4 · 명세 8-1):
 * - 들어올 때마다 어둡게 시작한다. 버튼으로 밝게 바꿀 수 있지만 그 값은 기억하지 않는다
 *   (7단계만 어두우면 그것 자체가 힌트라서, 모든 방이 똑같이 어둡게 시작한다)
 * - 다른 화면은 사용자가 고른 테마 그대로
 *
 * 테마가 바뀔 때마다 document 에 'themechange' 이벤트 (detail.theme) 를 보낸다.
 */
(() => {
    const KEY = 'theme';
    /** 방탈출 화면: 늘 어둡게 시작, 바꾼 값은 기억하지 않는다 */
    const ESCAPE_PATHS = ['/escape', '/room'];
    const root = document.documentElement;

    function valid(value) {
        return value === 'dark' || value === 'light' ? value : null;
    }

    function read(key) {
        try {
            return valid(localStorage.getItem(key));
        } catch (e) {
            return null; // 사생활 보호 모드 등에서 저장소를 못 쓰면 기본값을 쓴다
        }
    }

    function write(key, value) {
        try {
            if (value) localStorage.setItem(key, value);
            else localStorage.removeItem(key);
        } catch (e) {
            // 저장을 못 해도 이번 화면에서는 바뀐다
        }
    }

    function system() {
        return window.matchMedia && matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
    }

    /** 사용자가 고른 테마 (없으면 기기 설정) */
    function preferred() {
        return read(KEY) || system();
    }

    const escapeZone = ESCAPE_PATHS.includes(location.pathname);

    function renderButton() {
        const button = document.getElementById('theme-toggle');
        if (!button) return;
        const dark = root.dataset.theme === 'dark';
        button.textContent = dark ? '☀️' : '🌙';
        button.setAttribute('aria-label', dark ? '밝은 화면으로 바꾸기' : '어두운 화면으로 바꾸기');
        button.setAttribute('aria-pressed', String(dark));
    }

    function apply(theme) {
        const changed = root.dataset.theme !== theme;
        root.dataset.theme = theme;
        renderButton();
        if (changed) {
            document.dispatchEvent(new CustomEvent('themechange', { detail: { theme } }));
        }
    }

    window.Theme = {
        /** 지금 테마 'light' | 'dark' */
        get: () => root.dataset.theme,

        /** 버튼과 같은 동작. 방탈출 화면이 아니면 고른 값을 기억한다 */
        toggle() {
            const next = root.dataset.theme === 'dark' ? 'light' : 'dark';
            if (!escapeZone) write(KEY, next);
            apply(next);
        },

        /** 방탈출 화면인지 (늘 어둡게 시작하는 화면) */
        isEscapeZone: () => escapeZone,
    };

    apply(escapeZone ? 'dark' : preferred());
    try {
        localStorage.removeItem('theme-forced'); // 예전 7단계 강제 테마 기록 (더 쓰지 않음)
    } catch (e) { /* 무시 */ }

    document.addEventListener('DOMContentLoaded', () => {
        renderButton(); // 버튼이 이제 생겼으니 아이콘을 맞춘다
        const button = document.getElementById('theme-toggle');
        if (button) button.addEventListener('click', () => Theme.toggle());
    });
})();
