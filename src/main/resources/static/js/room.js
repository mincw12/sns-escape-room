/**
 * 방탈출 (/room): 지금 있는 방의 퍼즐(위, 접기) + 같은 방 사람들의 게시판(아래). PLAN.md 5-4-1
 * - 퍼즐 접기 상태는 방마다 브라우저에 기억한다 (새 방에 들어가면 펼친 채로 시작)
 * - 정답 제출: 퍼즐 아래 (접혀 있어도 제출 가능). 맞았는지는 서버만 판단하고, 화면은 정답을 모른다
 * - 남은 시도: "남은 시도 7/10 · 11:05에 초기화". 초기화 시각이 되면 화면에서 다시 10번으로 바꾼다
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

    // ---------- 정답 제출 · 남은 시도 ----------
    const form = $('answer-form');
    const input = $('answer-input');
    const submit = $('answer-submit');
    const message = $('answer-message');
    let attempts = room.attempts;
    let resetTimer = null;
    let sending = false;

    /** 서버가 주는 시각은 서울 기준 "2026-11-24T11:05:00" (시간대 표기 없음) → 그대로 시:분만 쓴다 */
    function hhmm(dateTime) {
        return dateTime.slice(11, 16);
    }

    function renderAttempts() {
        const blocked = attempts.remaining <= 0;
        let text = `남은 시도 ${attempts.remaining}/${attempts.max}`;
        if (attempts.resetAt) {
            text += blocked
                ? ` · ${hhmm(attempts.resetAt)}에 다시 낼 수 있어요`
                : ` · ${hhmm(attempts.resetAt)}에 초기화`;
        }
        $('attempt-status').textContent = text;
        input.disabled = blocked;
        submit.disabled = blocked || sending;

        // 초기화 시각이 되면 다시 10번 (서버도 같은 규칙: 구간이 끝난 뒤 첫 시도가 새 구간)
        clearTimeout(resetTimer);
        if (attempts.resetAt) {
            // 소수 초(.123456)는 브라우저마다 해석이 달라 잘라낸다. 시간대 표기가 없으니 브라우저 시간대로 읽힌다
            const wait = new Date(attempts.resetAt.slice(0, 19)).getTime() - Date.now();
            resetTimer = setTimeout(() => {
                attempts = { max: attempts.max, remaining: attempts.max, resetAt: null };
                message.textContent = '';
                renderAttempts();
            }, Math.max(0, wait) + 1000); // 1초 여유: 서버 시계보다 먼저 풀리지 않게
        }
    }

    function showMessage(text, kind) {
        message.textContent = text;
        message.className = `message message-${kind}`;
    }

    function showSuccess(result) {
        clearTimeout(resetTimer);
        form.hidden = true;
        $('answer-success-title').textContent = `🎉 정답! ${stage.animalName}의 방을 탈출했어요.`;
        if (result.nextStage) {
            const next = result.nextStage;
            $('answer-success-desc').textContent =
                `다음은 ${next.stageNo}단계 ${AnimalEmoji.of(next.animalCode)} ${next.animalName}의 방이에요.`;
            $('answer-next').textContent = '다음 방으로';
        } else {
            $('answer-success-desc').textContent = '마지막 방까지 모두 탈출했어요!';
            $('answer-next').textContent = '확인';
        }
        $('answer-success').hidden = false;
        $('answer-next').focus();
    }

    renderAttempts();

    $('answer-next').addEventListener('click', () => location.reload());

    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        const answer = input.value;
        if (!answer.trim()) {
            showMessage('정답을 입력해주세요.', 'error');
            input.focus();
            return;
        }

        sending = true;
        renderAttempts();
        try {
            const result = await Api.post('/api/rooms/current/answers', { answer });
            if (result.correct) {
                showSuccess(result);
                return;
            }
            attempts = result.attempts;
            input.value = '';
            showMessage('정답이 아니에요.', 'error');
        } catch (e) {
            showMessage(e.message, 'error');
            if (e.code === 'ROOM_001') {
                location.reload(); // 다른 탭에서 이미 탈출함 → 지금 방을 다시 받는다
                return;
            }
            if (e.code === 'ROOM_003') {
                // 횟수를 다 씀 (다른 탭에서 냈을 수 있다) → 서버의 현재 횟수로 맞춘다
                try {
                    attempts = (await Api.get('/api/rooms/current')).attempts || attempts;
                } catch (ignored) {
                    // 다시 받지 못해도 에러 문구는 이미 보여줬다
                }
            }
        } finally {
            sending = false;
            if (!form.hidden) {
                renderAttempts();
                if (!input.disabled) input.focus();
            }
        }
    });

    // ---------- 같은 방 게시판 ----------
    await Feed.start(stage.id);
})();
