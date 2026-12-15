package com.site.corebanking;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;

/**
 * Mọi request của MockMvc mặc định có quyền ADMIN, cho các test không kiểm tra phần xác thực. Gắn vào request thay
 * vì dùng @WithMockUser, vì @WithMockUser chỉ có tác dụng trên thread của test, không có ở các thread test tự tạo.
 */
@TestConfiguration
public class AdminMockMvcConfig {

    @Bean
    MockMvcBuilderCustomizer adminByDefault() {
        return builder -> builder.defaultRequest(get("/").with(user("admin").roles("ADMIN")));
    }
}
