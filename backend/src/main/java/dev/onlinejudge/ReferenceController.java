package dev.onlinejudge;

import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Fixed reference algorithms only. Never accepts or executes submitted source. */
@RestController
@RequestMapping("/api/reference")
public class ReferenceController {
 public record Request(String problemId,String input){}
 public record Output(String output,String mode){}
 @PostMapping(consumes="application/json")
 public Output reference(@RequestBody Request request){
  if(request==null||request.problemId()==null||request.input()==null||request.input().length()>2048)
   throw invalid();
  String input=request.input();
  if(input.endsWith("\r\n"))input=input.substring(0,input.length()-2);
  else if(input.endsWith("\n"))input=input.substring(0,input.length()-1);
  if(!input.chars().allMatch(c->c>=32&&c<=126||c==9))throw invalid();
  String output=switch(request.problemId()){
   case "sum" -> sum(input);
   case "reverse" -> new StringBuilder(input).reverse().toString();
   case "palindrome" -> {
    if(!input.matches("[a-z]+"))throw invalid();
    yield input.contentEquals(new StringBuilder(input).reverse())?"YES":"NO";
   }
   case "maximum" -> Integer.toString(Arrays.stream(numbers(input,1,100)).max().orElseThrow());
   case "distinct" -> Long.toString(Arrays.stream(numbers(input,1,100)).distinct().count());
   case "gcd" -> {
    int[] v=numbers(input,2,2);int a=v[0],b=v[1];
    if(a<0||b<0||(a==0&&b==0))throw invalid();
    while(b!=0){int t=a%b;a=b;b=t;}yield Integer.toString(a);
   }
   case "prime" -> {
    int n=numbers(input,1,1)[0];if(n<0||n>1000000)throw invalid();
    boolean prime=n>=2;for(int d=2;prime&&d*d<=n;d++)if(n%d==0)prime=false;
    yield prime?"YES":"NO";
   }
   case "brackets" -> brackets(input)?"YES":"NO";
   case "maxsubarray" -> {
    int[] v=numbers(input,1,100);long end=v[0],best=end;
    for(int i=1;i<v.length;i++){end=Math.max(v[i],end+v[i]);best=Math.max(best,end);}yield Long.toString(best);
   }
   case "binarysearch" -> {
    int[] v=numbers(input,2,101);for(int i=2;i<v.length;i++)if(v[i]<v[i-1])throw invalid();
    int lo=1,hi=v.length;while(lo<hi){int m=(lo+hi)/2;if(v[m]<v[0])lo=m+1;else hi=m;}
    yield Integer.toString(lo<v.length&&v[lo]==v[0]?lo-1:-1);
   }
   case "lis" -> {
    int[] v=numbers(input,1,100),tails=new int[v.length];int size=0;
    for(int n:v){int lo=0,hi=size;while(lo<hi){int m=(lo+hi)/2;if(tails[m]<n)lo=m+1;else hi=m;}tails[lo]=n;if(lo==size)size++;}
    yield Integer.toString(size);
   }
   case "editdistance" -> {
    String[] words=input.trim().split("\\s+");if(words.length!=2||!words[0].matches("[a-z]{1,100}")||!words[1].matches("[a-z]{1,100}"))throw invalid();
    String a=words[0],b=words[1];int[][] dp=new int[a.length()+1][b.length()+1];
    for(int i=0;i<=a.length();i++)dp[i][0]=i;for(int j=0;j<=b.length();j++)dp[0][j]=j;
    for(int i=1;i<=a.length();i++)for(int j=1;j<=b.length();j++)dp[i][j]=Math.min(Math.min(dp[i-1][j]+1,dp[i][j-1]+1),dp[i-1][j-1]+(a.charAt(i-1)==b.charAt(j-1)?0:1));
    yield Integer.toString(dp[a.length()][b.length()]);
   }
   default -> throw invalid();
  };
  return new Output(output,"REFERENCE_ONLY");
 }
 private int[] numbers(String input,int min,int max){
  String[] tokens=input.trim().split("\\s+");if(tokens.length<min||tokens.length>max)throw invalid();
  try{return Arrays.stream(tokens).mapToInt(Integer::parseInt).toArray();}catch(NumberFormatException e){throw invalid();}
 }
 private boolean brackets(String input){
  if(!input.chars().allMatch(c->"()[]{}".indexOf(c)>=0))throw invalid();
  Deque<Character> stack=new ArrayDeque<>();
  for(char c:input.toCharArray()){
   int i="([{".indexOf(c);if(i>=0)stack.push(c);
   else if(stack.isEmpty()||stack.pop()!="([{".charAt(")]}".indexOf(c)))return false;
  }return stack.isEmpty();
 }
 private String sum(String input){
  String[] values=input.trim().split("\\s+");
  if(values.length!=2||!values[0].matches("[+-]?[0-9]+")||!values[1].matches("[+-]?[0-9]+"))throw invalid();
  try{return Long.toString((long)Integer.parseInt(values[0])+Integer.parseInt(values[1]));}
  catch(NumberFormatException e){throw invalid();}
 }
 private ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST);}
}
