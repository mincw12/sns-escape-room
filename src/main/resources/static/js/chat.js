/**
 * 1부 채팅방 (/chat, PLAN.md 6-2). 들어갈 수 있는 방 목록은 서버가 준다 (/api/boards 의 STAGE · REVIEW).
 * - 방 고르기: ?room=stage-{단계 id} / review-{부}. 없으면 지금 진행 중인 단계의 방, 다 깼으면 후기 채팅방
 * - 스포글 숨기기: 브라우저에 기억한다 (localStorage 'chat-hide-spoilers'). 단계별 채팅방에서만 의미가 있다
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
    if (!me.snsUnlocked) {
        location.replace('/room');
        return;
    }

    let rooms;
    try {
        rooms = (await Api.get('/api/boards')).filter((b) => b.type !== 'ALL');
    } catch (e) {
        fail(e.message);
        return;
    }
    if (rooms.length === 0) {
        fail('아직 열린 채팅방이 없어요. 2단계에 들어가면 열려요.');
        return;
    }

    const keyOf = (room) => (room.type === 'REVIEW' ? `review-${room.partNo}` : `stage-${room.stage.id}`);
    const labelOf = (room) => (room.type === 'REVIEW' ? `${room.partNo}부 후기` : Stages.name(room.stage));

    const wanted = new URLSearchParams(location.search).get('room');
    const current = rooms.find((r) => keyOf(r) === wanted)
        || rooms.find((r) => r.type === 'STAGE' && !r.cleared)       // 지금 진행 중인 단계
        || rooms.find((r) => r.type === 'REVIEW')
        || rooms[rooms.length - 1];

    // ---------- 방 탭 ----------
    $('chat-tabs').replaceChildren(...rooms.map((room) => {
        const a = document.createElement('a');
        a.className = 'chat-tab';
        a.href = `/chat?room=${keyOf(room)}`;
        a.textContent = labelOf(room) + (room.type === 'STAGE' && room.cleared ? ' ✓' : '');
        if (room === current) a.setAttribute('aria-current', 'page');
        return a;
    }));

    // ---------- 방 안내 ----------
    let desc;
    if (current.type === 'REVIEW') {
        desc = `${current.partNo}부를 다 깬 사람들만 있는 방이에요. 마음껏 이야기해요.`;
    } else if (current.cleared) {
        desc = '이미 깬 단계예요. 지금 쓰는 글은 스포글이 되어, 아직 못 깬 사람에게 가려져 보여요.';
    } else {
        desc = '이 단계를 지나는 사람들의 방이에요. 단계를 깨면 지금 쓴 글은 다른 사람에게 숨겨져요.';
    }
    $('chat-room-desc').textContent = desc;

    // ---------- 스포글 숨기기 (단계별 채팅방) ----------
    let hideSpoilers = false;
    if (current.type === 'STAGE') {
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
    const boardKey = current.type === 'REVIEW' ? `review/${current.partNo}` : current.stage.id;
    await Feed.start(boardKey, { hideSpoilers });
})();
