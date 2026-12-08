package dev.onlinejudge;

import java.time.Instant;
import java.sql.Timestamp;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class QueueMaintenanceTest {
 @Autowired JdbcTemplate db;
 @Autowired QueueMaintenance maintenance;
 @Test void expiresAbandonedJobsWithoutWorkerPolling(){
  String user="m"+UUID.randomUUID().toString().replace("-","").substring(0,12);
  UUID stale=UUID.randomUUID(),fresh=UUID.randomUUID(),exhausted=UUID.randomUUID();
  Instant now=Instant.now();
  db.update("INSERT INTO judge_users VALUES(?,?,?)",user,"salt","hash");
  try{
   for(UUID id:new UUID[]{stale,fresh}){
    db.update("INSERT INTO judge_jobs(id,username,problem_id,source,status,created_at) VALUES(?,?,?,?,?,?)",id,user,"sum","test","QUEUED",Timestamp.from(id.equals(stale)?now.minusSeconds(901):now));
   }
   db.update("INSERT INTO judge_jobs(id,username,problem_id,source,status,lease_until,attempts) VALUES(?,?,?,?,?,?,?)",exhausted,user,"sum","test","RUNNING",Timestamp.from(now.minusSeconds(60)),3);
   maintenance.expire(now);
   for(UUID id:new UUID[]{stale,exhausted}){
    assertEquals("JUDGE_ERROR",db.queryForObject("SELECT status FROM judge_jobs WHERE id=?",String.class,id));
    assertNull(db.queryForObject("SELECT source FROM judge_jobs WHERE id=?",String.class,id));
   }
   assertEquals("QUEUED",db.queryForObject("SELECT status FROM judge_jobs WHERE id=?",String.class,fresh));
  }finally{db.update("DELETE FROM judge_jobs WHERE username=?",user);db.update("DELETE FROM judge_users WHERE username=?",user);}
 }
}
