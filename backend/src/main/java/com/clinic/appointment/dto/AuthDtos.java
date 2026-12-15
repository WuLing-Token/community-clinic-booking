package com.clinic.appointment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "请输入用户名") String username,
            @NotBlank(message = "请输入密码") String password
    ) {
    }

    public record RegisterRequest(
            @NotBlank(message = "请输入用户名")
            @Size(min = 4, max = 20, message = "用户名长度为 4 到 20 位")
            @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "用户名只能包含字母、数字和下划线")
            String username,
            @NotBlank(message = "请输入密码")
            @Size(min = 6, max = 32, message = "密码长度为 6 到 32 位")
            String password,
            @NotBlank(message = "请输入姓名")
            @Size(max = 50, message = "姓名过长")
            String realName,
            String phone,
            String sex,
            Integer age
    ) {
    }

    public record LoginResult(String token, Long userId, String username, String realName, String role) {
    }

    public record Profile(Long userId, String username, String realName, String role, String phone,
                          String email, String sex, Integer age, String idCard, String status) {
    }
}
