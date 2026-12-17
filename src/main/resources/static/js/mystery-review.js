/**
 * 머더 미스터리 사건 후기 방 (/mystery/{caseId}/review, 리뷰 P3-01). mystery-review.html 을 채운다.
 * - 들어갈 수 있는지는 서버가 정한다 (그 사건을 한 번이라도 끝냈는지). 못 들어가면 사건으로 가는 안내
 * - 엔딩 모음(GET /api/mystery/cases/{id}/endings)으로 사건 제목 대신 진실을 봤는지 알려 준다:
 *   진실을 봤으면 글이 다 보이고, 아니면 다른 사람 글은 가려져 '눌러서 보기' (가림은 서버가 masked 로 준다)
 * - 피드는 feed.js (게시판 키 mystery/{caseId}). 서버 글은 모두 textContent 로만 넣는다
 */
(async () => {
    const $ = (id) => document.getElementById(id);
    const caseId = Number(document.body.dataset.caseId);

    function fail(text, showLink = true) {
        $('review-loading').hidden = true;
        $('review-error-text').textContent = text;
        $('review-error-link').hidden = !showLink;
        $('review-error').hidden = false;
    }

    const me = await Api.me();
    if (!me) {
        location.replace('/login');
        return;
    }
    if (!Number.isFinite(caseId)) {
        fail('사건을 찾을 수 없어요.', false);
        return;
    }

    // 진실을 봤는지 (엔딩 모음). 못 받아도 방은 연다 — 가림은 서버가 정한다
    let sawTruth = false;
    try {
        const endings = await Api.request('GET', `/api/mystery/cases/${caseId}/endings`);
        sawTruth = endings.endings.some((e) => e.kind === 'TRUE' && e.got);
    } catch (e) {
        if (e.code === 'MYSTERY_001') {
            fail('사건을 찾을 수 없어요.', false);
            return;
        }
    }

    // 제목: 방탈출 목록에서 이 사건의 테마 이름을 찾는다 (없으면 '사건')
    try {
        const list = await Api.get('/api/escape/themes');
        const theme = list.themes.find((t) => t.mysteryCaseId === caseId);
        if (theme) {
            $('review-case-title').textContent = theme.title;
            document.title = `${theme.title} 후기 방`;
        }
    } catch (e) {
        // 제목은 덤
    }

    $('review-rule').textContent = sawTruth
        ? '진실을 본 사람이에요. 모든 글이 보여요. 아직 진실을 못 본 사람에게는 글이 가려져 보여요.'
        : '아직 진실 엔딩을 못 봤어요. 다른 사람 글은 범인 · 증거가 있을 수 있어 가려져 있어요 (눌러서 보기).';

    // 들어갈 수 있는지 먼저 (Feed 는 오류를 목록 위 한 줄로만 보여 주므로)
    try {
        await Api.get(`/api/boards/mystery/${caseId}/posts?size=1`);
    } catch (e) {
        fail(e.code === 'BOARD_001' ? '사건을 한 번이라도 끝내면 들어올 수 있어요.' : e.message);
        return;
    }

    $('review-loading').hidden = true;
    $('review-body').hidden = false;
    await Feed.start(`mystery/${caseId}`);
})();
