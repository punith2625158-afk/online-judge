package dev.onlinejudge;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
@RestController
@RequestMapping("/api/submissions")
public class SubmissionController {
 public record Request(String problemId,String language,String source){}
 public record Submission(UUID id,String problemId,String language,String status){}
 private final Map<UUID,Submission> submissions=new ConcurrentHashMap<>();
 @PostMapping @ResponseStatus(HttpStatus.ACCEPTED)
 public Submission submit(@RequestBody Request request){
 if(request==null || !Set.of("sum","reverse").contains(Objects.toString(request.problemId(),"")) || !"java".equals(request.language()) || request.source()==null || request.source().isBlank() || request.source().length()>16000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid submission");
 // Execution intentionally disabled; no source is executed or persisted.
 if(submissions.size()>=1000) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Prototype capacity reached");
 var submission=new Submission(UUID.randomUUID(),request.problemId(),request.language(),"NOT_EVALUATED");
 submissions.put(submission.id(),submission); return submission;
 }
 @GetMapping("/{id}") public Submission get(@PathVariable UUID id){var s=submissions.get(id);if(s==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND);return s;}
}