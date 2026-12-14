import type { BankverbindungAuswahl } from "./Bankverbindung";
import type { EntschaedigungPosition } from "./EntschaedigungPosition";
import type { Buchungsstatus } from "@/vermietung/enums/Buchungsstatus";
import type { Buchungsquelle } from "@/vermietung/enums/Buchungsquelle";
import { Berechnungsart } from "@/vermietung/enums/Berechnungsart";
import type { BuchungVerbrauchskosten } from "@/vermietung/types/BuchungVerbrauchskosten";
import type { VerbrauchskostenVorschau } from "./VerbrauchskostenVorschau";
import type { Rabattart } from "@/vermietung/enums/Rabattart";
import type { RabattwertTyp } from "@/vermietung/enums/RabattwertTyp";

export interface BuchungPosition {
  mietbereichId: number;
  mietbereichBezeichnung?: string;
  anzahl: number;
  vereinbarterPreis?: number;
  berechnungsart?: Berechnungsart;
  rabattwertTyp?: RabattwertTyp | null;
  rabattwert?: number | null;
  rabattbetrag?: number;
}

export interface Buchung {
  mietjahr?: number | null;
  mietverhaeltnisId?: number | null;
  verbrauchsarten?: string | null;
  verbrauchskostenErlassen?: boolean;
  kautionAktiv?: boolean | null;
  anzahlungAktiv?: boolean | null;

  veranstaltung?: string | null;
  fruehereBuchungsnummer?: string | null;
  zahlungsvariante?: "ANZAHLUNG" | "BEI_ABRECHNUNG" | "GESAMTMIETE_VORAUS" | "OHNE_ABRECHNUNG";
  bankverbindungAuswahl?: BankverbindungAuswahl;
  pufferVorStunden?: number;
  pufferNachStunden?: number;
  pufferFreigabe?: string;
  extraReinigungBetrag?: number | null;
  entschaedigungen?: EntschaedigungPosition[];
  abrechnungRevision?: number;
  abschlussRevision?: number;
  stornoDatum?: string | null;
  stornoErstattung?: number | null;
  stornoEinbehalt?: number | null;
  id: number;
  reservierungMailGesendetAm?: string | null;
  reservierungMailFehler?: string | null;
  buchungsnummer: string;
  herkunft?: string | null;
  status: Buchungsstatus;
  buchungsquelle: Buchungsquelle;

  createdAt: string | null;

  anreise: string;
  abreise: string;

  unbefristet: boolean;

  mietobjektId: number;
  mietobjektBezeichnung: string;

  mietbereichIds: number[];
  positionen: BuchungPosition[];

  mieterId: number;
  mieterVorname: string;
  mieterName: string;

  veranstalterVereinId?: number;
  veranstalter?: import("@/core/api/types/verein/VereinRef").VereinRef;

  anzahlJugendliche?: number | null;
  jugendAlterVon?: number | null;
  jugendAlterBis?: number | null;
  anzahlErwachsene?: number | null;

  bemerkung?: string | null;
  bewertung?: number | null;

  rabattart: Rabattart;
  rabattwertTyp?: RabattwertTyp | null;
  rabattwert?: number | null;
  rabattbetrag: number;
  kautionBetrag: number;
  anzahlungBetrag: number;

  verbrauchskosten?: BuchungVerbrauchskosten[];
  verbrauchskostenVorschau: VerbrauchskostenVorschau[];
}
