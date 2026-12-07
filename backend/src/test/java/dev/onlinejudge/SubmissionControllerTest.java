package dev.onlinejudge;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest @AutoConfigureMockMvc
class SubmissionControllerTest {
 @Autowired MockMvc mvc;
 @Autowired ObjectMapper json;
 @Test void acceptsAndRetrievesMetadata() throws Exception {
 var res=mvc.perform(post("/api/submissions").contentType("application/json").content(json.writeValueAsString(new SubmissionController.Request("sum","java","class Main {}")))).andExpect(status().isAccepted()).andExpect(jsonPath("$.status").value("NOT_EVALUATED")).andReturn();
 var id=json.readTree(res.getResponse().getContentAsString()).get("id").asText();
 mvc.perform(get("/api/submissions/"+id)).andExpect(status().isOk()).andExpect(jsonPath("$.problemId").value("sum")).andExpect(jsonPath("$.source").doesNotExist());
 }
 @Test void rejectsUnknownProblem() throws Exception {reject(new SubmissionController.Request("unknown","java","x"));}
 @Test void rejectsOversizedSource() throws Exception {reject(new SubmissionController.Request("sum","java","x".repeat(16001)));}
 @Test void rejectsLanguage() throws Exception {reject(new SubmissionController.Request("sum","python","x"));}
 @Test void rejectsBlankSource() throws Exception {reject(new SubmissionController.Request("sum","java"," "));}
 @Test void missingSubmission() throws Exception {mvc.perform(get("/api/submissions/00000000-0000-0000-0000-000000000000")).andExpect(status().isNotFound());}
 private void reject(SubmissionController.Request req) throws Exception {mvc.perform(post("/api/submissions").contentType("application/json").content(json.writeValueAsString(req))).andExpect(status().isBadRequest());}
}