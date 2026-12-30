package ru.unlegit.povtassocialnetwork.account.internal;

import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.web.PagedModel;
import ru.unlegit.povtassocialnetwork.support.*;
import ru.unlegit.povtassocialnetwork.web.PageQuery;
import ru.unlegit.povtassocialnetwork.account.internal.dto.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import ru.unlegit.povtassocialnetwork.support.ResponseReader.Query;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional
public class PeopleService {
    private final ResponseReader reader;
    private final ru.unlegit.povtassocialnetwork.support.SqlOperations db;

    @org.springdoc.core.annotations.ParameterObject
    public record PeopleFilter(@Size(max=255) String q, @Positive Long topicId, String academicRole,
            String university, String department, Boolean isMentor) {}
    public record Interest(long topicId, String name, String topicKind) {}

    @Transactional(readOnly = true)
    public PagedModel<UserProfileResponse> findPeople(long viewer, PeopleFilter request, PageQuery page) {
        var query = new Query(viewer, "view_user_profile(u.user_id,:viewer)",
                "user_profile u where visible_user(u.user_id,:viewer)", "u.user_id", "u.display_name")
                .search("concat_ws(' ',display_name,bio,university,department)", request.q())
                .filter("lower(university)=lower(?)", request.university()).filter("lower(department)=lower(?)", request.department())
                .filter("exists(select from user_topic where user_id=u.user_id and topic_id=?)", request.topicId())
                .filter("public_roles(u.user_id) @> jsonb_build_array(cast(? as text))", request.academicRole())
                .filter("exists(select from mentor_profile where user_id=u.user_id)=?", request.isMentor())
                .sort(page.sort(), Map.of("displayName","u.display_name","userId","u.user_id"));
        return reader.page(UserProfileResponse.class, query, page.toPageable("userId"));
    }

    @Transactional(readOnly = true)
    public UserProfileResponse ownProfile(long viewer) {
        return reader.one(UserProfileResponse.class, viewer, viewer);
    }

    @Transactional(readOnly = true)
    public PagedModel<Interest> userTopics(long viewer, long userId, PageQuery page) {
        profile(viewer, userId);
        var query = new Query(viewer, "jsonb_build_object('topicId',topic_id,'name',name,'topicKind',topic_kind)",
                "user_topic join topic using(topic_id) where true", "topic_id,topic_kind", "name").filter("user_id=?", userId)
                .sort(page.sort(), Map.of("name","name","topicKind","topic_kind","topicId","topic_id"));
        return reader.page(Interest.class, query, page.toPageable("topicId"));
    }

    @Transactional(readOnly = true)
    public PagedModel<AcademicAffiliationResponse> userAffiliations(long viewer, long userId, PageQuery page) {
        profile(viewer, userId);
        var query = new Query(viewer, """
                jsonb_build_object('affiliationId',affiliation_id,'userId',user_id,'academicRole',academic_role,
                    'verificationStatus',verification_status,'startsAt',starts_at,'endsAt',ends_at)
                """, "academic_affiliation where verification_status='VERIFIED'", "affiliation_id", "starts_at desc")
                .filter("user_id=?", userId)
                .sort(page.sort(), Map.of("startsAt","starts_at","academicRole","academic_role"));
        return reader.page(AcademicAffiliationResponse.class, query, page.toPageable("affiliationId"));
    }

    private void profile(long viewer, long userId) {
        if (!db.scalar(Boolean.class, "select visible_user(?,?)", userId, viewer)) {
            throw new AccessDeniedException("Private profile");
        }
    }
}
