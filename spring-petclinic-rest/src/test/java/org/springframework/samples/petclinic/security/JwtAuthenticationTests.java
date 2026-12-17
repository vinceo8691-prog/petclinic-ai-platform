package org.springframework.samples.petclinic.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.samples.petclinic.service.OwnerService;
import org.springframework.samples.petclinic.service.VetService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Employee authentication as the API sees it (B-005, ADR-0008 and ADR-0009): the real filter chain, converter,
 * validators, role hierarchy and method security, with tokens signed by a local test key instead of Cognito's.
 * Everything goes through {@code springSecurity()}; the standalone MockMvc setup used by the controller tests has no
 * security filters. Real HTTP is covered by {@link RealHttpStatusTests}.
 */
@SpringBootTest
@WebAppConfiguration
@Import(TestJwtConfiguration.class)
class JwtAuthenticationTests {

    private static final TestTokens TOKENS = TestJwtConfiguration.TOKENS;
    private static final String VET_ADMIN_ENDPOINT = "/api/vets";
    private static final String OWNER_ADMIN_V1_ENDPOINT = "/api/owners";
    private static final String OWNER_ADMIN_V2_ENDPOINT = "/api/v2/owners";

    @Autowired
    private WebApplicationContext webApplicationContext;

    @MockitoBean
    private VetService vetService;

    @MockitoBean
    private OwnerService ownerService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.webApplicationContext)
            .apply(springSecurity())
            .build();
        // Allowed calls prove the method ran: the mocked services answer an empty list (404 on v1) or an empty page.
        given(this.ownerService.findOwners(any(), any())).willReturn(Page.empty());
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private ResultActions getWith(String path, String token) throws Exception {
        return this.mockMvc.perform(get(path).accept(MediaType.APPLICATION_JSON)
            .header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private void assertUnauthorizedProblem(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
            .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.title").value("Unauthenticated"))
            .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"))
            .andExpect(jsonPath("$.timestamp").exists());
    }

    private void assertForbiddenProblem(ResultActions result) throws Exception {
        result.andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(jsonPath("$.title").value("Forbidden"))
            .andExpect(jsonPath("$.code").value("ROLE_NOT_PERMITTED"))
            .andExpect(jsonPath("$.timestamp").exists());
    }

    // ------------------------------------------------------------------ credentials that must be rejected: 401

    @Test
    void noCredentialIsUnauthorizedWithAProblemBody() throws Exception {
        assertUnauthorizedProblem(this.mockMvc.perform(get(VET_ADMIN_ENDPOINT).accept(MediaType.APPLICATION_JSON)));
    }

    @Test
    void garbageTokenIsUnauthorized() throws Exception {
        assertUnauthorizedProblem(getWith(VET_ADMIN_ENDPOINT, "not-a-token"));
    }

    @Test
    void expiredTokenIsUnauthorized() throws Exception {
        String expired = TOKENS.employeeToken(List.of("ADMIN"), Map.of(
            "iat", Instant.now().minusSeconds(900), "exp", Instant.now().minusSeconds(600)));
        assertUnauthorizedProblem(getWith(VET_ADMIN_ENDPOINT, expired));
    }

    @Test
    void tokenFromAnotherIssuerIsUnauthorized() throws Exception {
        String foreign = TOKENS.employeeToken(List.of("ADMIN"), Map.of("iss", "https://evil.example/pool"));
        assertUnauthorizedProblem(getWith(VET_ADMIN_ENDPOINT, foreign));
    }

    @Test
    void tokenIssuedToAnotherAppClientIsUnauthorized() throws Exception {
        String other = TOKENS.employeeToken(List.of("ADMIN"), Map.of("client_id", "some-other-client"));
        assertUnauthorizedProblem(getWith(VET_ADMIN_ENDPOINT, other));
    }

    @Test
    void idTokenIsRejectedAsAnAccessToken() throws Exception {
        String idToken = TOKENS.employeeToken(List.of("ADMIN"), Map.of("token_use", "id"));
        assertUnauthorizedProblem(getWith(VET_ADMIN_ENDPOINT, idToken));
    }

    @Test
    void tokenWithTamperedPayloadIsUnauthorized() throws Exception {
        String tampered = TestTokens.withTamperedPayload(TOKENS.employeeToken(List.of("VET_ADMIN")), List.of("ADMIN"));
        assertUnauthorizedProblem(getWith(OWNER_ADMIN_V1_ENDPOINT, tampered));
    }

    @Test
    void unsignedAlgNoneTokenIsUnauthorized() throws Exception {
        String unsigned = TestTokens.unsigned(TOKENS.employeeToken(List.of("ADMIN")));
        assertUnauthorizedProblem(getWith(OWNER_ADMIN_V1_ENDPOINT, unsigned));
    }

    @Test
    void tokenSignedByAnotherKeyIsUnauthorized() throws Exception {
        assertUnauthorizedProblem(getWith(OWNER_ADMIN_V1_ENDPOINT, TOKENS.signedByOtherKey(List.of("ADMIN"))));
    }

    @Test
    void theBodyOfAnUnauthorizedAnswerNeverNamesTheReasonOrTheToken() throws Exception {
        String expired = TOKENS.employeeToken(List.of("ADMIN"), Map.of(
            "iat", Instant.now().minusSeconds(900), "exp", Instant.now().minusSeconds(600)));
        MvcResult result = getWith(VET_ADMIN_ENDPOINT, expired).andReturn();
        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContainIgnoringCase("expired").doesNotContain(expired).doesNotContain("Jwt")
            .doesNotContain("eyJ");
        assertThat(result.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE)).doesNotContain("expired");
    }

    // ------------------------------------------------------------------ roles from groups, with the ADR-0006 hierarchy

    @Test
    void adminAloneSatisfiesBothResourceRolesThroughTheHierarchy() throws Exception {
        String token = TOKENS.employeeToken(List.of("ADMIN"));
        given(this.vetService.findAllVets()).willReturn(List.of());
        // An empty vet list is a 404 from the controller, which proves the method ran: the role check let it through.
        getWith(VET_ADMIN_ENDPOINT, token).andExpect(status().isNotFound());
        getWith(OWNER_ADMIN_V1_ENDPOINT, token).andExpect(status().isNotFound());
        getWith(OWNER_ADMIN_V2_ENDPOINT, token).andExpect(status().isOk());
    }

    @Test
    void ownerAdminCanUseOwnerEndpointsButIsForbiddenTheVetOnes() throws Exception {
        String token = TOKENS.employeeToken(List.of("OWNER_ADMIN"));
        getWith(OWNER_ADMIN_V1_ENDPOINT, token).andExpect(status().isNotFound());
        getWith(OWNER_ADMIN_V2_ENDPOINT, token).andExpect(status().isOk());
        assertForbiddenProblem(getWith(VET_ADMIN_ENDPOINT, token));
    }

    @Test
    void vetAdminIsForbiddenTheOwnerEndpointsOfBothVersions() throws Exception {
        String token = TOKENS.employeeToken(List.of("VET_ADMIN"));
        assertForbiddenProblem(getWith(OWNER_ADMIN_V1_ENDPOINT, token));
        assertForbiddenProblem(getWith(OWNER_ADMIN_V2_ENDPOINT, token));
    }

    @Test
    void aDeniedWriteIsForbidden() throws Exception {
        String token = TOKENS.employeeToken(List.of("OWNER_ADMIN"));
        assertForbiddenProblem(this.mockMvc.perform(delete(VET_ADMIN_ENDPOINT + "/1")
            .header(HttpHeaders.AUTHORIZATION, bearer(token))));
    }

    @Test
    void theBodyOfAForbiddenAnswerNeverNamesARole() throws Exception {
        String body = getWith(VET_ADMIN_ENDPOINT, TOKENS.employeeToken(List.of("OWNER_ADMIN")))
            .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("ROLE_VET_ADMIN").doesNotContain("ROLE_OWNER_ADMIN").doesNotContain("VET_ADMIN").doesNotContain("OWNER_ADMIN")
            .doesNotContain("AuthorizationDeniedException");
    }

    @Test
    void anAuthenticatedUserWithNoGroupsHasNoRoles() throws Exception {
        String token = TOKENS.employeeToken(List.of());
        assertForbiddenProblem(getWith(OWNER_ADMIN_V1_ENDPOINT, token));
        assertForbiddenProblem(getWith(VET_ADMIN_ENDPOINT, token));
    }

    @Test
    void aMissingGroupsClaimMeansNoRoles() throws Exception {
        assertForbiddenProblem(getWith(OWNER_ADMIN_V1_ENDPOINT, TOKENS.employeeToken(null)));
    }

    @Test
    void anUnknownOrMiscasedGroupGrantsNothing() throws Exception {
        String token = TOKENS.employeeToken(List.of("SUPERUSER", "admin", "ROLE_ADMIN"));
        assertForbiddenProblem(getWith(OWNER_ADMIN_V1_ENDPOINT, token));
        assertForbiddenProblem(getWith(VET_ADMIN_ENDPOINT, token));
    }

    @Test
    void aMalformedGroupsClaimGrantsNothing() throws Exception {
        String token = TOKENS.employeeToken(List.of(), Map.of("cognito:groups", "ADMIN"));
        assertForbiddenProblem(getWith(OWNER_ADMIN_V1_ENDPOINT, token));
    }

    // ------------------------------------------------------------------ security exceptions from deep in a call are never 500

    @Test
    void anAccessDeniedExceptionFromAServiceIsForbiddenNotAServerError() throws Exception {
        given(this.vetService.findAllVets()).willThrow(new AccessDeniedException("denied deep inside"));
        assertForbiddenProblem(getWith(VET_ADMIN_ENDPOINT, TOKENS.employeeToken(List.of("ADMIN"))));
    }

    @Test
    void anAuthenticationExceptionFromAServiceIsUnauthorizedNotAServerError() throws Exception {
        given(this.vetService.findAllVets()).willThrow(new AuthenticationCredentialsNotFoundException("none"));
        assertUnauthorizedProblem(getWith(VET_ADMIN_ENDPOINT, TOKENS.employeeToken(List.of("ADMIN"))));
    }

    // ------------------------------------------------------------------ the agent, with the production grant store

    @Test
    void noHandleIsUsableWhileNoGrantStoreExists() throws Exception {
        this.mockMvc.perform(get(VET_ADMIN_ENDPOINT)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKENS.agentToken()))
                .header("X-Agent-Grant", "pcg_anything"))
            .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------ what stays open

    @Test
    void theHealthEndpointDoesNotRequireACredential() throws Exception {
        MvcResult result = this.mockMvc.perform(get("/actuator/health")).andReturn();
        assertThat(result.getResponse().getStatus()).isNotIn(401, 403);
    }
}
