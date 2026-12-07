package dev.onlinejudge;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpSession;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest(properties={"judge.execution.enabled=true","judge.worker.key=local-ci-worker-key-at-least-32-characters"}) @AutoConfigureMockMvc
class SecurityRegressionTest {
 @Autowired MockMvc mvc; @Autowired ObjectMapper json;
 @Test void headersAndCrossSiteRegistration() throws Exception {
  mvc.perform(get("/api/problems")).andExpect(status().isOk()).andExpect(header().string("X-Frame-Options","DENY")).andExpect(header().string("Cache-Control","no-store"));
  mvc.perform(post("/api/v2/register").header("Sec-Fetch-Site","cross-site").contentType("application/json").content("{}")).andExpect(status().isForbidden());
  mvc.perform(post("/api/v2/register").contentType("application/json").content("x".repeat(100001))).andExpect(status().isPayloadTooLarge());
 }
 @Test void privateJobsAndWorkerCredentials() throws Exception {
  var first=register();var second=register();var a=(MockHttpSession)first.getRequest().getSession(false);var b=(MockHttpSession)second.getRequest().getSession(false);
  String csrf=json.readTree(first.getResponse().getContentAsString()).get("csrf").asText();
  var response=mvc.perform(post("/api/v2/jobs").session(a).header("X-CSRF-Token",csrf).contentType("application/json").content("{\"problemId\":\"sum\",\"source\":\"class Main {}\"}")).andExpect(status().isAccepted()).andReturn();
  String id=json.readTree(response.getResponse().getContentAsString()).get("id").asText();
  mvc.perform(get("/api/v2/jobs/"+id).session(b)).andExpect(status().isNotFound());
  mvc.perform(post("/api/v2/worker/claim").header("Authorization","Bearer wrong")).andExpect(status().isUnauthorized());
  // Remove this test's queued job so other tests can claim deterministically.
  db.update("DELETE FROM judge_jobs WHERE id=?",UUID.fromString(id));
 }
 @Autowired org.springframework.jdbc.core.JdbcTemplate db;
 private org.springframework.test.web.servlet.MvcResult register()throws Exception{
  String user="u"+UUID.randomUUID().toString().replace("-","").substring(0,12);
  return mvc.perform(post("/api/v2/register").contentType("application/json").content(json.writeValueAsString(new JudgeController.Credentials(user,"test-password-123")))).andExpect(status().isCreated()).andReturn();
 }
}
