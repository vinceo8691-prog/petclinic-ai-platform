package org.springframework.samples.petclinic.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.samples.petclinic.service.VetService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * MockMvc does not perform the servlet container's error dispatch, which is where a status can be rewritten (the
 * identity spike saw a 401 become a 403 through {@code sendError}). These checks go over real HTTP to a real embedded
 * server, as ADR-0008 requires.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestJwtConfiguration.class)
class RealHttpStatusTests {

    private static final TestTokens TOKENS = TestJwtConfiguration.TOKENS;
    private static final String VET_ENDPOINT = "/petclinic/api/vets";

    @Value("${local.server.port}")
    private int port;

    @MockitoBean
    private VetService vetService;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    private HttpResponse<String> get(String path, String authorizationHeader) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Accept", "application/json");
        if (authorizationHeader != null) {
            request.header("Authorization", authorizationHeader);
        }
        return httpClient.send(request.GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void assertProblem(HttpResponse<String> response, int status, String title, String code) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
        assertThat(response.body()).contains("\"status\":" + status).contains("\"title\":\"" + title + "\"")
            .contains("\"code\":\"" + code + "\"").contains("\"timestamp\"");
    }

    @Test
    void noCredentialAnswers401WithABearerChallengeOverRealHttp() throws Exception {
        HttpResponse<String> response = get(VET_ENDPOINT, null);
        assertProblem(response, 401, "Unauthenticated", "AUTHENTICATION_REQUIRED");
        assertThat(response.headers().firstValue("WWW-Authenticate")).contains("Bearer");
    }

    @Test
    void aGarbageTokenAnswers401OverRealHttp() throws Exception {
        assertProblem(get(VET_ENDPOINT, "Bearer not-a-token"), 401, "Unauthenticated", "AUTHENTICATION_REQUIRED");
    }

    @Test
    void anExpiredTokenAnswers401OverRealHttp() throws Exception {
        String expired = TOKENS.employeeToken(List.of("ADMIN"), Map.of(
            "iat", Instant.now().minusSeconds(900), "exp", Instant.now().minusSeconds(600)));
        assertProblem(get(VET_ENDPOINT, "Bearer " + expired), 401, "Unauthenticated", "AUTHENTICATION_REQUIRED");
    }

    @Test
    void aTokenSignedByAnotherKeyAnswers401OverRealHttp() throws Exception {
        String forged = TOKENS.signedByOtherKey(List.of("ADMIN"));
        assertProblem(get(VET_ENDPOINT, "Bearer " + forged), 401, "Unauthenticated", "AUTHENTICATION_REQUIRED");
    }

    @Test
    void aDeniedRoleAnswers403OverRealHttp() throws Exception {
        String token = TOKENS.employeeToken(List.of("OWNER_ADMIN"));
        assertProblem(get(VET_ENDPOINT, "Bearer " + token), 403, "Forbidden", "ROLE_NOT_PERMITTED");
    }

    @Test
    void aPermittedRoleReachesTheControllerOverRealHttp() throws Exception {
        // The mocked service returns no vets, which the controller answers with 404: the request got past security.
        String token = TOKENS.employeeToken(List.of("VET_ADMIN"));
        assertThat(get(VET_ENDPOINT, "Bearer " + token).statusCode()).isEqualTo(404);
    }

    @Test
    void aSecurityExceptionFromAServiceAnswers403NotAServerErrorOverRealHttp() throws Exception {
        given(this.vetService.findAllVets()).willThrow(new AccessDeniedException("denied deep inside"));
        String token = TOKENS.employeeToken(List.of("ADMIN"));
        assertProblem(get(VET_ENDPOINT, "Bearer " + token), 403, "Forbidden", "ROLE_NOT_PERMITTED");
    }
}
