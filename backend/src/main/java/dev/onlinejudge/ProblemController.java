package dev.onlinejudge;
import java.util.List;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/problems")
public class ProblemController {
 public record Problem(String id,String title,String difficulty,String topic,String statement,String exampleInput,String exampleOutput,String hint,String complexity){}
 private static final List<Problem> CATALOG=List.of(
 new Problem("sum","Sum of two integers","Easy","Math","Read two signed 32-bit integers and print their sum as a long.","7 -2","5","Use long arithmetic to avoid integer overflow.","O(1) time"),
 new Problem("reverse","Reverse a string","Easy","Strings","Read one line of ASCII text and print it in reverse order.","hello","olleh","Reverse characters without dropping spaces.","O(n) time"),
 new Problem("palindrome","Palindrome","Easy","Strings","Read one lowercase ASCII word. Print YES if it reads the same backwards, otherwise NO.","radar","YES","Compare characters from both ends.","O(n) time"),
 new Problem("maximum","Maximum element","Easy","Arrays","Read 1 to 100 signed 32-bit integers separated by whitespace. Print the largest.","-4 9 2","9","Scan once, keeping the largest value seen.","O(n) time, O(1) extra space"),
 new Problem("distinct","Distinct count","Easy","Hash sets","Read 1 to 100 signed 32-bit integers. Print the number of distinct values.","1 2 2 3","3","Insert each value into a set and return its size.","O(n) expected time, O(n) space"),
 new Problem("gcd","Greatest common divisor","Easy","Math","Read two nonnegative 32-bit integers, not both zero. Print their greatest common divisor.","48 18","6","Repeatedly replace (a,b) with (b,a mod b) until b is zero.","O(log min(a,b)) time"),
 new Problem("prime","Prime number","Easy","Math","Read one integer from 0 to 1,000,000. Print YES if prime, otherwise NO.","29","YES","Check divisors up to the square root; reject values below two.","O(sqrt(n)) time"),
 new Problem("brackets","Valid brackets","Medium","Stacks","Read a string containing only ()[]{} characters, possibly empty. Print YES if correctly nested, otherwise NO.","{[()]}","YES","Push opening brackets; each closing bracket must match the stack top.","O(n) time, O(n) space"),
 new Problem("maxsubarray","Maximum subarray","Medium","Dynamic programming","Read 1 to 100 signed 32-bit integers. Print the largest sum of a nonempty contiguous subarray as a long.","-2 1 -3 4 -1 2 1 -5 4","6","Kadane's algorithm: either extend the previous segment or start a new one.","O(n) time, O(1) extra space"),
 new Problem("binarysearch","Binary search","Medium","Search","Read a target followed by 1 to 100 sorted signed 32-bit integers. Print the first zero-based index of the target, or -1.","3 1 2 3 3 5","2","Use lower-bound binary search, then check equality.","O(log n) search time"),
 new Problem("lis","Longest increasing subsequence","Hard","Dynamic programming","Read 1 to 100 signed 32-bit integers. Print the length of the longest strictly increasing subsequence.","10 9 2 5 3 7 101 18","4","Maintain the smallest possible tail for each subsequence length; replace by lower bound.","O(n log n) time, O(n) space"),
 new Problem("editdistance","Edit distance","Hard","Dynamic programming","Read two lowercase ASCII words separated by whitespace, each 1 to 100 letters. Print the minimum insertions, deletions and substitutions to transform the first into the second.","kitten sitting","3","Use a DP table over prefixes, with insertion, deletion and substitution transitions.","O(mn) time, O(mn) space")
 );
 @GetMapping public List<Problem> problems(){return CATALOG;}
 public static boolean contains(String id){return id!=null&&CATALOG.stream().anyMatch(p->p.id().equals(id));}
}
