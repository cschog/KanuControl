package com.kcserver.vermietung.service;
import com.kcserver.core.config.SchemaMultiTenantConnectionProvider;
import com.kcserver.core.tenancy.*;
import com.kcserver.vermietung.config.UmsatzHibernateConfiguration;
import com.kcserver.vermietung.entity.UmsatzEinstellung;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.hibernate.engine.jdbc.connections.spi.MultiTenantConnectionProvider;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.*;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import javax.sql.DataSource;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class UmsatzHibernateTest {
 @Configuration @Import(UmsatzHibernateConfiguration.class) static class Config {
  @Bean DataSource ds()throws Exception{
   var ds=new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=PostgreSQL;DB_CLOSE_DELAY=-1","sa","");
   try(var c=ds.getConnection()){
    c.createStatement().execute("CREATE SCHEMA \"kanu\"");
    for(String schema:List.of("club_a","club_b")){
     c.createStatement().execute("CREATE SCHEMA \""+schema+"\"");c.setSchema(schema);
     c.createStatement().execute("CREATE TABLE umsatz_einstellung(id INT PRIMARY KEY,gelb DECIMAL(12,2),rot DECIMAL(12,2),maximum DECIMAL(12,2),warnmails BOOLEAN,empfaenger VARCHAR(2000),cc VARCHAR(2000),version BIGINT)");
     c.createStatement().execute("INSERT INTO umsatz_einstellung VALUES(1,19000,22000,25000,false,'','',0)");
    }
   }
   return ds;
  }
  @Bean UmsatzHintergrund warn(){return mock(UmsatzHintergrund.class);}
  @Bean LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource ds){
   var f=new LocalContainerEntityManagerFactoryBean();f.setDataSource(ds);f.setJpaVendorAdapter(new HibernateJpaVendorAdapter());f.setManagedTypes(PersistenceManagedTypes.of(UmsatzEinstellung.class.getName()));
   // Same explicitly built EMF/multi-tenant provider as production, rather than Boot's auto configuration.
   f.setJpaPropertyMap(Map.of("hibernate.multi_tenant_connection_provider",new SchemaMultiTenantConnectionProvider(ds),"hibernate.tenant_identifier_resolver",new CurrentTenantIdentifierResolver<String>(){
    public String resolveCurrentTenantIdentifier(){return TenantContext.getCurrentTenant()==null?"KANU":TenantContext.getCurrentTenant();}
    public boolean validateExistingCurrentSessions(){return true;}
   }));return f;
  }
  @Bean PlatformTransactionManager tm(EntityManagerFactory emf){return new JpaTransactionManager(emf);}
 }
 @Test void echteHibernateAenderungNachCommitUndRollbackMitGetrenntenMandanten(){
  try(var ctx=new AnnotationConfigApplicationContext(Config.class)){
   var tx=new TransactionTemplate(ctx.getBean(PlatformTransactionManager.class));var em=SharedEntityManagerCreator.createSharedEntityManager(ctx.getBean(EntityManagerFactory.class));var warn=ctx.getBean(UmsatzHintergrund.class);
   TenantContext.setCurrentTenant("club_a");

   tx.executeWithoutResult(s->em.find(UmsatzEinstellung.class,1).setGelb(new BigDecimal("18000")));
   verify(warn).vormerken(eq("club_a"),contains("UmsatzEinstellung #1"));clearInvocations(warn);
   tx.executeWithoutResult(s->{em.find(UmsatzEinstellung.class,1).setGelb(new BigDecimal("17000"));em.flush();s.setRollbackOnly();});verifyNoInteractions(warn);
   assertEquals(0,tx.execute(s->em.find(UmsatzEinstellung.class,1).getGelb()).compareTo(new BigDecimal("18000")));
   TenantContext.setCurrentTenant("club_b");assertEquals(0,tx.execute(s->em.find(UmsatzEinstellung.class,1).getGelb()).compareTo(new BigDecimal("19000")));
   verifyNoInteractions(warn);
  }finally{TenantContext.clear();}
 }
}
