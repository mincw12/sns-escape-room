/**
 * 열쇠 낱말 자동완성 (뮤즈와의 대화, 2단계 질문 연습 방).
 * 입력칸에 친 말에 후보의 열쇠 낱말이 들어 있을 때만 그 후보를 띄운다. 아무것도 안 치면 아무것도 안 뜬다.
 * "숫자가"처럼 조사가 붙어도 뜬다 (공백·대소문자 무시).
 * 후보 = 서버가 준 { text, keywords }
 */
const Keywords = (() => {
    /** 두 글자 이상 쳤는데 맞는 후보가 없을 때만 "없어요"를 보여 준다 (한 글자 칠 때마다 깜빡이지 않게) */
    const MIN_TYPED_FOR_EMPTY = 2;

    function plain(text) {
        return (text || '').replace(/\s+/g, '').toLowerCase();
    }

    /** 한 글자 낱말 뒤에 붙어도 되는 것: 조사 (+ '요') 와 끝의 문장 부호 */
    const PARTICLE = /^(?:(?:이|가|은|는|을|를|에|에서|에게|도|만|와|과|랑|이랑|의|로|으로|나|이나|까지|부터|처럼)요?|요)?$/;

    /** 한 글자 낱말이 띄어 쓴 낱말 하나로 (조사만 붙어) 들어 있는지: '비' → 비 · 비가 · 비는요 O / 비밀 · 예비 X */
    function shortHit(typed, key) {
        return (typed || '').toLowerCase().split(/\s+/).some((tok) => {
            const w = tok.replace(/[?!.,~…'"“”]+$/u, '');
            return w.startsWith(key) && PARTICLE.test(w.slice(key.length));
        });
    }

    /**
     * 친 말에 맞는 후보 (원래 순서 그대로, 원래 번호 index 와 함께).
     * options.strictShort: 한 글자 낱말은 shortHit 으로만 (머더 미스터리). 기본은 어디에 들어 있어도 (열세 시의 '걷' · '뛰' 처럼 말 줄기)
     */
    function match(typed, suggestions, options = {}) {
        const t = plain(typed);
        if (!t) return [];
        return (suggestions || [])
            .map((s, index) => ({ ...s, index }))
            .filter((s) => (s.keywords || []).some((k) => {
                const key = plain(k);
                if (!key) return false;
                if (options.strictShort && key.length === 1) return shortHit(typed, key);
                return t.includes(key);
            }));
    }

    /** "맞는 후보 없음" 안내를 보여 줄지 */
    function showEmpty(typed, matched) {
        return matched.length === 0 && plain(typed).length >= MIN_TYPED_FOR_EMPTY;
    }

    /** 자동완성 목록 안에 넣는 안내 한 줄 (고를 수 없다) */
    function emptyItem(text) {
        const li = document.createElement('li');
        li.className = 'chat-suggest-item chat-suggest-empty';
        li.setAttribute('role', 'option');
        li.setAttribute('aria-disabled', 'true');
        li.textContent = text;
        return li;
    }

    return { match, showEmpty, emptyItem };
})();
