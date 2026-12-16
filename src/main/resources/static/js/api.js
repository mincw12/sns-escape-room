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
        const multipart = body instanceof FormData;
        if (body && !multipart) headers['Content-Type'] = 'application/json';
        if (accessToken) headers['Authorization'] = `Bearer ${accessToken}`;

        let response;
        try {
            response = await fetch(url, {
                method,
                headers,
                body: multipart ? body : body ? JSON.stringify(body) : undefined,
                cache: asBlob ? "no-store" : "default",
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

    /**
     * 잠깐의 장애인지 (서버에 닿지 못함 · 5xx). 이때는 로그아웃으로 보지 않는다 (CLAUDE_REVIEW P1-1).
     * 503 중 '방 준비 중'(ROOM_014) 처럼 서버가 코드를 붙여 준 업무 오류는 장애가 아니다
     */
    function isTransient(e) {
        if (!(e instanceof ApiError)) return false;
        if (e.status === 0) return true;
        return e.status >= 500 && !(e.status === 503 && e.code);
    }

    /**
     * Refresh 쿠키로 Access 토큰 재발급. 성공하면 TokenResponse, 로그인 상태가 아니면(인증 실패) null.
     * 통신 오류 · 서버 장애면 null 대신 오류를 던진다 — 로그인 화면으로 보내지 않게
     */
    function refresh() {
        if (!refreshing) {
            refreshing = send('POST', '/api/auth/reissue')
                .then((tokens) => {
                    accessToken = tokens.accessToken;
                    return tokens;
                })
                .catch((e) => {
                    if (isTransient(e)) throw e; // 토큰은 그대로 둔다 (다시 시도하면 살아날 수 있음)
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
         * 로그인 상태가 아니면 null. 통신 오류 · 서버 장애면 오류를 던진다 (화면 위에 '다시 시도' 띠가 뜬다)
         */
        me() {
            if (!meRequest) {
                meRequest = (accessToken ? Promise.resolve(true) : refresh())
                    .then((ok) => (ok ? request('GET', '/api/members/me') : null))
                    .catch((e) => {
                        if (isTransient(e)) {
                            meRequest = null; // 다음에 다시 묻게
                            throw e;
                        }
                        return null;
                    })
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

        isTransient,
    };
})();

/**
 * 잠깐의 장애 안내 띠 (CLAUDE_REVIEW P1-1). 화면 JS 가 잡지 않은 통신 오류 · 서버 장애(로그인 확인 등)가 나면
 * 로그인 화면으로 보내지 않고 화면 위에 '다시 시도' 띠를 띄운다. 입력하던 내용은 그대로 둔다
 * (다시 시도 = 새로고침이라, 쓰던 글이 있으면 먼저 묻는다)
 */
const ConnectionBanner = (() => {
    let box = null;

    function hasDraft() {
        return Array.from(document.querySelectorAll('textarea, input[type="text"]'))
            .some((field) => field.value.trim() !== '');
    }

    function show(message) {
        if (!box) {
            box = document.createElement('div');
            box.className = 'connection-banner';
            box.setAttribute('role', 'alert');
            const text = document.createElement('span');
            const retry = document.createElement('button');
            retry.type = 'button';
            retry.className = 'btn btn-secondary';
            retry.textContent = '다시 시도';
            retry.addEventListener('click', () => {
                if (hasDraft() && !confirm('새로고침하면 입력한 내용이 사라져요. 다시 시도할까요?')) return;
                location.reload();
            });
            const close = document.createElement('button');
            close.type = 'button';
            close.className = 'connection-banner-close';
            close.setAttribute('aria-label', '닫기');
            close.textContent = '×';
            close.addEventListener('click', () => { box.hidden = true; });
            box.append(text, retry, close);
            document.body.prepend(box);
        }
        box.firstChild.textContent = message || '서버에 연결할 수 없어요. 잠시 후 다시 시도해 주세요.';
        box.hidden = false;
    }

    window.addEventListener('unhandledrejection', (event) => {
        if (Api.isTransient(event.reason)) {
            show(event.reason.status === 0 ? null : '서버에 잠깐 문제가 생겼어요. 잠시 후 다시 시도해 주세요.');
            event.preventDefault();
        }
    });

    return { show };
})();
