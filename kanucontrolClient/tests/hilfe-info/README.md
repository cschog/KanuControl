# Hilfe und Info prüfen

Die Vorschau verwendet das echte Hilfemenü, den echten InfoDialog und die Markdown-Dateien unter public/info. Es werden keine Backend-Daten geändert.

Vite mit der gemeinsamen Konfiguration starten:

```sh
node node_modules/vite/bin/vite.js --config tests/kjfp.vite.config.mts --host 127.0.0.1 --port 5181 --strictPort
```

In einem zweiten Terminal im Clientverzeichnis:

```sh
TEST_URL=http://127.0.0.1:5181/tests/hilfe-info/index.html node tests/hilfe-info/check.mjs
```

Vor dem Browserlauf werden interne Markdown-Links und Überschriftsanker in README und allen neun Hilfeseiten geprüft. Im Browser geprüft werden alle neun Menüeinträge, die tatsächlich geladenen Inhalte, sichtbare Dokumentationsstände, Fehleranzeigen, interne Navigation mit Überschriftsanker und horizontale Überläufe bei 375 und 1280 Pixeln. Screenshots liegen unter /tmp/kanucontrol-hilfe-info.

Die Prüfung ist auch in `npm run test:kjfp` bzw. `yarn test:kjfp` eingebunden.
