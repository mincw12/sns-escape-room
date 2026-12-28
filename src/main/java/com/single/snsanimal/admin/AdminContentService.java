package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.ContentCheckResponse;
import com.single.snsanimal.admin.dto.ContentSaveResponse;
import com.single.snsanimal.admin.dto.ContentVersionResponse;
import com.single.snsanimal.global.error.BusinessException;
import com.single.snsanimal.global.error.ErrorCode;
import com.single.snsanimal.member.Member;
import com.single.snsanimal.member.MemberRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 콘텐츠 관리 공통 (PLAN.md 6-7): 세 테마(방탈출 단계 · 머더 미스터리 · 퍼즐)를 같은 방식으로 다룬다.
 * - 넣기: JSON 통째로. 넣으면 그 대상은 저절로 '준비 중'(비공개)이 되고, 넣은 JSON 을 버전으로 남긴다.
 *   처음 넣을 때 이미 내용이 있으면 그 내용도 '처음 기록' 으로 먼저 남긴다 (되돌릴 수 있게)
 * - 검사만: 실제로 넣어 본 뒤 트랜잭션을 되돌린다 → 넣기와 똑같은 규칙(DB 제약까지)으로 검사하고 아무것도 바뀌지 않는다
 * - 내려받기: 정답이 들어 있어서 요청마다 관리자 비밀번호를 다시 확인한다 (컨트롤러가 작업 기록을 남긴다)
 * - 버전 목록 · 되돌리기: 되돌리기는 그 버전의 JSON 을 다시 넣는다 (그것도 새 버전으로 남는다)
 */
@Service
@Transactional
public class AdminContentService {

    private final Map<ContentTarget, ContentHandler> handlers = new EnumMap<>(ContentTarget.class);
    private final ContentVersionRepository versionRepository;
    private final MemberRepository memberRepository;
    private final AdminReauth adminReauth;

    public AdminContentService(List<ContentHandler> handlers, ContentVersionRepository versionRepository,
                               MemberRepository memberRepository, AdminReauth adminReauth) {
        handlers.forEach(h -> this.handlers.put(h.target(), h));
        this.versionRepository = versionRepository;
        this.memberRepository = memberRepository;
        this.adminReauth = adminReauth;
    }

    /** 넣기. 버전을 남기고 결과 한 줄 */
    public ContentSaveResponse save(ContentTarget target, Long targetId, String json, Long adminId) {
        return save(target, targetId, json, adminId, "넣기");
    }

    /** 검사만: 넣어 보고 되돌린다. 틀리면 ok = false 와 무엇이 틀렸는지 */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public ContentCheckResponse check(ContentTarget target, Long targetId, String json) {
        ContentHandler handler = handler(target);
        handler.themeId(targetId); // 대상이 없으면 여기서 (검사 결과가 아니라 오류로)
        try {
            ContentHandler.Result result = handler.apply(targetId, json);
            return new ContentCheckResponse(true, null, result.summary()
                    + (result.resetPlays() > 0 ? " · 처음부터가 될 판 " + result.resetPlays() : ""));
        } catch (BusinessException e) {
            return new ContentCheckResponse(false, e.getMessage(), null);
        } finally {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        }
    }

    /** 내려받기: 관리자 비밀번호를 이번 요청에서 다시 확인한다 (틀리면 ADMIN_015 · 잠김 ADMIN_016) */
    @Transactional(readOnly = true)
    public String export(ContentTarget target, Long targetId, Long adminId, String password) {
        ContentHandler handler = handler(target);
        handler.themeId(targetId);
        adminReauth.confirm(adminId, password);
        String json = handler.export(targetId);
        if (json == null) {
            throw new BusinessException(ErrorCode.CONTENT_NOT_FOUND);
        }
        return json;
    }

    /** 버전 목록 (새것부터, 내용 값 없이) */
    @Transactional(readOnly = true)
    public List<ContentVersionResponse> versions(ContentTarget target, Long targetId) {
        handler(target).themeId(targetId);
        List<ContentVersion> versions = versionRepository.findByTargetAndTargetIdOrderByIdDesc(target, targetId);
        Set<Long> adminIds = versions.stream().map(ContentVersion::getAdminId).collect(Collectors.toSet());
        Map<Long, String> names = memberRepository.findAllById(adminIds).stream()
                .collect(Collectors.toMap(Member::getId, Member::getNickname));
        return versions.stream()
                .map(v -> new ContentVersionResponse(v.getId(), v.getCreatedAt(), names.getOrDefault(v.getAdminId(), "?"),
                        v.getNote(), v.getContent().length()))
                .toList();
    }

    /** 되돌리기: 그 버전의 JSON 을 다시 넣는다 */
    public ContentSaveResponse restore(ContentTarget target, Long targetId, Long versionId, Long adminId) {
        ContentVersion version = versionRepository.findById(versionId)
                .filter(v -> v.getTarget() == target && v.getTargetId().equals(targetId))
                .orElseThrow(() -> new BusinessException(ErrorCode.CONTENT_VERSION_NOT_FOUND));
        return save(target, targetId, version.getContent(), adminId, "되돌리기 (#" + versionId + ")");
    }

    private ContentSaveResponse save(ContentTarget target, Long targetId, String json, Long adminId, String note) {
        ContentHandler handler = handler(target);
        Long themeId = handler.themeId(targetId);
        if (!versionRepository.existsByTargetAndTargetId(target, targetId)) {
            String before = handler.export(targetId);
            if (before != null) {
                versionRepository.save(ContentVersion.of(themeId, target, targetId, before, adminId, "처음 기록"));
            }
        }
        ContentHandler.Result result = handler.apply(targetId, json);
        // 다시 꺼낸 JSON 을 남긴다: 들여쓰기 · 정규화가 같아서 버전끼리 비교하기 좋고, 되돌리기가 늘 같은 결과
        String saved = handler.export(targetId);
        ContentVersion version = versionRepository.save(
                ContentVersion.of(themeId, target, targetId, saved == null ? json : saved, adminId, note));
        return new ContentSaveResponse(result.summary(), version.getId(), result.resetPlays());
    }

    private ContentHandler handler(ContentTarget target) {
        ContentHandler handler = handlers.get(target);
        if (handler == null) {
            throw new IllegalStateException("콘텐츠 처리기가 없습니다: " + target);
        }
        return handler;
    }
}
