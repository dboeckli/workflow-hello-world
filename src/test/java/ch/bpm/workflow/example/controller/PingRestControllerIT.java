package ch.bpm.workflow.example.controller;

import ch.bpm.workflow.example.util.ComposeTestSupport;
import com.google.gson.Gson;
import org.camunda.bpm.engine.test.Deployment;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.info.BuildProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.ComposeContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = { "camunda.bpm.job-execution.enabled=false",
        "camunda.bpm.client.disable-auto-fetching=true", "spring.datasource.generate-unique-name=true",
        "spring.datasource.hikari.jdbc-url=jdbc:h2:mem:PingRestControllerIT;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE" })
@Deployment(resources = "process.bpmn")
@ActiveProfiles(value = "local")
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class PingRestControllerIT {

    @Container
    static final ComposeContainer COMPOSE_CONTAINER = ComposeTestSupport.composeContainer(PingRestControllerIT.class)
        .withServices(ComposeTestSupport.LDAP_SERVICE)
        .withExposedService(ComposeTestSupport.LDAP_SERVICE, ComposeTestSupport.LDAP_PORT, Wait.forHealthcheck());

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        ComposeTestSupport.registerLdapProperties(registry, COMPOSE_CONTAINER);
    }

    @Autowired
    BuildProperties buildProperties;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void testGetInfo() throws Exception {
        this.mockMvc.perform(get("/restapi/ping").with(httpBasic("camunda-admin", "camunda-admin-password")))
            .andExpect(status().isOk())
            .andExpect(content().json(new Gson().toJson(createResponse())));
    }

    @Test
    void testGetInfoWithoutCredentials() throws Exception {
        this.mockMvc.perform(get("/restapi/ping")).andExpect(status().isUnauthorized());
    }

    @Test
    void testGetInfoWithWrongPassword() throws Exception {
        this.mockMvc.perform(get("/restapi/ping").with(httpBasic("camunda-admin", "wrong-password-here")))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @Disabled("currently disabled. role base authentication is not implemented yet")
    void testGetInfoNotAllowed() throws Exception {
        this.mockMvc.perform(get("/restapi/ping").with(httpBasic("user01", "user01-password")))
            .andExpect(status().isForbidden());
    }

    private PingRestController.PingResponse createResponse() {
        return PingRestController.PingResponse.builder()
            .mavenGroupdId(buildProperties.getGroup())
            .mavenArtifactId(buildProperties.getArtifact())
            .version(buildProperties.getVersion())
            .vendor(buildProperties.get("javaVendor"))
            .mavenTimeStamp(buildProperties.getTime().toString())
            .mavenUser(buildProperties.get("mavenUser"))
            .javaVersion(buildProperties.get("javaVersion"))
            .gitCommitId(buildProperties.get("commit-id"))
            .build();
    }

}
