package kc.isolated;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kcserver.core.config.JacksonConfig;
import com.kcserver.vermietung.dto.BuchungDTO;
import com.kcserver.vermietung.enumtype.*;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import java.math.BigDecimal;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;

class JacksonCompatibilityTest {
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class))
            .withUserConfiguration(JacksonConfig.class);

    @Test void bookingJsonPreservesDiscountDecimalDatesAndEnums() {
        context.run(c -> {
            ObjectMapper mapper = c.getBean(ObjectMapper.class);
            BuchungDTO booking = mapper.readValue("""
                    {"anreise":"2026-11-20T14:30:00","stornoDatum":"2026-11-21",
                     "createdAt":"2026-11-20T12:00:00Z","rabattart":"INDIVIDUELL",
                     "rabattwertTyp":"PROZENTUAL","rabattwert":10.00,"bemerkung":null}
                    """, BuchungDTO.class);
            assertEquals(LocalDateTime.of(2026,11,20,14,30), booking.getAnreise());
            assertEquals(LocalDate.of(2026,11,21), booking.getStornoDatum());
            assertEquals(Instant.parse("2026-11-20T12:00:00Z"), booking.getCreatedAt());
            assertEquals(new BigDecimal("10.00"), booking.getRabattwert());
            assertEquals(Rabattart.INDIVIDUELL, booking.getRabattart());
            assertEquals(RabattwertTyp.PROZENTUAL, booking.getRabattwertTyp());
            var json = mapper.readTree(mapper.writeValueAsBytes(booking));
            assertEquals("2026-11-20T14:30:00", json.get("anreise").asText());
            assertEquals("2026-11-21", json.get("stornoDatum").asText());
            assertEquals("INDIVIDUELL", json.get("rabattart").asText());
            assertFalse(json.has("teilnehmerdatenGueltig"));
            assertNull(booking.getBemerkung());
        });
    }

    @Test void existingEmptyDateAndEnumCoercionAndNullsRemainCompatible() {
        context.run(c -> {
            ObjectMapper mapper = c.getBean(ObjectMapper.class);
            BuchungDTO booking = mapper.readValue("""
                    {"anreise":"","stornoDatum":"","rabattart":"",
                     "rabattwertTyp":null,"rabattwert":null}
                    """, BuchungDTO.class);
            assertNull(booking.getAnreise());
            assertNull(booking.getStornoDatum());
            assertNull(booking.getRabattart());
            assertNull(booking.getRabattwertTyp());
            assertNull(booking.getRabattwert());
            assertThrows(JsonProcessingException.class,
                    () -> mapper.readValue("{\"rabattart\":\"UNKNOWN\"}", BuchungDTO.class));
        });
    }

    public static class GuardedInput { public String name; public boolean privileged; }
    public static class Envelope {
        @JsonIgnoreProperties("privileged")
        @JsonFormat(with = JsonFormat.Feature.ACCEPT_CASE_INSENSITIVE_PROPERTIES)
        public GuardedInput input;
    }
    @Test void caseInsensitivePropertiesCannotRestoreIgnoredSensitiveField() {
        context.run(c -> {
            ObjectMapper mapper = c.getBean(ObjectMapper.class);
            Envelope envelope = mapper.readValue(
                    "{\"input\":{\"NAME\":\"member\",\"privileged\":true}}", Envelope.class);
            assertEquals("member", envelope.input.name);
            assertFalse(envelope.input.privileged, "CVE-2026-54515: ignored field must remain unwritable");
        });
    }

    @Test void existingJjwtJacksonAdapterStillSignsAndParsesTenantClaims() {
        var key = Keys.hmacShaKeyFor(new byte[32]); // Public test fixture, never an application secret.
        String token = Jwts.builder().setSubject("test-user").claim("tenant", "club_a")
                .claim("roles", java.util.List.of("USER")).signWith(key).compact();
        var claims = Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token).getBody();
        assertEquals("test-user", claims.getSubject());
        assertEquals("club_a", claims.get("tenant", String.class));
        assertEquals(java.util.List.of("USER"), claims.get("roles"));
    }
}
