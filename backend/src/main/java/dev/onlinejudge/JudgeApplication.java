package dev.onlinejudge;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
public class JudgeApplication {
 public static void main(String[] args){ SpringApplication.run(JudgeApplication.class,args); }
}