package org.springframework.samples.petclinic.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.samples.petclinic.service.VetService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** A secret that is logged is a secret that leaked: run each kind of request at debug level and search every log line. */
@SpringBootTest
@WebAppConfiguration
@Import({TestJwtConfiguration.class, AgentTestConfiguration.class})
class LogLeakageTests {

    private static final TestTokens TOKENS = TestJwtConfiguration.TOKENS;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @MockitoBean
    private VetService vetService;

    @Test
    void noTokenAppearsInAnyLogLineEvenAtDebugLevel() throws Exception {
        Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        Level previousLevel = root.getLevel();
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        root.addAppender(appender);
        root.setLevel(Level.DEBUG);
        try {
            MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(this.webApplicationContext)
                .apply(springSecurity()).build();
            String validToken = TOKENS.employeeToken(List.of("VET_ADMIN"));
            String deniedToken = TOKENS.employeeToken(List.of("OWNER_ADMIN"));
            String expiredToken = TOKENS.employeeToken(List.of("ADMIN"), Map.of(
                "iat", Instant.now().minusSeconds(900), "exp", Instant.now().minusSeconds(600)));
            String forgedToken = TOKENS.signedByOtherKey(List.of("ADMIN"));
            // every kind of event: allowed, denied, expired, forged, malformed, and no credential at all
            for (String token : List.of(validToken, deniedToken, expiredToken, forgedToken, "not-a-token")) {
                mockMvc.perform(get("/api/vets").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
            }
            mockMvc.perform(get("/api/vets"));
            // the agent: a usable grant, an operation it may not perform, and a handle that matches nothing
            String handle = AgentTestConfiguration.GRANTS.insertActive(Set.of("ROLE_VET_ADMIN"),
                Set.of(AgentTestConfiguration.LIST_VETS));
            String agentToken = TOKENS.agentToken();
            for (var request : List.of(get("/api/vets").header("X-Agent-Grant", handle),
                delete("/api/vets/1").header("X-Agent-Grant", handle),
                get("/api/vets").header("X-Agent-Grant", "pcg_forged"))) {
                mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + agentToken));
            }

            List<String> lines = appender.list.stream()
                .map(event -> event.getLoggerName() + " | " + event.getFormattedMessage()
                    + (event.getThrowableProxy() == null ? "" : " | " + event.getThrowableProxy().getMessage()))
                .toList();
            assertThat(lines).as("the test must actually have captured log lines").isNotEmpty();
            assertThat(lines.stream().anyMatch(line -> line.contains("Access denied for")))
                .as("the denied request is logged with its principal").isTrue();
            Map<String, String> secrets = Map.of(
                "the grant handle", handle,
                "a handle prefix", "pcg_",
                "the agent token", agentToken,
                "the valid token", validToken,
                "the denied token", deniedToken,
                "the expired token", expiredToken,
                "the forged token", forgedToken,
                "any JWT header", "eyJ");
            secrets.forEach((label, secret) -> assertThat(lines.stream().filter(line -> line.contains(secret)).toList())
                .as("log lines containing " + label).isEmpty());
        } finally {
            root.detachAppender(appender);
            root.setLevel(previousLevel);
        }
    }
}
