package dev.onlinejudge;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PublicReleaseGuardTest {
 @Test void localModeCannotBindPublicly(){
  assertThrows(IllegalStateException.class,()->PublicReleaseGuard.validateBinding(false,"0.0.0.0"));
  assertDoesNotThrow(()->PublicReleaseGuard.validateBinding(false,"127.0.0.1"));
  assertDoesNotThrow(()->PublicReleaseGuard.validateBinding(true,"0.0.0.0"));
 }
 private final String key="a".repeat(64);
 @Test void localModeUnchanged(){assertDoesNotThrow(()->PublicReleaseGuard.validate(false,true,false,false,"",""));}
 @Test void publicRequiresSecureCookies(){assertThrows(IllegalStateException.class,()->PublicReleaseGuard.validate(true,false,false,false,"https://judge.example.org",key));}
 @Test void publicRejectsHttp(){assertThrows(IllegalStateException.class,()->PublicReleaseGuard.validate(true,false,false,true,"http://judge.example.org",key));}
 @Test void rejectsUnapprovedExecution(){assertThrows(IllegalStateException.class,()->PublicReleaseGuard.validate(true,true,false,true,"https://judge.example.org",key));}
 @Test void rejectsWeakWorkerSecret(){assertThrows(IllegalStateException.class,()->PublicReleaseGuard.validate(true,true,true,true,"https://judge.example.org","weak"));}
 @Test void acceptsDisabledPublicMode(){assertDoesNotThrow(()->PublicReleaseGuard.validate(true,false,false,true,"https://judge.example.org",""));}
 @Test void acceptsApprovedConfiguration(){assertDoesNotThrow(()->PublicReleaseGuard.validate(true,true,true,true,"https://judge.example.org",key));}
}
