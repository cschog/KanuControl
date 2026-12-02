package com.kcserver.vermietung.ical;

import org.springframework.stereotype.Component;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

/** Absichtlich nur Airbnb-HTTPS-Feeds und ganztägige, nicht wiederkehrende Ereignisse. */
@Component
public class AirbnbImportFeed {
    public static final int MAX_BYTES = 2_000_000;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    public record Event(String uid, LocalDate anreise, LocalDate abreise, String referenz, boolean storniert) {}
    private static final Pattern RESERVATION = Pattern.compile("https://(?:www\\.)?airbnb\\.(?:com|de|nl|fr|co\\.uk)/hosting/reservations/details/([A-Za-z0-9]+)");

    public static URI validateUrl(String value) {
        try {
            URI u = URI.create(value);
            if (!"https".equals(u.getScheme()) || !Set.of("www.airbnb.com", "www.airbnb.de", "www.airbnb.nl",
                    "www.airbnb.fr", "www.airbnb.co.uk", "airbnb.com").contains(u.getHost())
                    || u.getPort() != -1 || u.getUserInfo() != null || u.getFragment() != null
                    || !u.getPath().matches("/calendar/ical/[0-9]+\\.ics")
                    || u.getRawQuery() == null || !u.getRawQuery().matches("t=[A-Za-z0-9_-]+")) throw new IllegalArgumentException();
            return u;
        } catch (RuntimeException e) { throw new IllegalArgumentException("Bitte einen gültigen Airbnb-iCal-Exportlink eingeben."); }
    }

    public List<Event> fetch(String url) {
        URI uri = validateUrl(url);
        try {
            var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20))
                    .header("Accept", "text/calendar").GET().build();
            var response = http.send(request, info -> limitedBody());
            if (response.statusCode() != 200) throw new IllegalArgumentException("Kalenderabruf fehlgeschlagen. Bitte Airbnb-Link prüfen.");
            return parse(new String(response.body(), java.nio.charset.StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); throw new IllegalArgumentException("Kalenderabruf unterbrochen.");
        } catch (java.io.IOException e) { throw new IllegalArgumentException("Airbnb-Kalender nicht erreichbar."); }
    }

    private static HttpResponse.BodySubscriber<byte[]> limitedBody() {
        return new HttpResponse.BodySubscriber<>() {
            final HttpResponse.BodySubscriber<byte[]> delegate = HttpResponse.BodySubscribers.ofByteArray();
            java.util.concurrent.Flow.Subscription subscription;
            int bytes;
            boolean done;
            public java.util.concurrent.CompletionStage<byte[]> getBody() { return delegate.getBody(); }
            public void onSubscribe(java.util.concurrent.Flow.Subscription s) { subscription=s; delegate.onSubscribe(s); }
            public void onNext(List<java.nio.ByteBuffer> buffers) {
                if (done) return;
                for (var b : buffers) {
                    bytes += b.remaining();
                    if (bytes > MAX_BYTES) {
                        done=true; subscription.cancel(); delegate.onError(new java.io.IOException("Kalender zu groß.")); return;
                    }
                }
                delegate.onNext(buffers);
            }
            public void onError(Throwable e) { if (!done) { done=true; delegate.onError(e); } }
            public void onComplete() { if (!done) { done=true; delegate.onComplete(); } }
        };
    }

    public static List<Event> parse(String text) {
        if (text == null || text.length() > MAX_BYTES) throw invalid();
        String unfolded = text.replace("\r\n", "\n").replaceAll("\n[ \\t]", "").strip();
        if (!unfolded.startsWith("BEGIN:VCALENDAR\n") || !unfolded.endsWith("\nEND:VCALENDAR")) throw invalid();
        List<Event> events = new ArrayList<>(); Set<String> seen = new HashSet<>();
        Map<String,String> values = null; boolean ended = false;
        for (String line : unfolded.split("\n")) {
            if (line.equals("BEGIN:VEVENT")) {
                if (values != null || ended) throw invalid();
                values = new HashMap<>(); continue;
            }
            if (line.equals("END:VCALENDAR")) { if (values != null) throw invalid(); ended = true; continue; }
            if (line.equals("END:VEVENT")) {
                if (values == null) throw invalid();
                String uid = values.get("UID");
                if (uid == null || uid.isBlank() || uid.length() > 1000 || !seen.add(uid)) throw invalid();
                // A reservation-details link is positive evidence of a booking. Blocks are never bookings.
                var match = RESERVATION.matcher(values.getOrDefault("DESCRIPTION", "") + "\n" + values.getOrDefault("URL", ""));
                String ref = match.find() ? match.group(1).toUpperCase(Locale.ROOT) : null;
                boolean cancelled = "CANCELLED".equals(values.get("STATUS"));
                if (ref != null && !uid.endsWith("@kc")) {
                    if (values.containsKey("RRULE") || values.containsKey("RECURRENCE-ID") || values.containsKey("RDATE") || values.containsKey("EXDATE")) throw invalid();
                    try {
                        LocalDate start = LocalDate.parse(values.get("DTSTART"), DateTimeFormatter.BASIC_ISO_DATE);
                        LocalDate end = LocalDate.parse(values.get("DTEND"), DateTimeFormatter.BASIC_ISO_DATE);
                        if (!end.isAfter(start)) throw invalid();
                        events.add(new Event(uid, start, end, ref, cancelled));
                    } catch (RuntimeException e) { throw invalid(); }
                }
                values = null; continue;
            }
            if (values != null) {
                if (line.startsWith("BEGIN:") || line.startsWith("END:")) throw invalid();
                int colon = line.indexOf(':'); if (colon < 1) throw invalid();
                String key = line.substring(0,colon).split(";",2)[0].toUpperCase(Locale.ROOT);
                if (Set.of("UID","DESCRIPTION","URL","DTSTART","DTEND","STATUS","RRULE","RDATE","EXDATE","RECURRENCE-ID").contains(key)
                        && values.putIfAbsent(key,line.substring(colon+1)) != null) throw invalid();
            }
        }
        if (values != null || !ended || events.size() > 5000) throw invalid();
        return List.copyOf(events);
    }
    private static IllegalArgumentException invalid() { return new IllegalArgumentException("Airbnb-Kalender unvollständig oder Format nicht unterstützt. Es wurden keine Buchungen geändert."); }
}
