/**
 * 관리자 페이지 (PLAN.md 4장). 모든 데이터는 /api/admin/** 로 받는다 — 서버가 관리자(ACTIVE)만 통과시킨다.
 * - 관리자가 아니면 첫 화면으로 보낸다 (화면만의 처리, 실제 차단은 서버)
 * - 받은 값은 모두 textContent 로만 넣는다 (글 내용·닉네임에 HTML 이 있어도 그대로 글자로 보인다 → XSS 방지)
 * - 제재·강제 탈퇴·해제·삭제는 확인 창에서 사유를 받고 보낸다. 서버가 작업 기록에 남긴다
 */
(() => {
    const $ = (id) => document.getElementById(id);
    const PAGE_SIZE = 20;

    // ---------- 그리기 도우미 (textContent 만 쓴다) ----------

    function el(tag, text, className) {
        const node = document.createElement(tag);
        if (text !== undefined && text !== null) node.textContent = String(text);
        if (className) node.className = className;
        return node;
    }

    function button(text, onClick, className = 'btn-text') {
        const b = el('button', text, className);
        b.type = 'button';
        b.addEventListener('click', onClick);
        return b;
    }

    function fmt(dateTime) {
        if (!dateTime) return '-';
        return dateTime.replace('T', ' ').slice(0, 16);
    }

    function table(target, headers, rows) {
        const thead = el('thead');
        const tr = el('tr');
        headers.forEach((h) => tr.append(el('th', h)));
        thead.append(tr);
        const tbody = el('tbody');
        if (rows.length === 0) {
            const empty = el('tr');
            const td = el('td', '없어요', 'muted');
            td.colSpan = headers.length;
            empty.append(td);
            tbody.append(empty);
        }
        rows.forEach((cells) => {
            const row = el('tr');
            cells.forEach((cell) => {
                const td = el('td');
                if (cell instanceof Node) td.append(cell);
                else td.textContent = cell === null || cell === undefined ? '-' : String(cell);
                row.append(td);
            });
            tbody.append(row);
        });
        target.replaceChildren(thead, tbody);
    }

    function pager(target, page, load) {
        const prev = button('← 이전', () => load(page.page - 1), 'btn btn-secondary btn-sm');
        const next = button('다음 →', () => load(page.page + 1), 'btn btn-secondary btn-sm');
        prev.disabled = page.page <= 0;
        next.disabled = page.page + 1 >= page.totalPages;
        const info = el('span', `${page.totalElements}개 · ${page.totalPages === 0 ? 0 : page.page + 1}/${page.totalPages}쪽`, 'muted');
        target.replaceChildren(prev, info, next);
    }

    function say(text, error = false) {
        const box = $('admin-message');
        box.textContent = text;
        box.className = error ? 'message message-error' : 'message';
    }

    async function run(action, done) {
        try {
            await action();
            if (done) say(done);
        } catch (e) {
            say(e.message, true);
        }
    }

    const SANCTION = { WRITE_BAN: '글쓰기 금지', SUSPEND: '계정 정지' };
    const ACTION = {
        SANCTION: '제재', LIFT_SANCTION: '제재 해제', FORCE_WITHDRAW: '강제 탈퇴',
        DELETE_POST: '글 삭제', DELETE_COMMENT: '댓글 삭제',
        UPDATE_STAGE_CONTENT: '방 내용', ADD_STAGE_ANSWER: '정답 추가', UPDATE_TURTLE_SOUP: '바다거북 스프',
        UPDATE_DIALOGUE: '대본', UPDATE_STAGE_IMAGES: '방 이미지', DELETE_WITHDRAWN: '탈퇴 보관 삭제',
        UPDATE_STAGE_REWARD: '방 보상', UPDATE_ANSWER_BLANKS: '빈칸 정답', UPDATE_STAGE_WORDS: '7단계 단어',
    };

    function sanctionText(s) {
        return `${SANCTION[s.type]} · ${s.endsAt ? `${fmt(s.endsAt)}까지` : '영구'}`;
    }

    // ---------- 관리자 비밀번호 다시 확인 (서버 AdminReauth: 확인하면 10분 유지) ----------

    /**
     * 바꾸는 요청을 보낸다. 서버가 비밀번호 재확인이 필요하다고 하면(ADMIN_014) 비밀번호를 물어 확인한 뒤 한 번 더 보낸다.
     * 취소하면 '취소했어요' 에러를 던진다 (run 이 화면에 보여 준다)
     */
    async function write(send) {
        try {
            return await send();
        } catch (e) {
            if (e.code !== 'ADMIN_014') throw e;
            if (!(await askReauth())) throw new ApiError('비밀번호 확인을 취소해서 하지 않았어요.', 'CANCELLED', 0);
            return send();
        }
    }

    /** 비밀번호를 받아 POST /api/admin/reauth. 맞으면 true, 취소하면 false. 틀리면 창에 알리고 다시 묻는다 */
    function askReauth() {
        const dialog = $('reauth-dialog');
        const password = $('reauth-password');
        const message = $('reauth-message');
        message.textContent = '';
        return new Promise((resolve) => {
            const ask = () => {
                password.value = '';
                dialog.showModal();
                password.focus();
            };
            const onClose = async () => {
                const value = password.value;
                password.value = ''; // 비밀번호는 화면에 남겨 두지 않는다
                if (dialog.returnValue !== 'ok') {
                    dialog.removeEventListener('close', onClose);
                    resolve(false);
                    return;
                }
                try {
                    await Api.post('/api/admin/reauth', { password: value });
                    dialog.removeEventListener('close', onClose);
                    resolve(true);
                } catch (e) {
                    message.textContent = e.message; // 틀림 · 너무 많이 틀림
                    ask();
                }
            };
            dialog.addEventListener('close', onClose);
            ask();
        });
    }

    $('reauth-form').addEventListener('submit', (e) => {
        if (e.submitter && e.submitter.value === 'ok' && !$('reauth-password').value) {
            e.preventDefault();
            $('reauth-password').focus();
        }
    });

    // ---------- 확인 창 ----------

    /**
     * 사유를 묻는다. 취소하면 null, 확인하면 { reason, password }.
     * required 면 빈 사유로는 확인할 수 없다. needPassword 면 관리자 본인 비밀번호도 받는다 (강제 탈퇴)
     */
    function askReason(title, desc, required, needPassword = false) {
        const dialog = $('reason-dialog');
        $('reason-title').textContent = title;
        $('reason-desc').textContent = desc || '';
        $('reason-label').textContent = required ? '사유 (필수)' : '사유 (선택)';
        const input = $('reason-input');
        const password = $('reason-password');
        input.value = '';
        input.required = required;
        password.value = '';
        password.required = needPassword;
        $('reason-password-wrap').hidden = !needPassword;
        return new Promise((resolve) => {
            dialog.addEventListener('close', () => {
                const result = dialog.returnValue === 'ok' ? { reason: input.value.trim(), password: password.value } : null;
                password.value = ''; // 비밀번호는 화면에 남겨 두지 않는다
                resolve(result);
            }, { once: true });
            dialog.showModal();
        });
    }

    $('reason-form').addEventListener('submit', (e) => {
        if (!e.submitter || e.submitter.value !== 'ok') return;
        const input = $('reason-input');
        const password = $('reason-password');
        if (input.required && !input.value.trim()) {
            e.preventDefault();
            input.focus();
        } else if (password.required && !password.value) {
            e.preventDefault();
            password.focus();
        }
    });

    /** 계정 정지·영구 제재는 관리자 비밀번호를 다시 받는다 (서버도 확인한다) */
    function sanctionNeedsPassword() {
        return $('sanction-type').value === 'SUSPEND' || $('sanction-days').value === '';
    }

    function syncSanctionPassword() {
        $('sanction-password-wrap').hidden = !sanctionNeedsPassword();
    }

    $('sanction-type').addEventListener('change', syncSanctionPassword);
    $('sanction-days').addEventListener('change', syncSanctionPassword);

    function askSanction(member) {
        const dialog = $('sanction-dialog');
        $('sanction-title').textContent = `제재: ${member.loginId} (${member.nickname})`;
        $('sanction-reason').value = '';
        $('sanction-password').value = '';
        syncSanctionPassword();
        return new Promise((resolve) => {
            dialog.addEventListener('close', () => {
                const password = $('sanction-password').value;
                $('sanction-password').value = '';
                if (dialog.returnValue !== 'ok') return resolve(null);
                const days = $('sanction-days').value;
                resolve({
                    type: $('sanction-type').value,
                    days: days ? Number(days) : null,
                    reason: $('sanction-reason').value.trim(),
                    adminPassword: sanctionNeedsPassword() ? password : null,
                });
            }, { once: true });
            dialog.showModal();
        });
    }

    $('sanction-form').addEventListener('submit', (e) => {
        if (!e.submitter || e.submitter.value !== 'ok') return;
        const reason = $('sanction-reason');
        const password = $('sanction-password');
        if (!reason.value.trim()) {
            e.preventDefault();
            reason.focus();
        } else if (sanctionNeedsPassword() && !password.value) {
            e.preventDefault();
            password.focus();
        }
    });

    // ---------- 통계 ----------

    async function loadStats() {
        const s = await Api.get('/api/admin/stats');
        const cards = [
            ['회원', s.members.active], ['오늘 가입', s.members.joinedToday], ['7일 가입', s.members.joinedLast7Days],
            ['탈퇴', s.members.withdrawn], ['제재 중', s.members.sanctioned],
            ['오늘 글', s.activity.postsToday], ['오늘 댓글', s.activity.commentsToday],
            ['오늘 로그인', s.activity.loggedInToday],
            ...Object.entries(s.partCleared).map(([part, n]) => [`${part}부 클리어`, n]),
        ];
        $('stats-cards').replaceChildren(...cards.map(([label, value]) => {
            const card = el('div', null, 'admin-stat');
            card.append(el('span', label, 'muted'), el('strong', value));
            return card;
        }));
        table($('stats-stages'), ['단계', '푸는 중', '탈출', '정답 제출', '정답', '정답률', '탈출까지 평균'],
            s.stages.map((st) => [
                `${st.partNo}부 ${st.stageNo}단계`, st.inProgress, st.escaped, st.attempts, st.correctAttempts,
                st.attempts ? `${Math.round((st.correctAttempts / st.attempts) * 100)}%` : '-',
                st.averageSecondsToEscape === null ? '-' : duration(st.averageSecondsToEscape),
            ]));
    }

    function duration(seconds) {
        const h = Math.floor(seconds / 3600);
        const m = Math.round((seconds % 3600) / 60);
        return h ? `${h}시간 ${m}분` : `${m}분`;
    }

    // ---------- 회원 ----------

    let memberQuery = '';

    async function loadMembers(page = 0) {
        const params = new URLSearchParams({ page, size: PAGE_SIZE });
        if (memberQuery) params.set('q', memberQuery);
        const result = await Api.get(`/api/admin/members?${params}`);
        table($('member-table'), ['아이디', '닉네임', '이메일', '진행', '권한·상태', '가입', '마지막 로그인', '제재', ''],
            result.content.map((m) => [
                m.loginId, m.nickname, m.maskedEmail, progressText(m),
                `${m.role === 'ADMIN' ? '관리자' : '회원'} · ${m.status === 'ACTIVE' ? '활동' : '탈퇴'}`,
                fmt(m.createdAt), fmt(m.lastLoginAt),
                m.activeSanctions.map(sanctionText).join(', ') || '-',
                memberActions(m),
            ]));
        pager($('member-pager'), result, (p) => run(() => loadMembers(p)));
    }

    function progressText(m) {
        if (!m.stageNo) return '-';
        return m.partCleared ? `${m.partNo}부 클리어` : `${m.partNo}부 ${m.stageNo}단계`;
    }

    function memberActions(m) {
        const box = el('div', null, 'admin-actions');
        box.append(button('기록', () => run(() => showMember(m.id))));
        // 관리자·탈퇴 회원에게는 제재·탈퇴 버튼을 주지 않는다 (서버도 막는다)
        if (m.role !== 'ADMIN' && m.status === 'ACTIVE') {
            box.append(
                button('제재', () => sanctionMember(m)),
                button('강제 탈퇴', () => forceWithdraw(m), 'btn-text btn-text-danger'),
            );
        }
        return box;
    }

    async function showMember(id) {
        const m = await Api.get(`/api/admin/members/${id}`);
        const box = $('member-detail');
        const list = el('ul', null, 'admin-history');
        if (m.sanctionHistory.length === 0) list.append(el('li', '제재 기록이 없어요', 'muted'));
        m.sanctionHistory.forEach((s) => {
            const state = s.active ? '걸려 있음' : s.liftedAt ? `해제 ${fmt(s.liftedAt)}` : '끝남';
            list.append(el('li', `${fmt(s.startsAt)} · ${sanctionText(s)} · ${state} · ${s.reason} (${s.adminNickname})`));
        });
        box.replaceChildren(el('h2', `${m.loginId} (${m.nickname}) 제재 기록`, 'section-title'), list,
            button('닫기', () => { box.hidden = true; }));
        box.hidden = false;
    }

    async function sanctionMember(m) {
        const input = await askSanction(m);
        if (!input) return;
        await run(async () => {
            await write(() => Api.post(`/api/admin/members/${m.id}/sanctions`, input));
            await loadMembers();
        }, `${m.loginId} 에게 ${SANCTION[input.type]}을(를) 걸었어요.`);
    }

    async function forceWithdraw(m) {
        const answer = await askReason(`강제 탈퇴: ${m.loginId} (${m.nickname})`,
            '되돌릴 수 없어요. 아이디·이메일·닉네임은 보관되고, 모든 기기에서 로그아웃돼요.', true, true);
        if (answer === null) return;
        await run(async () => {
            await write(() => Api.post(`/api/admin/members/${m.id}/withdraw`, { reason: answer.reason, adminPassword: answer.password }));
            await loadMembers();
        }, `${m.loginId} 을(를) 탈퇴시켰어요.`);
    }

    $('member-search').addEventListener('submit', (e) => {
        e.preventDefault();
        memberQuery = $('member-q').value.trim();
        run(() => loadMembers(0));
    });

    // ---------- 제재 중 ----------

    async function loadSanctions(page = 0) {
        const result = await Api.get(`/api/admin/sanctions?page=${page}&size=${PAGE_SIZE}`);
        table($('sanction-table'), ['아이디', '닉네임', '제재', '시작', '사유', '건 관리자', ''],
            result.content.map((s) => [
                s.loginId, s.nickname, sanctionText(s), fmt(s.startsAt), s.reason, s.adminNickname,
                button('해제', () => lift(s)),
            ]));
        pager($('sanction-pager'), result, (p) => run(() => loadSanctions(p)));
    }

    async function lift(s) {
        const reason = (await askReason(`제재 해제: ${s.loginId}`, sanctionText(s), false))?.reason ?? null;
        if (reason === null) return;
        await run(async () => {
            await write(() => Api.post(`/api/admin/sanctions/${s.id}/lift`, { reason }));
            await loadSanctions();
        }, '제재를 해제했어요.');
    }

    // ---------- 게시글 ----------

    let postFilter = { board: '', q: '' };
    const BOARD = { ALL: '전체 게시판', STAGE: '단계별', REVIEW: '후기', MYSTERY: '머더 미스터리 후기' };

    async function loadPosts(page = 0) {
        const params = new URLSearchParams({ page, size: PAGE_SIZE });
        if (postFilter.board) params.set('board', postFilter.board);
        if (postFilter.q) params.set('q', postFilter.q);
        const result = await Api.get(`/api/admin/posts?${params}`);
        const list = $('post-list');
        list.replaceChildren(...result.content.map(postItem));
        if (result.content.length === 0) list.append(el('li', '글이 없어요', 'muted'));
        pager($('post-pager'), result, (p) => run(() => loadPosts(p)));
    }

    function postItem(p) {
        const li = el('li', null, 'admin-post');
        const where = p.board === 'STAGE' ? `${p.stageNo}단계 채팅방` : p.board === 'REVIEW' ? `${p.reviewPartNo}부 후기` : BOARD[p.board] || BOARD.ALL;
        const meta = el('p', `${where} · ${p.authorLoginId} (${p.authorNickname}) · ${fmt(p.createdAt)}${p.spoiler ? ' · 스포글' : ''}${p.editedAt ? ' · 수정됨' : ''}`, 'muted');
        const body = el('p', p.title ? `[${p.title}] ${p.content}` : p.content, 'admin-post-content');
        const comments = el('ul', null, 'admin-comments');
        comments.hidden = true;
        const actions = el('div', null, 'admin-actions');
        actions.append(
            button('댓글 보기', () => run(() => toggleComments(p, comments))),
            button('글 삭제', () => deletePost(p), 'btn-text btn-text-danger'),
        );
        li.append(meta, body, actions, comments);
        return li;
    }

    async function toggleComments(p, box) {
        if (!box.hidden) {
            box.hidden = true;
            return;
        }
        const list = await Api.get(`/api/admin/posts/${p.id}/comments`);
        box.replaceChildren(...list.map((c) => {
            const li = el('li');
            li.append(
                el('span', `${c.authorLoginId} (${c.authorNickname}) · ${fmt(c.createdAt)}${c.spoiler ? ' · 스포' : ''}: `, 'muted'),
                el('span', c.content),
                button('삭제', () => deleteComment(c, p, box), 'btn-text btn-text-danger'),
            );
            return li;
        }));
        if (list.length === 0) box.append(el('li', '댓글이 없어요', 'muted'));
        box.hidden = false;
    }

    async function deletePost(p) {
        const reason = (await askReason('글 삭제', p.content.slice(0, 100), false))?.reason ?? null;
        if (reason === null) return;
        await run(async () => {
            await write(() => Api.post(`/api/admin/posts/${p.id}/delete`, { reason }));
            await loadPosts();
        }, '글을 지웠어요.');
    }

    async function deleteComment(c, p, box) {
        const reason = (await askReason('댓글 삭제', c.content.slice(0, 100), false))?.reason ?? null;
        if (reason === null) return;
        await run(async () => {
            await write(() => Api.post(`/api/admin/comments/${c.id}/delete`, { reason }));
            box.hidden = true;
            await toggleComments(p, box);
        }, '댓글을 지웠어요.');
    }

    $('post-search').addEventListener('submit', (e) => {
        e.preventDefault();
        postFilter = { board: $('post-board').value, q: $('post-q').value.trim() };
        run(() => loadPosts(0));
    });

    // ---------- 작업 기록 ----------

    async function loadLogs(page = 0) {
        const result = await Api.get(`/api/admin/logs?page=${page}&size=${PAGE_SIZE}`);
        table($('log-table'), ['시각', '관리자', '작업', '대상', '내용'],
            result.content.map((l) => [fmt(l.createdAt), l.adminNickname, ACTION[l.action] || l.action,
                `${l.targetType} ${l.targetId}`, l.detail]));
        pager($('log-pager'), result, (p) => run(() => loadLogs(p)));
    }

    // ---------- 탈퇴 보관 ----------

    const chosen = new Set();

    async function loadWithdrawn(page = 0) {
        chosen.clear();
        $('withdrawn-delete').disabled = true;
        const result = await Api.get(`/api/admin/withdrawn-members?eligible=false&page=${page}&size=${PAGE_SIZE}`);
        table($('withdrawn-table'), ['', '아이디', '닉네임', '탈퇴', '지울 수 있음'],
            result.content.map((w) => {
                const check = el('input');
                check.type = 'checkbox';
                check.disabled = !w.deletable;
                check.setAttribute('aria-label', `${w.loginId} 고르기`);
                check.addEventListener('change', () => {
                    if (check.checked) chosen.add(w.id);
                    else chosen.delete(w.id);
                    $('withdrawn-delete').disabled = chosen.size === 0;
                });
                return [check, w.loginId, w.nickname, fmt(w.withdrawnAt), w.deletable ? '예' : '30일 전'];
            }));
        pager($('withdrawn-pager'), result, (p) => run(() => loadWithdrawn(p)));
    }

    $('withdrawn-delete').addEventListener('click', async () => {
        const reason = (await askReason('탈퇴 보관 지우기', `${chosen.size}개. 지우면 그 아이디·이메일·닉네임으로 다시 가입할 수 있어요.`, false))?.reason ?? null;
        if (reason === null) return;
        await run(async () => {
            await write(() => Api.request('DELETE', '/api/admin/withdrawn-members', { ids: [...chosen] }));
            await loadWithdrawn();
        }, '지웠어요.');
    });

    // ---------- 탭 ----------

    const LOADERS = {
        stats: loadStats, members: loadMembers, sanctions: loadSanctions,
        images: () => AdminImages.init(write), posts: loadPosts, logs: loadLogs, withdrawn: loadWithdrawn,
    };

    function openTab(name) {
        document.querySelectorAll('#admin-tabs [data-tab]').forEach((b) => {
            if (b.dataset.tab === name) b.setAttribute('aria-current', 'page');
            else b.removeAttribute('aria-current');
        });
        document.querySelectorAll('[data-panel]').forEach((p) => {
            p.hidden = p.dataset.panel !== name;
        });
        say('');
        run(() => LOADERS[name]());
    }

    document.querySelectorAll('#admin-tabs [data-tab]').forEach((b) => {
        b.addEventListener('click', () => openTab(b.dataset.tab));
    });

    // ---------- 시작: 관리자만 ----------

    Api.me().then((me) => {
        if (!me) {
            location.replace('/login');
            return;
        }
        if (me.role !== 'ADMIN') {
            location.replace('/'); // 화면만의 처리. 데이터는 서버가 관리자에게만 준다
            return;
        }
        $('admin-loading').hidden = true;
        $('admin-body').hidden = false;
        openTab('stats');
    });
})();
