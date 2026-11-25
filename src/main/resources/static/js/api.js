/**
 * /api/** 호출 공통 함수 + 로그인 상태 관리.
 *
 * 토큰 보관 방식
 * - Access 토큰: 이 파일의 변수(메모리)에만 둔다. localStorage 에 두지 않으므로 화면에 XSS 가 생겨도 오래 보관된 토큰을 훔쳐갈 수 없다.
 *   대신 페이지를 이동하거나 새로고침하면 사라지므로, 페이지가 열릴 때 Api.restoreSession() 으로 다시 받는다.
 * - Refresh 토큰: 서버가 HttpOnly 쿠키로 관리. JS 는 볼 수도 만질 수도 없고, /api/auth/reissue 요청에 브라우저가 자동으로 붙인다.
 *
 * 실패하면 서버의 공통 에러 응답 { code, message } 를 담은 ApiError 를 던진다.
 */
class ApiError extends Error {
    constructor(message, code, status) {
        super(message);
        this.code = code;     // 예: MEMBER_001
        this.status = status; // 예: 409
    }
}

const Api = (() => {
    let accessToken = null;
    let refreshing = null; // 재발급 요청이 동시에 여러 번 나가지 않게 공유하는 Promise
    let meRequest = null;  // Api.me() 결과를 페이지 안에서 공유

    /** asBlob = true 면 본문을 JSON 대신 Blob 으로 돌려준다 (방 이미지처럼 토큰이 필요한 파일) */
    async function send(method, url, body, asBlob = false) {
        const headers = {};
        if (body) headers['Content-Type'] = 'application/json';
        if (accessToken) headers['Authorization'] = `Bearer ${accessToken}`;

        let response;
        try {
            response = await fetch(url, {
                method,
                headers,
                body: body ? JSON.stringify(body) : undefined,
                credentials: 'same-origin', // Refresh 쿠키를 같은 사이트 요청에 실어 보냄
            });
        } catch (e) {
            throw new ApiError('서버에 연결할 수 없어요. 잠시 후 다시 시도해주세요.', 'NETWORK', 0);
        }

        if (response.status === 204) {
            return null;
        }
        if (asBlob && response.ok) {
            return response.blob();
        }
        let data = null;
        try {
            data = await response.json();
        } catch (e) {
            // 본문이 JSON 이 아닌 경우 (예: 서버 내부 오류 페이지)
        }
        if (!response.ok) {
            throw new ApiError(
                (data && data.message) || '요청을 처리하지 못했어요. 잠시 후 다시 시도해주세요.',
                data && data.code,
                response.status,
            );
        }
        return data;
    }

    /** Refresh 쿠키로 Access 토큰 재발급. 성공하면 TokenResponse, 로그인 상태가 아니면 null */
    function refresh() {
        if (!refreshing) {
            refreshing = send('POST', '/api/auth/reissue')
                .then((tokens) => {
                    accessToken = tokens.accessToken;
                    return tokens;
                })
                .catch(() => {
                    accessToken = null;
                    return null;
                })
                .finally(() => {
                    refreshing = null;
                });
        }
        return refreshing;
    }

    async function request(method, url, body, asBlob = false) {
        try {
            return await send(method, url, body, asBlob);
        } catch (e) {
            // Access 토큰 만료(AUTH_002) → 한 번만 재발급 후 다시 시도
            if (e.code === 'AUTH_002' && await refresh()) {
                return send(method, url, body, asBlob);
            }
            throw e;
        }
    }

    return {
        get: (url) => request('GET', url),
        post: (url, body) => request('POST', url, body),
        /** 파일(이미지 등)을 Blob 으로 받는다. 화면에는 URL.createObjectURL 로 보여 준다 */
        blob: (url) => request('GET', url, undefined, true),
        /** PUT·PATCH·DELETE 등 그 밖의 메서드 */
        request: (method, url, body) => request(method, url, body),

        /** 로그인 성공 응답을 받으면 호출 */
        setSession(tokens) {
            accessToken = tokens.accessToken;
        },

        /** 페이지가 열릴 때 호출: 쿠키가 살아 있으면 로그인 상태 복구 (TokenResponse), 아니면 null */
        restoreSession: refresh,

        /**
         * 내 정보 (/api/members/me). 한 페이지에서 여러 곳(상단 메뉴, 화면 JS)이 불러도 요청은 한 번만 보낸다.
         * 로그인 상태가 아니면 null.
         */
        me() {
            if (!meRequest) {
                meRequest = (accessToken ? Promise.resolve(true) : refresh())
                    .then((ok) => (ok ? request('GET', '/api/members/me') : null))
                    .catch(() => null)
                    .then((me) => {
                        if (!me) meRequest = null; // 로그인 전 결과는 기억하지 않는다 (로그인 직후 다시 물을 수 있게)
                        return me;
                    });
            }
            return meRequest;
        },

        async logout() {
            try {
                await send('POST', '/api/auth/logout');
            } finally {
                accessToken = null;
            }
        },
    };
})();
