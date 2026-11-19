/**
 * /api/** 호출 공통 함수.
 * 실패하면 서버의 공통 에러 응답 { code, message } 를 담은 ApiError 를 던진다.
 */
class ApiError extends Error {
    constructor(message, code, status) {
        super(message);
        this.code = code;     // 예: MEMBER_001
        this.status = status; // 예: 409
    }
}

const Api = {
    async request(method, url, body) {
        let response;
        try {
            response = await fetch(url, {
                method,
                headers: body ? { 'Content-Type': 'application/json' } : {},
                body: body ? JSON.stringify(body) : undefined,
            });
        } catch (e) {
            throw new ApiError('서버에 연결할 수 없어요. 잠시 후 다시 시도해주세요.', 'NETWORK', 0);
        }

        if (response.status === 204) {
            return null;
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
    },

    get(url) {
        return this.request('GET', url);
    },

    post(url, body) {
        return this.request('POST', url, body);
    },
};
