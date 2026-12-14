# PERF-001: Programmentwurf bei Teiländerungen erhalten

Namensänderungen führten im Update-Service zwei unbedingte Entwurfszuweisungen aus. Der vorhandene Nachweistest wurde vor Änderung erneut ausgeführt: 2 Tests, 1 fachlicher Fehler (`Bestehendes Programm` wurde null). Entfernt wurden ausschließlich diese beiden Zuweisungen.

Vertrag pro Feld, unabhängig von Name und anderem Entwurfsfeld:

| JSON-Wert | Wirkung |
|---|---|
| Feld fehlt / null | bestehenden Wert erhalten |
| `""` | ausdrücklich leeren; gespeichert als null |
| Text | validieren, normalisieren und ersetzen |

Titel aus Leerraum und Editor-HTML ohne sichtbaren Text werden wie bisher ebenfalls zu null normalisiert. Das Frontend sendet einen geleerten Editor als `<p><br></p>` und eine leere Überschrift als Leerstring. Kein neuer Null-Vertrag, keine Schemaänderung.

Die sieben Speicherservicetests prüfen JSON-Deserialisierung, Name/andere Felder, explizites null, unabhängige Titel-/Inhaltsänderung, Leeren und Bereinigung. Der Browsertest prüft die tatsächliche Payload des Form-Hooks nach Namensänderung und Editorleerung.

Vergleichbare Mappings geprüft: alle `setProgrammentwurf*`-Stellen (nur Create und Update), Veranstaltungsfelder, Beitragsstruktur-Update, Vereinsnormalisierung. Kein weiterer doppelter Programmentwurf-Schreibpfad gefunden. Im Veranstaltungsupdate werden jedoch countryCode, plz, ort, Unterkunft, Verpflegung und bei nicht individuellen Gebühren standardGebuehr ohne Präsenzprüfung gesetzt. Damit können partielle API-Payloads diese anderen Werte leeren. Der Form-Hook sendet verschiedene leere Detailfelder als undefined. Das ist ein verwandter Vertragsbefund, dessen Änderung eigene fachliche Entscheidungen zur ausdrücklichen Leerung benötigt; hier keine stillschweigende Änderung dieser Fachlogik.

Validierung: Backend-Auswahl 32 Tests, 0 Fehler, 0 übersprungen; vollständiger vorhandener KJFP-Browserlauf mit zehn Szenarien grün, ergänzt um Payload-Prüfungen. Java 21, Maven offline mit explizitem Byte-Buddy-Agent; Chrome lokal, Vite-API-Fixtures. Die Datenbankmigrationstests nutzen H2; kein PROD-Zugriff durch Tests. Ein erster Sandboxlauf scheiterte am Mockito-Self-Attach, ein weiterer am PDF-Prozess (Exit 134); der abschließende Lauf außerhalb der Sandbox war vollständig grün. Browser-Testausgabe musste für 375px umgebrochen werden. Rohbelege in followup-evidence.
