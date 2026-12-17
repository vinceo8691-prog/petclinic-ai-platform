package org.springframework.samples.petclinic.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.samples.petclinic.PetClinicApplication;

/**
 * Fail closed (B-086, ADR-0009 section 4): the real application is started with each bad configuration and must refuse,
 * and the main configuration must not be able to turn security off. This is the CI check the ADR asks for; it runs in
 * the backend build.
 */
class SecurityStartupGuardTests {

    private static final Path MAIN_RESOURCES = Path.of("src/main/resources");

    /** Starts the application on a random port with its own database. Arguments override the test properties. */
    private static ConfigurableApplicationContext start(String profiles, String... extraArguments) {
        List<String> arguments = new ArrayList<>(List.of(
            "--spring.profiles.active=" + profiles,
            "--server.port=0",
            "--spring.datasource.url=jdbc:h2:mem:guard-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1"));
        arguments.addAll(List.of(extraArguments));
        return new SpringApplicationBuilder(PetClinicApplication.class).run(arguments.toArray(String[]::new));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "h2,          --petclinic.security.enable=false,           petclinic.security.enable is not true",
        "'h2,deployed', --petclinic.security.enable=false,         petclinic.security.enable is not true",
        "h2,          --petclinic.security.enable=ture,            petclinic.security.enable is not true",
        "h2,          --petclinic.security.issuer-uri=,            issuer-uri is missing",
        "h2,          --petclinic.security.issuer-uri=http://issuer.test/pool, issuer-uri must be an https URL",
        "h2,          --petclinic.security.issuer-uri=not a url,   issuer-uri must be an https URL",
        "h2,          --petclinic.security.spa-client-id=,         spa-client-id is missing",
        "h2,          --petclinic.security.agent-client-id=test-spa-client, must differ from the spa-client-id",
        "'h2,local,deployed', --petclinic.security.enable=false,   cannot both be active"
    })
    void theApplicationRefusesToStart(String profiles, String argument, String expectedProblem) {
        assertThatThrownBy(() -> start(profiles, argument).close())
            .hasStackTraceContaining("Refusing to start")
            .hasStackTraceContaining(expectedProblem);
    }

    @Test
    void theLocalProfileTurnsSecurityOffWithoutAnySettings() throws Exception {
        try (ConfigurableApplicationContext context = start("h2,local",
            "--petclinic.security.enable=false", "--petclinic.security.issuer-uri=")) {
            assertThat(get(context, "/api/pettypes").statusCode()).isEqualTo(200);
        }
    }

    @Test
    void aValidConfigurationStartsSecuredAndReportsReady() throws Exception {
        try (ConfigurableApplicationContext context = start("h2,deployed")) {
            assertThat(get(context, "/api/pettypes").statusCode()).isEqualTo(401);
            assertThat(get(context, "/actuator/health/liveness").statusCode()).isEqualTo(200);
            HttpResponse<String> readiness = get(context, "/actuator/health/readiness");
            assertThat(readiness.statusCode()).isEqualTo(200);
            assertThat(readiness.body()).contains("\"status\":\"UP\"");
        }
    }

    @Test
    void theMainConfigurationIsSecuredByDefaultAndOnlyTheLocalProfileTurnsItOff() throws IOException {
        assertThat(settings("application.properties"))
            .contains("petclinic.security.enable=true")
            .noneMatch(line -> line.startsWith("spring.profiles.") && line.contains("local"));
        assertThat(settings("application-local.properties")).contains("petclinic.security.enable=false");
        try (var files = Files.list(MAIN_RESOURCES)) {
            for (Path file : files.filter(path -> path.getFileName().toString().endsWith(".properties")).toList()) {
                if (!file.getFileName().toString().equals("application-local.properties")) {
                    assertThat(Files.readString(file)).as(file.toString())
                        .doesNotContain("petclinic.security.enable=false");
                }
            }
        }
    }

    private static List<String> settings(String fileName) throws IOException {
        return Files.readAllLines(MAIN_RESOURCES.resolve(fileName)).stream()
            .map(String::trim).filter(line -> !line.startsWith("#")).toList();
    }

    private static HttpResponse<String> get(ConfigurableApplicationContext context, String path) throws Exception {
        String port = context.getEnvironment().getRequiredProperty("local.server.port");
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/petclinic" + path))
            .header("Accept", "application/json").GET().build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }
}
