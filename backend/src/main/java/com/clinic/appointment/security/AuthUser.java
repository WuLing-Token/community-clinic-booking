package com.clinic.appointment.security;

public record AuthUser(Long userId, String username, String role, String realName) {
}
