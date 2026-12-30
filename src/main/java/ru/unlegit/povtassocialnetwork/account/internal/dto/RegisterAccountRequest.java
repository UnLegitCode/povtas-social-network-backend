package ru.unlegit.povtassocialnetwork.account.internal.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterAccountRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 512) @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password,
        @Size(max = 255) @jakarta.validation.constraints.Pattern(regexp = "(?s).*\\S.*") String displayName
) {
    public RegisterAccountRequest(String email, String password) {
        this(email, password, null);
    }
    @Override
    public String toString() {
        return "RegisterAccountRequest[credentials redacted]";
    }
}
