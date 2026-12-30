package com.eliteproperties.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters") String password) {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password,
            Boolean rememberMe) {}

    public record EmailRequest(@NotBlank @Email String email) {}

    public record ResetRequest(@NotBlank @Size(min = 8, max = 72) String password) {}

    public record ProfileRequest(
            @Size(max = 120) String name,
            String currentPassword,
            @Size(min = 8, max = 72) String newPassword) {}
}
