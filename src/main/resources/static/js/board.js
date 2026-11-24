/**
 * 전체 게시판 (첫 화면 "/"). 피드 동작은 feed.js 에 있다.
 * 1단계(튜토리얼)를 깨기 전이면 방탈출(/room)로 보낸다 (서버도 게시판 API 를 막는다).
 */
(async () => {
    const me = await Api.me();
    if (!me) {
        location.replace('/login');
        return;
    }
    if (!me.snsUnlocked) {
        location.replace('/room');
        return;
    }
    await Feed.start('all');
})();
