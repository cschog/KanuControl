# Performance-Audit KanuControl

Stand: 14.12.2026, Europe/Berlin. Phase 1–3; keine Optimierungen oder PROD-Änderungen umgesetzt.

- [Audit und Grenzen](performance-audit.md)
- [Messwerte und Baseline](performance-baseline.md)
- [Priorisierte Befunde](performance-findings.md)
- [Umsetzungsplan zur Abstimmung](performance-optimization-plan.md)
- [Bestehendes Monitoring und Erweiterung](performance-monitoring.md)
- [Testkonzept](performance-test-concept.md)

Arbeitskopie: `performance-audit/source/`. Originalprojekt auf Merlin unverändert.
Quellstand: Git HEAD `8a709b2` plus sämtliche lokalen Änderungen und unversionierten Dateien der Sicherung. Client/Server deklarieren 2.9.9. Git-Historie zusätzlich lokal als `history.bundle` und Checkout `history/` gesichert. Build-Werkzeug ebenfalls lokal gesichert.

Rohbelege liegen außerhalb der Quellkopie unter `performance-audit/evidence/`; reproduzierbare Leseskripte unter `performance-audit/scripts/`. Keine Passwörter in den Auditbelegen. Messungen verwenden bestehende Zugänge; DB-Abfragen laufen mit read-only, 5 s Statement- und 1 s Lock-Timeout.

Der gezielte neue Regressionstest ist absichtlich rot und zeigt den bestehenden Fehler PERF-001. Er liegt nur in der Auditkopie. Das ist keine implementierte Fehlerbehebung.
