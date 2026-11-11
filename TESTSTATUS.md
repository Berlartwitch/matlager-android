# Leveranse- og teststatus

Oppdatert 11. november 2026.

## Bygg og automatiske tester

APK-en er kompilert med JDK 17, Gradle 8.11.1 og Android SDK 35 i GitHub Actions. `apksigner verify --verbose` bestod. Alle 36 tester bestod, inkludert 12 integrasjonstester på Android 15 (API 35, x86_64-emulator).

Test- og signaturresultater: [GitHub Actions, kjøring 4](https://github.com/Berlartwitch/matlager-android/actions/runs/42960035645), fullført med status **success**. Testet kode: `2656ba702ca960daad0947a86fd407361092fcf6`.

Appen ble installert og startet på Android 15-emulatoren etter testene. Starten returnerte `Status: ok`, og skjermbildet av startskjermen er visuelt kontrollert.

Levert fil: `Matlager.apk`, 43 219 613 byte. SHA-256: `bece69bb3d6f59e4e3f0459a33c4f58e1c25741c8d295502e246599a06f180d3`.

## Tidligere kildekontroller

- Prosjektstruktur, pakkenavn og manifestreferanser: kontrollert.
- Fire XML-filer: parsingen lyktes.
- 26 Kotlin-/Kotlin DSL-filer: strenger og parenteser gjennomgått med en enkel struktursjekk. **Dette er ikke kompilering eller typekontroll.**
- Gradle-wrapperen er hentet fra Gradles `v8.11.1`-kilde og SHA-256 samsvarer med Gradles offisielle sjekksum: `2db75c40782f5e8ba1fc278a5574bab070adccb2d21ca5a6e5ed840888448046`.
- PowerShell-byggeskriptet er syntakskontrollert.
- Ingen `TODO`, `FIXME` eller `NotImplementedError` i appkoden.
- Egen kodegjennomgang av transaksjoner, lageruttak, angre, importhistorikk og gjenoppretting.

Det lokale Windows-miljøet mangler Java og Android SDK. Bygging og kjøring er derfor utført på GitHub Actions.

## Tester som følger prosjektet

| Testsett | Antall | Status ved levering |
| --- | ---: | --- |
| JVM: uttaksregler og kode-normalisering | 11 | Bestått |
| JVM: CSV og sikkerhetskopiformat | 13 | Bestått |
| Android: Room, uttak, samtidighet, angre, flytting, import, backup og omstart | 12 | Bestått på Android 15-emulator |
| Android lint og APK-kompilering | – | Bestått; lint har 0 feil og 20 advarsler |
| APK-signatur | – | Verifisert med apksigner |
| Installasjon, oppstart og startskjerm | – | Bestått på Android 15-emulator |
| Kamera og ekte strekkoder på telefon | – | Ikke prøvd |
| Visuell kontroll av Compose på telefon | – | Ikke prøvd |
| Varsler i bakgrunnen og tillatelser på telefon | – | Ikke prøvd |

Lint-advarslene gjelder hovedsakelig nyere tilgjengelige biblioteker, eldre mål-API, Androids backupregler og to forslag til KTX-funksjoner. Ingen av dem stoppet byggingen. Tester på emulator erstatter ikke fysisk kontroll av kamera, tillatelser og bakgrunnsvarsler.

## Kontroll på fysisk telefon

1. **Ny vare:** scan ukjent kode, legg til bilde, navn, 3 stk, best før 15.06.2027 og Matbod / Hylle 1. Kontroller lagringen.
2. **Kjent vare:** scan samme kode. Navn, bilde, datotype og hylle skal være utfylt. Datoen skal være tom. Registrer 5 stk med dato 09.09.2028.
3. **Flere datoer:** produktoversikten skal vise 8 stk, detaljene to varegrupper.
4. **Uttak:** ta ut 2 automatisk. Det skal gjenstå 1 stk fra 2027 og 5 fra 2028. Angre skal gi 3 + 5 igjen. For stort antall skal avvises uten endring.
5. **Hylle:** flytt en varegruppe. Kontroller både hyllefilter og foretrukket plassering ved neste registrering. Opptatt hylle skal ikke kunne slettes.
6. **Omstart:** lukk appen og start igjen, også etter omstart av telefonen. Kontroller bilde, beholdning og mulighet til å angre siste uttak.
7. **Uten nett:** installer APK på en telefon i flymodus, og prøv første skanning, registrering, redigering og uttak uten å slå på nett.
8. **CSV:** eksporter og importer samme fil to ganger. Beholdningen skal ikke øke. Bruk opp en eksportert vare og importer den gamle filen igjen; varen skal fortsatt være brukt opp.
9. **Sikkerhetskopi:** lag backup med bilder. Gjenopprett på en annen installasjon. Kontroller datoer, bilder, hyller, innstillinger og antall. Prøv også en ugyldig ZIP; dagens data skal bestå.
10. **Tillatelser:** avvis kamera og varsler. Manuell kode og resten av appen skal fortsatt fungere. Aktiver tillatelsene i Android-innstillinger og prøv igjen.
11. **Datoer:** kontroller passert dato, dato i dag, 7 og 30 dager, og at best før / siste forbruksdag aldri blandes.
12. **Visning:** prøv lys/mørk modus, større tekst, skjermrotasjon, lange navn og tastatur på liten skjerm.

## Avgrensninger

- Ingen skysynkronisering eller konto. UUID-er og importhistorikk er lagt til som grunnlag for senere utvidelse.
- En ny kode slår ikke opp produktinformasjon på nettet. Produktnavn og bilde registreres første gang.
- Datoen leses ikke med OCR; den velges fra kalenderen.
- Flytting gjelder hele den valgte varegruppen. Det finnes ikke en egen funksjon for å dele en gruppe mellom to hyller.
- Angre gjelder siste uttak. Vanlig sletting av en varegruppe har bekreftelse, men egen angrefunksjon er ikke implementert.
- Ingen signert produksjonsutgivelse eller publisering på Google Play.

Kilde for sjekksum: https://gradle.org/release-checksums/
