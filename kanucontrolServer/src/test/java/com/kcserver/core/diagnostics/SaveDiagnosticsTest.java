package com.kcserver.core.diagnostics;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.mock.web.*;
import javax.sql.DataSource;
import java.sql.*;
import static org.assertj.core.api.Assertions.*;

class SaveDiagnosticsTest {
    @AfterEach void cleanup() { SaveTrace.clear(); RequestTiming.clear(); }
    private ApplicationContextRunner context() {
        return new ApplicationContextRunner().withUserConfiguration(SaveDiagnosticsConfiguration.class)
            .withBean(ObjectMapper.class, ObjectMapper::new);
    }
    @Test void onlyExplicitEnvironmentAndPropertyEnableDiagnostics() {
        context().withPropertyValues("kc.performance.enabled=true").run(c -> assertThat(c).doesNotHaveBean("saveDiagnosticsFilter"));
        context().withPropertyValues("spring.profiles.active=test").run(c -> assertThat(c).doesNotHaveBean("saveDiagnosticsFilter"));
        context().withPropertyValues("spring.profiles.active=test,prod", "kc.performance.enabled=true").run(c -> assertThat(c).hasBean("saveDiagnosticsFilter"));
        context().withPropertyValues("spring.profiles.active=test", "kc.performance.enabled=true").run(c -> assertThat(c).hasBean("saveDiagnosticsFilter"));
    }
    @Test void completeRequestTimingHeadersAndCleanupPreserveResponse() throws Exception {
        var filter=new SaveDiagnosticsConfiguration().comparisonRequestTimings(new ObjectMapper().enable(com.fasterxml.jackson.databind.SerializationFeature.INDENT_OUTPUT)).getFilter();
        var request=new MockHttpServletRequest("GET","/api/admin/performance/probe");
        request.addHeader("X-KC-Measure","a5fe0f09-1234-1234-1234-123456789012");
        var response=new MockHttpServletResponse();
        filter.doFilter(request,response,(r,s)->{RequestTiming.measure("audit-register",()->42);s.getWriter().write("original response");});
        assertThat(response.getContentAsString()).isEqualTo("original response");
        assertThat(response.getHeader("X-KC-Request-Metrics")).doesNotContain("\n","\r");
        var timings=new ObjectMapper().readTree(response.getHeader("X-KC-Request-Metrics"));
        assertThat(timings.has("server-total")).isTrue();assertThat(timings.has("audit-register")).isTrue();
        assertThat(RequestTiming.active()).isFalse();
        var failed=new MockHttpServletRequest("POST","/api/admin/performance/save");failed.addHeader("X-KC-Measure","a5fe0f09-1234-1234-1234-123456789012");
        assertThatThrownBy(()->filter.doFilter(failed,new MockHttpServletResponse(),(r,s)->{throw new jakarta.servlet.ServletException("local");})).isInstanceOf(jakarta.servlet.ServletException.class);
        assertThat(RequestTiming.active()).isFalse();
        var unmeasured=new MockHttpServletRequest("GET","/api/personen");unmeasured.addHeader("X-KC-Measure","a5fe0f09-1234-1234-1234-123456789012");
        filter.doFilter(unmeasured,new MockHttpServletResponse(),(r,s)->assertThat(RequestTiming.active()).isFalse());
    }
    @Test void unavailableMetricSerializationCannotBreakTheResponse() throws Exception {
        var broken=org.mockito.Mockito.mock(ObjectMapper.class);
        var filter=new SaveDiagnosticsConfiguration().comparisonRequestTimings(broken).getFilter();
        var request=new MockHttpServletRequest("GET","/api/admin/performance/probe");request.addHeader("X-KC-Measure","a5fe0f09-1234-1234-1234-123456789012");
        var response=new MockHttpServletResponse();filter.doFilter(request,response,(r,s)->s.getWriter().write("ok"));
        assertThat(response.getContentAsString()).isEqualTo("ok");assertThat(RequestTiming.active()).isFalse();
    }
    @Test void jwtMeasurementDelegatesWithoutChangingValidationOrErrors() {
        var processor=SaveDiagnosticsConfiguration.saveDiagnosticsPostProcessor();
        var jwt=org.springframework.security.oauth2.jwt.Jwt.withTokenValue("local-test").header("alg","none").claim("sub","test").build();
        org.springframework.security.oauth2.jwt.JwtDecoder decoder=token->jwt;
        var wrapped=(org.springframework.security.oauth2.jwt.JwtDecoder)processor.postProcessAfterInitialization(decoder,"jwtDecoder");
        RequestTiming.begin();assertThat(wrapped.decode("test")).isSameAs(jwt);assertThat(RequestTiming.snapshot()).containsKey("jwt-decode");
        var failure=new org.springframework.security.oauth2.jwt.JwtException("invalid local token");
        org.springframework.security.oauth2.jwt.JwtDecoder bad=token->{throw failure;};
        var invalid=(org.springframework.security.oauth2.jwt.JwtDecoder)processor.postProcessAfterInitialization(bad,"jwtDecoder");
        assertThatThrownBy(()->invalid.decode("test")).isSameAs(failure);
    }

    @Test void rateLimitAndCorrelationIdAreBounded() {
        var limiter = new SaveDiagnosticsConfiguration.LogLimit(2);
        assertThat(limiter.allow()).isTrue(); assertThat(limiter.allow()).isTrue(); assertThat(limiter.allow()).isFalse();
        var request = new MockHttpServletRequest("GET", "/api/veranstaltungen");
        request.addHeader("X-KC-Action-Id", "unsafe-id");
        assertThat(SaveDiagnosticsConfiguration.actionId(request)).isNull();
    }
    @Test void jdbcMeasuresExecutionAndCommitWithoutChangingSchemaOrExceptions() throws Exception {
        DataSource raw = new DriverManagerDataSource("jdbc:h2:mem:trace;DB_CLOSE_DELAY=-1", "sa", "");
        try (Connection c = raw.getConnection(); Statement s = c.createStatement()) {
            s.execute("CREATE SCHEMA IF NOT EXISTS A"); s.execute("CREATE SCHEMA IF NOT EXISTS B");
            s.execute("CREATE TABLE IF NOT EXISTS A.EVENT(ID INT)"); s.execute("CREATE TABLE IF NOT EXISTS B.EVENT(ID INT)");
        }
        var source = new SaveDiagnosticsConfiguration.TimedDataSource(raw);
        var manager = new DataSourceTransactionManager(source);
        manager.addListener(new SaveDiagnosticsConfiguration.TransactionTimings());
        SaveTrace trace = SaveTrace.begin("local");RequestTiming.begin();
        new TransactionTemplate(manager).executeWithoutResult(status -> {
            var c = org.springframework.jdbc.datasource.DataSourceUtils.getConnection(source);
            try {
                c.setSchema("A");
                try (var s = c.prepareStatement("INSERT INTO EVENT VALUES (?)")) { s.setInt(1, 42); s.executeUpdate(); }
                c.setSchema("B");
                try (var s = c.createStatement(); var rows = s.executeQuery("SELECT COUNT(*) FROM EVENT")) {
                    rows.next(); assertThat(rows.getInt(1)).isZero();
                }
                assertThatThrownBy(() -> c.createStatement().executeQuery("SELECT * FROM MISSING")).isInstanceOf(SQLException.class);
                c.setSchema("PUBLIC");
            } catch (SQLException e) { throw new RuntimeException(e); }
        });
        assertThat(RequestTiming.snapshot().get("jdbc-execute")[0]).isEqualTo(3);
        assertThat(RequestTiming.snapshot().get("jdbc-commit")[0]).isEqualTo(1);
        assertThat(trace.timings().get("jdbc-execute")[0]).isEqualTo(3);
        assertThat(trace.timings().get("jdbc-commit")[0]).isEqualTo(1);
        assertThat(trace.timings().get("transaction")[0]).isEqualTo(1);
        assertThat(trace.timings().keySet()).noneMatch(k -> k.contains("INSERT") || k.contains("EVENT"));
        SaveTrace.clear(); assertThat(SaveTrace.measure("off", () -> 9)).isEqualTo(9);
    }
    @Test void filterLimitsRoutesAndAlwaysClearsThreadLocal() throws Exception {
        var config = new SaveDiagnosticsConfiguration();
        var filter = config.saveDiagnosticsFilter(new ObjectMapper(), new org.springframework.mock.env.MockEnvironment()).getFilter();
        var request = new MockHttpServletRequest("GET", "/api/veranstaltungen/42");
        filter.doFilter(request, new MockHttpServletResponse(), (r, s) -> assertThat(SaveTrace.current()).isNull());
        request = new MockHttpServletRequest("PUT", "/api/veranstaltungen/42"); request.addHeader("X-KC-Action-Id", "a5fe0f09-1234-1234-1234-123456789012");
        final var measured = request;
        assertThatThrownBy(() -> filter.doFilter(measured, new MockHttpServletResponse(), (r, s) -> {
            assertThat(SaveTrace.current()).isNotNull(); throw new jakarta.servlet.ServletException("test");
        })).isInstanceOf(jakarta.servlet.ServletException.class);
        assertThat(SaveTrace.current()).isNull();
    }
}
