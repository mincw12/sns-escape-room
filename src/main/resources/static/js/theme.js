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
 * 강제 테마 (7단계에 들어오면 다크로 시작, 명세 8-1):
 * - Theme.force('dark') 로 켠다. 강제 중에도 버튼으로 바꿀 수 있지만 그 값은 기억하지 않는다.
 *   새로고침하거나 다시 들어오면 다시 강제 테마로 시작한다.
 * - 새로고침 때 밝은 화면이 번쩍이지 않게 강제 테마를 'theme-forced' 에 적어 두고, 방탈출 화면(/room)에서만 따른다.
 * - Theme.release() 로 끝내면 사용자가 고른 테마로 돌아간다 (7단계를 깼을 때).
 *
 * 테마가 바뀔 때마다 document 에 'themechange' 이벤트 (detail.theme) 를 보낸다.
 */
(() => {
    const KEY = 'theme';
    const FORCED_KEY = 'theme-forced';
    const FORCED_PATH = '/room';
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

    let forced = location.pathname === FORCED_PATH ? read(FORCED_KEY) : null;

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

        /** 버튼과 같은 동작. 강제 중이 아니면 고른 값을 기억한다 */
        toggle() {
            const next = root.dataset.theme === 'dark' ? 'light' : 'dark';
            if (!forced) write(KEY, next);
            apply(next);
        },

        /** 강제 테마 시작. 다시 들어와도 이 테마로 시작한다 (방탈출 화면에서만) */
        force(theme) {
            if (!valid(theme)) return;
            forced = theme;
            write(FORCED_KEY, theme);
            apply(theme);
        },

        /** 강제 테마를 끝내고 사용자가 고른 테마로 돌아간다 */
        release() {
            forced = null;
            write(FORCED_KEY, null);
            apply(preferred());
        },

        isForced: () => forced !== null,
    };

    apply(forced || preferred());

    document.addEventListener('DOMContentLoaded', () => {
        renderButton(); // 버튼이 이제 생겼으니 아이콘을 맞춘다
        const button = document.getElementById('theme-toggle');
        if (button) button.addEventListener('click', () => Theme.toggle());
    });
})();
