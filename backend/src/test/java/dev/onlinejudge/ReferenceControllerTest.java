package dev.onlinejudge;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.web.server.ResponseStatusException;

class ReferenceControllerTest {
 private final ReferenceController controller=new ReferenceController();
 private String run(String id,String input){return controller.reference(new ReferenceController.Request(id,input)).output();}
 @Test void sumAvoidsOverflow(){assertEquals("4294967294",run("sum","2147483647 2147483647"));}
 @Test void negativeSum(){assertEquals("-4294967296",run("sum","-2147483648 -2147483648"));}
 @Test void reversePreservesSpaces(){assertEquals(" cba ",run("reverse"," abc "));}
 @Test void emptyReverse(){assertEquals("",run("reverse",""));}
 @Test void palindrome(){assertEquals("YES",run("palindrome","radar\r\n"));assertEquals("NO",run("palindrome","java"));}
 @Test void rejectsInvalidInput(){
  for(var request:new ReferenceController.Request[]{new ReferenceController.Request("sum","2147483648 1"),new ReferenceController.Request("sum","1 2 3"),new ReferenceController.Request("reverse","a\nb"),new ReferenceController.Request("palindrome","ABC"),new ReferenceController.Request("unknown","abc"),new ReferenceController.Request("reverse","a".repeat(2049))}){
   assertThrows(ResponseStatusException.class,()->controller.reference(request));
  }
 }
}
