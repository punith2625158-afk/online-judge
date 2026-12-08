package dev.onlinejudge;
import java.util.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/v2")
public class JudgeController {
 private final JdbcTemplate db;
 private final boolean enabled;
 private final String key;
 private final boolean publicMode;
 private final java.util.concurrent.atomic.AtomicLong lastWorkerContact=new java.util.concurrent.atomic.AtomicLong(Long.MIN_VALUE);
 private final SecureRandom random=new SecureRandom();
 private static final Set<String> PROBLEMS=Set.of("sum","reverse","palindrome");
 private static final int MAX_USER_HISTORY=1000, MAX_TOTAL_HISTORY=10000;
 private static final Set<String> VERDICTS=Set.of("ACCEPTED","WRONG_ANSWER","COMPILE_ERROR","RUNTIME_ERROR","TIME_LIMIT_EXCEEDED","OUTPUT_LIMIT_EXCEEDED","JUDGE_ERROR");
 public JudgeController(JdbcTemplate db,@Value("${judge.execution.enabled:false}") boolean enabled,@Value("${judge.worker.key:}") String key,@Value("${judge.public.mode:false}") boolean publicMode){this.db=db;this.enabled=enabled;this.key=key;this.publicMode=publicMode;if(enabled&&key.length()<32)throw new IllegalStateException("Worker key too short");}
 public record Credentials(String username,String password){}
 public record Login(String username,String csrf,boolean executionEnabled){}
 public record Submit(String problemId,String source){}
 public record Job(UUID id,String problemId,String status,int passed,int total){}
 public record Claim(UUID id,String problemId,String source,UUID claimToken){}
 public record Result(UUID claimToken,String verdict,int passed,int total){}
 public record Score(String username,int solved){}
 private ResponseStatusException err(HttpStatus status){return new ResponseStatusException(status);}
 private byte[] bytes(int n){byte[] b=new byte[n];random.nextBytes(b);return b;}
 private String hash(String password,byte[] salt){
  PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),salt,600000,256);
  try{return Base64.getEncoder().encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded());}catch(GeneralSecurityException e){throw new IllegalStateException(e);}finally{spec.clearPassword();}
 }
 private boolean eq(String a,String b){return a!=null&&b!=null&&MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8),b.getBytes(StandardCharsets.UTF_8));}
 private String validate(Credentials c){if(c==null||c.username()==null||!c.username().matches("[A-Za-z0-9_]{3,32}")||c.password()==null||c.password().length()<12||c.password().length()>128)throw err(HttpStatus.BAD_REQUEST);return c.username().toLowerCase(Locale.ROOT);}
 private Login session(HttpServletRequest r,String u){var old=r.getSession(false);if(old!=null)old.invalidate();var s=r.getSession(true);String csrf=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes(32));s.setAttribute("user",u);s.setAttribute("csrf",csrf);return new Login(u,csrf,enabled);}
 @PostMapping(value="/register",consumes="application/json") @ResponseStatus(HttpStatus.CREATED)
 public synchronized Login register(@RequestBody Credentials c,HttpServletRequest r){String u=validate(c);if(publicMode&&db.queryForObject("SELECT COUNT(*) FROM judge_users",Integer.class)>=10000)throw err(HttpStatus.TOO_MANY_REQUESTS);byte[] salt=bytes(16);try{db.update("INSERT INTO judge_users VALUES(?,?,?)",u,Base64.getEncoder().encodeToString(salt),hash(c.password(),salt));}catch(DuplicateKeyException e){throw err(HttpStatus.CONFLICT);}return session(r,u);}
 @PostMapping(value="/login",consumes="application/json")
 public Login login(@RequestBody Credentials c,HttpServletRequest r){String u=validate(c);var rows=db.query("SELECT salt,password_hash FROM judge_users WHERE username=?",(rs,n)->new String[]{rs.getString(1),rs.getString(2)},u);String actual=hash(c.password(),rows.isEmpty()?new byte[16]:Base64.getDecoder().decode(rows.getFirst()[0]));if(rows.isEmpty()||!eq(actual,rows.getFirst()[1]))throw err(HttpStatus.UNAUTHORIZED);return session(r,u);}
 private String user(HttpServletRequest r,boolean write){var s=r.getSession(false);if(s==null||s.getAttribute("user")==null)throw err(HttpStatus.UNAUTHORIZED);if(write&&!eq((String)s.getAttribute("csrf"),r.getHeader("X-CSRF-Token")))throw err(HttpStatus.FORBIDDEN);return (String)s.getAttribute("user");}
 @GetMapping("/capabilities") public Map<String,Boolean> capabilities(){return Map.of("executionEnabled",enabled,"workerAvailable",enabled&&(!publicMode||workerAvailable()));}
 @GetMapping("/session") public Login current(HttpServletRequest r){return new Login(user(r,false),(String)r.getSession(false).getAttribute("csrf"),enabled);}
 @PostMapping("/logout") @ResponseStatus(HttpStatus.NO_CONTENT) public void logout(HttpServletRequest r){user(r,true);r.getSession(false).invalidate();}
 @PostMapping(value="/jobs",consumes="application/json") @ResponseStatus(HttpStatus.ACCEPTED)
 public synchronized Job submit(@RequestBody Submit body,HttpServletRequest r){
  String u=user(r,true);if(body==null||!PROBLEMS.contains(Objects.toString(body.problemId(),""))||body.source()==null||body.source().isBlank()||body.source().length()>16000||body.source().indexOf(0)>=0||!StandardCharsets.UTF_8.newEncoder().canEncode(body.source()))throw err(HttpStatus.BAD_REQUEST);
  if(!enabled||(publicMode&&!workerAvailable()))throw err(HttpStatus.SERVICE_UNAVAILABLE);
  expireExhausted(Timestamp.from(Instant.now()));
  if(publicMode&&db.queryForObject("SELECT COUNT(*) FROM judge_jobs WHERE username=? AND created_at>=?",Integer.class,u,Timestamp.from(Instant.now().minusSeconds(86400)))>=50)throw err(HttpStatus.TOO_MANY_REQUESTS);
  if(db.queryForObject("SELECT COUNT(*) FROM judge_jobs WHERE username=?",Integer.class,u)>=MAX_USER_HISTORY||db.queryForObject("SELECT COUNT(*) FROM judge_jobs",Integer.class)>=MAX_TOTAL_HISTORY)throw err(HttpStatus.TOO_MANY_REQUESTS);
  if(db.queryForObject("SELECT COUNT(*) FROM judge_jobs WHERE username=? AND status IN ('QUEUED','RUNNING')",Integer.class,u)>=5||db.queryForObject("SELECT COUNT(*) FROM judge_jobs WHERE status IN ('QUEUED','RUNNING')",Integer.class)>=100)throw err(HttpStatus.TOO_MANY_REQUESTS);
  UUID id=UUID.randomUUID();db.update("INSERT INTO judge_jobs(id,username,problem_id,source,status) VALUES(?,?,?,?,?)",id,u,body.problemId(),body.source(),"QUEUED");return new Job(id,body.problemId(),"QUEUED",0,5);
 }
 private Job row(java.sql.ResultSet rs,int n)throws java.sql.SQLException{return new Job(rs.getObject("id",UUID.class),rs.getString("problem_id"),rs.getString("status"),rs.getInt("passed"),rs.getInt("total"));}
 @GetMapping("/jobs") public List<Job> jobs(HttpServletRequest r){return db.query("SELECT id,problem_id,status,passed,total FROM judge_jobs WHERE username=? ORDER BY created_at DESC,id DESC LIMIT 50",this::row,user(r,false));}
 @GetMapping("/jobs/{id}") public Job job(@PathVariable UUID id,HttpServletRequest r){return db.query("SELECT id,problem_id,status,passed,total FROM judge_jobs WHERE id=? AND username=?",this::row,id,user(r,false)).stream().findFirst().orElseThrow(()->err(HttpStatus.NOT_FOUND));}
 @GetMapping("/leaderboard") public List<Score> scores(HttpServletRequest r){user(r,false);return db.query("SELECT username,COUNT(DISTINCT problem_id) AS solved FROM judge_jobs WHERE status='ACCEPTED' GROUP BY username ORDER BY solved DESC,username LIMIT 50",(rs,n)->new Score(rs.getString(1),rs.getInt(2)));}
 private boolean workerAvailable(){
  long last=lastWorkerContact.get();
  return last!=Long.MIN_VALUE && System.nanoTime()-last<300_000_000_000L;
 }
 private void worker(HttpServletRequest r){if(!enabled||!eq("Bearer "+key,r.getHeader("Authorization"))||(publicMode&&!"runsc".equals(r.getHeader("X-Judge-Runtime"))))throw err(HttpStatus.UNAUTHORIZED);}
 private void expireExhausted(Timestamp now){
  db.update("UPDATE judge_jobs SET status='JUDGE_ERROR',source=NULL,claim_token=NULL,lease_until=NULL WHERE status='QUEUED' AND created_at<?",Timestamp.from(now.toInstant().minusSeconds(900)));
  db.update("UPDATE judge_jobs SET status='JUDGE_ERROR',source=NULL,claim_token=NULL,lease_until=NULL WHERE status='RUNNING' AND lease_until<? AND attempts>=3",now);
 }
 @PostMapping("/worker/claim") public synchronized ResponseEntity<Claim> claim(HttpServletRequest r){
  worker(r);lastWorkerContact.set(System.nanoTime());Timestamp now=Timestamp.from(Instant.now());
  expireExhausted(now);
  var ids=db.query("SELECT id FROM judge_jobs WHERE status='QUEUED' OR (status='RUNNING' AND lease_until<? AND attempts<3) ORDER BY created_at,id LIMIT 1",(rs,n)->rs.getObject(1,UUID.class),now);
  if(ids.isEmpty())return ResponseEntity.noContent().build();UUID id=ids.getFirst(),token=UUID.randomUUID();
  if(db.update("UPDATE judge_jobs SET status='RUNNING',claim_token=?,lease_until=?,attempts=attempts+1 WHERE id=? AND (status='QUEUED' OR (status='RUNNING' AND lease_until<? AND attempts<3))",token,Timestamp.from(Instant.now().plusSeconds(300)),id,now)!=1)return ResponseEntity.noContent().build();
  return ResponseEntity.ok(db.queryForObject("SELECT problem_id,source FROM judge_jobs WHERE id=?",(rs,n)->new Claim(id,rs.getString("problem_id"),rs.getString("source"),token),id));
 }
 @PostMapping(value="/worker/jobs/{id}/result",consumes="application/json") @ResponseStatus(HttpStatus.NO_CONTENT)
 public void result(@PathVariable UUID id,@RequestBody Result res,HttpServletRequest r){
  worker(r);if(res==null||res.claimToken()==null||!VERDICTS.contains(Objects.toString(res.verdict(),""))||res.total()!=5||res.passed()<0||res.passed()>5||("ACCEPTED".equals(res.verdict())!=(res.passed()==5)))throw err(HttpStatus.BAD_REQUEST);
  if(db.update("UPDATE judge_jobs SET status=?,passed=?,total=?,source=NULL,claim_token=NULL,lease_until=NULL WHERE id=? AND status='RUNNING' AND claim_token=? AND lease_until>=?",res.verdict(),res.passed(),res.total(),id,res.claimToken(),Timestamp.from(Instant.now()))!=1)throw err(HttpStatus.CONFLICT);
  lastWorkerContact.set(System.nanoTime());
 }
}