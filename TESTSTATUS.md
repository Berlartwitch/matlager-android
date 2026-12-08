# Matlager 1.9 · 8. desember 2026

[Android-kjøring](https://github.com/Berlartwitch/matlager-android/actions/runs/47996724149) fra `e67f06c0b59c36afb009f39b873a1f1fcf50f27a`.

- 31 ulike tester besto på Android 15-emulatoren. Tre av disse ble kjørt separat med eller uten nett. Testene omfatter valg av lokalt navnesøk uten overføring, språk, personverntekst, sikkerhetskopier, gruppedeling og bakgrunnssynk.
- 43 enhetstester besto i ordinær kjøring. Den siste, et oppslag mot produktkatalogen, besto i egen kjøring. Lint rapporterte 28 advarsler og ingen feil i hver variant.
- Den signerte AAB-filen ble kontrollert med bundletool 1.18.3. Pakken er `no.berlar.matlager.app`, versjon 1.9.0, kode 10 og mål-API 36. Alle 539 innholdsfiler har riktig opplastingssignatur. Generering av delpakker lyktes. Native biblioteker for arm64 og x86-64 besto statiske kontroller av ELF- og ZIP-justering for 16 KB.
- Personvernerklæringen ble hentet uten innlogging og sammenlignet med alle fire språk i begge filer.
- Test-APK-en har eget pakkenavn `no.berlar.matlager.app.test19` og separat testsignatur. Den kan installeres ved siden av butikkversjonen.

| Fil | SHA-256 |
| --- | --- |
| Matlager-1.9.aab | `b0f5564ec74a5d487ffb53ff39abcb26055e0fbb6d7c18a616294d8e3b9188b4` |
| Matlager-1.9-test.apk | `527bbdb910a4d9a3af7f8b0547e9747b541286c40b186e3642e996f865031c8b` |

Testene på emulator bruker testvarianten. Den signerte butikkversjonen er ikke prøvd gjennom Play på fysiske telefoner. Test den i internsporet før bredere distribusjon. Se [veiledningen](PLAY.md).

# Matlager 1.8 · 7. desember 2026

[Android-testene](https://github.com/Berlartwitch/matlager-android/actions/runs/47857350923) besto for `09b28b3fb54e1b420fce31ffe4692701a9d59be2`. Testene omfatter 30 ulike scenarioer på Android 15-emulator, blant annet språkbytte mellom alle fire språk, gjenåpning av skjermen, deling over internett og lokal synk uten internett. Enhetstestene kontrollerer også språkvalg, dynamiske tekster, produktnavn og datoformat.

APK-en er en separat testinstallasjon med pakkenavn `no.berlar.matlager.sync18`. Signaturen og de fire personverntekstene i APK-en er kontrollert. Filen er 43 875 535 byte og har SHA-256 `5121e19d4520b7aac67086898af4f27ee4cccf9a4a541874f336b478779d1d15`.

Versjonen er ikke prøvd på fysiske telefoner. Test gjerne tekstplass med stor skrift, påminnelser og en gruppe der telefonene bruker forskjellige språk.

# Matlager 1.7 · 7. desember 2026

[Android-kjøringen](https://github.com/Berlartwitch/matlager-android/actions/runs/47737652880) bygde versjon 1.7.0-beta1 fra `3180313d461ba88f8deb39471cb1c3a3d55a9473`. [Transporttestene](https://github.com/Berlartwitch/matlager-android/actions/runs/47737370336) brukte samme JavaScript og serveroppsett. APK-en er en separat testinstallasjon med pakkenavn `no.berlar.matlager.sync17`.

Signaturen og innholdet i Matlager-1.7.apk er kontrollert. Filen er 43 822 676 byte. SHA-256 er `91e318ccdc8990d7ba28dd6a89474ebb8952fd243de92ba3f00ef8c832dca87f`.

## Resultater

- 29 ulike Android-tester besto på Android 15 i emulator. De tre testene som hoppes over i den ordinære kjøringen, besto i egne kjøringer. Enhetstester, lint, APK og usignert AAB besto også.
- To separate lagre i emulatoren delte via krypterte TCP-forbindelser på det lokale nettverksgrensesnittet. Testen brukte oppgitt adresse og dekket godkjenning, bilde, samtidige uttak, ny tilkobling og fjerning av et medlem.
- Med Wi-Fi og mobildata slått av kontrollerte en egen test at Android manglet validert internett. QR-koden ble generert og lest med den innebygde skanneren. Samme delingsprøve kjørte på den lokale tilbakekoblingsadressen uten meldingsserver.
- En faktisk WorkManager-jobb uten åpen aktivitet sendte en oppdatering. Mottakeren koblet seg opp først etter at jobben var ferdig. En ny jobb hentet mottakerens uttak etter at mottakeren var koblet fra.
- Egne tester dekket store bilder mellom separate synkrunder, tre klienter via internett, forsinket levering på offentlig og privat server og transport mellom tre maskiner.

## Gjenstår på fysiske telefoner

Kontroller automatisk oppdagelse mellom to telefoner, QR med kamera, bytte mellom mobilnett og Wi-Fi og batterisparing over natten. For en praktisk prøve kan du koble fra internett på ruteren mens Wi-Fi fortsatt er aktivt. Slå av mobildata på begge telefonene, hold appene åpne og legg til en vare. Kontroller mottak, gjør et uttak på den andre telefonen og sjekk antallet på den første. Bruk adressen som vises hos eieren hvis automatisk søk ikke finner telefonen.

---

# Matlager Familie 1.6 · 6. desember 2026

[Android-kjøring](https://github.com/Berlartwitch/matlager-android/actions/runs/47702376953) og [nettprøver](https://github.com/Berlartwitch/matlager-android/actions/runs/47702376943) besto på `5170970f3e06f486ca97b43ed49e6ec4976dd376`. Room-skjema 5 i denne grenen kommer direkte fra den kjøringen.

Den signerte testfilen Matlager-1.6-Familie.apk er 43 477 680 byte. SHA-256 er `8171845e44509a3155e17bea4b50e5734ade218b583c2e3486f00e9680ab2b58`.

- 23 ulike Android-tester besto på Android 15 i emulator, inkludert nettprøven som kjøres separat. Enhetstester, lint og bygging av APK og usignert AAB besto også.
- Tre uavhengige databaser i emulatoren delte et lager over internett. Før godkjenning fikk en deltaker ingen varer. Etter fjerning beholdt telefonen tre enheter mens de andre fikk oppdatert antall til to.
- Egne tester dekker bilder, samtidige uttak, tapt bekreftelse, omstart, avvist tilgang, navn, dato, CSV, ZIP, lokal sletting og gjenoppretting.
- Transporten ble også testet på tre separate maskiner. Oppsettet med Caddy og Mosquitto ble kjørt i et midlertidig testmiljø. Det er ingen ny permanent server i drift.
- APK-signatur og filinnhold er kontrollert separat. Fysiske telefoner og publisering i Play er ikke testet.

---

# Historikk for 1.1

Oppdatert 11. november 2026. Versjon **1.1.0**, versionCode **2**.

## Resultat

APK-en er bygget med JDK 17, Gradle 8.11.1 og Android SDK 35 i GitHub Actions. Alle **55 tester** bestod. `apksigner verify --verbose --print-certs` verifiserte signaturen. Appen ble deretter installert og startet på Android 15-emulatoren.

Testkjøring: [GitHub Actions](https://github.com/Berlartwitch/matlager-android/actions/runs/43001493191), status **success**. Testet kode: `2862a9765246355adc0a10a5a41df4530f237e9c`.

Levert fil: `Matlager.apk`, 43,235,997 byte.

APK SHA-256: `c5f785322851d5292bceef06b23713f065f85eb040cd70aa704bd66049ac130c`.

Signeringssertifikat SHA-256: `d98f845c78ede33df43eb50bf1a5bc9df43912d5fa0bec441a722733bc7237eb`. Sertifikatet samsvarer med nøkkelen i den separate signeringskopien. Den faste nøkkelen er også gjenbrukt av påfølgende CI-bygg.

## Endringer

- «Legg til vare» åpner kameraet. «Legg til uten strekkode» finnes på hjemskjermen og øverst til høyre ved kameraet.
- Registrering uten strekkode oppretter et eget produkt. «Legg til» inne på produktet fyller på det samme produktet.
- Dato kan stå tom, skrives inn eller velges med den separate «Kalender»-knappen. Ugyldige datoer avvises, og en eksisterende dato kan fjernes.
- Varer uten dato vises som «Uten dato», sorteres etter daterte varer og utløser ikke datovarsler.
- CSV og sikkerhetskopier støtter manglende kode/dato. Tidligere CSV-filer og sikkerhetskopier kan fortsatt leses.
- Databaseversjon 2 har en migrering som beholder ID-er, varer, hyller, bildehenvisninger, innstillinger, angredata og importhistorikk.
- Tidligere lagringsmelding lukkes når neste registrering åpnes, slik at den ikke dekker lagreknappen.

## Testdekning

| Testsett | Antall | Resultat |
| --- | ---: | --- |
| JVM: lageruttak og kode-normalisering | 13 | Bestått |
| JVM: CSV og sikkerhetskopiformat | 17 | Bestått |
| JVM: datoformat og validering | 5 | Bestått |
| Android: database, uttak, samtidighet, angre, import, backup og omstart | 17 | Bestått |
| Android: migrering fra databaseversjon 1 | 1 | Bestått |
| Android: kameraets snarvei, manuell registrering, påfyll, dato og kalender | 2 | Bestått |
| Android lint | – | 0 feil, 23 advarsler |
| APK-signatur, installasjon og oppstart | – | Bestått |

Android-testene kjøres på API 35, x86_64-emulator. Skjermbildene av hjemskjerm, kameraskjerm og datofelt inngår i testrapporten. Nøkkelen og APK-ens sertifikat er også sammenlignet lokalt. Lint-advarslene stanser ikke byggingen.

## Installere over den første testversjonen

Den første APK-ens signeringsnøkkel ble ikke bevart. Denne APK-en kan derfor ikke installeres direkte oppå den første versjonen. **Ta sikkerhetskopi før avinstallering.**

1. I gammel app: **Innstillinger → Lagre sikkerhetskopi**. Lagre ZIP-filen utenfor appen, for eksempel i Nedlastinger, og vent til lagringen er fullført.
2. Avinstaller gammel app og installer den nye APK-en.
3. I ny app: **Innstillinger → Gjenopprett sikkerhetskopi**. Velg ZIP-filen og bekreft.

En Android-test gjenoppretter en sikkerhetskopi i format 1 med varer, dato, hyller, innstillinger, importhistorikk og bilde på en ny database. Senere oppdateringer må bruke nøkkelen fra versjon 1.1 for å kunne installeres direkte.

## Gjenstående kontroll på fysisk telefon

- Kamera og ekte strekkoder, også ved første skanning uten nett.
- Kameratillatelse, bilder fra telefonens kamera/galleri og bakgrunnsvarsler.
- Telefonens tastatur, store skrifter, rotasjon og lys/mørk modus.
- Brukerens egen sikkerhetskopi og lager etter gjenoppretting.

Emulatortester erstatter ikke disse telefonkontrollene. Dato leses ikke automatisk fra emballasjen; den skrives inn eller velges i kalenderen. Appen har lokal lagring uten konto eller skysynkronisering, og er ikke publisert på Google Play.
