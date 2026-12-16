/**
 * 방 화면이 부를 API 주소. 보통은 내 방(/api/rooms/current/**) · 내 보관함(/api/inventory/**).
 * 관리자 체험(/admin/themes/preview)에서는 room.html 의 body 에 data-room-api · data-inventory-api 가 붙고,
 * 같은 화면 코드가 체험 API(/api/admin/preview/**, 관리자의 그림자 계정)로 부른다 → 관리자 본인의 진행은 그대로.
 * 서버가 응답에 넣어 주는 주소(방 이미지 · 보관함 그림)도 url() 로 체험 주소로 바꾼다.
 */
const RoomApi = (() => {
    const ROOM = '/api/rooms/current';
    const INVENTORY = '/api/inventory';
    const data = document.body.dataset;
    const room = data.roomApi || ROOM;
    const inventory = data.inventoryApi || INVENTORY;

    /** 서버가 준 주소 → 지금 화면이 부를 주소 */
    function url(value) {
        if (value.startsWith(ROOM)) return room + value.slice(ROOM.length);
        if (value.startsWith(INVENTORY)) return inventory + value.slice(INVENTORY.length);
        return value;
    }

    return {
        /** 관리자 체험 중인지 */
        preview: Boolean(data.roomApi),
        room: (path = '') => room + path,
        inventory: (path = '') => inventory + path,
        url,
    };
})();
