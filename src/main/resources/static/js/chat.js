/**
 * 채팅방 (/chat, PLAN.md 6-2). 들어갈 수 있는 방은 서버가 테마별로 준다 (GET /api/chat-rooms).
 * - PC에서는 오른쪽, 모바일에서는 채팅방 변경 버튼으로 테마와 방을 고른다.
 * - 방 고르기: ?room={방 id} 또는 ?theme={테마 id}[&review={부}].
 *   없으면 지금 진행 중인 단계의 방이 있는 테마, 그 테마 안에서는 진행 중인 단계 방 → 후기 방 순
 * - 스포글 숨기기: 브라우저에 기억한다 (localStorage 'chat-hide-spoilers'). 단계 방과 함께 푸는 방 등에서 사용한다
 * - 가림·숨김 표시는 서버가 글마다 알려 준다 (masked / hiddenFromOthers), 그리기는 feed.js
 */
(async () => {
    const $ = (id) => document.getElementById(id);
    const HIDE_KEY = 'chat-hide-spoilers';

    function fail(text) {
        $('chat-loading').hidden = true;
        $('chat-error').textContent = text;
        $('room-list').textContent = text;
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
        fail('아직 열린 채팅방이 없어요.');
        return;
    }

    /** 잠긴 테마 탭을 눌렀을 때: 그 테마의 방이 열리는 때 */
    const LOCKED = {
        ESCAPE: (user) => (user.snsUnlocked
            ? '2단계에 들어가면 그 단계를 지나는 사람들의 방이 열려요.'
            : '방탈출 1단계를 깨고 2단계에 들어가면 단계마다 방이 열려요.'),
        MYSTERY: () => '사건을 시작하면 함께 푸는 방이, 사건을 끝내면 후기 방이 열려요.',
        PUZZLE: () => '퍼즐을 시작하면 함께 푸는 방이, 다 깨면 후기 방이 열려요.',
    };

    const params = new URLSearchParams(location.search);
    const isOpenStage = (r) => r.kind === 'STAGE' && !r.cleared;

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
            || themes.find((t) => t.rooms.length > 0)
            || themes[0];
        current = currentTheme.rooms.length > 0 ? Community.defaultRoom(currentTheme, Number(params.get('review')) || null) : null;
    }

    Community.renderRooms(themes, currentTheme, current);
    Community.cover($('chat-hero'), currentTheme);
    $('chat-theme-title').textContent = currentTheme.title;
    $('chat-room-name').textContent = current?.name || (currentTheme.released ? '잠긴 채팅방' : '준비 중');
    Community.avatar($('composer-avatar'), me);

    // ---------- 아직 들어갈 방이 없는 테마: 여는 방법만 표시 ----------
    if (!current) {
        $('chat-feed').hidden = true;
        $('chat-room-desc').textContent = !currentTheme.released
            ? '아직 준비 중인 테마예요. 열리면 여기서 이야기할 수 있어요.'
            : (LOCKED[currentTheme.kind] ? LOCKED[currentTheme.kind](me) : '아직 열리지 않았어요.');
        document.title = `${currentTheme.title} 채팅방`;
        $('chat-loading').hidden = true;
        $('chat-body').hidden = false;
        return;
    }
    document.title = `${currentTheme.title} ${current.name} 채팅방`;

    // ---------- 방 안내 ----------
    let desc;
    if (current.kind === 'STAGE') {
        desc = current.cleared
            ? '이미 깬 단계예요. 지금 쓰는 글은 스포글이 되어, 아직 못 깬 사람에게 가려져 보여요.'
            : '이 단계를 지나는 사람들의 방이에요. 단계를 깨면 지금 쓴 글은 다른 사람에게 숨겨져요.';
    } else if (current.access === 'FINISHED') {
        // 끝낸 사람만 있는 방 (후기 방 · 관리자 방)
        if (currentTheme.kind === 'MYSTERY') {
            desc = current.revealed
                ? '진실을 본 사람이에요. 모든 글이 보여요. 아직 진실을 못 본 사람에게는 글이 가려져 보여요.'
                : '아직 진실 엔딩을 못 봤어요. 다른 사람 글은 범인 · 증거가 있을 수 있어 가려져 있어요 (눌러서 보기).';
        } else if (currentTheme.kind === 'ESCAPE') {
            desc = `${current.partNo}부를 다 깬 사람들만 있는 방이에요. 마음껏 이야기해요.`;
        } else {
            desc = '이 테마를 다 깬 사람들만 있는 방이에요. 마음껏 이야기해요.';
        }
    } else {
        // 시작한 사람 · 누구나 방 (함께 푸는 방 · 관리자 방): 끝낸 사람의 글은 스포글
        const who = current.access === 'ANYONE' ? '누구나 들어오는 방이에요.' : '이 테마를 시작한 사람들이 모이는 방이에요.';
        if (!current.cleared) {
            desc = current.kind === 'PLAYING' ? '테마를 끝낸 사람의 글은 가려져요.'
                : `${who} 테마를 끝낸 사람의 글은 가려져요.`;
        } else if (currentTheme.kind === 'MYSTERY' && !current.revealed) {
            desc = `${who} 사건을 끝냈으니 지금 쓰는 글은 스포글이 돼요. 진실을 본 사람의 글은 아직 가려져 보여요.`;
        } else {
            desc = `${who} 이미 끝냈으니 지금 쓰는 글은 스포글이 되어, 아직 못 끝낸 사람에게 가려져 보여요.`;
        }
    }
    $('chat-room-desc').textContent = desc;

    // ---------- 스포글 숨기기 (단계 방 · 시작한 사람 · 누구나 방) ----------
    let hideSpoilers = false;
    if (current.kind === 'STAGE' || current.access !== 'FINISHED') {
        try {
            hideSpoilers = localStorage.getItem(HIDE_KEY) === '1';
        } catch (e) {
            // 기억하지 못하면 보이게 둔다
        }
        $('spoiler-toggle').checked = hideSpoilers;
        $('spoiler-toggle-wrap').hidden = false;
        $('chat-tip').hidden = false;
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
