package app.flow.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The OpenAPI document is the contract the frontend client is generated from (orval). Operation ids become function
 * and hook names there, so they must be unique and stable: springdoc's "_1", "_2" suffixes for clashing Java method
 * names depend on bean order and would silently rename the client.
 */
@IntegrationTest
class OpenApiOperationIdsIT {

    private final MockMvc mvc;

    @Autowired
    OpenApiOperationIdsIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    @Test
    void should_haveUniqueOperationIdsWithoutNumericSuffix_when_openApiRequested() throws Exception {
        List<String> ids = JsonPath.read(apiDocs(), "$.paths.*.*.operationId");

        assertThat(ids).isNotEmpty().doesNotHaveDuplicates().noneMatch(id -> id.matches(".*_\\d+$"));
    }

    @ParameterizedTest(name = "{1} {0} -> {2}")
    @CsvSource({
        "/api/notifications,             get,    notifications",
        "/api/admin/groups,              get,    adminGroups",
        "/api/admin/groups,              post,   createGroup",
        "/api/admin/groups/{groupId},    delete, deleteGroup",
        "/api/admin/courses,             get,    adminCourses",
        "/api/admin/courses,             post,   createCourse",
        "/api/admin/courses/{courseId},  delete, deleteCourse",
        "/api/admin/lessons,             post,   createLesson",
        "/api/admin/lessons/{lessonId},  delete, deleteLesson",
        "/api/admin/users,               post,   createUser",
        "/api/calendar/events,           post,   createEvent",
        "/api/calendar/events/{eventId}, put,    updateEvent",
        "/api/calendar/events/{eventId}, delete, deleteEvent",
        "/api/feed/posts/{postId},       delete, deletePost",
        "/api/notes,                     get,    notes",
        "/api/notes,                     post,   createNote",
        "/api/notes/{noteId},            get,    getNote",
        "/api/notes/{noteId},            put,    updateNote",
        "/api/notes/{noteId},            delete, deleteNote",
        "/api/courses/{courseId}/materials,              get,    courseMaterials",
        "/api/courses/{courseId}/materials,              post,   createCourseMaterial",
        "/api/courses/{courseId}/materials/{materialId}, delete, deleteCourseMaterial",
        "/api/payments/my,                               get,    myPayments",
        "/api/payments/my/pay,                           post,   pay",
        "/api/admin/payments/charges,                    post,   createPaymentCharge"
    })
    void should_exposeExplicitOperationId_when_endpointDocumented(String path, String method, String expectedId)
            throws Exception {
        String id = JsonPath.read(apiDocs(), "$.paths['%s'].%s.operationId".formatted(path, method));

        assertThat(id).isEqualTo(expectedId);
    }

    private String apiDocs() throws Exception {
        return mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }
}
