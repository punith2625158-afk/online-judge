package dev.onlinejudge;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest(properties={"judge.execution.enabled=true","judge.worker.key=local-ci-worker-key-at-least-32-characters"}) @AutoConfigureMockMvc
class QueueRecoveryTest {
 @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate db;
 private static final String KEY="Bearer local-ci-worker-key-at-least-32-characters";
 @Test void expiredClaimsAreReassignedThenExhausted() throws Exception {
  String user="u"+UUID.randomUUID().toString().replace("-","").substring(0,12);
  UUID id=UUID.randomUUID(), stale=UUID.randomUUID();
  db.update("INSERT INTO judge_users VALUES(?,?,?)",user,"salt","hash");
  try {
   db.update("INSERT INTO judge_jobs(id,username,problem_id,source,status,claim_token,lease_until,attempts) VALUES(?,?,?,?,?,?,?,?)",id,user,"sum","class Main {}","RUNNING",stale,Timestamp.from(Instant.now().minusSeconds(60)),2);
   var r=mvc.perform(post("/api/v2/worker/claim").header("Authorization",KEY)).andExpect(status().isOk()).andReturn();
   var claim=json.readTree(r.getResponse().getContentAsString());
   assertEquals(id.toString(),claim.get("id").asText());
   assertNotEquals(stale.toString(),claim.get("claimToken").asText());
   mvc.perform(post("/api/v2/worker/jobs/"+id+"/result").header("Authorization",KEY).contentType("application/json").content(json.writeValueAsString(new JudgeController.Result(stale,"ACCEPTED",5,5)))).andExpect(status().isConflict());
   db.update("UPDATE judge_jobs SET lease_until=? WHERE id=?",Timestamp.from(Instant.now().minusSeconds(60)),id);
   mvc.perform(post("/api/v2/worker/claim").header("Authorization",KEY)).andExpect(status().isNoContent());
   assertEquals("JUDGE_ERROR",db.queryForObject("SELECT status FROM judge_jobs WHERE id=?",String.class,id));
   assertNull(db.queryForObject("SELECT source FROM judge_jobs WHERE id=?",String.class,id));
  } finally {db.update("DELETE FROM judge_jobs WHERE id=?",id);db.update("DELETE FROM judge_users WHERE username=?",user);}
 }
 @Test void rejectsNulBeforeDatabaseInsert() throws Exception {
  String user="u"+UUID.randomUUID().toString().replace("-","").substring(0,12);
  var r=mvc.perform(post("/api/v2/register").contentType("application/json").content(json.writeValueAsString(new JudgeController.Credentials(user,"test-password-123")))).andExpect(status().isCreated()).andReturn();
  try {
   var session=(MockHttpSession)r.getRequest().getSession(false);
   String csrf=json.readTree(r.getResponse().getContentAsString()).get("csrf").asText();
   mvc.perform(post("/api/v2/jobs").session(session).header("X-CSRF-Token",csrf).contentType("application/json").content(json.writeValueAsString(new JudgeController.Submit("sum","class "+(char)0+"Main {}")))).andExpect(status().isBadRequest());
   assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM judge_jobs WHERE username=?",Integer.class,user));
  } finally {db.update("DELETE FROM judge_jobs WHERE username=?",user);db.update("DELETE FROM judge_users WHERE username=?",user);}
 }
}
