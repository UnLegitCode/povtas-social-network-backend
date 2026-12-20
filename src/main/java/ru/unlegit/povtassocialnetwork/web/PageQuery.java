package ru.unlegit.povtassocialnetwork.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ParameterObject
public record PageQuery(
        @Schema(defaultValue = "0") @Min(0) Integer page,
        @Schema(defaultValue = "20") @Min(1) @Max(100) Integer size,
        @Schema(description = "field,asc or field,desc") String sort
) {
    public Pageable toPageable(String orderBy) {
        int pageNumber = page == null ? 0 : page;
        int pageSize = size == null ? 20 : size;
        if ((long) pageNumber * pageSize > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Page offset is too large");
        }
        return PageRequest.of(pageNumber, pageSize, Sort.by(orderBy));
    }

    public Pageable ordered(String id) {
        return ordered(id, true);
    }

    public Pageable ordered(String id, boolean includeTopicKind) {
        var base = toPageable(id);
        var defaults = switch (id) {
            case "postId" -> Sort.by(Sort.Direction.DESC, "publishedAt", id);
            case "commentId" -> Sort.by("createdAt", id);
            case "topicId" -> Sort.by("name", id);
            case "notificationId", "invitationId" -> Sort.by(Sort.Direction.DESC, id);
            case "id.topicId" -> includeTopicKind ? Sort.by(id, "id.topicKind") : Sort.by(id);
            default -> Sort.by(id);
        };
        if (sort == null) return PageRequest.of(base.getPageNumber(), base.getPageSize(), defaults);
        String[] parts = sort.split(",", -1);
        String field = parts[0];
        if (id.equals("id." + field)) field = id;
        var allowed = switch (id) {
            case "projectId" -> java.util.Set.of("title", "deadline", "projectStatus");
            case "taskId" -> java.util.Set.of("title", "dueAt", "taskStatus");
            case "commentId", "consultationId" -> java.util.Set.of("createdAt");
            case "requestId" -> java.util.Set.of("submittedAt");
            case "postId" -> java.util.Set.of("title", "publishedAt");
            case "invitationId" -> java.util.Set.of("expiresAt");
            case "affiliationId" -> java.util.Set.of("startsAt", "academicRole");
            case "topicId" -> java.util.Set.of("name");
            case "attachmentId" -> java.util.Set.of("fileName","sizeBytes");
            default -> java.util.Set.<String>of();
        };
        if (parts.length > 2 || !id.equals(field) && !allowed.contains(field)) throw new IllegalArgumentException();
        var direction = parts.length == 1 ? Sort.Direction.ASC : Sort.Direction.fromString(parts[1]);
        var ordering = Sort.by(direction, field);
        if (id.equals("id.topicId") && includeTopicKind) ordering = ordering.and(Sort.by("id.topicKind"));
        return PageRequest.of(base.getPageNumber(), base.getPageSize(), field.equals(id) ? ordering : ordering.and(Sort.by(id)));
    }
}
