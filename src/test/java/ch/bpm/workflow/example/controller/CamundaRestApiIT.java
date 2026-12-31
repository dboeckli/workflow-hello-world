package ch.bpm.workflow.example.controller;

import ch.bpm.workflow.example.util.ComposeTestSupport;
import lombok.extern.slf4j.Slf4j;
import org.camunda.bpm.engine.ProcessEngine;
import org.camunda.bpm.engine.test.Deployment;
import org.json.JSONArray;
import org.json.JSONException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.ComposeContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.camunda.bpm.engine.test.assertions.bpmn.AbstractAssertions.init;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = { "camunda.bpm.job-execution.enabled=false",
        "camunda.bpm.client.disable-auto-fetching=true", "spring.datasource.generate-unique-name=true",
        "spring.datasource.hikari.jdbc-url=jdbc:h2:mem:CamundaRestApiIT;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE" })
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@ActiveProfiles(value = "local")
@Deployment(resources = "process.bpmn")
@Slf4j
class CamundaRestApiIT {

    @Container
    static final ComposeContainer COMPOSE_CONTAINER = ComposeTestSupport.composeContainer(CamundaRestApiIT.class)
        .withServices(ComposeTestSupport.LDAP_SERVICE)
        .withExposedService(ComposeTestSupport.LDAP_SERVICE, ComposeTestSupport.LDAP_PORT, Wait.forHealthcheck());

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        ComposeTestSupport.registerLdapProperties(registry, COMPOSE_CONTAINER);
    }

    @LocalServerPort
    private int port;

    @Value("${server.servlet.context-path:}")
    private String contextPath;

    @Autowired
    private RestClient.Builder restClientBuilder;

    private RestClient restClient;

    @Autowired
    ProcessEngine processEngine;

    @BeforeEach
    void setUp() {
        restClient = restClientBuilder.build();
        init(processEngine);
        log.info("### ProcessEngine started: {}", processEngine.getName());
    }

    @Test
    void getEngineInfo() throws JSONException {
        ResponseEntity<String> response = restClient.get()
            .uri("http://localhost:" + port + contextPath + "/engine-rest/engine")
            .retrieve()
            .toEntity(String.class);

        log.info("######### Engine info: {}", response.getBody());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        JSONArray jsonArray = new JSONArray(response.getBody());
        String expectedEngineName = processEngine.getName();
        boolean expectedEngineFound = false;
        for (int i = 0; i < jsonArray.length(); i++) {
            String engineName = jsonArray.getJSONObject(i).getString("name");
            if (engineName.equals(expectedEngineName)) {
                expectedEngineFound = true;
                break;
            }

        }
        assertThat("Expected engine name not found: " + expectedEngineName, expectedEngineFound, is(true));
    }

}
