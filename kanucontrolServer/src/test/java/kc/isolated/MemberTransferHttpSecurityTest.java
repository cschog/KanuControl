package kc.isolated;

import com.kcserver.core.config.SecurityConfig;
import com.kcserver.core.membertransfer.*;
import com.kcserver.core.tenancy.TenantFilter;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.cors.*;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import java.util.List;
import static com.kcserver.core.membertransfer.MemberTransferDTOs.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MemberTransferHttpSecurityTest {
    @Configuration @EnableWebSecurity @EnableWebMvc @Import(SecurityConfig.class)
    static class Config {
        @Bean com.kcserver.vermietung.ical.PublicAirbnbTenantFilter feed(){return new com.kcserver.vermietung.ical.PublicAirbnbTenantFilter(mock(com.kcserver.vermietung.ical.AirbnbExportRegistry.class));}
        @Bean JwtDecoder decoder(){return mock(JwtDecoder.class);}
        @Bean TenantFilter tenantFilter(){return (r,s,c)->c.doFilter(r,s);}
        @Bean CorsConfigurationSource corsConfigurationSource(){return r->new CorsConfiguration();}
        @Bean MemberTransferService service(){return mock(MemberTransferService.class);}
        @Bean MemberImportAuditService audit(){return mock(MemberImportAuditService.class);}
        @Bean MemberTransferController controller(MemberTransferService s,MemberImportAuditService a){return new MemberTransferController(s,a,new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules().disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS));}
    }
    AnnotationConfigWebApplicationContext context; MockMvc mvc; MemberTransferService service;
    @BeforeEach void setup(){context=new AnnotationConfigWebApplicationContext();context.setServletContext(new MockServletContext());context.register(Config.class);context.refresh();mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();service=context.getBean(MemberTransferService.class);when(service.exportPeople(List.of(1L))).thenReturn(new Document(MemberTransferService.FORMAT,1,List.of()));}
    @AfterEach void close(){context.close();}
    @ParameterizedTest @ValueSource(strings={"ADMIN","KJFP","FAHRTEN","USER","VERMIETUNG","HOMEPAGE_INTEGRATION"})
    void exportPreviewExecuteAndEventsUseExistingRoleModel(String role)throws Exception {
        boolean allowed=List.of("ADMIN","KJFP","FAHRTEN").contains(role);var auth=jwt().authorities(new SimpleGrantedAuthority("ROLE_"+role));int status=allowed?200:403;
        var export=mvc.perform(post("/api/mitglieder-json/export").with(auth).contentType("application/json").content("[1]")).andExpect(status().is(status));
        if(allowed)export.andExpect(content().contentType("application/json")).andExpect(header().string("Content-Disposition","attachment; filename=personen-export.json")).andExpect(jsonPath("$.version").value(1));
        mvc.perform(get("/api/mitglieder-json/veranstaltungen").with(auth)).andExpect(status().is(status));
        mvc.perform(post("/api/mitglieder-json/preview").with(auth).contentType("application/json").content("{}")).andExpect(status().is(status));
        mvc.perform(post("/api/mitglieder-json/execute").with(auth).contentType("application/json").content("{\"previewId\":\"test\"}")).andExpect(status().is(status));
        if(!allowed)verifyNoInteractions(service);
    }
    @ParameterizedTest @ValueSource(strings={"BASIC","FULL"})
    void exportScopeRemovesBankAndPhoneFieldsButAlwaysKeepsEfz(String scope)throws Exception {
        var person=new com.kcserver.core.dto.person.PersonSaveDTO();person.setVorname("Anna");person.setName("Muster");
        person.setTelefon("0123456789");person.setTelefonFestnetz("02403123456");person.setBankName("Testbank");person.setIban("DE02120300000000202051");person.setBic("BYLADEM1001");person.setEfz(java.time.LocalDate.of(2026,1,2));
        when(service.exportPeople(List.of(1L))).thenReturn(new Document(MemberTransferService.FORMAT,1,List.of(new Input(person,List.of(),false,null))));
        var result=mvc.perform(post("/api/mitglieder-json/export").param("scope",scope)
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_KJFP"))).contentType("application/json").content("[1]"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.personen[0].person.efz").value("2026-01-02"))
                .andExpect(jsonPath("$.personen[0].person.vorname").value("Anna"));
        if(scope.equals("BASIC")) result.andExpect(jsonPath("$.personen[0].person.bankName").doesNotExist())
                .andExpect(jsonPath("$.personen[0].person.iban").doesNotExist()).andExpect(jsonPath("$.personen[0].person.bic").doesNotExist())
                .andExpect(jsonPath("$.personen[0].person.telefon").doesNotExist()).andExpect(jsonPath("$.personen[0].person.telefonFestnetz").doesNotExist());
        else result.andExpect(jsonPath("$.personen[0].person.bankName").value("Testbank"))
                .andExpect(jsonPath("$.personen[0].person.iban").value(person.getIban())).andExpect(jsonPath("$.personen[0].person.bic").value(person.getBic()))
                .andExpect(jsonPath("$.personen[0].person.telefon").value(person.getTelefon())).andExpect(jsonPath("$.personen[0].person.telefonFestnetz").value(person.getTelefonFestnetz()));
    }
    @Test void unknownExportScopeIsRejected()throws Exception {
        mvc.perform(post("/api/mitglieder-json/export").param("scope","UNKNOWN")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_KJFP"))).contentType("application/json").content("[1]"))
                .andExpect(status().isBadRequest());verifyNoInteractions(service);
    }
    @Test void authenticationRequired()throws Exception {mvc.perform(post("/api/mitglieder-json/export").contentType("application/json").content("[1]")).andExpect(status().isUnauthorized());verifyNoInteractions(service);}
}
