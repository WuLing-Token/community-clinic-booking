package com.clinic.appointment.web;

import com.clinic.appointment.common.ApiResponse;
import com.clinic.appointment.dto.AuthDtos.LoginRequest;
import com.clinic.appointment.dto.AuthDtos.LoginResult;
import com.clinic.appointment.dto.AuthDtos.Profile;
import com.clinic.appointment.dto.AuthDtos.RegisterRequest;
import com.clinic.appointment.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "认证")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "登录")
    @PostMapping("/login")
    public ApiResponse<LoginResult> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request.username(), request.password()));
    }

    @Operation(summary = "患者注册")
    @PostMapping("/register")
    public ApiResponse<LoginResult> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(authService.register(request));
    }

    @Operation(summary = "当前用户")
    @GetMapping("/me")
    public ApiResponse<Profile> me() {
        return ApiResponse.ok(authService.me());
    }
}
