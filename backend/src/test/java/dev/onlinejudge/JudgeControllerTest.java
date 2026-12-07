package dev.onlinejudge;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest(properties={"judge.execution.enabled=true","judge.worker.key=local-ci-worker-key-at-least-32-characters"}) @AutoConfigureMockMvc
class JudgeControllerTest {
 @Autowired MockMvc mvc; @Autowired ObjectMapper json;
 private static final String KEY="Bearer local-ci-worker-key-at-least-32-characters";
 @Test void lifecycleAndAccessControl() throws Exception {
  String user="u"+UUID.randomUUID().toString().replace("-","").substring(0,12);
  var reg=mvc.perform(post("/api/v2/register").contentType("application/json").content(json.writeValueAsString(new JudgeController.Credentials(user,"test-password-123")))).andExpect(status().isCreated()).andReturn();
  var session=(MockHttpSession)reg.getRequest().getSession(false);
  String csrf=json.readTree(reg.getResponse().getContentAsString()).get("csrf").asText();
  String body=json.writeValueAsString(new JudgeController.Submit("sum","class Main {}"));
  mvc.perform(post("/api/v2/jobs").contentType("application/json").content(body)).andExpect(status().isUnauthorized());
  mvc.perform(post("/api/v2/jobs").session(session).contentType("application/json").content(body)).andExpect(status().isForbidden());
  var submitted=mvc.perform(post("/api/v2/jobs").session(session).header("X-CSRF-Token",csrf).contentType("application/json").content(body)).andExpect(status().isAccepted()).andReturn();
  String id=json.readTree(submitted.getResponse().getContentAsString()).get("id").asText();
  mvc.perform(post("/api/v2/worker/claim")).andExpect(status().isUnauthorized());
  var claimed=mvc.perform(post("/api/v2/worker/claim").header("Authorization",KEY)).andExpect(status().isOk()).andReturn();
  String token=json.readTree(claimed.getResponse().getContentAsString()).get("claimToken").asText();
  String result=json.writeValueAsString(new JudgeController.Result(UUID.fromString(token),"ACCEPTED",5,5));
  mvc.perform(post("/api/v2/worker/jobs/"+id+"/result").header("Authorization",KEY).contentType("application/json").content(result)).andExpect(status().isNoContent());
  mvc.perform(post("/api/v2/worker/jobs/"+id+"/result").header("Authorization",KEY).contentType("application/json").content(result)).andExpect(status().isConflict());
  mvc.perform(get("/api/v2/jobs/"+id).session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACCEPTED")).andExpect(jsonPath("$.source").doesNotExist());
  mvc.perform(get("/api/v2/leaderboard").session(session)).andExpect(status().isOk()).andExpect(jsonPath("$[0].solved").value(1));
  mvc.perform(post("/api/v2/logout").session(session).header("X-CSRF-Token",csrf)).andExpect(status().isNoContent());
 }
}
