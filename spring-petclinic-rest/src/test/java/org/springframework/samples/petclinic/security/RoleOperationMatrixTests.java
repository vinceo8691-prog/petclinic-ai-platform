package org.springframework.samples.petclinic.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.samples.petclinic.security.RoleOperationMatrixTests.Access.ADMINISTRATOR;
import static org.springframework.samples.petclinic.security.RoleOperationMatrixTests.Access.ANY_EMPLOYEE;
import static org.springframework.samples.petclinic.security.RoleOperationMatrixTests.Access.OWNER_OR_VET_STAFF;
import static org.springframework.samples.petclinic.security.RoleOperationMatrixTests.Access.OWNER_STAFF;
import static org.springframework.samples.petclinic.security.RoleOperationMatrixTests.Access.VET_STAFF;
import static org.springframework.samples.petclinic.security.RoleOperationMatrixTests.Caller.ADMIN;
import static org.springframework.samples.petclinic.security.RoleOperationMatrixTests.Caller.NO_ROLE;
import static org.springframework.samples.petclinic.security.RoleOperationMatrixTests.Caller.OWNER_ADMIN;
import static org.springframework.samples.petclinic.security.RoleOperationMatrixTests.Caller.VET_ADMIN;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.samples.petclinic.service.OwnerService;
import org.springframework.samples.petclinic.service.PetService;
import org.springframework.samples.petclinic.service.PetTypeService;
import org.springframework.samples.petclinic.service.SpecialtyService;
import org.springframework.samples.petclinic.service.UserService;
import org.springframework.samples.petclinic.service.VetService;
import org.springframework.samples.petclinic.service.VisitService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * The role-by-operation authorization matrix (B-015, ADR-0006, ADR-0008), over real HTTP with signed access tokens.
 *
 * <p>The table below is written by hand and is not derived from the {@code @PreAuthorize} annotations, so changing an
 * annotation fails this test. A mapped endpoint without a row also fails it. The services are mocked: nothing is written,
 * and a refused request must not reach any of them. Request bodies are valid on purpose, because Spring validates a body
 * before method security runs, and an invalid one would answer 400 without testing the role. The agent's machine identity
 * is covered by {@link AgentCeilingTests}.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestJwtConfiguration.class)
class RoleOperationMatrixTests {

    /** An employee with a valid access token, by Cognito group. */
    enum Caller {
        NO_ROLE(List.of()),
        OWNER_ADMIN(List.of("OWNER_ADMIN")),
        VET_ADMIN(List.of("VET_ADMIN")),
        ADMIN(List.of("ADMIN"));

        private final List<String> groups;

        Caller(List<String> groups) {
            this.groups = groups;
        }
    }

    /** Which callers may perform an operation. */
    enum Access {
        ADMINISTRATOR(EnumSet.of(ADMIN)),
        OWNER_STAFF(EnumSet.of(OWNER_ADMIN, ADMIN)),
        VET_STAFF(EnumSet.of(VET_ADMIN, ADMIN)),
        OWNER_OR_VET_STAFF(EnumSet.of(OWNER_ADMIN, VET_ADMIN, ADMIN)),
        /** No role needed: a valid employee token is enough. These return no business data. */
        ANY_EMPLOYEE(EnumSet.allOf(Caller.class));

        private final EnumSet<Caller> allowed;

        Access(EnumSet<Caller> allowed) {
            this.allowed = allowed;
        }
    }

    record Operation(String method, String pattern, Access access, String body) {

        String key() {
            return method + " " + pattern;
        }

        @Override
        public String toString() {
            return key() + " -> " + access;
        }
    }

    private static final String OWNER = """
        {"firstName":"Ada","lastName":"Lovelace","address":"1 Main St.","city":"Madison","telephone":"6085551023"}""";
    private static final String NEW_PET = """
        {"name":"Leo","birthDate":"2020-09-07","type":{"id":1,"name":"cat"}}""";
    private static final String PET = """
        {"id":1,"name":"Leo","birthDate":"2020-09-07","type":{"id":1,"name":"cat"},"visits":[]}""";
    private static final String VISIT_FIELDS = """
        {"date":"2024-01-01","description":"rabies shot"}""";
    private static final String VISIT = """
        {"id":1,"petId":1,"date":"2024-01-01","description":"rabies shot"}""";
    private static final String SPECIALTY = """
        {"id":1,"name":"radiology"}""";
    private static final String VET = """
        {"id":1,"firstName":"James","lastName":"Carter","specialties":[]}""";
    private static final String PET_TYPE_FIELDS = """
        {"name":"cat"}""";
    private static final String PET_TYPE = """
        {"id":1,"name":"cat"}""";
    private static final String USER = """
        {"username":"john.doe","password":"test-only","enabled":true,"roles":[{"name":"OWNER_ADMIN"}]}""";

    /** "ANY" marks a mapping that accepts every HTTP method; it is called with GET. */
    private static final List<Operation> MATRIX = List.of(
        // owners, and the pets and visits under an owner
        row("GET", "/api/owners", OWNER_STAFF),
        row("POST", "/api/owners", OWNER_STAFF, OWNER),
        row("GET", "/api/owners/{ownerId}", OWNER_STAFF),
        row("PUT", "/api/owners/{ownerId}", OWNER_STAFF, OWNER),
        row("DELETE", "/api/owners/{ownerId}", OWNER_STAFF),
        row("GET", "/api/v2/owners", OWNER_STAFF),
        row("POST", "/api/owners/{ownerId}/pets", OWNER_STAFF, NEW_PET),
        row("GET", "/api/owners/{ownerId}/pets/{petId}", OWNER_STAFF),
        row("PUT", "/api/owners/{ownerId}/pets/{petId}", OWNER_STAFF, NEW_PET),
        row("POST", "/api/owners/{ownerId}/pets/{petId}/visits", OWNER_STAFF, VISIT_FIELDS),
        // pets
        row("GET", "/api/pets", OWNER_STAFF),
        row("GET", "/api/pets/{petId}", OWNER_STAFF),
        row("PUT", "/api/pets/{petId}", OWNER_STAFF, PET),
        row("DELETE", "/api/pets/{petId}", OWNER_STAFF),
        row("GET", "/api/v2/pets", OWNER_STAFF),
        // visits
        row("GET", "/api/visits", OWNER_STAFF),
        row("POST", "/api/visits", OWNER_STAFF, VISIT),
        row("GET", "/api/visits/{visitId}", OWNER_STAFF),
        row("PUT", "/api/visits/{visitId}", OWNER_STAFF, VISIT_FIELDS),
        row("DELETE", "/api/visits/{visitId}", OWNER_STAFF),
        // vets (decision I: the list too)
        row("GET", "/api/vets", VET_STAFF),
        row("POST", "/api/vets", VET_STAFF, VET),
        row("GET", "/api/vets/{vetId}", VET_STAFF),
        row("PUT", "/api/vets/{vetId}", VET_STAFF, VET),
        row("DELETE", "/api/vets/{vetId}", VET_STAFF),
        // specialties
        row("GET", "/api/specialties", VET_STAFF),
        row("POST", "/api/specialties", VET_STAFF, SPECIALTY),
        row("GET", "/api/specialties/{specialtyId}", VET_STAFF),
        row("PUT", "/api/specialties/{specialtyId}", VET_STAFF, SPECIALTY),
        row("DELETE", "/api/specialties/{specialtyId}", VET_STAFF),
        // pet types
        row("GET", "/api/pettypes", OWNER_OR_VET_STAFF),
        row("GET", "/api/pettypes/{petTypeId}", OWNER_OR_VET_STAFF),
        row("POST", "/api/pettypes", VET_STAFF, PET_TYPE_FIELDS),
        row("PUT", "/api/pettypes/{petTypeId}", VET_STAFF, PET_TYPE),
        row("DELETE", "/api/pettypes/{petTypeId}", VET_STAFF),
        // users
        row("POST", "/api/users", ADMINISTRATOR, USER),
        // no business data
        row("GET", "/api/oops", ANY_EMPLOYEE),
        row("ANY", "/", ANY_EMPLOYEE),
        row("ANY", "/error", ANY_EMPLOYEE),
        row("GET", "/v3/api-docs", ANY_EMPLOYEE),
        row("GET", "/v3/api-docs.yaml", ANY_EMPLOYEE),
        row("GET", "/v3/api-docs/swagger-config", ANY_EMPLOYEE),
        row("GET", "/swagger-ui.html", ANY_EMPLOYEE));

    private static final TestTokens TOKENS = TestJwtConfiguration.TOKENS;

    private static Operation row(String method, String pattern, Access access) {
        return new Operation(method, pattern, access, null);
    }

    private static Operation row(String method, String pattern, Access access, String body) {
        return new Operation(method, pattern, access, body);
    }

    static Stream<Operation> operations() {
        return MATRIX.stream();
    }

    @Value("${local.server.port}")
    private int port;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @MockitoBean
    private OwnerService ownerService;
    @MockitoBean
    private PetService petService;
    @MockitoBean
    private PetTypeService petTypeService;
    @MockitoBean
    private SpecialtyService specialtyService;
    @MockitoBean
    private UserService userService;
    @MockitoBean
    private VetService vetService;
    @MockitoBean
    private VisitService visitService;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    void everyMappedEndpointHasExactlyOneRow() {
        Set<String> mapped = new TreeSet<>();
        for (var mapping : handlerMapping.getHandlerMethods().keySet()) {
            Set<RequestMethod> methods = mapping.getMethodsCondition().getMethods();
            List<String> methodNames = methods.isEmpty() ? List.of("ANY") : methods.stream().map(Enum::name).toList();
            for (String pattern : mapping.getPatternValues()) {
                methodNames.forEach(method -> mapped.add(method + " " + pattern));
            }
        }
        assertThat(MATRIX).extracting(Operation::key).doesNotHaveDuplicates()
            .containsExactlyInAnyOrderElementsOf(mapped);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("operations")
    void onlyThePermittedCallersGetPastSecurity(Operation operation) throws Exception {
        HttpResponse<String> anonymous = send(operation, null);
        assertThat(anonymous.statusCode()).as("no token").isEqualTo(401);
        assertThat(anonymous.body()).contains("\"code\":\"AUTHENTICATION_REQUIRED\"");

        for (Caller caller : EnumSet.complementOf(operation.access().allowed)) {
            HttpResponse<String> refused = send(operation, caller);
            assertThat(refused.statusCode()).as("%s is refused", caller).isEqualTo(403);
            assertThat(refused.body()).contains("\"code\":\"ROLE_NOT_PERMITTED\"");
        }
        verifyNoInteractions(ownerService, petService, petTypeService, specialtyService, userService, vetService,
            visitService);

        for (Caller caller : operation.access().allowed) {
            // Past security the mocked services give 2xx, 404 or 500. A 400 would leave the role untested.
            assertThat(send(operation, caller).statusCode()).as("%s is allowed", caller)
                .isNotIn(400, 401, 403, 405, 415);
        }
    }

    private HttpResponse<String> send(Operation operation, Caller caller) throws Exception {
        String method = operation.method().equals("ANY") ? "GET" : operation.method();
        String path = operation.pattern().replaceAll("\\{[^}]+}", "1");
        HttpRequest.BodyPublisher body = operation.body() == null
            ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString(operation.body());
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/petclinic" + path))
            .header("Accept", "application/json")
            .method(method, body);
        if (operation.body() != null) {
            request.header("Content-Type", "application/json");
        }
        if (caller != null) {
            request.header("Authorization", "Bearer " + TOKENS.employeeToken(caller.groups));
        }
        return httpClient.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

}
