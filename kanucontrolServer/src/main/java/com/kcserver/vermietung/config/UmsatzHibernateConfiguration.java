package com.kcserver.vermietung.config;
import com.kcserver.vermietung.service.UmsatzHintergrund;
import org.hibernate.boot.Metadata;
import org.hibernate.boot.spi.BootstrapContext;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.event.service.spi.EventListenerRegistry;
import org.hibernate.event.spi.EventType;
import org.hibernate.integrator.spi.Integrator;
import org.hibernate.jpa.boot.spi.IntegratorProvider;
import org.hibernate.service.spi.SessionFactoryServiceRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.*;
import java.util.*;
@Configuration
public class UmsatzHibernateConfiguration {
 @Bean(name="umsatzExecutor") org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor umsatzExecutor(){
  var executor=new org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor();
  executor.setCorePoolSize(1);executor.setMaxPoolSize(1);executor.setQueueCapacity(256);
  executor.setThreadNamePrefix("umsatz-");executor.setWaitForTasksToCompleteOnShutdown(true);executor.setAwaitTerminationSeconds(60);
  return executor;
 }

 @Bean static org.springframework.beans.factory.config.BeanPostProcessor umsatzEvents(ObjectProvider<UmsatzHintergrund> service){
  return new org.springframework.beans.factory.config.BeanPostProcessor(){
   @Override public Object postProcessBeforeInitialization(Object bean,String name){
    // Production defines its own EMF, bypassing Boot's HibernatePropertiesCustomizers.
    if(bean instanceof org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean factory){
     install(factory.getJpaPropertyMap());
    }
    return bean;
   }
   private void install(java.util.Map<String,Object> properties){
   var previous=(IntegratorProvider)properties.get("hibernate.integrator_provider");
   properties.put("hibernate.integrator_provider",(IntegratorProvider)()->{
    List<Integrator> all=new ArrayList<>();if(previous!=null)all.addAll(previous.getIntegrators());
    all.add(new Integrator(){
     @Override public void integrate(Metadata metadata,BootstrapContext context,SessionFactoryImplementor factory){
      var registry=factory.getServiceRegistry().getService(EventListenerRegistry.class);var listener=new UmsatzAenderungsListener(service);
      registry.appendListeners(EventType.POST_INSERT,listener);registry.appendListeners(EventType.POST_UPDATE,listener);registry.appendListeners(EventType.POST_DELETE,listener);
      registry.appendListeners(EventType.POST_COLLECTION_RECREATE,listener);registry.appendListeners(EventType.POST_COLLECTION_UPDATE,listener);registry.appendListeners(EventType.POST_COLLECTION_REMOVE,listener);
     }
     @Override public void disintegrate(SessionFactoryImplementor factory,SessionFactoryServiceRegistry registry){}
    });return all;
   });
   }
  };
 }
}
