package dev.onlinejudge;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest(properties={"judge.public.mode=true","judge.public.origin=https://judge.example.org","server.servlet.session.cookie.secure=true","judge.public.release-approved=true","judge.execution.enabled=true","judge.worker.key=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"})
@AutoConfigureMockMvc
class PublicModeTest {
 @Autowired MockMvc mvc;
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
