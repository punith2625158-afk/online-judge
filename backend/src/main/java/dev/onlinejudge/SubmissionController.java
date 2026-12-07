package dev.onlinejudge;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
@RestController
@RequestMapping("/api/submissions")
public class SubmissionController {
 public record Request(String problemId,String language,String source){}
 public record Submission(UUID id,String problemId,String language,String status){}
 private final JdbcTemplate db;
 public SubmissionController(JdbcTemplate db){this.db=db;}
 @PostMapping @ResponseStatus(HttpStatus.ACCEPTED)
 public synchronized Submission submit(@RequestBody Request request){
 if(request==null || !Set.of("sum","reverse","palindrome").contains(Objects.toString(request.problemId(),"")) || !"java".equals(request.language()) || request.source()==null || request.source().isBlank() || request.source().length()>16000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid submission");
 if(db.queryForObject("SELECT COUNT(*) FROM submissions",Integer.class)>=1000)throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
 var s=new Submission(UUID.randomUUID(),request.problemId(),request.language(),"NOT_EVALUATED");
 // No untrusted source execution. Store metadata only until a secure runner exists.
 db.update("INSERT INTO submissions(id,problem_id,language,status) VALUES (?,?,?,?)",s.id(),s.problemId(),s.language(),s.status());
 return s;
 }
 @GetMapping("/{id}") public Submission get(@PathVariable UUID id){
 return db.query("SELECT id,problem_id,language,status FROM submissions WHERE id=?",(r,n)->new Submission(r.getObject("id",UUID.class),r.getString("problem_id"),r.getString("language"),r.getString("status")),id).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
 }
}