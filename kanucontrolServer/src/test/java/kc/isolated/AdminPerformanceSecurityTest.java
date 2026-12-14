package kc.isolated;
import com.kcserver.core.diagnostics.admin.*;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class AdminPerformanceSecurityTest {
 @Configuration @EnableMethodSecurity(proxyTargetClass=true) static class Config {
  @Bean AdminPerformanceService performance(){return mock(AdminPerformanceService.class);}
  @Bean PerformanceHistoryService history(){return mock(PerformanceHistoryService.class);}
  @Bean AdminPerformanceController controller(AdminPerformanceService p,PerformanceHistoryService h){return new AdminPerformanceController(p,h);}
 }
 @Test void allEndpointsRequireAdmin(){try(var ctx=new AnnotationConfigApplicationContext(Config.class)){
  var c=ctx.getBean(AdminPerformanceController.class);
  for(String role:List.of("ADMIN","KJFP","VERMIETUNG","USER","HOMEPAGE_INTEGRATION")){
   SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("local-test","unused",List.of(new SimpleGrantedAuthority("ROLE_"+role))));
   List<org.junit.jupiter.api.function.Executable> calls=List.of(()->c.status(),()->c.probe(),()->c.ping(),()->c.prepare(),()->c.setup(new AdminPerformanceController.Setup(1)),()->c.save(new AdminPerformanceController.Save(AdminPerformanceService.Scenario.NAME)),()->c.runs(0),()->c.run(UUID.randomUUID()),()->c.store(new PerformanceHistoryService.SaveRequest("tenant","ERROR",List.of())));
   for(var call:calls)if(role.equals("ADMIN"))assertDoesNotThrow(call);else assertThrows(AccessDeniedException.class,call);
  }
 }finally{SecurityContextHolder.clearContext();}}
}
