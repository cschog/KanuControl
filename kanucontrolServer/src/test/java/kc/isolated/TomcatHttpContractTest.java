package kc.isolated;

import com.kcserver.core.config.SecurityConfig;
import com.kcserver.core.tenancy.*;
import com.kcserver.vermietung.ical.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.annotation.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.cors.*;
import org.springframework.web.multipart.MultipartFile;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Real embedded servlet container; no production database or Keycloak connection. */
class TomcatHttpContractTest {
    @Configuration
    @EnableAutoConfiguration(exclude = {
            org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration.class,
            org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration.class,
            org.springframework.boot.autoconfigure.liquibase.LiquibaseAutoConfiguration.class})
    @Import(SecurityConfig.class)
    static class Config {
        @Bean Probe probe() { return new Probe(); }
        @Bean JwtDecoder decoder() {
            JwtDecoder decoder = mock(JwtDecoder.class);
            when(decoder.decode("valid")).thenReturn(Jwt.withTokenValue("valid").header("alg", "RS256")
                    .subject("user").claim("tenant", "club_a").build());
            when(decoder.decode("invalid")).thenThrow(new BadJwtException("invalid signature"));
            return decoder;
        }
        @Bean TenantSchemaService schemas() { return mock(TenantSchemaService.class); }
        @Bean TenantFilter tenants(TenantSchemaService schemas) { return new JwtTenantFilter(schemas); }
        @Bean FilterRegistrationBean<TenantFilter> tenantRegistration(TenantFilter filter) {
            var registration = new FilterRegistrationBean<>(filter);
            registration.setEnabled(false);
            return registration;
        }
        @Bean PublicAirbnbTenantFilter feed() {
            return new PublicAirbnbTenantFilter(mock(AirbnbExportRegistry.class));
        }
        @Bean CorsConfigurationSource corsConfigurationSource() { return request -> new CorsConfiguration(); }
    }
    @RestController static class Probe {
        @PostMapping("/api/container-probe") String write() { return TenantContext.getCurrentTenant(); }
        @PostMapping(value = "/api/container-upload", consumes = "multipart/form-data")
        String upload(@RequestParam("file") MultipartFile file) throws Exception {
            return TenantContext.getCurrentTenant() + ":" + new String(file.getBytes(), StandardCharsets.UTF_8);
        }
    }
    private static ServletWebServerApplicationContext context;
    private static URI base;
    private static HttpClient client;
    @BeforeAll static void start() {
        var app = new SpringApplication(Config.class);
        app.setDefaultProperties(Map.of("server.address", "127.0.0.1", "server.port", "0",
                "spring.main.banner-mode", "off", "spring.jmx.enabled", "false"));
        context = (ServletWebServerApplicationContext) app.run("--spring.config.name=tomcat-contract-test", "--server.port=0",
                "--server.address=127.0.0.1");
        base = URI.create("http://127.0.0.1:" + context.getWebServer().getPort());
        client = HttpClient.newHttpClient();
    }
    @AfterAll static void stop() { if (context != null) context.close(); }
    private HttpResponse<String> write(String... headers) throws Exception {
        var request = HttpRequest.newBuilder(base.resolve("/api/container-probe"))
                .POST(HttpRequest.BodyPublishers.noBody());
        if (headers.length > 0) request.headers(headers);
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
    @Test void bearerRoutesTenantWithoutCreatingSession() throws Exception {
        var response = write("Authorization", "Bearer valid");
        assertEquals(200, response.statusCode());
        assertEquals("club_a", response.body());
        assertTrue(response.headers().allValues("set-cookie").isEmpty());
        assertEquals("nosniff", response.headers().firstValue("x-content-type-options").orElseThrow());
        assertEquals(401, write().statusCode());
    }
    @Test void cookieAndInvalidBearerDoNotAuthenticate() throws Exception {
        assertEquals(401, write("Cookie", "access_token=valid; JSESSIONID=guess").statusCode());
        assertEquals(401, write("Authorization", "Bearer invalid").statusCode());
    }
    @Test void multipartBytesAndTenantSurviveRealContainerParsing() throws Exception {
        String body = "--kc-boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"probe.txt\"\r\n"
                + "Content-Type: text/plain; charset=UTF-8\r\n\r\nBeleg äöü\r\n--kc-boundary--\r\n";
        var request = HttpRequest.newBuilder(base.resolve("/api/container-upload"))
                .header("Authorization", "Bearer valid")
                .header("Content-Type", "multipart/form-data; boundary=kc-boundary")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertEquals("club_a:Beleg äöü", response.body());
    }
    @Test void conflictingContentLengthsAreRejectedBeforeApplicationRouting() throws Exception {
        try (var socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", base.getPort()), 3000);
            socket.setSoTimeout(3000);
            String request = "POST /api/container-probe HTTP/1.1\r\nHost: localhost\r\n"
                    + "Authorization: Bearer valid\r\nContent-Length: 0\r\nContent-Length: 1\r\n"
                    + "Connection: close\r\n\r\nx";
            socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
            var reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                    socket.getInputStream(), StandardCharsets.US_ASCII));
            assertTrue(reader.readLine().startsWith("HTTP/1.1 400"));
        }
    }
}
