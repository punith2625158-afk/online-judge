package dev.onlinejudge;

import java.util.Locale;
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
   default -> throw invalid();
  };
  return new Output(output,"REFERENCE_ONLY");
 }
 private String sum(String input){
  String[] values=input.trim().split("\\s+");
  if(values.length!=2||!values[0].matches("[+-]?[0-9]+")||!values[1].matches("[+-]?[0-9]+"))throw invalid();
  try{return Long.toString((long)Integer.parseInt(values[0])+Integer.parseInt(values[1]));}
  catch(NumberFormatException e){throw invalid();}
 }
 private ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST);}
}
