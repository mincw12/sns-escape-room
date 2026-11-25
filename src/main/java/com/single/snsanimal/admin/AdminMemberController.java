package com.single.snsanimal.admin;

import com.single.snsanimal.admin.dto.AdminActionLogResponse;
import com.single.snsanimal.admin.dto.AdminCommentResponse;
import com.single.snsanimal.admin.dto.AdminMemberResponse;
import com.single.snsanimal.admin.dto.AdminPostResponse;
import com.single.snsanimal.admin.dto.AdminReasonRequest;
import com.single.snsanimal.admin.dto.AdminStatsResponse;
import com.single.snsanimal.admin.dto.ForceWithdrawRequest;
import com.single.snsanimal.admin.dto.PageResponse;
import com.single.snsanimal.admin.dto.SanctionRequest;
import com.single.snsanimal.admin.dto.SanctionResponse;
import com.single.snsanimal.global.security.AuthMember;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 관리자 페이지 API (PLAN.md 4장): 통계 · 회원 · 제재 · 강제 탈퇴 · 게시글 · 작업 기록.
 * /api/admin/** 는 관리자이면서 ACTIVE 인 회원만 (SecurityConfig). 바꾸는 작업은 모두 작업 기록에 남는다.
 * 지우기·해제도 본문(사유)을 받기 위해 POST 로 둔다.
 */
@Tag(name = "Admin - Members", description = "관리자 페이지: 통계 · 회원 · 제재 · 게시글 · 작업 기록")
@Validated
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminMemberController {

    /** 한 페이지 최대 개수 (큰 값으로 전체를 한 번에 긁어 가지 못하게) */
    private static final int MAX_PAGE_SIZE = 50;

    private final AdminMemberService adminMemberService;
    private final AdminPostService adminPostService;
    private final AdminStatsService adminStatsService;

    // ---------- 통계 ----------

    @Operation(summary = "이용자 통계", description = "회원 수, 단계별 인원, 오늘 활동량, 단계별 풀이 통계")
    @GetMapping("/stats")
    public AdminStatsResponse stats() {
        return adminStatsService.stats();
    }

    // ---------- 회원 ----------

    @Operation(summary = "회원 검색", description = "아이디·닉네임에 q 가 들어간 회원 (최근 가입 순). 이메일은 일부를 가린다")
    @GetMapping("/members")
    public PageResponse<AdminMemberResponse> members(@RequestParam(required = false) @Size(max = 20) String q,
                                                     @RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return adminMemberService.search(q, pageable(page, size));
    }

    @Operation(summary = "회원 한 명", description = "제재 기록 전부 포함")
    @GetMapping("/members/{memberId}")
    public AdminMemberResponse member(@PathVariable Long memberId) {
        return adminMemberService.detail(memberId);
    }

    @Operation(summary = "제재", description = """
            WRITE_BAN 글쓰기 금지 / SUSPEND 계정 정지 (모든 기기 로그아웃). days = 1·7·30, 비우면 영구. 사유 필수.
            계정 정지·영구 제재는 adminPassword(관리자 본인 비밀번호) 필수 (MEMBER_008, 15분에 5번 틀리면 AUTH_008).
            관리자(자기 자신 포함)는 제재할 수 없다 (ADMIN_007)""")
    @PostMapping("/members/{memberId}/sanctions")
    @ResponseStatus(HttpStatus.CREATED)
    public SanctionResponse sanction(@AuthenticationPrincipal AuthMember me, @PathVariable Long memberId,
                                     @Valid @RequestBody SanctionRequest request) {
        return adminMemberService.sanction(me.memberId(), memberId, request.getType(), request.getDays(),
                request.getReason(), request.getAdminPassword());
    }

    @Operation(summary = "강제 탈퇴", description = "사유·adminPassword 필수. 일반 탈퇴와 같은 처리. 관리자는 탈퇴시킬 수 없다 (ADMIN_007)")
    @PostMapping("/members/{memberId}/withdraw")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forceWithdraw(@AuthenticationPrincipal AuthMember me, @PathVariable Long memberId,
                              @Valid @RequestBody ForceWithdrawRequest request) {
        adminMemberService.forceWithdraw(me.memberId(), memberId, request.getReason(), request.getAdminPassword());
    }

    @Operation(summary = "제재 중인 사람 목록", description = "지금 걸려 있는 제재 (최근 것부터)")
    @GetMapping("/sanctions")
    public PageResponse<SanctionResponse> sanctions(@RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "20") int size) {
        return adminMemberService.activeSanctions(pageable(page, size));
    }

    @Operation(summary = "제재 해제", description = "걸려 있는 제재만 (ADMIN_008)")
    @PostMapping("/sanctions/{sanctionId}/lift")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void lift(@AuthenticationPrincipal AuthMember me, @PathVariable Long sanctionId,
                     @Valid @RequestBody AdminReasonRequest request) {
        adminMemberService.lift(me.memberId(), sanctionId, request.getReason());
    }

    // ---------- 게시글 ----------

    @Operation(summary = "게시글 목록", description = "모든 게시판, 숨김 글 포함 (최신순). board = ALL / STAGE / REVIEW, memberId = 작성자, q = 본문 검색")
    @GetMapping("/posts")
    public PageResponse<AdminPostResponse> posts(@RequestParam(required = false) String board,
                                                 @RequestParam(required = false) Long memberId,
                                                 @RequestParam(required = false) @Size(max = 50) String q,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return adminPostService.posts(board, memberId, q, pageable(page, size));
    }

    @Operation(summary = "글의 댓글", description = "숨김 댓글 포함 (오래된 순)")
    @GetMapping("/posts/{postId}/comments")
    public List<AdminCommentResponse> comments(@PathVariable Long postId) {
        return adminPostService.comments(postId);
    }

    @Operation(summary = "글 삭제", description = "사유는 선택. 작업 기록에 작성자와 내용 앞부분이 남는다")
    @PostMapping("/posts/{postId}/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePost(@AuthenticationPrincipal AuthMember me, @PathVariable Long postId,
                           @Valid @RequestBody AdminReasonRequest request) {
        adminPostService.deletePost(me.memberId(), postId, request.getReason());
    }

    @Operation(summary = "댓글 삭제", description = "사유는 선택. 작업 기록에 작성자와 내용 앞부분이 남는다")
    @PostMapping("/comments/{commentId}/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(@AuthenticationPrincipal AuthMember me, @PathVariable Long commentId,
                              @Valid @RequestBody AdminReasonRequest request) {
        adminPostService.deleteComment(me.memberId(), commentId, request.getReason());
    }

    // ---------- 작업 기록 ----------

    @Operation(summary = "관리자 작업 기록", description = "최근 것부터. 지우는 API 는 없다")
    @GetMapping("/logs")
    public PageResponse<AdminActionLogResponse> logs(@RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return adminStatsService.logs(pageable(page, size));
    }

    private static Pageable pageable(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
    }
}
