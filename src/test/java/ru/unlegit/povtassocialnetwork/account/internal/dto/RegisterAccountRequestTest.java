package ru.unlegit.povtassocialnetwork.account.internal.dto;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class RegisterAccountRequestTest {
    @Test
    void acceptsPasswordInJsonWithoutExposingItInJsonOrLogs() {
        var mapper = JsonMapper.builder().build();
        var request = mapper.readValue("""
                {"email":"student@example.test","password":"registration-secret"}
                """, RegisterAccountRequest.class);

        assertEquals("registration-secret", request.password());
        assertFalse(mapper.valueToTree(request).has("password"));
        assertFalse(request.toString().contains(request.password()));
    }

    @Test
    void rejectsMalformedEmailAndBlankPassword() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var request = new RegisterAccountRequest("invalid-address", " ");
            var invalidFields = factory.getValidator().validate(request).stream()
                    .map(violation -> violation.getPropertyPath().toString())
                    .collect(Collectors.toSet());

            assertEquals(Set.of("email", "password"), invalidFields);
        }
    }
}
