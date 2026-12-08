package dev.onlinejudge;
import java.io.IOException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.filter.OncePerRequestFilter;
@Component
public class LocalSecurityFilter extends OncePerRequestFilter {
 @Value("${judge.public.mode:false}") private boolean publicMode;
 @Value("${judge.public.origin:}") private String origin;
 private long window=System.nanoTime();
 private int attempts=0;
 private synchronized boolean allowAuth(){
  long now=System.nanoTime();if(now-window>=60_000_000_000L){window=now;attempts=0;}
  return ++attempts<=30;
 }
 @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)throws ServletException,IOException{
  res.setHeader("X-Content-Type-Options","nosniff");
  res.setHeader("X-Frame-Options","DENY");
  res.setHeader("Referrer-Policy","no-referrer");
  res.setHeader("Content-Security-Policy","default-src 'self'; script-src 'self'; style-src 'self'; object-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'");
  if(req.getRequestURI().startsWith("/api/"))res.setHeader("Cache-Control","no-store");
  String requestPath=req.getRequestURI().substring(req.getContextPath().length());
  if(publicMode){
   res.setHeader("Strict-Transport-Security","max-age=31536000");
   if(requestPath.startsWith("/api/submissions")){res.sendError(404);return;}
   if("POST".equals(req.getMethod())&&requestPath.startsWith("/api/v2/")&&!requestPath.startsWith("/api/v2/worker/")&&!origin.equals(req.getHeader("Origin"))){res.sendError(403);return;}
  }
  if("POST".equals(req.getMethod())){
   if(req.getContentLengthLong()>100_000){res.sendError(413);return;}
   if(req.getContentLengthLong()<0 && req.getContentType()!=null && req.getContentType().startsWith("application/json")){res.sendError(411);return;}
   String path=req.getRequestURI().substring(req.getContextPath().length());
   if(path.equals("/api/v2/login")||path.equals("/api/v2/register")){
    String site=req.getHeader("Sec-Fetch-Site");
    if("cross-site".equals(site)){res.sendError(403);return;}
    if(!allowAuth()){res.setHeader("Retry-After","60");res.sendError(429);return;}
   }
  }
  chain.doFilter(req,res);
 }
}
