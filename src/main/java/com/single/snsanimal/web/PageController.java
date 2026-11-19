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

    @GetMapping("/")
    public String home() {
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
}
