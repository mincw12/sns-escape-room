/**
 * 방탈출 (/room): 지금 있는 방. PLAN.md 5-4-1
 * - 방은 'N단계'로만 부른다 (stages.js). 게시판은 없다
 * - 문제 + 맞혀야 할 것 + 뮤즈의 말 + 힌트 (퍼즐 접기는 방마다 브라우저에 기억)
 * - 단계 종류별: 튜토리얼·퍼즐 = 뮤즈와의 대화 (room-dialogue.js), 바다거북 스프 = 질문 (room-soup.js)
 * - 보관함 (inventory.js): 맞히면 받은 보상을 토스트로 알린다 (toast.js)
 * - 정답 제출: 접혀 있어도 제출 가능. 맞았는지는 서버만 판단한다. 튜토리얼은 대화를 끝내야 정답칸이 열린다
 * - 남은 시도: "남은 시도 7/10 · 11:05에 초기화". 초기화 시각이 되면 화면에서 다시 10번으로 바꾼다
 */
(async () => {
    const $ = (id) => document.getElementById(id);
    /** 7단계 정답칸 글자 수 (명세 8-5: _ _ _) */
    const FINALE_LETTERS = 3;

    if (!await Api.restoreSession()) {
        location.replace('/login');
        return;
    }

    let room;
    try {
        room = await Api.get('/api/rooms/current');
    } catch (e) {
        $('room-loading').textContent = e.message; // 방 영역은 숨긴 채라 불러오기 문구 자리에 에러를 보여준다
        return;
    }
    $('room-loading').hidden = true;
    Inventory.init(); // 보관함은 모든 방을 깬 뒤에도 보인다

    Api.me().then((me) => {
        $('room-chat-link').hidden = !me || !me.snsUnlocked;
    });

    // 방탈출 화면은 모든 방이 다크 모드로 시작한다 (theme.js, PLAN.md 6-4). 7단계만 따로 어둡게 하지 않는다
    const isFinale = room.stage && room.stage.stageType === 'FINALE';

    // 부의 마지막 방까지 탈출한 경우
    if (!room.stage) {
        $('room-done').hidden = false;
        return;
    }

    const stage = room.stage;
    // 준비 중인 방 (V16): 일반 회원에게는 내용이 오지 않는다 → 안내만. 관리자 · 테스트 계정은 띠를 달고 그대로
    if (room.preparing && room.puzzle == null) {
        $('room-preparing-title').textContent = `${Stages.name(stage)}를 고치고 있어요`;
        // 갈 수 있는 곳만 권한다 (CLAUDE_REVIEW P0-2): 게시판이 열린 사람 → 게시판, 아니면 → 방탈출 목록
        const me = await Api.me();
        const toBoard = Boolean(me && me.snsUnlocked);
        $('room-preparing-desc').textContent = toBoard
            ? '준비가 끝나면 다시 열려요. 그동안 게시판에서 이야기 나눠 보세요.'
            : '준비가 끝나면 다시 열려요. 조금 뒤에 다시 와 주세요.';
        $('room-preparing-go').textContent = toBoard ? '게시판 가기' : '방탈출 목록으로';
        $('room-preparing-go').href = toBoard ? '/' : '/escape';
        $('room-preparing').hidden = false;
        return;
    }
    $('room-preparing-banner').hidden = !room.preparing;
    // 7단계: 돌리는 시계 + 둘레 단어 (단어는 밝은 모드에서만)
    if (isFinale) MetaClock.init($('meta-clock'), room.words);
    $('room-stage').textContent = Stages.caption(stage);
    $('room-title').textContent = Stages.name(stage);
    $('puzzle-text').textContent = room.puzzle; // 줄바꿈은 CSS(pre-wrap)로 살린다
    showText('muse-intro', room.museIntro);
    showText('puzzle-question', room.question && `Q. ${room.question}`);
    renderImages(room.images);
    InscriptionTablet.render($('inscription'), room.inscription); // 3·5단계 석판 (없는 방은 그대로 숨김)
    $('room').hidden = false;

    /**
     * 방 이미지. <img src="/api/..."> 로는 Access 토큰(메모리)을 붙일 수 없으므로
     * Api.blob 으로 받아 blob URL 로 보여 준다 (CSP img-src 에 blob: 허용). 한 장이 실패해도 나머지는 보여 준다.
     */
    function renderImages(images) {
        if (!images || images.length === 0) return;
        const wrap = $('puzzle-images');
        wrap.replaceChildren(...images.map((image) => {
            const figure = document.createElement('figure');
            figure.className = 'puzzle-image';
            const img = document.createElement('img');
            img.alt = image.alt;
            img.loading = 'lazy';
            figure.append(img);
            Api.blob(image.url)
                .then((blob) => {
                    img.src = URL.createObjectURL(blob);
                })
                .catch(() => {
                    const fail = document.createElement('figcaption');
                    fail.className = 'hint';
                    fail.textContent = `이미지를 불러오지 못했어요: ${image.alt}`;
                    figure.replaceChildren(fail);
                });
            return figure;
        }));
        wrap.hidden = false;
    }

    Api.me().then((me) => {
        $('sns-locked').hidden = !me || me.snsUnlocked;
    }); // 같은 요청을 공유한다 (Api.me)

    function showText(id, text) {
        $(id).textContent = text || '';
        $(id).hidden = !text;
    }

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

    // ---------- 힌트 (하나씩) ----------
    function renderHints(hints) {
        if (!hints || hints.total === 0) return;
        $('hints').hidden = false;
        $('hint-list').replaceChildren(...hints.opened.map((text) => {
            const li = document.createElement('li');
            li.textContent = text;
            return li;
        }));
        const left = hints.total - hints.opened.length;
        $('hint-open').hidden = left === 0;
        $('hint-open').textContent = `💡 힌트 보기 (${hints.opened.length + 1}/${hints.total})`;
    }

    renderHints(room.hints);
    $('hint-open').addEventListener('click', async () => {
        $('hint-open').disabled = true;
        try {
            renderHints(await Api.post('/api/rooms/current/hints'));
        } catch (e) {
            $('hint-open').textContent = e.message;
        } finally {
            $('hint-open').disabled = false;
        }
    });

    // ---------- 정답 제출 · 남은 시도 ----------
    const form = $('answer-form');
    const input = $('answer-input');
    const submit = $('answer-submit');
    const message = $('answer-message');
    const blankInputs = room.answerTemplate
        ? renderBlanks(room.answerTemplate)
        : (isFinale ? renderLetters(FINALE_LETTERS) : []);
    const letterMode = !room.answerTemplate && isFinale;

    /**
     * 7단계 정답칸: 글자 하나씩 n 칸 (_ _ _). (명세 8-5).
     * 한 글자를 치면 다음 칸으로, 빈 칸에서 지우기를 누르면 앞 칸으로. 낼 때는 이어 붙여 한 줄 정답(answer)으로 낸다
     */
    function renderLetters(n) {
        const box = $('answer-blanks');
        const inputs = [];
        for (let i = 0; i < n; i++) {
            const letter = document.createElement('input');
            letter.className = 'letter-input';
            letter.maxLength = 1;
            letter.autocomplete = 'off';
            letter.setAttribute('autocapitalize', 'characters');
            letter.setAttribute('aria-label', `${i + 1}번째 글자`);
            letter.addEventListener('input', () => {
                letter.value = letter.value.trim().slice(-1);
                if (letter.value && inputs[i + 1]) inputs[i + 1].focus();
            });
            letter.addEventListener('keydown', (e) => {
                if (e.key === 'Backspace' && !letter.value && inputs[i - 1]) inputs[i - 1].focus();
            });
            box.append(letter);
            inputs.push(letter);
        }
        box.classList.add('answer-letters');
        box.hidden = false;
        input.hidden = true;
        submit.closest('.row').classList.add('row-end');
        return inputs;
    }

    /**
     * 빈칸 정답 문장 ("{1}은 {2} 중이었고 …")을 그리고, 빈칸마다 입력칸을 넣는다. 한 줄 입력칸은 숨긴다.
     * 빈칸 번호 순서대로 입력칸 목록을 돌려준다 (빈칸 방이 아니면 빈 목록)
     */
    function renderBlanks(template) {
        if (!template) return [];
        const sentence = $('answer-blanks');
        const inputs = [];
        template.split(/(\{\d+\})/).forEach((part) => {
            const blank = part.match(/^\{(\d+)\}$/);
            if (!blank) {
                if (part) sentence.append(document.createTextNode(part)); // 글자로만 넣는다 (XSS 방지)
                return;
            }
            const box = document.createElement('input');
            box.className = 'blank-input';
            box.maxLength = 50;
            box.autocomplete = 'off';
            box.dataset.blank = blank[1];
            box.setAttribute('aria-label', `빈칸 ${blank[1]}`);
            // 숫자만 넣는 빈칸 (예: "{1}시 {2}분"): 숫자 키패드, 숫자 말고는 지운다
            if ((room.numericBlanks || []).includes(Number(blank[1]))) {
                box.classList.add('blank-input-number');
                box.inputMode = 'numeric';
                box.maxLength = 4;
                box.setAttribute('aria-label', `빈칸 ${blank[1]} (숫자)`);
                box.addEventListener('input', () => {
                    const digits = box.value.replace(/\D/g, '');
                    if (digits !== box.value) box.value = digits;
                });
            }
            sentence.append(box);
            inputs.push(box);
        });
        sentence.hidden = false;
        input.hidden = true;
        submit.closest('.row').classList.add('row-end');
        return inputs.sort((a, b) => Number(a.dataset.blank) - Number(b.dataset.blank));
    }

    /** 입력칸 전부 (한 줄 입력칸 + 빈칸) */
    function answerFields() {
        return blankInputs.length ? blankInputs : [input];
    }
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
        answerFields().forEach((field) => { field.disabled = blocked; });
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

    /**
     * 맞힌 뒤 펼쳐 보는 글: 바다거북 스프는 '진상 보기', 퍼즐 방(3·5단계)은 '해독문 보기'.
     * 누르면 펼치고, 다시 누르면 접는다. 진상 · 해독문은 맞힌 응답에만 온다
     */
    function renderTruth(truth) {
        $('truth-box').hidden = !truth;
        if (!truth) return;
        const reading = stage.stageType === 'PUZZLE';
        const showLabel = reading ? '📜 해독문 보기' : '🔍 진상 보기';
        const hideLabel = reading ? '해독문 접기' : '진상 접기';
        const toggle = $('truth-toggle');
        toggle.textContent = showLabel;
        document.querySelector('#truth-text .truth-label').textContent = reading ? '이렇게 읽어요' : '이런 일이 있었어요';
        $('truth-body').textContent = truth;
        toggle.addEventListener('click', () => {
            const open = $('truth-text').hidden;
            $('truth-text').hidden = !open;
            toggle.setAttribute('aria-expanded', String(open));
            toggle.textContent = open ? hideLabel : showLabel;
        });
    }

    /** 맞혔을 때: 탈출 안내 + (바다거북 스프면) 진상 보기 + 보상 토스트 (1부 작업명세 2-3) */
    function showSuccess(result) {
        clearTimeout(resetTimer);
        form.hidden = true;
        $('dialogue').hidden = true;
        $('soup').hidden = true;
        renderTruth(result.truth);
        $('answer-success-title').textContent = `🎉 정답! ${Stages.name(stage)}를 탈출했어요.`;
        showText('muse-solved', result.museSolved && `뮤즈: “${result.museSolved}”`);
        if (result.nextStage) {
            $('answer-success-desc').textContent = `다음은 ${Stages.name(result.nextStage)}예요.`;
            $('answer-next').textContent = '다음 방으로';
        } else {
            $('answer-success-desc').textContent = `${stage.partNo}부의 마지막 방까지 모두 탈출했어요!`;
            $('answer-next').textContent = '확인';
        }
        if (stage.stageType === 'TUTORIAL') {
            $('answer-success-desc').textContent += ' 이제 전체 게시판이 열렸어요.';
            // 새로고침 없이 바로 게시판 · 채팅방으로 갈 수 있게 (CLAUDE_REVIEW P1-3)
            $('answer-board').hidden = false;
            $('room-chat-link').hidden = false;
            document.querySelectorAll('[data-requires-sns]').forEach((el) => { el.hidden = false; });
        }
        // 보상은 카드 안에 적는다. 업적 토스트는 화면 위쪽에 띄워 버튼을 가리지 않게
        showText('answer-reward', result.reward && `🎒 ${Inventory.addedMessage(result.reward.name)}`);
        document.body.classList.add('toasts-top');
        $('answer-success').hidden = false;
        $('answer-next').focus();
        Achievements.check(); // 탈출로 얻은 업적 (첫 걸음 · 한밤의 탈출 등)
        // 7단계를 깨면 시계와 둘레 단어를 치운다
        if (isFinale) {
            MetaClock.clear();
        }
    }

    function openAnswerForm() {
        form.hidden = false;
        renderAttempts();
    }

    $('answer-next').addEventListener('click', () => location.reload());

    form.addEventListener('submit', async (event) => {
        event.preventDefault();
        const empty = answerFields().find((field) => !field.value.trim());
        if (empty) {
            showMessage(letterMode ? '모든 칸에 글자를 넣어 주세요.'
                : (blankInputs.length ? '빈칸을 모두 채워 주세요.' : '정답을 입력해주세요.'), 'error');
            empty.focus();
            return;
        }
        let body;
        if (letterMode) {
            body = { answer: blankInputs.map((field) => field.value.trim()).join('') };
        } else if (blankInputs.length) {
            body = { blanks: blankInputs.map((field) => field.value) };
        } else {
            body = { answer: input.value };
        }

        sending = true;
        renderAttempts();
        try {
            const result = await Api.post('/api/rooms/current/answers', body);
            if (result.correct) {
                showSuccess(result);
                return;
            }
            attempts = result.attempts;
            // 한 줄 정답과 글자 칸은 지우고, 빈칸 문장은 일부만 고칠 수 있게 남겨 둔다
            if (!blankInputs.length) input.value = '';
            if (letterMode) blankInputs.forEach((field) => { field.value = ''; });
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
                const first = answerFields()[0];
                if (!first.disabled) first.focus();
            }
        }
    });

    // ---------- 단계 종류별 ----------
    if (stage.stageType === 'TURTLE_SOUP') {
        RoomSoup.start();
    }
    if (room.hasDialogue) {
        // 튜토리얼은 대화를 끝내야 정답칸이 열린다 (서버도 ROOM_009 로 막는다). 다른 방은 바로 연다
        if (stage.stageType !== 'TUTORIAL') openAnswerForm();
        let opened = stage.stageType !== 'TUTORIAL';
        await RoomDialogue.start(stage.id, () => {
            if (!opened) {
                opened = true;
                openAnswerForm();
            }
        });
    } else {
        openAnswerForm();
    }
})();
