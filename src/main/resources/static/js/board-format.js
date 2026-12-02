/**
 * 전체 게시판 목록·상세가 같이 쓰는 표시 도우미.
 * 서버 시각은 LocalDateTime (한국 시간, 시간대 표기 없음) 이라 +09:00 을 붙여서 읽는다.
 */
const BoardFormat = (() => {
    const pad = (n) => String(n).padStart(2, '0');

    function parse(serverTime) {
        return new Date(serverTime.slice(0, 19) + '+09:00');
    }

    /** 한국 시간 기준 연·월·일·시·분 (보는 사람의 기기 시간대와 상관없이) */
    function parts(date) {
        const kst = new Date(date.getTime() + 9 * 3600 * 1000);
        return {
            y: kst.getUTCFullYear(), m: kst.getUTCMonth() + 1, d: kst.getUTCDate(),
            hh: kst.getUTCHours(), mm: kst.getUTCMinutes(),
        };
    }

    /** 목록용: 오늘 글은 "14:05", 그 전은 "2026.12.01" */
    function listDate(serverTime) {
        const p = parts(parse(serverTime));
        const today = parts(new Date());
        if (p.y === today.y && p.m === today.m && p.d === today.d) {
            return `${pad(p.hh)}:${pad(p.mm)}`;
        }
        return `${p.y}.${pad(p.m)}.${pad(p.d)}`;
    }

    /** 상세용: "2026.12.01 14:05" */
    function fullDate(serverTime) {
        const p = parts(parse(serverTime));
        return `${p.y}.${pad(p.m)}.${pad(p.d)} ${pad(p.hh)}:${pad(p.mm)}`;
    }

    /** 작성자 칭호 배지 (없으면 null). 글자로만 넣는다 */
    function titleBadge(title) {
        if (!title) return null;
        const span = document.createElement('span');
        span.className = 'title-badge';
        span.textContent = title;
        return span;
    }

    /** 아바타 = 닉네임 첫 글자 (탈퇴한 회원은 👤). 동물은 쓰지 않는다 (PLAN.md 5-1) */
    function avatar(author) {
        return author.memberId ? Array.from(author.nickname)[0] : '👤';
    }

    return { listDate, fullDate, avatar, titleBadge };
})();
