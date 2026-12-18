package com.single.snsanimal.board.dto

import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

/**
 * 내가 들어갈 수 있는 채팅방을 테마별로 묶은 것 (GET /api/chat-rooms, PLAN.md 6-2). 테마는 방탈출 목록 순서
 */
data class ChatThemeResponse(
    val themeId: Long,
    val title: String,
    /** ESCAPE / MYSTERY / PUZZLE */
    val kind: String,
    val rooms: List<ChatRoomResponse>,
)

/** 채팅방 하나 */
data class ChatRoomResponse(
    val id: Long,
    /** STAGE = 방탈출 단계 방, REVIEW = 후기 방 */
    val kind: String,
    /** 단계 방이면 그 단계 번호. 아니면 null */
    val stageNo: Int?,
    val partNo: Int,
    /** 탭 이름: 'N단계', 방탈출 후기 = 'N부 후기', 다른 테마 후기 = '후기' */
    val name: String,
    /** 단계 방에서 내가 그 단계를 깼는지 (깼으면 내 새 글은 스포글). 후기 방은 true */
    val cleared: Boolean,
    /** 가린 글 없이 다 보이는지. 머더 미스터리 후기 방에서 진실 엔딩을 못 봤으면 false, 나머지는 true */
    val revealed: Boolean,
)

/** 글·댓글 작성자 */
data class AuthorResponse(
    /** 탈퇴한 회원이면 null */
    val memberId: Long?,
    /** 탈퇴한 회원이면 "탈퇴한 회원" */
    val nickname: String,
    /** 작성자가 지금 있는 단계 번호 (닉네임 옆 'N단계' 표시용, PLAN.md 6-1). 탈퇴한 회원이면 null */
    val stageNo: Int?,
    /** 작성자 칭호 (고른 업적 이름, PLAN.md 6-1). 고르지 않았거나 탈퇴한 회원이면 null */
    val title: String?,
)

data class PostResponse(
    val id: Long,
    /** 글이 있는 채팅방 id. 전체 게시판 글이면 null */
    val roomId: Long?,
    val author: AuthorResponse,
    /** 제목. 전체 게시판 글만, 채팅방 글은 null */
    val title: String?,
    val content: String,
    val createdAt: LocalDateTime,
    /** 수정한 적 없으면 null */
    val editedAt: LocalDateTime?,
    val likeCount: Long,
    val commentCount: Long,
    val likedByMe: Boolean,
    /** 내가 쓴 글이면 true (수정·삭제 버튼 표시용. 실제 권한은 서버가 다시 확인) */
    val mine: Boolean,
    /** 스포글(그 단계를 깬 뒤에 쓴 글)인지 */
    val spoiler: Boolean,
    /** 나에게 가려서 보여 줄지 (스포글이고 내가 그 단계를 아직 못 깸). 화면에서 눌러야 내용이 보인다 */
    val masked: Boolean,
    /** 내 글인데 다른 사람에게는 숨겨졌는지 (진행 중에 쓰고 그 단계를 깸, PLAN.md 5-5) */
    val hiddenFromOthers: Boolean,
)

/** 피드 한 묶음. 다음 묶음은 cursor = nextCursor 로 요청 */
data class FeedResponse(
    val posts: List<PostResponse>,
    val nextCursor: Long?,
    val hasNext: Boolean,
)

/**
 * 글 쓰기·수정. 전체 게시판은 제목 필수 (없으면 BOARD_008, 서비스에서 확인), 채팅방은 제목을 쓰지 않는다 (보내도 무시)
 */
data class PostRequest(
    @field:Schema(example = "7단계 시계 다들 어떻게 보셨어요?")
    @field:Size(max = 50, message = "제목은 50자까지 쓸 수 있어요.")
    val title: String? = null,
    @field:Schema(example = "오늘 처음 들어왔어요")
    @field:NotBlank(message = "내용을 입력해주세요.")
    @field:Size(max = 500, message = "글은 500자까지 쓸 수 있어요.")
    val content: String?,
)

data class CommentResponse(
    val id: Long,
    val author: AuthorResponse,
    val content: String,
    val createdAt: LocalDateTime,
    val mine: Boolean,
    /** 글과 같은 뜻 (PostResponse 참고) */
    val spoiler: Boolean,
    val masked: Boolean,
    val hiddenFromOthers: Boolean,
    /**
     * 답글이면 맨 위 댓글의 id, 댓글이면 null. 목록은 오래된 순이라 부모가 늘 먼저 나온다 → 화면이 부모 밑에 붙인다.
     * 부모가 지워졌거나 숨겨져 목록에 없으면 답글 혼자 보여 준다
     */
    val parentId: Long?,
)

data class CommentPageResponse(
    val comments: List<CommentResponse>,
    val nextCursor: Long?,
    val hasNext: Boolean,
)

data class CommentRequest(
    @field:Schema(example = "저도 만나고 싶어요!")
    @field:NotBlank(message = "댓글을 입력해주세요.")
    @field:Size(max = 300, message = "댓글은 300자까지 쓸 수 있어요.")
    val content: String?,
    /** 답글이면 답글을 달 댓글의 id (없으면 맨 위 댓글) */
    @field:Schema(example = "12")
    val parentId: Long? = null,
)

data class LikeResponse(
    val liked: Boolean,
    val likeCount: Long,
)

// ---------- 전체 게시판: 글 게시판 형식 (목록 → 상세) ----------

/** 전체 게시판 목록의 한 줄: 제목 [댓글 수] · 작성자 · 작성일 · 조회수. 본문은 담지 않는다 (상세에서) */
data class PostSummaryResponse(
    val id: Long,
    val title: String,
    /** 작성자 칭호는 나중에 (PLAN.md 6-1, 예정) */
    val author: AuthorResponse,
    val commentCount: Long,
    val viewCount: Long,
    val createdAt: LocalDateTime,
    /** 내가 쓴 글 (목록에서 표시용) */
    val mine: Boolean,
)

/** 글 상세 (전체 게시판). 연 사람의 조회 기록을 남긴 뒤의 조회수 */
data class PostDetailResponse(
    val post: PostResponse,
    val viewCount: Long,
)
