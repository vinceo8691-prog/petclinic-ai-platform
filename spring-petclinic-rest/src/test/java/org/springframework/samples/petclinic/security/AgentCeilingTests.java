package org.springframework.samples.petclinic.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.samples.petclinic.security.AgentTestConfiguration.LIST_OWNERS;
import static org.springframework.samples.petclinic.security.AgentTestConfiguration.LIST_VETS;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.samples.petclinic.service.VetService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * The agent-origin ceiling (B-018, ADR-0007 decision 6, ADR-0008 decision 6), over real HTTP. Grants are inserted by
 * the test. The mocked vet service answers an empty list, so a 404 from {@code /api/vets} means the request got past
 * security and reached the controller.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestJwtConfiguration.class, AgentTestConfiguration.class})
class AgentCeilingTests {

    private static final TestTokens TOKENS = TestJwtConfiguration.TOKENS;
    private static final AgentTestConfiguration.InMemoryGrantStore GRANTS = AgentTestConfiguration.GRANTS;
    private static final Set<String> VET_ADMIN_ROLE = Set.of("ROLE_VET_ADMIN");
    private static final String VETS = "/api/vets";

    @Value("${local.server.port}")
    private int port;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @MockitoBean
    private VetService vetService;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    private HttpResponse<String> send(String method, String path, String token, String... handles) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/petclinic" + path))
            .header("Accept", "application/json")
            .method(method, HttpRequest.BodyPublishers.noBody());
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        for (String handle : handles) {
            request.header("X-Agent-Grant", handle);
        }
        return httpClient.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static void assertRefused(HttpResponse<String> response, int status, String code) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/problem+json");
        assertThat(response.body()).contains("\"code\":\"" + code + "\"").doesNotContain("pcg_");
    }

    private static void assertNotViaAssistant(HttpResponse<String> response) {
        assertRefused(response, 403, "NOT_PERMITTED_VIA_ASSISTANT");
    }

    private static void assertUnusableGrant(HttpResponse<String> response) {
        assertRefused(response, 401, "AUTHENTICATION_REQUIRED");
    }

    // ------------------------------------------------------------------ the machine identity on its own

    @Test
    void theMachineTokenAloneIsRefusedOnEveryMappedEndpoint() throws Exception {
        List<String> notRefused = new ArrayList<>();
        int checked = 0;
        for (var mapping : handlerMapping.getHandlerMethods().keySet()) {
            Set<RequestMethod> methods = mapping.getMethodsCondition().getMethods();
            for (String pattern : mapping.getPatternValues()) {
                for (String method : methods.isEmpty() ? List.of("GET") : methods.stream().map(Enum::name).toList()) {
                    String path = pattern.replaceAll("\\{[^}]+}", "1");
                    int status = send(method, path, TOKENS.agentToken()).statusCode();
                    checked++;
                    if (status != 403) {
                        notRefused.add(method + " " + path + " -> " + status);
                    }
                }
            }
        }
        assertThat(checked).as("the endpoints were actually enumerated").isGreaterThan(30);
        assertThat(notRefused).isEmpty();
    }

    @Test
    void theMachineTokenStaysWithoutAuthorityEvenIfItCarriesGroups() throws Exception {
        String agentWithGroups = TOKENS.employeeToken(List.of("ADMIN"), Map.of("client_id", TestTokens.AGENT_CLIENT));
        assertNotViaAssistant(send("GET", VETS, agentWithGroups));
    }

    // ------------------------------------------------------------------ handles that cannot be used

    @ParameterizedTest
    @ValueSource(strings = {"", "pcg_unknown", "not-a-handle"})
    void aHandleThatMatchesNoGrantIsUnauthorized(String handle) throws Exception {
        assertUnusableGrant(send("GET", VETS, TOKENS.agentToken(), handle));
    }

    @Test
    void anExpiredRevokedOrOtherAgentsGrantIsUnauthorized() throws Exception {
        String expired = GRANTS.insert(VET_ADMIN_ROLE, Set.of(LIST_VETS), TestTokens.AGENT_CLIENT,
            Instant.now().minusSeconds(1), null);
        String revoked = GRANTS.insert(VET_ADMIN_ROLE, Set.of(LIST_VETS), TestTokens.AGENT_CLIENT,
            Instant.now().plusSeconds(120), Instant.now());
        String otherAgents = GRANTS.insert(VET_ADMIN_ROLE, Set.of(LIST_VETS), "another-agent",
            Instant.now().plusSeconds(120), null);
        for (String handle : List.of(expired, revoked, otherAgents)) {
            assertUnusableGrant(send("GET", VETS, TOKENS.agentToken(), handle));
        }
    }

    @Test
    void aRepeatedHandleHeaderIsUnauthorized() throws Exception {
        String handle = GRANTS.insertActive(VET_ADMIN_ROLE, Set.of(LIST_VETS));
        assertUnusableGrant(send("GET", VETS, TOKENS.agentToken(), handle, handle));
    }

    @Test
    void aHandleWithoutAnyTokenIsUnauthorized() throws Exception {
        String handle = GRANTS.insertActive(VET_ADMIN_ROLE, Set.of(LIST_VETS));
        assertUnusableGrant(send("GET", VETS, null, handle));
    }

    @Test
    void anEmployeeCannotUseAHandle() throws Exception {
        String handle = GRANTS.insertActive(VET_ADMIN_ROLE, Set.of(LIST_VETS));
        String employee = TOKENS.employeeToken(List.of("VET_ADMIN"));
        assertRefused(send("GET", VETS, employee, handle), 403, "ROLE_NOT_PERMITTED");
    }

    @Test
    void anUnreadableGrantStoreAnswers503AndNeverGivesAccess() throws Exception {
        HttpResponse<String> response = send("GET", VETS, TOKENS.agentToken(),
            AgentTestConfiguration.HANDLE_THAT_BREAKS_THE_STORE);
        assertRefused(response, 503, "TEMPORARILY_UNAVAILABLE");
        assertThat(response.headers().firstValue("Retry-After")).contains("5");
        verify(vetService, never()).findAllVets();
    }

    // ------------------------------------------------------------------ what a usable grant allows, and what it does not

    @Test
    void anAllowedOperationWithAPermittedRoleReachesTheController() throws Exception {
        String handle = GRANTS.insertActive(VET_ADMIN_ROLE, Set.of(LIST_VETS));
        assertThat(send("GET", VETS, TOKENS.agentToken(), handle).statusCode()).isEqualTo(404);
        verify(vetService).findAllVets();
    }

    @Test
    void anAllowedOperationStillNeedsTheEmployeesRole() throws Exception {
        String handle = GRANTS.insertActive(Set.of("ROLE_OWNER_ADMIN"), Set.of(LIST_VETS));
        assertRefused(send("GET", VETS, TOKENS.agentToken(), handle), 403, "ROLE_NOT_PERMITTED");
        verify(vetService, never()).findAllVets();
    }

    @Test
    void anOperationMustBeBothOnTheServerAllowlistAndInTheGrant() throws Exception {
        // In the grant but not on the server's list: a bad grant row cannot widen access.
        String widened = GRANTS.insertActive(Set.of("ROLE_ADMIN"), Set.of("GET /api/pettypes"));
        assertNotViaAssistant(send("GET", "/api/pettypes", TOKENS.agentToken(), widened));
        // On the server's list but not in the grant.
        String narrow = GRANTS.insertActive(Set.of("ROLE_ADMIN"), Set.of(LIST_OWNERS));
        assertNotViaAssistant(send("GET", VETS, TOKENS.agentToken(), narrow));
    }

    @Test
    void writesAndOtherReadsAreRefusedEvenForAnAdministratorsGrant() throws Exception {
        String handle = GRANTS.insertActive(Set.of("ROLE_ADMIN"), Set.of(LIST_VETS, LIST_OWNERS));
        String agent = TOKENS.agentToken();
        assertNotViaAssistant(send("DELETE", VETS + "/1", agent, handle));
        assertNotViaAssistant(send("POST", VETS, agent, handle));
        assertNotViaAssistant(send("PUT", "/api/owners/1", agent, handle));
        assertNotViaAssistant(send("GET", VETS + "/1", agent, handle));
        assertNotViaAssistant(send("GET", "/api/v2/owners", agent, handle));
        assertNotViaAssistant(send("GET", VETS + "/", agent, handle));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/vets;extra=1", "/api//vets", "/api/owners/%2e%2e/vets", "/api/owners/../vets"})
    void aMalformedPathNeverReachesData(String path) throws Exception {
        String handle = GRANTS.insertActive(Set.of("ROLE_ADMIN"), Set.of(LIST_VETS, LIST_OWNERS));
        assertThat(send("GET", path, TOKENS.agentToken(), handle).statusCode()).isIn(400, 401, 403);
        verify(vetService, never()).findAllVets();
    }

    @Test
    void theProductionAllowlistIsEmptyInThisRelease() {
        assertThat(AgentAllowlist.RELEASE_ONE.operations()).isEmpty();
    }
}
