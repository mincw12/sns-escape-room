/**
 * 성향 테스트 화면.
 * 답은 화면이 들고 있다가 마지막 문항에서 한 번에 제출한다 (서버에 중간 저장 없음).
 */
(async () => {
    const $ = (id) => document.getElementById(id);
    const steps = ['step-mode', 'step-question', 'step-result', 'step-done'];

    const state = {
        attemptId: null,
        questions: [],
        answers: [], // index → true/false
        index: 0,
        busy: false,
    };

    function show(step) {
        steps.forEach((id) => { $(id).hidden = id !== step; });
        showError('');
    }

    function showError(text) {
        $('form-error').textContent = text;
        $('form-error').hidden = !text;
    }

    function setLoading(on) {
        state.busy = on;
        $('loading').hidden = !on;
        document.querySelectorAll('.card button').forEach((b) => { b.disabled = on; });
    }

    // ---------- 로그인 확인 ----------
    const session = await Api.restoreSession();
    if (!session) {
        location.replace('/login');
        return;
    }
    if (session.status === 'ACTIVE') {
        $('mode-desc').textContent = '이미 나의 동물이 정해져 있어요. 재미로 다시 해볼까요? (메인 동물은 바뀌지 않아요)';
    }

    // ---------- 1. 모드 선택 → 출제 ----------
    document.querySelectorAll('.mode-option').forEach((button) => {
        button.addEventListener('click', async () => {
            if (state.busy) return;
            setLoading(true);
            try {
                const res = await Api.post('/api/onboarding/tests', { mode: button.dataset.mode });
                state.attemptId = res.attemptId;
                state.questions = res.questions;
                state.answers = new Array(res.questions.length);
                state.index = 0;
                show('step-question');
                renderQuestion();
            } catch (e) {
                showError(e.message);
            } finally {
                setLoading(false);
            }
        });
    });

    // ---------- 2. 문항 ----------
    function renderQuestion() {
        const total = state.questions.length;
        const current = state.index + 1;
        $('question-text').textContent = state.questions[state.index].content;
        $('progress-text').textContent = `${current} / ${total}`;
        $('progress-bar').style.width = `${(state.index / total) * 100}%`;
        $('progress').setAttribute('aria-valuemax', String(total));
        $('progress').setAttribute('aria-valuenow', String(state.index));
        $('prev').hidden = state.index === 0;

        // 이전 문항으로 돌아왔을 때 고른 답 표시
        document.querySelectorAll('.btn-answer').forEach((b) => {
            b.classList.toggle('is-selected', String(state.answers[state.index]) === b.dataset.agree);
        });
    }

    document.querySelectorAll('.btn-answer').forEach((button) => {
        button.addEventListener('click', () => {
            if (state.busy) return;
            state.answers[state.index] = button.dataset.agree === 'true';
            if (state.index < state.questions.length - 1) {
                state.index++;
                renderQuestion();
            } else {
                submitAnswers();
            }
        });
    });

    $('prev').addEventListener('click', () => {
        if (state.busy || state.index === 0) return;
        state.index--;
        renderQuestion();
    });

    // ---------- 3. 제출 → 후보 2마리 ----------
    async function submitAnswers() {
        $('progress-bar').style.width = '100%';
        setLoading(true);
        try {
            const res = await Api.post(`/api/onboarding/tests/${state.attemptId}/answers`, {
                answers: state.questions.map((q, i) => ({ questionId: q.id, agree: state.answers[i] })),
            });
            renderCandidates(res.candidates);
            show('step-result');
        } catch (e) {
            showError(e.message);
        } finally {
            setLoading(false);
        }
    }

    function renderCandidates(candidates) {
        const list = $('candidates');
        list.replaceChildren();
        candidates.forEach((animal) => {
            const button = document.createElement('button');
            button.type = 'button';
            button.className = 'candidate';

            const emoji = document.createElement('span');
            emoji.className = 'candidate-emoji';
            emoji.setAttribute('aria-hidden', 'true');
            emoji.textContent = AnimalEmoji.of(animal.code);

            const name = document.createElement('strong');
            name.className = 'candidate-name';
            name.textContent = animal.name;

            const desc = document.createElement('span');
            desc.className = 'candidate-desc';
            desc.textContent = animal.description;

            button.append(emoji, name, desc);
            button.addEventListener('click', () => choose(animal));
            list.append(button);
        });
    }

    // ---------- 4. 선택 ----------
    async function choose(animal) {
        if (state.busy) return;
        setLoading(true);
        try {
            const res = await Api.post(`/api/onboarding/tests/${state.attemptId}/choice`, { animalId: animal.id });
            if (res.accessToken) {
                // 회원 상태가 ACTIVE 로 바뀌었으므로 새 토큰으로 교체
                Api.setSession(res);
            }
            $('done-emoji').textContent = AnimalEmoji.of(res.animal.code);
            $('done-title').textContent = res.mainAnimalSet
                ? `나의 동물은 ${res.animal.name}!`
                : `이번 결과는 ${res.animal.name}`;
            $('done-desc').textContent = res.mainAnimalSet
                ? `${res.animal.description}. 이제 ${res.animal.name} 친구들과 이야기할 수 있어요.`
                : '재미로 해본 결과라 메인 동물은 그대로예요.';
            show('step-done');
        } catch (e) {
            showError(e.message);
        } finally {
            setLoading(false);
        }
    }

    // 실수로 뒤로 가기·새로고침하면 답이 사라지므로 진행 중이면 한 번 묻는다
    window.addEventListener('beforeunload', (event) => {
        if (!$('step-question').hidden) {
            event.preventDefault();
        }
    });
})();
