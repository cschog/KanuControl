package kc.isolated;
import com.kcserver.vermietung.controller.UmsatzController;
import com.kcserver.vermietung.service.UmsatzService;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class UmsatzSecurityTest {
 @Configuration @EnableMethodSecurity(proxyTargetClass=true) static class Config {
  @Bean UmsatzService service(){return mock(UmsatzService.class);}
  @Bean UmsatzController controller(UmsatzService s){return new UmsatzController(s);}
 }
 @Test void nurAdminKonfiguriertUndVermietungLiest(){try(var ctx=new AnnotationConfigApplicationContext(Config.class)){
  var c=ctx.getBean(UmsatzController.class);
  for(String role:List.of("ADMIN","VERMIETUNG","USER","HOMEPAGE_INTEGRATION")){
   SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("test","unused",List.of(new SimpleGrantedAuthority("ROLE_"+role))));
   if(List.of("ADMIN","VERMIETUNG").contains(role))assertDoesNotThrow(()->c.get(2026));else assertThrows(AccessDeniedException.class,()->c.get(2026));
   if(role.equals("ADMIN"))assertDoesNotThrow(()->{c.config();});else assertThrows(AccessDeniedException.class,()->{c.config();});
  }
 }finally{SecurityContextHolder.clearContext();}}
}
