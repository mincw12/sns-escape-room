/** 게시판과 채팅방에서 같은 방 목록을 사용한다. 입장 가능 여부와 가림 규칙은 서버 응답을 따른다. */
const Community = (() => {
    const $ = id => document.getElementById(id);
    const panel = $('room-panel');
    const dialog = $('room-dialog');
    const list = $('room-list');

    // 같은 링크를 모바일에서는 모달로 옮긴다. 회전으로 두 열이 되면 원래 자리로 돌려놓는다.
    $('room-switch').addEventListener('click', () => {
        dialog.append(panel);
        dialog.showModal();
    });
    $('room-close').addEventListener('click', () => dialog.close());
    dialog.addEventListener('close', () => $('room-dock').append(panel));
    matchMedia('(max-width: 870px)').addEventListener('change', event => {
        if (!event.matches && dialog.open) dialog.close();
    });

    function icon(name) {
        const ns = 'http://www.w3.org/2000/svg';
        const svg = document.createElementNS(ns, 'svg');
        svg.setAttribute('aria-hidden', 'true');
        svg.classList.add('community-icon');
        const use = document.createElementNS(ns, 'use');
        use.setAttribute('href', '/img/community.svg#' + name);
        svg.append(use);
        return svg;
    }

    function avatar(target, author) {
        target.textContent = author.memberId ? Array.from(author.nickname)[0] : '👤';
        if (author.memberId) target.dataset.tone = Number(author.memberId) % 6;
    }

    function cover(parent, theme, small = false) {
        const builtIn = ['thirteen-oclock', 'dark-lighthouse', 'nameless-number'].includes(theme.slug);
        const fallback = builtIn ? '/img/' + theme.slug + (small ? '-card' : '-mobile') + '.webp' : null;
        if (!theme.coverUrl && !fallback) return;
        const image = new Image();
        image.alt = '';
        if (small) image.loading = 'lazy';
        image.addEventListener('error', () => {
            if (fallback && image.getAttribute('src') !== fallback) image.src = fallback;
            else image.remove();
        });
        image.src = theme.coverUrl || fallback;
        parent.prepend(image);
    }

    function defaultRoom(theme, reviewPart) {
        return (reviewPart && theme.rooms.find(r => r.kind === 'REVIEW' && r.partNo === reviewPart))
            || theme.rooms.find(r => r.kind === 'STAGE' && !r.cleared)
            || [...theme.rooms].reverse().find(r => r.kind === 'REVIEW')
            || theme.rooms[0];
    }

    function renderRooms(themes, activeTheme, current) {
        list.replaceChildren();
        if (!themes.length) list.textContent = '아직 열린 채팅방이 없어요.';
        for (const theme of themes) {
            const active = activeTheme === theme;
            const room = defaultRoom(theme);
            const link = document.createElement('a');
            link.className = 'room-cover';
            link.href = '/chat?theme=' + theme.themeId;
            if (active) link.setAttribute('aria-current', 'true');
            const title = document.createElement('strong');
            title.textContent = theme.title;
            const caption = document.createElement('span');
            if (!room) caption.append(icon('lock'), theme.released ? '잠김' : '준비 중');
            else if (active) caption.textContent = '현재 테마';
            else caption.append(room.name, icon('right'));
            cover(link, theme, true);
            link.append(title, caption);
            list.append(link);
            if (!active) continue;

            for (const entry of theme.rooms) {
                const route = document.createElement('a');
                route.className = 'room-route';
                route.href = '/chat?room=' + entry.id;
                route.append(icon('hash'), entry.name);
                if (entry.kind === 'STAGE' && entry.cleared) {
                    route.append(icon('check'));
                    route.setAttribute('aria-label', entry.name + ' 완료');
                }
                if (entry === current) {
                    route.setAttribute('aria-current', 'page');
                    route.append(icon('right'));
                }
                list.append(route);
            }
        }
    }

    // 글 목록·상세의 정상 동작이 사이드바 요청에 의존하지 않도록 한다.
    Api.me().then(async me => {
        if (!me) return;
        avatar($('nav-account-avatar'), me);
        if ($('chat-body') || !me.snsUnlocked) return;
        try {
            renderRooms(await Api.get('/api/chat-rooms'));
        } catch {
            list.textContent = '채팅방 목록을 불러오지 못했어요. ';
            const link = document.createElement('a');
            link.href = '/chat';
            link.textContent = '채팅방으로 이동';
            list.append(link);
        }
    });
    return { avatar, icon, cover, renderRooms, defaultRoom };
})();
