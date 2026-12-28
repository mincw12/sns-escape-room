/** 인증된 이미지만 받아서 표시한다. 디코딩 후에는 임시 URL을 보관하지 않는다. */
const ImageViewer = (() => {
    const pending = new Map();
    const observer = new IntersectionObserver(entries => {
        for (const entry of entries) {
            if (!entry.isIntersecting) continue;
            observer.unobserve(entry.target);
            const start = pending.get(entry.target);
            pending.delete(entry.target);
            start?.();
        }
    });

    function clear(container) {
        for (const target of pending.keys()) {
            if (container.contains(target)) {
                observer.unobserve(target);
                pending.delete(target);
            }
        }
        container.replaceChildren();
    }

    async function load(host, image, thumbnail = false) {
        const img = new Image();
        img.alt = image.alt;
        img.draggable = false;
        host.replaceChildren(img);
        host.classList.add('image-loading');
        let url;
        try {
            // 관리자 체험이면 체험 주소로 (room-api.js, 방 화면에서만 있다)
            const source = typeof RoomApi === 'undefined' ? image.url : RoomApi.url(image.url);
            const path = new URL(source, location.href);
            if (thumbnail) path.searchParams.set('thumbnail', 'true');
            const blob = await Api.blob(path.pathname + path.search);
            if (!host.contains(img)) return;
            url = URL.createObjectURL(blob);
            img.src = url;
            await img.decode();
        } catch {
            if (!host.contains(img)) return;
            if (host.tagName === 'BUTTON') {
                host.textContent = '다시 시도';
                host.setAttribute('aria-label', image.alt + ' 다시 시도');
            } else {
                const retry = document.createElement('button');
                retry.textContent = '이미지 다시 시도';
                retry.onclick = () => load(host, image);
                host.replaceChildren(retry);
            }
        } finally {
            if (url) URL.revokeObjectURL(url);
            if (host.contains(img) || !host.querySelector('img')) host.classList.remove('image-loading');
        }
    }

    function button(images, index, className, thumbnail = false) {
        const image = images[index];
        const el = document.createElement('button');
        el.type = 'button';
        el.className = className;
        const start = () => {
            el.setAttribute('aria-label', (image.name || image.alt) + ' 크게 보기');
            return load(el, image, thumbnail);
        };
        el.textContent = '불러오는 중…';
        el.classList.add('image-loading');
        el.onclick = () => {
            if (el.classList.contains('image-loading')) return;
            if (el.querySelector('img')) show(images, index);
            else start();
        };
        pending.set(el, start);
        observer.observe(el);
        return el;
    }

    function show(images, index) {
        const dialog = document.createElement('dialog');
        dialog.className = 'image-viewer';
        dialog.setAttribute('aria-label', '그림 확대');
        const bar = document.createElement('div');
        bar.className = 'image-controls';
        const canvas = document.createElement('div');
        canvas.className = 'image-canvas';
        const caption = document.createElement('div');
        caption.className = 'image-caption';
        caption.setAttribute('aria-live', 'polite');
        dialog.append(bar, canvas, caption);
        document.body.append(dialog);

        let scale = 1, x = 0, y = 0;
        const points = new Map();
        function transform(value) {
            scale = Math.max(1, Math.min(6, value));
            const bound = size => size * (scale - 1) / 2;
            const dx = bound(canvas.clientWidth), dy = bound(canvas.clientHeight);
            x = Math.max(-dx, Math.min(dx, x));
            y = Math.max(-dy, Math.min(dy, y));
            const img = canvas.querySelector('img');
            if (img) img.style.transform = 'translate(' + x + 'px,' + y + 'px) scale(' + scale + ')';
        }
        function display(step) {
            index = (index + step + images.length) % images.length;
            const image = images[index];
            points.clear();
            transform(1);
            caption.textContent = (index + 1) + ' / ' + images.length + ' · ' + (image.name || image.alt);
            load(canvas, image);
        }
        function control(label, action) {
            const btn = document.createElement('button');
            btn.type = 'button';
            btn.textContent = label;
            btn.onclick = action;
            bar.append(btn);
        }
        if (images.length > 1) {
            control('이전', () => display(-1));
            control('다음', () => display(1));
        }
        control('축소', () => transform(scale / 1.5));
        control('원래 크기', () => transform(1));
        control('확대', () => transform(scale * 1.5));
        control('닫기', () => dialog.close());
        dialog.onkeydown = e => {
            if (images.length < 2) return;
            if (e.key === 'ArrowRight') display(1);
            if (e.key === 'ArrowLeft') display(-1);
        };
        canvas.onpointerdown = e => {
            if (e.target.tagName === 'BUTTON') return;
            canvas.setPointerCapture(e.pointerId);
            points.set(e.pointerId, e);
        };
        canvas.onlostpointercapture = e => points.delete(e.pointerId);
        canvas.onpointermove = e => {
            const old = points.get(e.pointerId);
            if (!old) return;
            points.set(e.pointerId, e);
            const other = [...points.values()].find(p => p.pointerId !== e.pointerId);
            if (other) {
                const distance = p => Math.hypot(other.clientX - p.clientX, other.clientY - p.clientY);
                transform(scale * distance(e) / Math.max(1, distance(old)));
            } else {
                x += e.clientX - old.clientX;
                y += e.clientY - old.clientY;
                transform(scale);
            }
        };
        dialog.onclose = () => {
            clear(canvas);
            dialog.remove();
        };
        dialog.showModal();
        display(0);
    }
    return { button, clear, show };
})();
