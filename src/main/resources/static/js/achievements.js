/**
 * 업적 (내 정보 화면의 업적 창 + 얻었을 때 토스트). toast.js 다음에 불러온다.
 * - Achievements.check(): 아직 알리지 않은 업적을 받아 토스트로 한 번씩 띄운다 (POST /api/achievements/new).
 *   이 파일을 넣은 화면은 열릴 때 한 번 저절로 확인한다 (좋아요처럼 남이 해 준 일로 얻은 업적도 여기서 뜬다).
 *   탈출·질문·글·댓글처럼 업적이 생길 수 있는 일을 한 뒤에도 부른다
 * - Achievements.render(목록 요소, 개수 요소): 내 정보 화면의 업적 창 (GET /api/achievements)
 *   분류별로 묶고, 못 얻은 업적은 흐리게 + 조건, 숨은 업적은 '???'
 * 사용자 입력은 없지만 서버 글도 textContent 로만 넣는다
 */
const Achievements = (() => {
    const ICONS = { PROGRESS: '🚪', SOCIAL: '💬', HIDDEN: '🌙' };
    let checking = null;

    function check() {
        if (checking) return checking; // 한 화면에서 겹쳐 부르면 한 번만
        checking = Api.post('/api/achievements/new')
            .then((items) => items.forEach((a) => Toast.show(`🏅 업적 달성: ${a.title}`)))
            .catch(() => { /* 업적 알림이 실패해도 화면은 그대로 */ })
            .finally(() => { checking = null; });
        return checking;
    }

    function dateText(serverTime) {
        const d = new Date(serverTime.slice(0, 19) + '+09:00');
        return d.toLocaleDateString('ko-KR', { timeZone: 'Asia/Seoul' });
    }

    function tile(a) {
        const li = document.createElement('li');
        li.className = `achievement${a.earned ? ' is-earned' : ''}`;
        const icon = document.createElement('span');
        icon.className = 'achievement-icon';
        icon.setAttribute('aria-hidden', 'true');
        icon.textContent = a.earned ? '🏅' : (a.hidden ? '❔' : '🔒');
        const body = document.createElement('div');
        body.className = 'achievement-body';
        const title = document.createElement('p');
        title.className = 'achievement-title';
        title.textContent = a.title;
        const desc = document.createElement('p');
        desc.className = 'achievement-desc';
        desc.textContent = a.description;
        body.append(title, desc);
        // 진행도 (숫자로 셀 수 있는 업적을 아직 못 얻었을 때만 서버가 준다)
        if (a.progress != null && a.goal) {
            const wrap = document.createElement('div');
            wrap.className = 'achievement-progress';
            const bar = document.createElement('progress');
            bar.max = a.goal;
            bar.value = a.progress;
            bar.setAttribute('aria-label', `${a.title} 진행도`);
            const text = document.createElement('span');
            text.className = 'achievement-progress-text';
            text.textContent = `${a.progress} / ${a.goal}`;
            wrap.append(bar, text);
            body.append(wrap);
        }
        if (a.earned) {
            const when = document.createElement('p');
            when.className = 'achievement-date';
            when.textContent = `${dateText(a.earnedAt)} 달성`;
            body.append(when);
        }
        li.setAttribute('aria-label', `${a.title}, ${a.earned ? '달성' : '아직 못 얻음'}`);
        li.append(icon, body);
        return li;
    }

    async function render(list, count) {
        const res = await Api.get('/api/achievements');
        count.textContent = `${res.earnedCount} / ${res.total}`;
        const groups = [];
        res.items.forEach((a) => {
            let group = groups.find((g) => g.category === a.category);
            if (!group) {
                group = { category: a.category, label: a.categoryLabel, items: [] };
                groups.push(group);
            }
            group.items.push(a);
        });
        list.replaceChildren(...groups.map((g) => {
            const section = document.createElement('section');
            section.className = 'achievement-group';
            const heading = document.createElement('h3');
            heading.className = 'achievement-group-title';
            heading.textContent = `${ICONS[g.category] || ''} ${g.label}`;
            const ul = document.createElement('ul');
            ul.className = 'achievement-list';
            ul.append(...g.items.map(tile));
            section.append(heading, ul);
            return section;
        }));
    }

    // 화면이 열릴 때 한 번: 로그인했으면 새 업적 확인
    Api.me().then((me) => { if (me) check(); });

    return { check, render };
})();
