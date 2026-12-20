package ru.unlegit.povtassocialnetwork.support;

public record EventSummaryResponse(Long eventId, java.time.Instant startsAt, java.time.Instant endsAt, String location, String format, String status) {
}
