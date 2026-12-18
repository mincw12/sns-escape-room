/**
 * 채팅방 (/chat, PLAN.md 6-2). 들어갈 수 있는 방은 서버가 테마별로 준다 (GET /api/chat-rooms).
 * - 위 줄: 테마 (둘 이상일 때만), 아래 줄: 그 테마의 방 (단계 방 · 후기 방)
 * - 방 고르기: ?room={방 id} 또는 ?theme={테마 id}[&review={부}].
 *   없으면 지금 진행 중인 단계의 방이 있는 테마, 그 테마 안에서는 진행 중인 단계 방 → 후기 방 순
 * - 스포글 숨기기: 브라우저에 기억한다 (localStorage 'chat-hide-spoilers'). 단계 방에서만 의미가 있다
 * - 가림·숨김 표시는 서버가 글마다 알려 준다 (masked / hiddenFromOthers), 그리기는 feed.js
 */
(async () => {
    const $ = (id) => document.getElementById(id);
    const HIDE_KEY = 'chat-hide-spoilers';

    function fail(text) {
        $('chat-loading').hidden = true;
        $('chat-error').textContent = text;
        $('chat-error').hidden = false;
    }

    const me = await Api.me();
    if (!me) {
        location.replace('/login');
        return;
    }

    let themes;
    try {
        themes = await Api.get('/api/chat-rooms');
    } catch (e) {
        fail(e.message);
        return;
    }
    if (themes.length === 0) {
        fail(me.snsUnlocked
            ? '아직 열린 채팅방이 없어요. 방탈출 2단계에 들어가거나 테마를 끝내면 열려요.'
            : '아직 열린 채팅방이 없어요. 방탈출 1단계를 깨거나 테마를 끝내면 열려요.');
        return;
    }

    const params = new URLSearchParams(location.search);
    const isOpenStage = (r) => r.kind === 'STAGE' && !r.cleared;

    /** 테마 안에서 먼저 보여 줄 방: ?review={부} → 진행 중인 단계 방 → 후기 방 → 마지막 방 */
    function defaultRoom(theme, reviewPart) {
        return (reviewPart && theme.rooms.find((r) => r.kind === 'REVIEW' && r.partNo === reviewPart))
            || theme.rooms.find(isOpenStage)
            || [...theme.rooms].reverse().find((r) => r.kind === 'REVIEW')
            || theme.rooms[theme.rooms.length - 1];
    }

    let currentTheme;
    let current;
    const wantedRoom = Number(params.get('room'));
    for (const theme of themes) {
        const found = theme.rooms.find((r) => r.id === wantedRoom);
        if (found) {
            currentTheme = theme;
            current = found;
        }
    }
    if (!current) {
        currentTheme = themes.find((t) => t.themeId === Number(params.get('theme')))
            || themes.find((t) => t.rooms.some(isOpenStage))
            || themes[0];
        current = defaultRoom(currentTheme, Number(params.get('review')) || null);
    }

    function tab(text, href, selected) {
        const a = document.createElement('a');
        a.className = 'chat-tab';
        a.href = href;
        a.textContent = text;
        if (selected) a.setAttribute('aria-current', 'page');
        return a;
    }

    // ---------- 테마 · 방 탭 ----------
    $('chat-themes').hidden = themes.length < 2;
    $('chat-themes').replaceChildren(...themes.map((theme) =>
        tab(theme.title, `/chat?theme=${theme.themeId}`, theme === currentTheme)));
    $('chat-tabs').setAttribute('aria-label', `${currentTheme.title} 채팅방`);
    $('chat-tabs').replaceChildren(...currentTheme.rooms.map((room) =>
        tab(room.name + (room.kind === 'STAGE' && room.cleared ? ' ✓' : ''), `/chat?room=${room.id}`, room === current)));
    $('chat-theme-title').textContent = currentTheme.title;
    document.title = `${currentTheme.title} ${current.name} 채팅방`;

    // ---------- 방 안내 ----------
    let desc;
    if (current.kind === 'STAGE') {
        desc = current.cleared
            ? '이미 깬 단계예요. 지금 쓰는 글은 스포글이 되어, 아직 못 깬 사람에게 가려져 보여요.'
            : '이 단계를 지나는 사람들의 방이에요. 단계를 깨면 지금 쓴 글은 다른 사람에게 숨겨져요.';
    } else if (currentTheme.kind === 'MYSTERY') {
        desc = current.revealed
            ? '진실을 본 사람이에요. 모든 글이 보여요. 아직 진실을 못 본 사람에게는 글이 가려져 보여요.'
            : '아직 진실 엔딩을 못 봤어요. 다른 사람 글은 범인 · 증거가 있을 수 있어 가려져 있어요 (눌러서 보기).';
    } else if (currentTheme.kind === 'ESCAPE') {
        desc = `${current.partNo}부를 다 깬 사람들만 있는 방이에요. 마음껏 이야기해요.`;
    } else {
        desc = '이 테마를 다 깬 사람들만 있는 방이에요. 마음껏 이야기해요.';
    }
    $('chat-room-desc').textContent = desc;

    // ---------- 스포글 숨기기 (단계 방) ----------
    let hideSpoilers = false;
    if (current.kind === 'STAGE') {
        try {
            hideSpoilers = localStorage.getItem(HIDE_KEY) === '1';
        } catch (e) {
            // 기억하지 못하면 보이게 둔다
        }
        $('spoiler-toggle').checked = hideSpoilers;
        $('spoiler-toggle-wrap').hidden = false;
        $('spoiler-toggle').addEventListener('change', (event) => {
            try {
                localStorage.setItem(HIDE_KEY, event.target.checked ? '1' : '0');
            } catch (e) {
                // 저장하지 못해도 이번 화면에는 반영한다
            }
            // 새로고침하지 않는다: 쓰던 글이 사라지지 않게 목록만 다시 받는다 (CLAUDE_REVIEW P0-1)
            Feed.reload({ hideSpoilers: event.target.checked });
        });
    }

    $('chat-loading').hidden = true;
    $('chat-body').hidden = false;
    await Feed.start(`/api/chat-rooms/${current.id}`, { hideSpoilers });
})();
