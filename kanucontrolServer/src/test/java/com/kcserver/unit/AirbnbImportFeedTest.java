package com.kcserver.unit;
import com.kcserver.vermietung.ical.AirbnbImportFeed;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AirbnbImportFeedTest {
    static final String EVENT = """
        BEGIN:VEVENT
        DTSTART;VALUE=DATE:20270305
        DTEND;VALUE=DATE:20270307
        SUMMARY:Reserved
        UID:example@airbnb.com
        DESCRIPTION:Reservation URL: https://www.airbnb.com/hosting/reservations/de
         tails/TEST123456\\nPhone Number (Last 4 Digits): 1234
        END:VEVENT
        """;
    static String feed(String events) { return "BEGIN:VCALENDAR\nVERSION:2.0\n"+events+"END:VCALENDAR\n"; }
    @Test void echtesAirbnbFormatMitGefaltetemBuchungslink() {
        var result=AirbnbImportFeed.parse(feed(EVENT).replace("\n","\r\n"));
        assertEquals(1,result.size());var e=result.getFirst();
        assertEquals(LocalDate.of(2027,3,5),e.anreise());assertEquals(LocalDate.of(2027,3,7),e.abreise());
        assertEquals("TEST123456",e.referenz());assertFalse(e.storniert());
    }
    @Test void sperrenSindKeineBuchungen() {
        String block=EVENT.replace("example@airbnb.com","block@airbnb.com").replace("SUMMARY:Reserved","SUMMARY:Airbnb (Not available)")
                .replace("DESCRIPTION:Reservation URL: https://www.airbnb.com/hosting/reservations/de\n tails/TEST123456\\nPhone Number (Last 4 Digits): 1234\n","");
        assertEquals(1,AirbnbImportFeed.parse(feed(EVENT+block)).size());
    }
    @Test void titelAlleinGiltNichtAlsBuchungsnachweis() {
        String value=EVENT.replace("https://www.airbnb.com/hosting/reservations/de\n tails/TEST123456","https://example.invalid/TEST123456");
        assertTrue(AirbnbImportFeed.parse(feed(value)).isEmpty());
    }
    @Test void rueckgespiegelteKcEreignisseBleibenDraussen(){assertTrue(AirbnbImportFeed.parse(feed(EVENT.replace("example@airbnb.com","hash@kc"))).isEmpty());}
    @Test void expliziteStornierungWirdErkannt(){assertTrue(AirbnbImportFeed.parse(feed(EVENT.replace("SUMMARY:Reserved","STATUS:CANCELLED\nSUMMARY:Reserved"))).getFirst().storniert());}
    @Test void unvollstaendigeUndDoppelteEreignisseWerdenAbgelehnt(){
        for(String invalid:List.of(feed(EVENT+EVENT),feed(EVENT).replace("END:VCALENDAR", ""),feed(EVENT).replace("END:VEVENT\n",""),"<html>Login</html>",feed(EVENT.replace("UID:example@airbnb.com\n",""))))
            assertThrows(IllegalArgumentException.class,()->AirbnbImportFeed.parse(invalid));
    }
    @Test void datumEndeIstExklusivUndMussNachStartLiegen(){
        for(String bad:List.of("20270305","20270304","20270230","20270307T120000Z"))
            assertThrows(IllegalArgumentException.class,()->AirbnbImportFeed.parse(feed(EVENT.replace("20270307",bad))));
    }
    @Test void serienWerdenNichtStillAlsEinzelbuchungImportiert(){
        assertThrows(IllegalArgumentException.class,()->AirbnbImportFeed.parse(feed(EVENT.replace("SUMMARY:Reserved","RRULE:FREQ=DAILY\nSUMMARY:Reserved"))));
    }
    @Test void leereKalenderSindGueltig(){assertTrue(AirbnbImportFeed.parse(feed("")).isEmpty());}
    @Test void urlAkzeptiertNurAirbnbKalenderOhneUmleitungOderFremdziel(){
        assertNotNull(AirbnbImportFeed.validateUrl("https://www.airbnb.de/calendar/ical/12345.ics?t=example_123"));
        for(String invalid:List.of("https://kc.example/api/kalender/airbnb/token.ics", "http://www.airbnb.com/calendar/ical/12.ics?t=a",
                "https://www.airbnb.com.evil.example/calendar/ical/12.ics?t=a", "https://127.0.0.1/calendar/ical/12.ics?t=a",
                "https://user@www.airbnb.com/calendar/ical/12.ics?t=a", "https://www.airbnb.com:444/calendar/ical/12.ics?t=a",
                "https://www.airbnb.com/calendar/ical/12.ics?t=a#x", "https://www.airbnb.com/calendar/ical/12.ics?t=a&redirect=x"))
            assertThrows(IllegalArgumentException.class,()->AirbnbImportFeed.validateUrl(invalid));
    }
    @Test void zuGrosseAntwortWirdAbgelehnt(){assertThrows(IllegalArgumentException.class,()->AirbnbImportFeed.parse("x".repeat(AirbnbImportFeed.MAX_BYTES+1)));}
    @Test void bereitgestellterKalenderOptionalAlsLokalerIntegrationstest() throws Exception {
        String file=System.getProperty("airbnb.fixture");if(file==null)return;
        var e=AirbnbImportFeed.parse(java.nio.file.Files.readString(java.nio.file.Path.of(file)));
        assertEquals(1,e.size());assertEquals(LocalDate.of(2027,3,5),e.getFirst().anreise());assertEquals(LocalDate.of(2027,3,7),e.getFirst().abreise());
    }
}
