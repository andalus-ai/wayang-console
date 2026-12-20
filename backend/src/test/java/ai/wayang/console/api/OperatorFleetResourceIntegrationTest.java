package ai.wayang.console.api;

import ai.wayang.console.application.RuntimeRegistryService;
import ai.wayang.console.testsupport.PostgresTestResource;
import ai.wayang.console.testsupport.TestConsoleOperatorIdentityProvider;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
@QuarkusTestResource(PostgresTestResource.class)
class OperatorFleetResourceIntegrationTest {
    @Inject RuntimeRegistryService registry;

    @Test
    void operatorEndpointsRequireAuthentication() {
        given()
                .contentType(ContentType.JSON)
                .when().post("/api/v1/console/runtimes/" + UUID.randomUUID() + "/rotate-credential")
                .then().statusCode(401);
    }

    @Test
    @TestSecurity(user = "runtime-reader", roles = {"console:runtime:read"})
    void readOnlyOperatorCannotRotateOrRevokeRuntime() {
        var runtime = enrolledRuntime("reader-runtime");

        given()
                .contentType(ContentType.JSON)
                .when().post("/api/v1/console/runtimes/" + runtime.runtimeId() + "/rotate-credential")
                .then().statusCode(403);

        given()
                .contentType(ContentType.JSON)
                .when().post("/api/v1/console/runtimes/" + runtime.runtimeId() + "/revoke")
                .then().statusCode(403);

        assertEquals(runtime.runtimeId(), registry.authenticate(runtime.registrationToken()).id());
    }

    @Test
    @TestSecurity(user = "runtime-admin", roles = {"console:runtime:admin"})
    void rotationInvalidatesOldBearerAndNewBearerWorksUntilRuntimeRevocation() {
        var runtime = enrolledRuntime("admin-runtime");

        var rotated = given()
                .contentType(ContentType.JSON)
                .when().post("/api/v1/console/runtimes/" + runtime.runtimeId() + "/rotate-credential")
                .then().statusCode(200)
                .body("runtimeId", equalTo(runtime.runtimeId().toString()))
                .body("token", not(isEmptyOrNullString()))
                .body("expiresAt", notNullValue())
                .body("credentialVersion", equalTo(2))
                .extract().jsonPath().getString("token");

        assertNotEquals(runtime.registrationToken(), rotated);

        heartbeat(runtime.registrationToken(), 401);
        heartbeat(rotated, 200);

        String detail = given()
                .when().get("/api/v1/console/runtimes/" + runtime.runtimeId())
                .then().statusCode(200)
                .extract().asString();
        assertFalse(detail.contains(runtime.registrationToken()));
        assertFalse(detail.contains(rotated));

        String fleetPage = given()
                .when().get("/api/v1/console/runtimes")
                .then().statusCode(200)
                .extract().asString();
        assertFalse(fleetPage.contains(runtime.registrationToken()));
        assertFalse(fleetPage.contains(rotated));

        given()
                .contentType(ContentType.JSON)
                .when().post("/api/v1/console/runtimes/" + runtime.runtimeId() + "/revoke")
                .then().statusCode(204);

        heartbeat(rotated, 401);
    }

    private EnrolledRuntime enrolledRuntime(String instanceId) {
        var enrollment = registry.issueEnrollmentToken(
                TestConsoleOperatorIdentityProvider.ORGANIZATION_ID,
                TestConsoleOperatorIdentityProvider.ENVIRONMENT_ID,
                Duration.ofHours(1));
        var enrolled = registry.enroll(enrollment.token(), instanceId, "1.0.0", "deployment-test", "host-test", "linux");
        return new EnrolledRuntime(UUID.fromString(enrolled.registrationId()), enrolled.registrationToken());
    }

    private void heartbeat(String token, int expectedStatus) {
        given()
                .auth().oauth2(token)
                .contentType(ContentType.JSON)
                .body(Map.of("health", "HEALTHY"))
                .when().post("/api/v1/runtime/heartbeat")
                .then().statusCode(expectedStatus);
    }

    private record EnrolledRuntime(UUID runtimeId, String registrationToken) {}
}
