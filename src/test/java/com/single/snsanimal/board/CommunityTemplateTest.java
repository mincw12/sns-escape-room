package com.single.snsanimal.board;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import static org.assertj.core.api.Assertions.assertThat;

class CommunityTemplateTest {

    private String render(String page) {
        var servlet = new MockServletContext();
        var web = JakartaServletWebApplication.buildApplication(servlet);
        var exchange = web.buildExchange(new MockHttpServletRequest(servlet), new MockHttpServletResponse());
        var resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine.process(page, new WebContext(exchange));
    }

    @Test
    void 커뮤니티_화면만_공통_방_목록과_스타일을_쓴다() {
        for (String page : new String[]{"board", "board-post", "chat"}) {
            String html = render(page);
            assertThat(html).contains("/css/community.css", "/js/community.js", "id=\"room-panel\"",
                    "id=\"room-switch\"", "id=\"room-dialog\"");
            if (page.equals("chat")) {
                assertThat(html).contains("id=\"composer\"", "id=\"spoiler-toggle\"", "id=\"chat-tip\"");
            } else {
                assertThat(html).doesNotContain("id=\"chat-tip\"");
            }
        }
        assertThat(render("escape")).doesNotContain("/css/community.css", "id=\"room-panel\"");
    }
}
