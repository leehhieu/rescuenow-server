package com.example.rescueserver.auth.dto;

import java.time.Instant;

import com.example.rescueserver.user.UserDto;

public record LoginResponse(String token, Instant expiresAt, UserDto user) {
}
