package com.kcserver.vermietung.service;

import java.util.*;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** No expression evaluator: templates can only use this explicit contract. */
public final class VorlagenModell {
    private VorlagenModell() {}
    public enum Vorgang { RESERVIERUNG, BESTAETIGUNG, STORNIERUNG, ABLEHNUNG, ABRECHENBAR, ABGERECHNET }
    public enum Bedingung { IMMER, HAUSREGELN_ERFORDERLICH, ANZAHLUNG_POSITIV, KAUTION_POSITIV, RESTMIETE_POSITIV,
        FRUEHERE_BUCHUNGSNUMMER_VORHANDEN, OG_GEBUCHT, OG_NICHT_GEBUCHT, STORNO_UNTER_56_TAGEN, STORNO_AB_56_TAGEN,
        ZAHLUNG_OHNE_ABRECHNUNG, ZAHLUNG_ANZAHLUNG, ZAHLUNG_BEI_ABRECHNUNG, ZAHLUNG_GESAMTMIETE_VORAUS,
        RESTZAHLUNG_POSITIV, ERSTATTUNG_POSITIV, AUSGEGLICHEN, STORNO_ERSTATTUNG_POSITIV, STORNO_EINBEHALT_POSITIV, STORNO_OHNE_ZAHLUNG }
    public record Variante(Bedingung bedingung, String text) {}
    public record Block(String titel, String text, Bedingung bedingung, List<Variante> varianten) {}
    public record Vorlage(Long version, String betreff, String mailtext, List<Block> bloecke, String anrede) {
        public Vorlage { anrede = anrede == null ? "Hallo {{vorname}}," : anrede; }
        public Vorlage(Long version, String betreff, String mailtext, List<Block> bloecke) {
            this(version, betreff, mailtext, bloecke, null);
        }
    }
    public record Briefpapier(Long version, String gruss, boolean pdfVorhanden, boolean bildVorhanden) {}
    public static final Set<String> FELDER = Set.of("buchungsnummer", "fruehere_buchungsnummer", "vorname", "nachname", "anreise", "abreise", "mietbetrag",
        "anzahlung", "kaution", "restmiete", "zahlungsfrist", "briefdatum", "mietobjekt", "bank_name", "bank_iban", "bank_bic", "hausregeln_url", "abrechnungssumme", "restzahlung", "erstattung", "saldo",
        "organisation", "mieter_bank_name", "mieter_bank_iban", "mieter_bank_bic", "mieter_kontoinhaber", "stornodatum", "storno_gezahlter_betrag", "storno_bereits_erstattet", "storno_erstattung", "storno_einbehalt");
    private static final Pattern TOKEN = Pattern.compile("\\{\\{([a-z_]+)}}");
    public static ResponseStatusException fehler(String text) { return new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, text); }
    /** Multipart form fields can use CRLF even when the textarea contains LF. */
    public static String normalisieren(String text) {
        return text == null ? null : text.replace("\r\n", "\n").replace('\r', '\n');
    }
    /** Known legacy standard wording only; individual wording remains editable. No database write. */
    private static String stornoText(String text) {
        if(text==null)return null;
        return text.replace("Da die Stornierung mindestens 56 Tage vor Mietbeginn erfolgt, werden alle geleisteten Zahlungen zurückerstattet.",
                "Gemäß der Stornoregel werden die erstattbaren Zahlungen zurückgezahlt. Eine gezahlte Kaution wird unabhängig von der Stornierungsfrist erstattet.")
            .replace("Nach der vereinbarten Stornoregel werden die geleisteten Zahlungen nicht erstattet.",
                "Nach der vereinbarten Stornoregel werden Mietzahlungen einbehalten. Eine gezahlte Kaution wird zurückgezahlt.")
            .replace("Bei Stornierung weniger als 56 Tage vor Mietbeginn werden keine geleisteten Zahlungen erstattet.",
                "Bei Stornierung weniger als 56 Tage vor Mietbeginn werden Mietzahlungen einbehalten. Eine gezahlte Kaution wird unabhängig von der Stornierungsfrist zurückgezahlt.")
            .replace("Innerhalb von 56 Tagen erfolgt keine Erstattung.",
                "Innerhalb von 56 Tagen werden Mietzahlungen einbehalten; eine gezahlte Kaution wird zurückgezahlt.");
    }
    public static Vorlage normalisieren(Vorlage v) {
        if (v == null) return null;
        // Keep single-line fields unchanged so validation still rejects header/title breaks.
        return new Vorlage(v.version(), v.betreff(), stornoText(normalisieren(v.mailtext())), v.bloecke() == null ? null :
            v.bloecke().stream().map(b -> b == null ? null : new Block(b.titel(), stornoText(normalisieren(b.text())), b.bedingung(),
                b.varianten() == null ? null : b.varianten().stream().map(x -> x == null ? null : new Variante(x.bedingung(), stornoText(normalisieren(x.text())))).toList())).toList(), normalisieren(v.anrede()));
    }
    public static void pruefeText(String text, boolean leerErlaubt) {
        text = normalisieren(text);
        if (text == null || (!leerErlaubt && text.isBlank()) || text.length() > 12000) throw fehler("Text fehlt oder überschreitet 12000 Zeichen.");
        var matcher = TOKEN.matcher(text);
        while (matcher.find()) if (!FELDER.contains(matcher.group(1))) throw fehler("Unbekannter Platzhalter: " + matcher.group());
        String rest = matcher.replaceAll("");
        if (rest.contains("{{") || rest.contains("}}")) throw fehler("Ungültiger Platzhalter. Bitte aus dem Feldkatalog auswählen.");
        if (text.codePoints().anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\t')) throw fehler("Unerlaubtes Steuerzeichen im Text.");
    }
    public static void pruefe(Vorlage v) {
        if (v == null) throw fehler("Vorlage fehlt.");
        pruefeText(v.betreff(), false); pruefeText(v.mailtext(), false); pruefeText(v.anrede(), true);
        if (v.anrede().contains("\n") || v.anrede().contains("\r") || v.anrede().length() > 250) throw fehler("Die PDF-Anrede muss einzeilig und höchstens 250 Zeichen lang sein.");
        if (v.betreff().contains("\n") || v.betreff().contains("\r") || v.betreff().length() > 250) throw fehler("Der Betreff muss einzeilig und höchstens 250 Zeichen lang sein.");
        if (v.bloecke() == null || v.bloecke().isEmpty() || v.bloecke().size() > 5) throw fehler("Eine Vorlage benötigt ein bis fünf Textblöcke.");
        for (Block b : v.bloecke()) {
            if (b == null || b.bedingung() == null) throw fehler("Block oder Bedingung fehlt.");
            pruefeText(b.titel(), false); pruefeText(b.text(), true);
            if (b.titel().length() > 120 || b.titel().contains("\n") || b.titel().contains("\r")) throw fehler("Blocktitel muss einzeilig und höchstens 120 Zeichen lang sein.");
            if (b.varianten() != null) {
                if (b.varianten().size() > 8) throw fehler("Zu viele Textvarianten.");
                var seen = new HashSet<Bedingung>();
                for (Variante x : b.varianten()) {
                    if (x == null || x.bedingung() == null || !seen.add(x.bedingung())) throw fehler("Ungültige oder doppelte Variantenbedingung.");
                    pruefeText(x.text(), false);
                }
            }
        }
    }
    public static String ersetzen(String text, Map<String,String> daten) {
        text = normalisieren(text);
        if ("false".equals(daten.get("_hausregeln_erforderlich")))
            text = ohneHausregeln(text);
        pruefeText(text, true);
        String first = daten.get("vorname");
        boolean platzhalterVorname = first != null && first.strip().matches("_+");
        if (platzhalterVorname) {
            text = namenspaareErsetzen(text, "{{nachname}}", "{{vorname}}", true);
            text = namenspaareErsetzen(text, "{{vorname}}", "{{nachname}}", false);
        }
        // Optional legacy-number sentences must disappear as a whole when there is no value.
        if (Objects.toString(daten.get("fruehere_buchungsnummer"), "").isBlank() && text.contains("{{fruehere_buchungsnummer}}")) {
            text = altnummerSaetzeEntfernen(text).strip();
        }
        var matcher = TOKEN.matcher(text); var out = new StringBuilder();
        while (matcher.find()) {
            String value = platzhalterVorname && matcher.group(1).equals("vorname")
                    ? daten.get("nachname") : daten.get(matcher.group(1));
            if (matcher.group(1).equals("fruehere_buchungsnummer") && (value==null || value.isBlank())) {
                matcher.appendReplacement(out, ""); continue;
            }
            if (value == null || value.isBlank()) throw fehler("Pflichtwert für " + matcher.group() + " fehlt.");
            matcher.appendReplacement(out, java.util.regex.Matcher.quoteReplacement(value));
        }
        matcher.appendTail(out); return out.toString();
    }
    private static String namenspaareErsetzen(String text, String erster, String zweiter, boolean kommaPflicht) {
        var out = new StringBuilder(text.length());
        int kopiertBis = 0;
        int sucheAb = 0;
        int start;
        while ((start = text.indexOf(erster, sucheAb)) >= 0) {
            int ende = start + erster.length();
            while (ende < text.length() && regexLeerraum(text.charAt(ende))) ende++;
            boolean komma = ende < text.length() && text.charAt(ende) == ',';
            if (komma) ende++;
            while (ende < text.length() && regexLeerraum(text.charAt(ende))) ende++;
            if ((!kommaPflicht || komma) && text.startsWith(zweiter, ende)) {
                ende += zweiter.length();
                out.append(text, kopiertBis, start).append("{{nachname}}");
                kopiertBis = ende;
                sucheAb = ende;
            } else {
                sucheAb = start + erster.length();
            }
        }
        return out.append(text, kopiertBis, text.length()).toString();
    }

    private static boolean regexLeerraum(char c) {
        // Preserve Java's default (non-Unicode) \\s semantics.
        return c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\f' || c == '\u000b';
    }

    private static String altnummerSaetzeEntfernen(String text) {
        var out = new StringBuilder(text.length());
        int start = 0;
        for (int ende = 0; ende <= text.length(); ende++) {
            char grenze = ende == text.length() ? '\0' : text.charAt(ende);
            if (ende == text.length() || grenze == '.' || grenze == '!' || grenze == '?' || grenze == '\n') {
                String abschnitt = text.substring(start, ende);
                if (!abschnitt.contains("{{fruehere_buchungsnummer}}")) {
                    out.append(abschnitt);
                    if (ende < text.length()) out.append(grenze);
                } else if (grenze == '\n') {
                    out.append(grenze);
                }
                start = ende + 1;
            }
        }
        return out.toString();
    }

    static String ohneHausregeln(String text) {
        // Split before placeholder substitution so dots in URLs cannot leave fragments.
        return text.replaceAll("(?im)[^.!?\\n]*(?:[Hh]ausregeln|\\{\\{hausregeln_url}})[^.!?\\n]*(?:[.!?]|$)", "");
    }

    public static List<String> texte(Vorlage v, Map<String,String> daten, Set<Bedingung> wahr) {
        pruefe(v); var result = new ArrayList<String>();
        for (Block b : v.bloecke()) if (wahr.contains(b.bedingung())) {
            String text = ersetzen(b.text(), daten);
            if (b.varianten() != null) for (Variante x : b.varianten()) if (wahr.contains(x.bedingung())) text += "\n" + ersetzen(x.text(), daten);
            // Titel dienen ausschließlich der Orientierung im Vorlageneditor.
            if (!text.isBlank()) result.add(text.strip());
        }
        return result;
    }
}
