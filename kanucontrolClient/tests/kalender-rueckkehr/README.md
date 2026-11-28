# Kalenderrückkehr und Homepage-Sperrbalken

Lokaler Test mit Beispieldaten, ohne produktive Datenänderung.

1. `node tests/kalender-rueckkehr/server.cjs`
2. `KC_PLAYWRIGHT_MODULE=/pfad/zu/playwright node tests/kalender-rueckkehr/browser.cjs`

Prüft die tatsächliche BuchungenView: Statuswechsel zwischen Liste/Kalender, erhaltenen Listenfilter, Rückkehr zum Monat und Tag auf Desktop sowie im internen mobilen Scrollbereich. Die Homepage-Prüfung lädt die originalen Assets aus WordPress_Plugin/kc-buchungsanfrage und prüft einen Sperrbalken pro Tag einschließlich freier Lücken, Mitternachtsgrenzen und erhaltener Einzeldetails.
