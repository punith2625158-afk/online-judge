package dev.onlinejudge;
import java.util.List;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/problems")
public class ProblemController {
 public record Problem(String id,String title,String difficulty,String statement){}
 @GetMapping public List<Problem> problems(){return List.of(new Problem("sum","Sum of two integers","Easy","Read two integers and print their sum."),new Problem("reverse","Reverse a string","Easy","Read one line and print it in reverse order."));}
}