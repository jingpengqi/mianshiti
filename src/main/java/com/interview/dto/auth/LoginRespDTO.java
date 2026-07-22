package com.interview.dto.auth;

import lombok.Data;

/**
 * 登录响应 DTO
 */
@Data
public class LoginRespDTO {

    /**
     * 身份凭证
     */
    private String token;

    /**
     * 用户信息
     */
    private UserInfo userInfo;

    @Data
    public static class UserInfo {

        /**
         * 用户 ID
         */
        private Long id;

        /**
         * 用户名
         */
        private String username;

        /**
         * 昵称
         */
        private String nickname;

        /**
         * 头像 URL
         */
        private String avatar;

        /**
         * 邮箱
         */
        private String email;
    }
}
