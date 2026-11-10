# Leveranse- og teststatus

Kontrollert 10. november 2026.

## Hva som faktisk er kontrollert her

- Prosjektstruktur, pakkenavn og manifestreferanser: kontrollert.
- Fire XML-filer: parsingen lyktes.
- 26 Kotlin-/Kotlin DSL-filer: strenger og parenteser gjennomgått med en enkel struktursjekk. **Dette er ikke kompilering eller typekontroll.**
- Gradle-wrapperen er hentet fra Gradles `v8.11.1`-kilde og SHA-256 samsvarer med Gradles offisielle sjekksum: `2db75c40782f5e8ba1fc278a5574bab070adccb2d21ca5a6e5ed840888448046`.
- PowerShell-byggeskriptet er syntakskontrollert.
- Ingen `TODO`, `FIXME` eller `NotImplementedError` i appkoden.
- Egen kodegjennomgang av transaksjoner, lageruttak, angre, importhistorikk og gjenoppretting.

**Byggeforsøket stoppet før Gradle kunne starte:** `JAVA_HOME is not set and no 'java' command could be found in your PATH.` Android SDK er heller ikke installert. Nettoppslag for nedlasting av verktøy fra dette kjøremiljøet feilet. Ingen APK er produsert.

## Tester som følger prosjektet

| Testsett | Antall | Status ved levering |
| --- | ---: | --- |
| JVM: uttaksregler og kode-normalisering | 11 | Skrevet, ikke kjørt |
| JVM: CSV og sikkerhetskopiformat | 13 | Skrevet, ikke kjørt |
| Android: Room, uttak, samtidighet, angre, flytting, import, backup og omstart | 12 | Skrevet, ikke kjørt |
| Android lint og APK-kompilering | – | Ikke kjørt; byggeforsøket stoppet på manglende Java |
| Kamera og ekte strekkoder på telefon | – | Ikke prøvd |
| Visuell kontroll av Compose på telefon | – | Ikke prøvd |
| Varsler i bakgrunnen og tillatelser på telefon | – | Ikke prøvd |

Ingen funksjon er merket som bestått telefon- eller kjøretidstest. Koden kan fortsatt ha kompilerings- eller kjøretidsfeil som disse testene vil avdekke når Android-verktøyene er tilgjengelige.

## Gjennomfør etter første vellykkede bygg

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
