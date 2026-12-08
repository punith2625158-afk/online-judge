package dev.onlinejudge;

import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PublicReleaseGuard {
 public PublicReleaseGuard(@Value("${judge.public.mode:false}") boolean publicMode,
    @Value("${judge.execution.enabled:false}") boolean execution,
    @Value("${judge.public.release-approved:false}") boolean approved,
    @Value("${server.servlet.session.cookie.secure:false}") boolean secureCookies,
    @Value("${judge.public.origin:}") String origin,
    @Value("${judge.worker.key:}") String key) {
  validate(publicMode,execution,approved,secureCookies,origin,key);
 }
 static void validate(boolean publicMode,boolean execution,boolean approved,boolean secureCookies,String origin,String key){
  if(!publicMode)return;
  if(!secureCookies)throw new IllegalStateException("Public mode requires Secure cookies");
  URI url;
  try{url=URI.create(origin);}catch(IllegalArgumentException e){throw new IllegalStateException("Invalid public origin",e);}
  if(!"https".equals(url.getScheme())||url.getHost()==null||url.getUserInfo()!=null||url.getQuery()!=null||url.getFragment()!=null||!url.getPath().isEmpty())
   throw new IllegalStateException("Public origin must be an HTTPS origin without a path");
  if(execution&&(!approved||!key.matches("[a-fA-F0-9]{64,128}")))
   throw new IllegalStateException("Public execution requires external release approval and a random hex worker secret");
 }
}
