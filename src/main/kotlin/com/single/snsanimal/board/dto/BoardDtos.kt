package com.single.snsanimal.board.dto

import com.single.snsanimal.stage.dto.StageResponse
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.LocalDateTime

/** 내가 들어갈 수 있는 게시판 하나 (전체 게시판 또는 지금 있는 방의 게시판) */
data class BoardResponse(
    /** ALL = 전체 게시판, STAGE = 방 게시판 */
    val type: String,
    /** 방 게시판이면 그 방. 전체 게시판이면 null */
    val stage: StageResponse?,
) {
    companion object {
        const val ALL = "ALL"
        const val STAGE = "STAGE"

        // @JvmStatic → Java 에서 BoardResponse.allBoard() 처럼 static 메서드로 호출할 수 있게 한다
        @JvmStatic
        fun allBoard() = BoardResponse(ALL, null)

        @JvmStatic
        fun stageBoard(stage: StageResponse) = BoardResponse(STAGE, stage)
    }
}

/** 글·댓글 작성자 */
data class AuthorResponse(
    /** 탈퇴한 회원이면 null */
    val memberId: Long?,
    /** 탈퇴한 회원이면 "탈퇴한 회원" */
    val nickname: String,
    /** 작성자가 지금 있는 단계 번호 (닉네임 옆 'N단계' 표시용, PLAN.md 6-1). 탈퇴한 회원이면 null */
    val stageNo: Int?,
)

data class PostResponse(
    val id: Long,
    /** 글이 있는 방 게시판. 전체 게시판 글이면 null */
    val stageId: Long?,
    val author: AuthorResponse,
    val content: String,
    val createdAt: LocalDateTime,
    /** 수정한 적 없으면 null */
    val editedAt: LocalDateTime?,
    val likeCount: Long,
    val commentCount: Long,
    val likedByMe: Boolean,
    /** 내가 쓴 글이면 true (수정·삭제 버튼 표시용. 실제 권한은 서버가 다시 확인) */
    val mine: Boolean,
)

/** 피드 한 묶음. 다음 묶음은 cursor = nextCursor 로 요청 */
data class FeedResponse(
    val posts: List<PostResponse>,
    val nextCursor: Long?,
    val hasNext: Boolean,
)

data class PostRequest(
    @field:Schema(example = "오늘 산책하다 친구를 만났어요")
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
)

data class LikeResponse(
    val liked: Boolean,
    val likeCount: Long,
)
