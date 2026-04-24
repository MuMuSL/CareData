package com.health.monitor.vo;

import lombok.Data;

@Data
public class LoginVO {
    private String token;
    private String username;
    private String nickname;
    private Long userId;
}