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

    /** 첫 주소: 로그인 화면으로 (로그인 상태면 로그인 화면의 JS 가 /home 으로 다시 보낸다) */
    @GetMapping("/")
    public String root() {
        return "redirect:/login";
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

    /** 성향 테스트. 가입 직후(ONBOARDING) 로그인하면 여기로 온다. ACTIVE 는 "재미로 다시 해보기" */
    @GetMapping("/onboarding/test")
    public String onboardingTest() {
        return "onboarding-test";
    }

    /** 동물 게시판 (?animal={id} 로 탭 선택). ACTIVE 회원의 로그인 후 첫 화면 */
    @GetMapping("/boards")
    public String boards() {
        return "board";
    }

    @GetMapping("/account/withdraw")
    public String withdraw() {
        return "withdraw";
    }

    /** 로그인 후 첫 화면 (임시). 로그인 여부는 화면의 JS 가 판단한다 */
    @GetMapping("/home")
    public String home() {
        return "home";
    }
}
