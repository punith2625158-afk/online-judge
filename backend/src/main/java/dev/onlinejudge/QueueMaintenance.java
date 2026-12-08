package dev.onlinejudge;

import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class QueueMaintenance {
 private final JdbcTemplate db;
 public QueueMaintenance(JdbcTemplate db){this.db=db;}
 @Scheduled(fixedDelayString="${judge.maintenance.interval-ms:60000}",initialDelayString="${judge.maintenance.interval-ms:60000}")
 public void sweep(){expire(Instant.now());}
 void expire(Instant now){
  db.update("UPDATE judge_jobs SET status='JUDGE_ERROR',source=NULL,claim_token=NULL,lease_until=NULL WHERE status='QUEUED' AND created_at<?",Timestamp.from(now.minusSeconds(900)));
  db.update("UPDATE judge_jobs SET status='JUDGE_ERROR',source=NULL,claim_token=NULL,lease_until=NULL WHERE status='RUNNING' AND lease_until<? AND attempts>=3",Timestamp.from(now));
 }
}
