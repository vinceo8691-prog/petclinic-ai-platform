package org.springframework.samples.petclinic.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Token minting is a risk: anything that can sign a token the API accepts can act as an administrator. The test key,
 * the test issuer and the test app client exist in test sources only. These checks read the main sources and resources
 * (what a deployed build contains) and fail if any of them leaks in. Maven runs tests from the module directory.
 */
class TestSecretsAbsentFromMainTest {

    private static final Path MAIN_SOURCES = Path.of("src/main/java");
    private static final Path MAIN_RESOURCES = Path.of("src/main/resources");

    private static List<Path> filesUnder(Path directory) throws IOException {
        try (Stream<Path> paths = Files.walk(directory)) {
            return paths.filter(Files::isRegularFile).toList();
        }
    }

    @Test
    void mainResourcesNeverConfigureTheTestIssuerOrTheTestClient() throws IOException {
        for (Path file : filesUnder(MAIN_RESOURCES)) {
            if (file.toString().endsWith(".properties") || file.toString().endsWith(".yml")) {
                String content = Files.readString(file, java.nio.charset.StandardCharsets.ISO_8859_1);
                assertThat(content).as(file.toString()).doesNotContain(TestTokens.ISSUER)
                    .doesNotContain(TestTokens.SPA_CLIENT).doesNotContain(TestTokens.AGENT_CLIENT);
            }
        }
    }

    @Test
    void mainSourcesContainNoTokenSigningFacility() throws IOException {
        for (Path file : filesUnder(MAIN_SOURCES)) {
            String content = Files.readString(file);
            assertThat(content).as(file.toString()).doesNotContain("NimbusJwtEncoder").doesNotContain("JwtEncoder")
                .doesNotContain("withPublicKey").doesNotContain(TestTokens.ISSUER);
        }
    }

    @Test
    void theMainConfigurationAcceptsNoTokenWhenNoIssuerIsConfigured() throws IOException {
        List<String> lines = Files.readAllLines(MAIN_RESOURCES.resolve("application.properties")).stream()
            .map(String::trim).toList();
        assertThat(lines).contains("petclinic.security.issuer-uri=", "petclinic.security.spa-client-id=");
    }
}
