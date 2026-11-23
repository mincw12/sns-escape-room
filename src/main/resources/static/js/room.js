/**
 * 방탈출 (/room): 지금 있는 방의 퍼즐(위, 접기) + 같은 방 사람들의 게시판(아래). PLAN.md 5-4-1
 * - 퍼즐 접기 상태는 방마다 브라우저에 기억한다 (새 방에 들어가면 펼친 채로 시작)
 * - 정답 제출·남은 시도 횟수는 MVP 2번에서 퍼즐 아래에 붙인다
 */
(async () => {
    const $ = (id) => document.getElementById(id);

    if (!await Api.restoreSession()) {
        location.replace('/login');
        return;
    }

    let room;
    try {
        room = await Api.get('/api/rooms/current');
    } catch (e) {
        $('room-loading').textContent = e.message; // 게시판 영역은 숨긴 채라 불러오기 문구 자리에 에러를 보여준다
        return;
    }
    $('room-loading').hidden = true;

    // 모든 방을 탈출한 경우
    if (!room.stage) {
        $('room-done').hidden = false;
        return;
    }

    const stage = room.stage;
    $('room-emoji').textContent = AnimalEmoji.of(stage.animalCode);
    $('room-stage').textContent = `${stage.stageNo}단계 · ${stage.animalName}`;
    $('room-title').textContent = stage.title;
    $('puzzle-text').textContent = room.puzzle; // 줄바꿈은 CSS(pre-wrap)로 살린다
    $('room').hidden = false;
    $('room-board').hidden = false;

    // ---------- 퍼즐 접기 (방마다 기억) ----------
    const storageKey = `puzzle-collapsed:${stage.id}`;

    function readCollapsed() {
        try {
            return localStorage.getItem(storageKey) === '1';
        } catch (e) {
            return false; // 저장소를 못 쓰는 환경(사생활 보호 모드 등)이면 펼친 채로
        }
    }

    function setCollapsed(collapsed) {
        $('puzzle').hidden = collapsed;
        const toggle = $('puzzle-toggle');
        toggle.textContent = collapsed ? '퍼즐 보기 ▼' : '퍼즐 접기 ▲';
        toggle.setAttribute('aria-expanded', String(!collapsed));
        try {
            localStorage.setItem(storageKey, collapsed ? '1' : '0');
        } catch (e) {
            // 기억하지 못해도 화면 동작에는 문제없다
        }
    }

    setCollapsed(readCollapsed());
    $('puzzle-toggle').addEventListener('click', () => setCollapsed(!$('puzzle').hidden));

    // ---------- 같은 방 게시판 ----------
    await Feed.start(stage.id);
})();
