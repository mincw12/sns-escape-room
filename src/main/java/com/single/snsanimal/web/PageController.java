package com.single.snsanimal.web;

import com.single.snsanimal.auth.RecoveryQuestion;
import com.single.snsanimal.member.dto.SignupRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 화면(Thymeleaf 템플릿)을 돌려주는 컨트롤러. 데이터 처리는 하지 않고,
 * 화면 안의 JavaScript 가 /api/** 를 호출한다.
 * (@RestController 는 JSON 을, @Controller 는 templates/{이름}.html 을 돌려준다)
 */
@Controller
public class PageController {

    /** 첫 화면 = 전체 게시판. 로그인 여부는 화면의 JS 가 판단한다 (로그인 전이면 /login 으로 보낸다) */
    @GetMapping("/")
    public String board() {
        return "board";
    }

    /** 방탈출: 지금 있는 방 (문제, 뮤즈와의 대화 / 바다거북 스프 질문, 정답 제출). 1단계를 깨기 전 첫 화면 */
    @GetMapping("/room")
    public String room() {
        return "room";
    }

    /** 1부 채팅방: 단계별 채팅방 + 후기 채팅방 (?room=stage-{id} / review-{부}). 로그인·1단계 여부는 JS 가 판단 */
    @GetMapping("/chat")
    public String chat() {
        return "chat";
    }

    /** 예전 게시판 주소 (/boards?board=…). 방 게시판은 방탈출 화면으로 옮겼다 */
    @GetMapping("/boards")
    public String oldBoards() {
        return "redirect:/room";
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

    @GetMapping("/account/withdraw")
    public String withdraw() {
        return "withdraw";
    }

    /** 내 정보. 로그인 여부는 화면의 JS 가 판단한다 */
    @GetMapping("/home")
    public String home() {
        return "home";
    }
}
