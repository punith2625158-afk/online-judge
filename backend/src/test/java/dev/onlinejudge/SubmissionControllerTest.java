package dev.onlinejudge;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class SubmissionControllerTest {
 @Test void acceptsWithoutExecuting(){var c=new SubmissionController();var s=c.submit(new SubmissionController.Request("sum","java","class Main {}"));assertEquals("NOT_EVALUATED",s.status());assertEquals(s,c.get(s.id()));}
 @Test void rejectsUnknownProblem(){var c=new SubmissionController();assertThrows(ResponseStatusException.class,()->c.submit(new SubmissionController.Request("unknown","java","x")));}
 @Test void rejectsOversizedSource(){var c=new SubmissionController();assertThrows(ResponseStatusException.class,()->c.submit(new SubmissionController.Request("sum","java","x".repeat(16001))));}
}