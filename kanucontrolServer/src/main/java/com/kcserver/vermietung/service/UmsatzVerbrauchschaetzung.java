package com.kcserver.vermietung.service;

import com.kcserver.vermietung.dto.VerbrauchskostenVorschauDTO;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import java.math.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/** Forecast only: historical physical consumption, normalized by rental days, at current tariffs. */
public final class UmsatzVerbrauchschaetzung {
    private UmsatzVerbrauchschaetzung() {}
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    public static UmsatzBerechnung.Verbrauch berechne(Buchung booking, List<Verbrauchskosten> tariffs,
            List<BuchungVerbrauchskosten> history, List<VerbrauchskostenVorschauDTO> preview, LocalDate today) {
        if (booking.getAnreise() == null || booking.getAbreise() == null || booking.isUnbefristet()
                || booking.getMietobjekt() == null)
            return new UmsatzBerechnung.Verbrauch(ZERO, false, false);
        var selected = booking.getVerbrauchsarten() == null ? null
                : Arrays.stream(booking.getVerbrauchsarten().split(",")).map(String::strip)
                        .filter(s -> !s.isEmpty()).collect(Collectors.toSet());
        var relevant = tariffs.stream().filter(t -> t.getMietobjekt() != null
                && Objects.equals(t.getMietobjekt().getId(), booking.getMietobjekt().getId()))
                .filter(t -> t.getVerbrauchsart() != null
                        && (selected == null || selected.contains(t.getVerbrauchsart().name()))).toList();
        long days = tage(booking);
        BigDecimal amount = ZERO;
        boolean complete = true, estimated = false;
        Set<String> found = new HashSet<>();
        List<String> explanations = new ArrayList<>();
        for (var choice : VerbrauchspreisAuswahl.zumDatum(relevant, booking.getAnreise().toLocalDate())) {
            found.add(choice.basis().getVerbrauchsart().name());
            if (choice.hinweis() != null) { complete = false; continue; }
            var tariff = choice.konfiguration();
            switch (tariff.getAbrechnungsart()) {
                case PAUSCHALE -> amount = amount.add(tariff.getPreis());
                case TAGESPREIS -> amount = amount.add(tariff.getPreis().multiply(BigDecimal.valueOf(days)));
                case ZAEHLERSTAND -> {
                    Map<Long, Zaehler> meters = new TreeMap<>();
                    for (var position : booking.getMietbereiche()) {
                        if (position.getMietbereich() == null) continue;
                        for (var meter : position.getMietbereich().getZaehler()) {
                            if (meter.isAktiv() && meter.getId() != null
                                    && meter.getVerbrauchsart() == tariff.getVerbrauchsart())
                                meters.putIfAbsent(meter.getId(), meter);
                        }
                    }
                    if (meters.isEmpty()) { complete = false; continue; }
                    for (var meter : meters.values()) {
                        var actual = preview.stream().filter(p -> p.erfolgreich() && p.kosten() != null
                                && Objects.equals(p.zaehlerId(), meter.getId())
                                && p.verbrauchsart() == tariff.getVerbrauchsart()).toList();
                        if (actual.size() == 1) { amount = amount.add(actual.getFirst().kosten()); continue; }
                        String unit = tariff.getMengeneinheit() == null || tariff.getMengeneinheit().isBlank()
                                ? meter.getMengeneinheit() : tariff.getMengeneinheit();
                        if (unit == null || unit.isBlank() || !unit.equals(meter.getMengeneinheit())) {
                            complete = false; continue;
                        }
                        var sample = durchschnitt(booking, meter.getId(), tariff.getVerbrauchsart(), unit, history, today);
                        if (sample == null) {
                            complete = false;
                            explanations.add("Keine vergleichbaren Vorjahresverbräuche für " + meter.getBezeichnung() + ".");
                            continue;
                        }
                        BigDecimal cost = sample.quantity().multiply(BigDecimal.valueOf(days)).multiply(tariff.getPreis())
                                .divide(BigDecimal.valueOf(sample.days()), 2, RoundingMode.HALF_UP);
                        amount = amount.add(cost); estimated = true;
                        BigDecimal daily = sample.quantity().divide(BigDecimal.valueOf(sample.days()), 4, RoundingMode.HALF_UP);
                        explanations.add(tariff.getVerbrauchsart() + " / " + meter.getBezeichnung() + ": "
                                + daily.stripTrailingZeros().toPlainString() + " " + unit + "/Miettag × " + days
                                + " Tage × " + tariff.getPreis().toPlainString() + " € = " + cost.toPlainString()
                                + " € (" + sample.count() + " abgeschlossene Vorjahresbuchungen, "
                                + sample.years().stream().map(String::valueOf).collect(Collectors.joining(", ")) + ")");
                    }
                }
            }
        }
        complete &= selected == null || found.containsAll(selected);
        return new UmsatzBerechnung.Verbrauch(amount.setScale(2, RoundingMode.HALF_UP), complete, false,
                estimated, explanations.isEmpty() ? null : String.join(" ", explanations));
    }

    private record Durchschnitt(BigDecimal quantity, long days, int count, Set<Integer> years) {}

    private static Durchschnitt durchschnitt(Buchung target, Long meterId, Verbrauchsart type, String unit,
            List<BuchungVerbrauchskosten> history, LocalDate today) {
        if (profil(target).containsKey(Long.MIN_VALUE)) return null;
        Map<Long, List<BuchungVerbrauchskosten>> candidates = new HashMap<>();
        for (var row : history) {
            var booking = row.getBuchung();
            if (booking == null || booking.getId() == null || Objects.equals(booking.getId(), target.getId())
                    || booking.getStatus() != Buchungsstatus.ABGESCHLOSSEN
                    || booking.getBuchungsquelle() != Buchungsquelle.DIREKT || Zahlungsplan.ohneAbrechnung(booking)
                    || booking.getAnreise() == null || booking.getAbreise() == null || booking.isUnbefristet()
                    || !booking.getAbreise().isAfter(booking.getAnreise())
                    || booking.getAnreise().getYear() >= target.getAnreise().getYear()
                    || booking.getAbreise().isAfter(LocalDate.of(target.getAnreise().getYear(), 1, 1).atStartOfDay())
                    || booking.getAbreise().toLocalDate().isAfter(today)
                    || booking.getMietobjekt() == null
                    || !Objects.equals(booking.getMietobjekt().getId(), target.getMietobjekt().getId())
                    || !profil(booking).equals(profil(target))
                    || row.getAbrechnungsart() != Verbrauchsabrechnungsart.ZAEHLERSTAND
                    || row.getVerbrauchsart() != type || !Objects.equals(row.getZaehlerId(), meterId)
                    || !unit.equals(row.getMengeneinheit()) || row.getVerbrauch() == null
                    || row.getVerbrauch().signum() < 0) continue;
            candidates.computeIfAbsent(booking.getId(), id -> new ArrayList<>()).add(row);
        }
        BigDecimal quantity = BigDecimal.ZERO; long days = 0; int count = 0;
        Set<Integer> years = new TreeSet<>();
        for (var rows : candidates.values()) {
            // Ambiguous duplicate snapshots must not inflate the average.
            if (rows.size() != 1) continue;
            var row = rows.getFirst();
            quantity = quantity.add(row.getVerbrauch()); days += tage(row.getBuchung()); count++;
            years.add(row.getBuchung().getAnreise().getYear());
        }
        return count == 0 ? null : new Durchschnitt(quantity, days, count, years);
    }

    private static Map<Long, Integer> profil(Buchung booking) {
        Map<Long, Integer> result = new TreeMap<>();
        for (var p : booking.getMietbereiche()) {
            if (p.getMietbereich() == null || p.getMietbereich().getId() == null || p.getAnzahl() == null)
                return Map.of(Long.MIN_VALUE, -1);
            result.merge(p.getMietbereich().getId(), p.getAnzahl(), Integer::sum);
        }
        return result;
    }
    private static long tage(Buchung booking) {
        return Math.max(1, ChronoUnit.DAYS.between(booking.getAnreise().toLocalDate(), booking.getAbreise().toLocalDate()));
    }
}
