package com.single.snsanimal.web;

import com.single.snsanimal.auth.RecoveryQuestion;
import com.single.snsanimal.member.dto.SignupRequest;
import com.single.snsanimal.mystery.MysteryCase;
import com.single.snsanimal.mystery.MysteryCaseRepository;
import com.single.snsanimal.puzzle.PuzzleSet;
import com.single.snsanimal.puzzle.PuzzleSetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 화면(Thymeleaf 템플릿)을 돌려주는 컨트롤러. 데이터 처리는 하지 않고,
 * 화면 안의 JavaScript 가 /api/** 를 호출한다.
 * (@RestController 는 JSON 을, @Controller 는 templates/{이름}.html 을 돌려준다)
 */
@Controller
@RequiredArgsConstructor
public class PageController {

    private final MysteryCaseRepository mysteryCaseRepository;
    private final PuzzleSetRepository puzzleSetRepository;

    /** 첫 화면 = 전체 게시판. 로그인 여부는 화면의 JS 가 판단한다 (로그인 전이면 /login 으로 보낸다) */
    @GetMapping("/")
    public String board() {
        return "board";
    }

    /** 전체 게시판 글 상세. 글 내용은 화면의 JS 가 /api/posts/{id} 로 받는다 */
    @GetMapping("/board/{postId}")
    public String boardPost(@PathVariable Long postId) {
        return "board-post";
    }

    /** 방탈출 목록: 테마 · 부 · 내 단계 진행 (PLAN.md 6-4). 상단 '방탈출' 메뉴가 여기로 온다. 내용은 escape.js 가 받는다 */
    @GetMapping("/escape")
    public String escape() {
        return "escape";
    }

    /** 방탈출: 지금 있는 방 (문제, 뮤즈와의 대화 / 바다거북 스프 질문, 정답 제출). 1단계를 깨기 전 첫 화면 */
    @GetMapping("/room")
    public String room() {
        return "room";
    }

    /**
     * 머더 미스터리 한 판 (PLAN.md 6-5): 교신 기록 · 현장 보고 · 심문 · 수첩 · 추리 · 엔딩 · 타이머.
     * 사건 id 는 body 의 data-case-id 로 넘기고 mystery.js 가 /api/mystery 로 시작 · 이어 하기를 한다 (로그인 여부도 JS 가 본다)
     */
    @GetMapping("/mystery/{caseId}")
    public String mystery(@PathVariable Long caseId, Model model) {
        model.addAttribute("caseId", caseId);
        return "mystery";
    }

    /**
     * 머더 미스터리 사건 후기 방: 채팅방 화면의 그 테마로 보낸다 (V24 부터 후기 방도 채팅방, PLAN.md 6-2).
     * 엔딩 화면 · 방탈출 목록의 '후기 방' 링크가 여기로 온다. 없는 사건이면 채팅방 첫 화면
     */
    @GetMapping("/mystery/{caseId}/review")
    public String mysteryReview(@PathVariable Long caseId) {
        MysteryCase c = mysteryCaseRepository.findById(caseId).orElse(null);
        if (c != null && c.isPartCase()) { // 방탈출 테마의 부에 붙은 사건(V29): 그 부의 후기 방
            return "redirect:/chat?theme=" + c.getThemeId() + "&review=" + c.getPartNo();
        }
        return chatOfTheme(c == null ? null : c.getThemeId());
    }

    /**
     * 퍼즐 테마 한 판 (PLAN.md 6-6): 문양 스도쿠 · 문양 합 · 문양 로직 · 수식 신호등. 묶음 id 는 body 의 data-set-id 로,
     * puzzle.js 가 /api/puzzles 로 시작 · 이어 하기를 한다 (로그인 여부도 JS 가 본다)
     */
    @GetMapping("/puzzle/{setId}")
    public String puzzle(@PathVariable Long setId, Model model) {
        model.addAttribute("setId", setId);
        return "puzzle";
    }

    /** 퍼즐 후기 방: 채팅방 화면의 그 테마로 보낸다 (클리어 화면의 '후기 방'). 없는 묶음이면 채팅방 첫 화면 */
    @GetMapping("/puzzle/{setId}/review")
    public String puzzleReview(@PathVariable Long setId) {
        return chatOfTheme(puzzleSetRepository.findById(setId).map(PuzzleSet::getThemeId).orElse(null));
    }

    private static String chatOfTheme(Long themeId) {
        return themeId == null ? "redirect:/chat" : "redirect:/chat?theme=" + themeId;
    }

    /**
     * 채팅방 (PLAN.md 6-2): 들어갈 수 있는 방을 테마별로. ?room={방 id} 또는 ?theme={테마 id}[&review={부}] 로 고른다.
     * 로그인 여부 · 들어갈 수 있는 방은 JS 가 /api/chat-rooms 로 본다
     */
    @GetMapping("/chat")
    public String chat() {
        return "chat";
    }

    @GetMapping("/signup")
    public String signup(Model model) {
        model.addAttribute("questions", RecoveryQuestion.values());
        // 입력 규칙을 서버(DTO)와 화면이 같은 값으로 쓰도록 정규식을 내려준다
        model.addAttribute("loginIdPattern", SignupRequest.LOGIN_ID_REGEX);
        model.addAttribute("passwordPattern", SignupRequest.PASSWORD_REGEX);
        model.addAttribute("nicknamePattern", SignupRequest.NICKNAME_REGEX);
        return "signup";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    /** 아이디 찾기 · 비밀번호 찾기 (비밀 질문). 같은 화면을 mode 로 나눠 그린다 */
    @GetMapping("/account/find-id")
    public String findLoginId(Model model) {
        model.addAttribute("mode", "id");
        return "find-account";
    }

    @GetMapping("/account/find-password")
    public String findPassword(Model model) {
        model.addAttribute("mode", "password");
        model.addAttribute("passwordPattern", SignupRequest.PASSWORD_REGEX);
        return "find-account";
    }

    @GetMapping("/account/withdraw")
    public String withdraw() {
        return "withdraw";
    }

    /**
     * 관리자 페이지 (PLAN.md 4장). HTML 에는 데이터가 없고, 데이터는 /api/admin/** (관리자만) 로 받는다.
     * 관리자가 아니면 화면의 JS 가 첫 화면으로 보낸다
     */
    @GetMapping("/admin")
    public String admin() {
        return "admin";
    }

    /** 옛 방탈출 관리 주소: 단계 공개 · 테스트 계정은 테마 관리의 '공개' · '체험' 탭으로 옮겼다 (PLAN.md 6-7) */
    @GetMapping("/admin/rooms")
    public String adminRooms() {
        return "redirect:/admin/themes";
    }

    /** 테마 관리 (관리자): 테마 · 부 정보와 단계별 콘텐츠 준비 정도, 단계마다 '체험하기' */
    @GetMapping("/admin/themes")
    public String adminThemes() {
        return "admin-themes";
    }

    /**
     * 관리자 체험: 방 화면(room.html)을 그대로 쓰고, 화면의 JS 가 /api/admin/preview/** 로 부른다 (내 진행과 분리).
     * 체험할 방은 테마 관리에서 고른다 (POST /api/admin/preview/start)
     */
    @GetMapping("/admin/themes/preview")
    public String adminPreview(Model model) {
        model.addAttribute("preview", true);
        return "room";
    }

    /** 관리자 머더 미스터리 체험: 플레이 화면(mystery.html) 그대로, JS 가 /api/admin/preview/mystery/** 로 부른다 (내 판과 분리) */
    @GetMapping("/admin/themes/mystery-preview/{caseId}")
    public String adminMysteryPreview(@PathVariable Long caseId, Model model) {
        model.addAttribute("preview", true);
        model.addAttribute("caseId", caseId);
        return "mystery";
    }

    /** 관리자 퍼즐 체험: 플레이 화면(puzzle.html) 그대로, JS 가 /api/admin/preview/puzzles/** 로 부른다 (내 진행과 분리, PLAN.md 6-7) */
    @GetMapping("/admin/themes/puzzle-preview/{setId}")
    public String adminPuzzlePreview(@PathVariable Long setId, Model model) {
        model.addAttribute("preview", true);
        model.addAttribute("setId", setId);
        return "puzzle";
    }

    /** 내 정보. 로그인 여부는 화면의 JS 가 판단한다 */
    @GetMapping("/home")
    public String home() {
        return "home";
    }
}
