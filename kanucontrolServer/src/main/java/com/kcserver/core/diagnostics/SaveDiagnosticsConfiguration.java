package com.kcserver.core.diagnostics;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.transaction.ConfigurableTransactionManager;
import org.springframework.transaction.TransactionExecution;
import org.springframework.transaction.TransactionExecutionListener;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.io.IOException;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.*;
import java.util.*;

/** Opt-in diagnostics on TEST/PROD; bounded metadata-only logs for event saves. */
@Configuration(proxyBeanMethods = false)
@Profile("dev | test | prod")
@ConditionalOnProperty(name = "kc.performance.enabled", havingValue = "true")
public class SaveDiagnosticsConfiguration {
    @Bean
    static BeanPostProcessor saveDiagnosticsPostProcessor() {
        return new BeanPostProcessor() {
            @Override public Object postProcessAfterInitialization(Object bean, String name) {
                if (bean instanceof JwtDecoder decoder) return (JwtDecoder) token -> RequestTiming.measure("jwt-decode", () -> decoder.decode(token));
                if (bean instanceof ConfigurableTransactionManager manager) manager.addListener(new TransactionTimings());
                if (name.equals("dataSource") && bean instanceof DataSource source && !(bean instanceof TimedDataSource)) return new TimedDataSource(source);
                return bean;
            }
        };
    }

    @Bean
    org.springframework.web.servlet.config.annotation.WebMvcConfigurer comparisonMvcTimings(){
        return new org.springframework.web.servlet.config.annotation.WebMvcConfigurer(){
            @Override public void addInterceptors(org.springframework.web.servlet.config.annotation.InterceptorRegistry registry){
                registry.addInterceptor(new org.springframework.web.servlet.HandlerInterceptor(){
                    @Override public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler){
                        if(RequestTiming.active())request.setAttribute("kc.perf.mvc-start",System.nanoTime());return true;
                    }
                    @Override public void afterCompletion(HttpServletRequest request,HttpServletResponse response,Object handler,Exception failure){
                        if(request.getAttribute("kc.perf.mvc-start") instanceof Long start)RequestTiming.record("mvc",System.nanoTime()-start);
                    }
                });
            }
        };
    }

    @Bean
    FilterRegistrationBean<OncePerRequestFilter> comparisonRequestTimings(ObjectMapper mapper) {
        var registration=new FilterRegistrationBean<OncePerRequestFilter>();
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE+10);
        registration.addUrlPatterns("/api/*");
        registration.setFilter(new OncePerRequestFilter(){
            @Override protected boolean shouldNotFilter(HttpServletRequest request){
                String id=request.getHeader("X-KC-Measure");
                return id==null||!id.matches("[0-9a-fA-F-]{36}")||!request.getRequestURI().matches(
                        "/api/(admin/performance/(probe|ping|save)|veranstaltungen(/aktiv)?|active-schema)");
            }
            @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
                    throws IOException,ServletException {
                RequestTiming.begin();long start=System.nanoTime();
                var cached=new ContentCachingResponseWrapper(response);
                try{
                    chain.doFilter(request,cached);
                    RequestTiming.record("server-total",System.nanoTime()-start);
                    var timings=RequestTiming.snapshot();
                    if(!response.isCommitted()){
                        try{
                            cached.setHeader("X-KC-Request-Metrics",mapper.writer().without(com.fasterxml.jackson.databind.SerializationFeature.INDENT_OUTPUT).writeValueAsString(timings));
                            String total=String.format(java.util.Locale.ROOT,"server-total;dur=%.3f",timings.get("server-total")[1]);
                            cached.setHeader("Server-Timing",total);
                        }catch(com.fasterxml.jackson.core.JsonProcessingException|RuntimeException ignored){
                            // Diagnostics must not turn a successfully committed request into an error.
                        }
                    }
                    cached.copyBodyToResponse();
                }finally{RequestTiming.clear();}
            }
        });
        return registration;
    }

    @Bean
    FilterRegistrationBean<OncePerRequestFilter> saveDiagnosticsFilter(ObjectMapper mapper, Environment environment) {
        long slowMs = Math.max(0, environment.getProperty("kc.performance.slow-ms", Long.class, 500L));
        int sampleEvery = Math.max(1, environment.getProperty("kc.performance.sample-every", Integer.class, 20));
        int limit = Math.max(1, Math.min(600, environment.getProperty("kc.performance.max-logs-per-minute", Integer.class, 60)));
        var limiter = new LogLimit(limit);
        var registration = new FilterRegistrationBean<OncePerRequestFilter>();
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 20);
        registration.addUrlPatterns("/api/*");
        registration.setFilter(new OncePerRequestFilter() {
            @Override protected boolean shouldNotFilter(HttpServletRequest request) {
                boolean save = request.getMethod().equals("PUT") && request.getRequestURI().matches("/api/veranstaltungen/\\d+");
                boolean followup = request.getMethod().equals("GET") && actionId(request) != null
                        && request.getRequestURI().matches("/api/(veranstaltungen(/aktiv|/\\d+)?|active-schema|beitragsstrukturen|unterkunftsarten|verpflegungsmodelle)");
                return !save && !followup;
            }
            @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                    FilterChain chain) throws IOException, ServletException {
                String actionId = actionId(request);
                String requestId = UUID.randomUUID().toString();
                String correlationId = actionId == null ? requestId : actionId;
                SaveTrace trace = SaveTrace.begin(requestId);
                response.setHeader("X-KC-Perf-Id", trace.id);
                long start = System.nanoTime();
                boolean failed = true;
                try { chain.doFilter(request, response); failed = false; }
                finally {
                    long elapsed=System.nanoTime()-start;
                    trace.record("http", elapsed);
                    SaveTrace.clear();
                    // Fixed route labels only; never log URLs, bodies, headers or IDs from requests.
                    String route = request.getRequestURI().matches("/api/veranstaltungen/\\d+") ? "event-detail"
                            : request.getRequestURI().equals("/api/veranstaltungen") ? "event-list" : "other-api";
                    Map<String, Object> output = new LinkedHashMap<>();
                    output.put("id", trace.id); output.put("actionId", correlationId); output.put("route", route);
                    output.put("method", request.getMethod()); output.put("status", response.getStatus());
                    output.put("failed", failed); output.put("requestContentLength", request.getContentLengthLong());
                    output.put("responseContentLength", response.getHeader("Content-Length"));
                    output.put("timings_count_sumMs_maxMs", trace.timings());
                    boolean sample = Math.floorMod(UUID.fromString(correlationId).hashCode(), sampleEvery) == 0;
                    boolean slow = elapsed / 1_000_000.0 >= slowMs;
                    output.put("reason", failed || response.getStatus() >= 400 ? "error" : slow ? "slow" : "sample");
                    if ((failed || response.getStatus() >= 400 || slow || sample) && limiter.allow())
                    LoggerFactory.getLogger("kc.performance").info("KC_PERF {}", mapper.writeValueAsString(output));
                }
            }
        });
        return registration;
    }

    static String actionId(HttpServletRequest request) {
        String value = request.getHeader("X-KC-Action-Id");
        return value != null && value.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}") ? value : null;
    }
    static final class LogLimit {
        private final int maximum;
        private long window = System.nanoTime();
        private int count;
        LogLimit(int maximum) { this.maximum = maximum; }
        synchronized boolean allow() {
            long now = System.nanoTime();
            if (now - window >= 60_000_000_000L) { window = now; count = 0; }
            return count++ < maximum;
        }
    }

    static final class TransactionTimings implements TransactionExecutionListener {
        private final ThreadLocal<Map<TransactionExecution, Long>> starts = new ThreadLocal<>();
        @Override public void beforeBegin(TransactionExecution tx) {
            if (SaveTrace.current() != null) {
                if (starts.get() == null) starts.set(new IdentityHashMap<>());
                starts.get().put(tx, System.nanoTime());
            }
        }
        private void finish(TransactionExecution tx) {
            Map<TransactionExecution, Long> active = starts.get();
            if (active == null) return;
            Long start = active.remove(tx);
            if (active.isEmpty()) starts.remove();
            if (start != null && SaveTrace.current() != null) SaveTrace.current().record("transaction", System.nanoTime() - start);
        }
        @Override public void afterBegin(TransactionExecution tx, Throwable failure) { if (failure != null) finish(tx); }
        @Override public void afterCommit(TransactionExecution tx, Throwable failure) { finish(tx); }
        @Override public void afterRollback(TransactionExecution tx, Throwable failure) { finish(tx); }
    }

    static final class TimedDataSource extends DelegatingDataSource implements AutoCloseable {
        TimedDataSource(DataSource source) { super(source); }
        @Override public Connection getConnection() throws SQLException { return acquire(() -> super.getConnection()); }
        @Override public Connection getConnection(String user, String password) throws SQLException {
            return acquire(() -> super.getConnection(user, password));
        }
        private Connection acquire(ConnectionSupplier supplier) throws SQLException {
            SaveTrace trace = SaveTrace.current(); long start = System.nanoTime();
            try { return connection(supplier.get()); }
            finally { long elapsed=System.nanoTime()-start; if (trace != null) trace.record("connection-acquire", elapsed); RequestTiming.record("connection-acquire",elapsed); }
        }
        @Override public void close() throws Exception {
            if (getTargetDataSource() instanceof AutoCloseable closeable) closeable.close();
        }
    }
    @FunctionalInterface interface ConnectionSupplier { Connection get() throws SQLException; }

    static Object invoke(Object target, Method method, Object[] args) throws Throwable {
        try { return method.invoke(target, args); }
        catch (InvocationTargetException e) { throw e.getCause(); }
    }
    static Connection connection(Connection target) {
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[]{Connection.class}, (proxy, method, args) -> {
            String name = method.getName();
            SaveTrace trace = SaveTrace.current(); long start = System.nanoTime();
            try {
                Object result = invoke(target, method, args);
                if (result instanceof Statement statement && Set.of("createStatement", "prepareStatement", "prepareCall").contains(name)) {
                    String sql = args != null && args.length > 0 && args[0] instanceof String text ? text : null;
                    return statement(statement, sql);
                }
                return result;
            } finally {
                if (Set.of("commit", "rollback").contains(name)) {long elapsed=System.nanoTime()-start; if(trace!=null)trace.record("jdbc-"+name,elapsed);RequestTiming.record("jdbc-"+name,elapsed);}
            }
        });
    }
    static Statement statement(Statement target, String preparedSql) {
        Class<?> type = target instanceof CallableStatement ? CallableStatement.class : target instanceof PreparedStatement ? PreparedStatement.class : Statement.class;
        return (Statement) Proxy.newProxyInstance(Statement.class.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            SaveTrace trace = SaveTrace.current(); String name = method.getName();
            boolean execute = name.startsWith("execute");
            long start = System.nanoTime();
            try { return invoke(target, method, args); }
            finally {
                if (execute) {
                    long elapsed = System.nanoTime() - start;
                    RequestTiming.record("jdbc-execute",elapsed);
                    if(trace!=null){
                    String sql = preparedSql != null ? preparedSql : args != null && args.length > 0 && args[0] instanceof String text ? text : "statement-batch";
                    trace.record("jdbc-execute", elapsed);
                    trace.record("sql-" + fingerprint(sql), elapsed);
                    }
                }
            }
        });
    }
    static String fingerprint(String sql) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(sql.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 8);
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
