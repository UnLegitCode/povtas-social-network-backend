package ru.unlegit.povtassocialnetwork.account.internal.dto;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreateAcademicAffiliationRequestTest {
    @Test
    void acceptsOpenEndedPeriodsAndRejectsAnEndBeforeTheStart() {
        var startsAt = Instant.parse("2026-09-01T00:00:00Z");
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();

            assertTrue(validator.validate(new CreateAcademicAffiliationRequest("STUDENT", startsAt, null)).isEmpty());

            var reversed = new CreateAcademicAffiliationRequest("STUDENT", startsAt, startsAt.minusSeconds(1));
            var violations = validator.validate(reversed);
            assertEquals(1, violations.size());
            assertEquals("periodValid", violations.iterator().next().getPropertyPath().toString());
        }
    }
}
