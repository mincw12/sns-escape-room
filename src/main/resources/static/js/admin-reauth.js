/**
 * 관리자 비밀번호 재확인 (ADMIN_014). 바꾸는 관리자 요청이 재확인을 요구하면 비밀번호 창(#reauth-dialog)을 띄우고,
 * 확인되면 같은 요청을 한 번 더 보낸다. 확인은 10분 유지된다 (서버 AdminReauth).
 * 쓰는 화면: 방탈출 관리(/admin/rooms), 테마 관리(/admin/themes). 화면에 #reauth-dialog · #reauth-form · #reauth-password · #reauth-message 가 있어야 한다.
 * 사용: await AdminReauth.write(() => Api.put(...))
 */
const AdminReauth = (() => {
    const $ = (id) => document.getElementById(id);

    async function write(send) {
        try {
            return await send();
        } catch (e) {
            if (e.code !== 'ADMIN_014') throw e;
            if (!(await ask())) throw new Error('비밀번호 확인을 취소해서 하지 않았어요.');
            return send();
        }
    }

    function ask() {
        const dialog = $('reauth-dialog');
        const password = $('reauth-password');
        const notice = $('reauth-message');
        notice.textContent = '';
        return new Promise((resolve) => {
            const open = () => {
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
                    notice.textContent = e.message;
                    open();
                }
            };
            dialog.addEventListener('close', onClose);
            open();
        });
    }

    // 빈 비밀번호로 '확인'을 누르면 창을 닫지 않는다
    document.addEventListener('submit', (e) => {
        if (e.target.id !== 'reauth-form') return;
        if (e.submitter && e.submitter.value === 'ok' && !$('reauth-password').value) {
            e.preventDefault();
            $('reauth-password').focus();
        }
    });

    return { write };
})();
