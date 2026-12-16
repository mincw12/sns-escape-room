const AdminImages = (() => {
    const $ = id => document.getElementById('image-' + id);
    const stage = $('stage'), role = $('role'), form = $('form'), rows = $('rows');
    let items = [], endpoint, limit, dirty = false;

    let authorizedWrite;
    async function init(write) {
        authorizedWrite = write;
        if (stage.options.length) return;
        const { stages } = await Api.get('/api/admin/stats');
        stage.replaceChildren(...stages.map(s => new Option(s.partNo + '부 ' + s.stageNo + '단계', s.stageId)));
    }

    async function busy(action) {
        $('selection').disabled = $('editor').disabled = true;
        $('status').textContent = '처리 중…';
        try {
            $('status').textContent = await action();
        } catch (error) {
            $('status').textContent = error.code === 'ADMIN_009'
                ? '저장하지 못했습니다. 손상된 파일이 없는지, PNG·JPEG·WebP 형식과 크기, 설명이 조건에 맞는지 확인하세요.'
                : error.message;
        } finally {
            $('selection').disabled = $('editor').disabled = false;
        }
    }

    function render() {
        rows.replaceChildren(...items.map((item, index) => {
            const row = document.createElement('div');
            row.className = 'image-editor-row';
            const img = new Image();
            const url = URL.createObjectURL(item.file);
            img.onload = img.onerror = () => URL.revokeObjectURL(url);
            img.alt = '미리보기 ' + (index + 1);
            img.src = url;
            const input = document.createElement('input');
            input.required = true;
            input.maxLength = 200;
            input.placeholder = '그림을 설명하는 대체 텍스트';
            input.setAttribute('aria-label', (index + 1) + '번 그림 설명');
            input.value = item.alt;
            input.oninput = () => {
                item.alt = input.value;
                dirty = true;
            };
            row.append(img, input);
            function action(text, change) {
                const button = document.createElement('button');
                button.type = 'button';
                button.className = 'btn btn-secondary';
                button.textContent = text;
                button.onclick = () => {
                    change();
                    dirty = true;
                    render();
                };
                row.append(button);
            }
            if (index > 0) action('위로', () => items.splice(index - 1, 0, ...items.splice(index, 1)));
            if (index + 1 < items.length) action('아래로', () => items.splice(index + 1, 0, ...items.splice(index, 1)));
            action('삭제', () => items.splice(index, 1));
            return row;
        }));
    }

    function changeTarget(event) {
        const select = event.target;
        if (dirty && !confirm('저장하지 않은 변경을 버릴까요?')) {
            select.value = select.dataset.loaded;
            return;
        }
        form.hidden = true;
        items = [];
        rows.replaceChildren();
        dirty = false;
        $('status').textContent = '편집하려면 불러오기를 누르세요.';
    }
    stage.onchange = role.onchange = changeTarget;

    $('load').onclick = () => {
        if (!stage.value || (dirty && !confirm('저장하지 않은 변경을 버릴까요?'))) return;
        busy(async () => {
            const path = '/api/admin/stages/' + stage.value + '/images';
            const target = path + '?reward=' + role.value;
            const infos = await Api.get(target);
            const files = await Promise.all(infos.map(async info => ({
                file: await Api.blob(path + '/' + info.seq), alt: info.alt
            })));
            items = files;
            stage.dataset.loaded = stage.value;
            role.dataset.loaded = role.value;
            endpoint = target;
            limit = role.value === 'true' ? 1 : 3;
            $('title').textContent = stage.selectedOptions[0].text + ' · ' + role.selectedOptions[0].text;
            dirty = false;
            form.hidden = false;
            render();
            return items.length + '장 불러왔습니다.';
        });
    };

    function add(files) {
        if ($('editor').disabled || !files.length) return;
        if (files.length + items.length > limit) {
            $('status').textContent = '최대 ' + limit + '장입니다. 교체하려면 먼저 기존 그림을 삭제하세요.';
            return;
        }
        // 일부 모바일 파일 선택기는 WebP의 MIME 유형을 비워 둔다.
        // 형식은 서버에서 시그니처와 실제 디코딩 결과로 검사한다.
        if ([...files].some(file => !file.size || file.size > 2 * 1024 * 1024)) {
            $('status').textContent = '빈 파일이거나 2MB를 초과한 파일이 있습니다.';
            return;
        }
        items.push(...Array.from(files, file => ({ file, alt: '' })));
        dirty = true;
        render();
        $('status').textContent = '그림 설명을 입력한 뒤 저장하세요.';
    }
    $('files').onchange = e => {
        add(e.target.files);
        e.target.value = '';
    };
    form.ondragover = e => e.preventDefault();
    form.ondrop = e => {
        e.preventDefault();
        add(e.dataTransfer.files);
    };
    form.onsubmit = e => {
        e.preventDefault();
        if (!dirty || $('editor').disabled) return;
        if (items.some(item => !item.alt.trim())) {
            $('status').textContent = '그림마다 공백이 아닌 설명을 입력하세요.';
            return;
        }
        if (!items.length && !confirm($('title').textContent + ' 이미지를 모두 삭제할까요?')) return;
        busy(async () => {
            const data = new FormData();
            data.append('count', String(items.length));
            for (const item of items) {
                data.append('files', item.file, 'image');
                data.append('alts', item.alt.trim());
            }
            await authorizedWrite(() => Api.post(endpoint, data));
            dirty = false;
            return items.length + '장 저장했습니다. 방이 준비 중으로 바뀌었습니다. 방탈출 관리에서 확인 후 공개하세요.';
        });
    };
    return { init };
})();
