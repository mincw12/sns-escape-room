/**
 * 토스트 알림: 화면 아래에 잠깐 떴다가 사라지는 한 줄 (1부 작업 명세 1-2, 보상을 받았을 때).
 * Toast.show('보관함에 ...') — 여러 개가 오면 아래에 쌓인다. 화면 읽기 프로그램에도 읽힌다 (aria-live).
 */
const Toast = (() => {
    const SHOW_MS = 3500;
    let box = null;

    function container() {
        if (!box) {
            box = document.createElement('div');
            box.className = 'toast-box';
            box.setAttribute('role', 'status');
            box.setAttribute('aria-live', 'polite');
            document.body.append(box);
        }
        return box;
    }

    function show(text) {
        const item = document.createElement('p');
        item.className = 'toast';
        item.textContent = text; // textContent 로만 넣는다 (XSS 방지)
        container().append(item);
        setTimeout(() => {
            item.classList.add('toast-out');
            setTimeout(() => item.remove(), 300);
        }, SHOW_MS);
    }

    return { show };
})();
