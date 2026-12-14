import type { BankverbindungAuswahl } from "./Bankverbindung";
import type { EntschaedigungPosition } from "./EntschaedigungPosition";
import type { Buchungsstatus } from "@/vermietung/enums/Buchungsstatus";
import type { Buchungsquelle } from "@/vermietung/enums/Buchungsquelle";
import type { Rabattart } from "@/vermietung/enums/Rabattart";
import type { RabattwertTyp } from "@/vermietung/enums/RabattwertTyp";

export interface BuchungPositionSave {
  mietbereichId: number;
  anzahl: number;
  individuellerPreis?: number | null;
}

export interface BuchungSave {
  mietjahr?: number | null;
  mietverhaeltnisId?: number | null;
  verbrauchsarten?: string | null;
  verbrauchskostenErlassen?: boolean;
  kautionAktiv?: boolean | null;
  anzahlungAktiv?: boolean | null;

  veranstaltung?: string | null;
  fruehereBuchungsnummer?: string | null;
  mietpreiseNeuBerechnen?: boolean;
  mietpreisStichtag?: string;
  zahlungsvariante?: "ANZAHLUNG" | "BEI_ABRECHNUNG" | "GESAMTMIETE_VORAUS" | "OHNE_ABRECHNUNG";
  bankverbindungAuswahl?: BankverbindungAuswahl;
  pufferVorStunden?: number;
  pufferNachStunden?: number;
  pufferFreigabe?: string;
  extraReinigungBetrag?: number | null;
  entschaedigungen?: EntschaedigungPosition[];
  abrechnungRevision?: number;
  abschlussRevision?: number;
  anreise: string;
  abreise: string;

  unbefristet?: boolean;

  mietobjektId: number;
  mieterId: number;

  buchungsquelle: Buchungsquelle;

  mietbereichIds: number[];
  positionen: BuchungPositionSave[];

  veranstalterVereinId?: number;
  status?: Buchungsstatus;
  
  anzahlJugendliche?: number | null;
  jugendAlterVon?: number | null;
  jugendAlterBis?: number | null;
  anzahlErwachsene?: number | null;

  bemerkung: string;
  bewertung: number | null;

  rabattart: Rabattart;
  rabattwertTyp: RabattwertTyp | null;
  rabattwert: number | null;
  kautionBetrag: number;
  anzahlungBetrag: number;
}
