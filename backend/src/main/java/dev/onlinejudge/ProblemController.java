package dev.onlinejudge;
import java.util.List;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/problems")
public class ProblemController {
 public record Problem(String id,String title,String difficulty,String statement,String exampleInput,String exampleOutput){}
 @GetMapping public List<Problem> problems(){return List.of(
 new Problem("sum","Sum of two integers","Easy","Read two signed 32-bit integers and print their sum as a long.","7 -2","5"),
 new Problem("reverse","Reverse a string","Easy","Read one line of ASCII text and print it in reverse order.","hello","olleh"),
 new Problem("palindrome","Palindrome","Easy","Read one lowercase ASCII word. Print YES if it reads the same backwards, otherwise NO.","radar","YES"));}
}