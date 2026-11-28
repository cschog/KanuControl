package com.kcserver.vermietung.service;

import com.kcserver.vermietung.entity.Buchung;
import com.kcserver.vermietung.entity.Mietobjekt;
import com.kcserver.vermietung.enumtype.BankverbindungAuswahl;

public final class BuchungBankverbindung {
    private BuchungBankverbindung() {}

    public static com.kcserver.vermietung.entity.Bankverbindung konto(Buchung b){
        if(b.getBuchungsquelle()==com.kcserver.vermietung.enumtype.Buchungsquelle.AIRBNB || Zahlungsplan.ohneAbrechnung(b))return null;
        return b.getBankverbindungAuswahl()==BankverbindungAuswahl.ALTERNATIV
            ? b.getMietobjekt().getBankverbindungAlternativ():b.getMietobjekt().getBankverbindungPrimaer();
    }

    public static void waehlen(Buchung buchung, Mietobjekt objekt, BankverbindungAuswahl auswahl) {
        var gewaehlt = auswahl != null ? auswahl : buchung.getBankverbindungAuswahl();
        if (gewaehlt == null) gewaehlt = BankverbindungAuswahl.PRIMAER;
        if(buchung.getBuchungsquelle()==com.kcserver.vermietung.enumtype.Buchungsquelle.AIRBNB || Zahlungsplan.ohneAbrechnung(buchung)){
            buchung.setBankverbindungAuswahl(gewaehlt);return;
        }
        // Also checks unresolved migration conflicts for the chosen account.
        var konto=gewaehlt==BankverbindungAuswahl.ALTERNATIV?objekt.getBankverbindungAlternativ():objekt.getBankverbindungPrimaer();
        if (gewaehlt == BankverbindungAuswahl.ALTERNATIV) {
            var bank = konto;
            if (bank == null || bank.getIban() == null || bank.getIban().isBlank()) {
                throw new IllegalArgumentException("Unter Verwaltung ist keine sekundäre Bankverbindung hinterlegt.");
            }
        }
        buchung.setBankverbindungAuswahl(gewaehlt);
    }
}
