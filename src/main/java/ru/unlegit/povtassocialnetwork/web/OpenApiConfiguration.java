package ru.unlegit.povtassocialnetwork.web;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem.HttpMethod;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {
    private static final String BEARER_AUTH = "bearerAuth";

    @Bean
    OpenAPI socialNetworkApi() {
        var components = new Components()
                .addSecuritySchemes(BEARER_AUTH, new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer")
                        .bearerFormat("JWT").description("Paste the accessToken returned by POST /api/auth/login."))
                .addSchemas("ApiProblem", new ObjectSchema()
                        .addProperty("type", new StringSchema().format("uri-reference"))
                        .addProperty("title", new StringSchema())
                        .addProperty("status", new IntegerSchema())
                        .addProperty("code", new StringSchema())
                        .addProperty("errors", new io.swagger.v3.oas.models.media.ArraySchema().items(new ObjectSchema()
                                .addProperty("field", new StringSchema()).addProperty("message", new StringSchema())))
                        .addProperty("detail", new StringSchema())
                        .addProperty("instance", new StringSchema().format("uri-reference")))
                .addResponses("Unauthorized", problem("Authentication is required."))
                .addResponses("Forbidden", problem("Access is denied."));
        return new OpenAPI()
                .addServersItem(new io.swagger.v3.oas.models.servers.Server().url("/"))
                .info(new Info().title("POVTAS Social Network API").version("1.1.0").description("""
                        Register with **POST /api/accounts**, then send your email and password to **POST /api/auth/login**.
                        Paste the returned `accessToken` into **Authorize**. It expires in 30 minutes.
                        Send the latest `refreshToken` in the JSON body of **POST /api/auth/refresh** without a bearer
                        header. Save both replacement tokens. Reusing a token revokes that refresh session.
                        **POST /api/auth/logout** takes the same body and ends the refresh session.
                        Issued access tokens remain valid until expiration.
                        """))
                .components(components)
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }

    @Bean
    OpenApiCustomizer documentApiSecurity() {
        return api -> api.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, operation) -> {
            boolean registration = method == HttpMethod.POST && path.equals("/api/accounts");
            boolean logout = method == HttpMethod.POST && path.equals("/api/auth/logout");
            boolean credentials = method == HttpMethod.POST
                    && (path.equals("/api/auth/login") || path.equals("/api/auth/refresh"));
            boolean recovery = List.of("/api/auth/forgot-password", "/api/auth/reset-password", "/api/auth/verify-email").contains(path);
            if (operation.getSummary() == null) operation.setSummary(words(operation.getOperationId()));
            if (operation.getDescription() == null) {
                operation.setDescription(operation.getSummary() + ". " + method + " " + path);
            }
            if (operation.getParameters() != null) {
                operation.setParameters(operation.getParameters().stream().filter(p ->
                        !"query".equals(p.getIn()) || !path.contains("{" + p.getName() + "}")).toList());
            }
            if (operation.getParameters() != null) operation.getParameters().forEach(parameter -> {
                if (parameter.getDescription() == null) parameter.setDescription(switch (parameter.getName()) {
                    case "q" -> "Case-insensitive search text";
                    case "sort" -> "Allowed field followed by ,asc or ,desc";
                    case "size" -> "Items per page, 1 to 100";
                    case "page" -> "Zero-based page number";
                    default -> words(parameter.getName());
                });
            });
            var responses = operation.getResponses();
            if (method == HttpMethod.GET) {
                String element = switch (path) {
                    case "/api/accounts/me/topics" -> "UserTopicResponse";
                    case "/api/communities/{communityId}/topics" -> "CommunityTopicResponse";
                    case "/api/communities/{communityId}/posts/{postId}/attachments" -> "AttachmentResponse";
                    default -> null;
                };
                if (element != null) {
                    var rows = new io.swagger.v3.oas.models.media.ArraySchema()
                            .items(new Schema<>().$ref("#/components/schemas/" + element));
                    var paged = new ObjectSchema().addProperty("content", rows)
                            .addProperty("page", new Schema<>().$ref("#/components/schemas/PageMetadata"));
                    responses.get("200").getContent().get("application/json").setSchema(
                            new io.swagger.v3.oas.models.media.ComposedSchema().addOneOfItem(rows).addOneOfItem(paged));
                    operation.setDescription("Returns a page when page, size or sort is given. Otherwise returns the legacy array.");
                }
            }
            if (path.endsWith("/notifications/stream")) {
                responses.get("200").getContent().get("text/event-stream").setSchema(new StringSchema()
                        .description("SSE frames with id, event notification and JSON NotificationResponse data."));
            }
            responses.putIfAbsent("400", problem("Invalid input or query parameters."));
            if (path.contains("{")) responses.putIfAbsent("404", problem("Resource unavailable."));
            if (method != HttpMethod.GET) responses.putIfAbsent("409", problem("Conflicting state or duplicate."));
            if (path.contains("avatar") || path.endsWith("attachments")) {
                if (method == HttpMethod.PUT || method == HttpMethod.POST) {
                    responses.putIfAbsent("413", problem("Upload exceeds the size limit."));
                    responses.putIfAbsent("415", problem("Unsupported media type."));
                }
                responses.putIfAbsent("503", problem("Storage unavailable."));
            }
            if (path.endsWith("forgot-password") || path.endsWith("resend-verification")) {
                responses.putIfAbsent("429", problem("Wait one minute before retrying."));
            }
            if (registration || credentials || logout || recovery) {
                operation.setSecurity(List.of());
            }
            if (!registration && !logout && !recovery) {
                operation.getResponses().putIfAbsent("401", new ApiResponse().$ref("#/components/responses/Unauthorized"));
            }
            if (!registration && !credentials && !logout && !recovery) {
                operation.getResponses().putIfAbsent("403", new ApiResponse().$ref("#/components/responses/Forbidden"));
            }
        }));
    }

    @Bean
    @SuppressWarnings("unchecked")
    OpenApiCustomizer documentDomainValues() {
        return api -> api.getComponents().getSchemas().forEach((name, schema) -> {
            if (schema.getProperties() == null) return;
            schema.getProperties().forEach((key, property) -> {
                Schema<String> field = (Schema<String>) property;
                String values = switch (key.toString()) {
                    case "visibility", "profileVisibility" -> "PUBLIC PRIVATE";
                    case "joinPolicy" -> "OPEN REQUEST INVITE_ONLY";
                    case "memberRole" -> "OWNER MODERATOR MEMBER";
                    case "memberStatus", "currentUserMembershipStatus" -> "ACTIVE ENDED";
                    case "communityStatus" -> "ACTIVE ARCHIVED";
                    case "projectRole" -> "LEAD CONTRIBUTOR";
                    case "projectStatus" -> "DRAFT IN_PROGRESS SUBMITTED ACCEPTED ARCHIVED";
                    case "taskStatus" -> "OPEN COMPLETED";
                    case "requestStatus" -> name.contains("Consultation") ? "PENDING ACCEPTED REJECTED WITHDRAWN SCHEDULED COMPLETED CANCELLED"
                            : "PENDING APPROVED REJECTED WITHDRAWN";
                    case "invitationStatus" -> "PENDING ACCEPTED DECLINED";
                    case "accountStatus" -> "ACTIVE DISABLED";
                    case "verificationStatus" -> "PENDING VERIFIED";
                    case "eventType" -> name.contains("Notification") ? null : "LECTURE SEMINAR CONFERENCE WORKSHOP HACKATHON MEETING OTHER";
                    case "status" -> name.startsWith("Event") ? "SCHEDULED IN_PROGRESS COMPLETED CANCELLED" : null;
                    case "format" -> "ONLINE OFFLINE HYBRID";
                    default -> null;
                };
                if (values != null && field.getEnum()==null) {
                    for (String value : values.split(" ")) field.addEnumItemObject(value);
                }
                switch (key.toString()) {
                    case "postType" -> field.setDescription("ARTICLE, DISCUSSION, EVENT, ANNOUNCEMENT or legacy strings such as NOTE.");
                    case "academicRole" -> field.setDescription("STUDENT, RESEARCHER, TEACHER, POSTGRADUATE or institution-specific role.");
                    case "topicKind" -> field.setDescription("INTEREST, SKILL or another user-defined category.");
                }
            });
        });
    }

    private String words(String name) {
        return name.replaceAll("([a-z])([A-Z])", "$1 $2").replaceAll("_[0-9]+$", "");
    }

    private ApiResponse problem(String description) {
        return new ApiResponse().description(description).content(new Content().addMediaType("application/problem+json",
                new MediaType().schema(new Schema<>().$ref("#/components/schemas/ApiProblem"))));
    }
}
