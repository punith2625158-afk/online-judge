package dev.onlinejudge;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest(properties={"judge.public.mode=true","judge.public.origin=https://judge.example.org","server.servlet.session.cookie.secure=true","judge.public.release-approved=true","judge.execution.enabled=true","judge.worker.key=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"})
@AutoConfigureMockMvc
class PublicModeTest {
 @Autowired MockMvc mvc;
 @Autowired org.springframework.jdbc.core.JdbcTemplate db;
 @Autowired tools.jackson.databind.json.JsonMapper json;
 @Test void refusesJobsUntilCompatibleWorkerContactsApi()throws Exception{
  String user="p"+java.util.UUID.randomUUID().toString().replace("-","").substring(0,12);
  var r=mvc.perform(post("/api/v2/register").header("Origin","https://judge.example.org").contentType("application/json").content(json.writeValueAsString(new JudgeController.Credentials(user,"test-password-123")))).andExpect(status().isCreated()).andReturn();
  try{
   var session=(org.springframework.mock.web.MockHttpSession)r.getRequest().getSession(false);
   String csrf=json.readTree(r.getResponse().getContentAsString()).get("csrf").asText();
   String body=json.writeValueAsString(new JudgeController.Submit("sum","class Main {}"));
   mvc.perform(post("/api/v2/jobs").header("Origin","https://judge.example.org").session(session).header("X-CSRF-Token",csrf).contentType("application/json").content(body)).andExpect(status().isServiceUnavailable());
   mvc.perform(post("/api/v2/worker/claim").header("Authorization","Bearer 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef").header("X-Judge-Runtime","runsc")).andExpect(status().isNoContent());
   mvc.perform(post("/api/v2/jobs").header("Origin","https://judge.example.org").session(session).header("X-CSRF-Token",csrf).contentType("application/json").content(body)).andExpect(status().isAccepted());
  }finally{db.update("DELETE FROM judge_jobs WHERE username=?",user);db.update("DELETE FROM judge_users WHERE username=?",user);}
 }
 @Test void rejectsLegacyAndUntrustedOrigin()throws Exception{
  mvc.perform(get("/api/submissions/00000000-0000-0000-0000-000000000000")).andExpect(status().isNotFound());
  mvc.perform(post("/api/v2/register").contentType("application/json").content("{}")).andExpect(status().isForbidden());
  mvc.perform(post("/api/v2/register").header("Origin","https://evil.example.org").contentType("application/json").content("{}")).andExpect(status().isForbidden());
  mvc.perform(post("/api/v2/register").header("Origin","https://judge.example.org").contentType("application/json").content("{}")).andExpect(status().isBadRequest());
 }
 @Test void rejectsOrdinaryRuntime()throws Exception{
  mvc.perform(post("/api/v2/worker/claim").header("Authorization","Bearer 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef").header("X-Judge-Runtime","runc")).andExpect(status().isUnauthorized());
 }
}
