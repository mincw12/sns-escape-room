/**
 * 전체 게시판 (첫 화면 "/"). 피드 동작은 feed.js 에 있다.
 * 방 게시판은 방탈출 화면(/room, room.js)에 있다.
 */
(async () => {
    if (!await Api.restoreSession()) {
        location.replace('/login');
        return;
    }
    await Feed.start('all');
})();
