# Matlager for Android og iPhone

Android-prosjektet ligger i roten. iPhone- og iPad-versjonen ligger i [ios](ios/README.md) og åpnes med Xcode.

| Versjon | Kilde | Innhold |
| --- | --- | --- |
| 1.9 | [Android](https://github.com/Berlartwitch/matlager-android/tree/beta/1.9) | Google Play-test, offentlig personvernerklæring og valgfritt navnesøk. |
| 1.8 beta | [Android](https://github.com/Berlartwitch/matlager-android/tree/beta/1.8) | Norsk bokmål, engelsk, svensk og dansk. |
| 1.7 beta | [Android](https://github.com/Berlartwitch/matlager-android/tree/beta/1.7) | Lokalnett uten internett, QR-kode, bakgrunnssynk og kryptert mellomlagring. |
| 1.6 familiebeta | [Android](https://github.com/Berlartwitch/matlager-android/tree/beta/1.6) | Godkjenn og fjern telefoner, se hvem som la inn varer, gjenopprett lokale kopier og slett lageret på én telefon. |
| 1.5 gruppebeta | [Android](https://github.com/Berlartwitch/matlager-android/tree/beta/1.5) | Flere telefoner deler lager over internett. |
| 1.4 synkbeta | [Android](https://github.com/Berlartwitch/matlager-android/tree/beta/1.4) | Deling mellom to telefoner. |
| 1.3 beta | [Prøvegren](https://github.com/Berlartwitch/matlager-android/tree/beta/1.3) | Automatisk navnesøk, sist brukte lagerplass, tastatur som lukkes ved ferdig dato og justerbare varsler. |
| 1.2.0 | [Hovedgren](https://github.com/Berlartwitch/matlager-android/tree/main) | Automatisk datoformatering på Android og iOS. Tast `121229` for `12.12.29`. |
| 1.1.0 | [Android](https://github.com/Berlartwitch/matlager-android/tree/v1.1.0) · [iOS](https://github.com/Berlartwitch/matlager-android/tree/v1.1.0-ios/ios) | Valgfri dato, kalender og registrering uten strekkode. |
| 1.0.0 | [Android](https://github.com/Berlartwitch/matlager-android/tree/v1.0.0) | Første Android-versjon. |

## Matlager 1.9 for Android

[Google Play og datasikkerhet](PLAY.md) · [Personvernerklæring](https://raw.githubusercontent.com/Berlartwitch/matlager-android/refs/heads/beta/1.9/PRIVACY.txt) · [Teststatus](TESTSTATUS.md)

Google Play-utgaven bruker `no.berlar.matlager.app`, versjon 1.9.0 og kode 10. Den separate test-APK-en bruker `no.berlar.matlager.app.test19`. Begge kan ligge ved siden av 1.8. Appen spør før den sender en ukjent strekkode til navnesøk. Endre valget i innstillingene. Språk, datoformat, sikkerhetskopier og deling fra 1.8 er videreført.

**Flytting** La alle enheter synke ferdig. Eksporter en ZIP fra den gamle appen og kontroller lageret etter gjenoppretting. Flytter hele gruppen, gjenopprett bare hos eieren. Opprett ny gruppe og inviter de andre med tomme installasjoner. Ved bytte av bare én medlemstelefon kan eieren godkjenne den nye installasjonen i eksisterende gruppe. Fjern gammel tilgang når alt stemmer. Velg bakgrunnssynk på nytt. Behold gammel app til du har kontrollert dataene.

Ved bygging lager GitHub Actions en usignert AAB. Signer lokalt med privat opplastingsnøkkel før opplasting. Hold nøkler og passord utenfor prosjektet.

## Språk i Android 1.8

Velg **Innstillinger → Språk / Language**. Norsk bokmål er standard. Velg engelsk, svensk, dansk eller «Følg telefonen». Hvis telefonens språk mangler, brukes norsk. Valget lagres på hver telefon og fungerer uten nett. Påminnelser, deling, hjelpetekster og personvern følger valget. Ved nettoppslag prøver appen produktnavnet på valgt språk først.

Egne navn, kommentarer, datoformat og CSV-format er uendret. 1.8 bruker samme delingsprotokoll som 1.7. Den installeres separat som `no.berlar.matlager.sync18` fordi testversjonene signeres hver for seg.

**Flytting fra 1.7** Lagre en ZIP utenfor appen først. Gjenopprett den i 1.8 og kontroller varene før du eventuelt fjerner den gamle appen. Ved flytting av en hel gruppe bør alle synke ferdig først. Gjenopprett én kopi hos eieren, opprett en ny gruppe og inviter resten til det tomme lageret i 1.8. Velg bakgrunnssynk på nytt på hver telefon.

## Android

En norsk app for matlager: legg til med eller uten strekkode, skriv dato eller velg fra kalender, og legg varen på en navngitt hylle. Dato er valgfritt. Data ligger lokalt på telefonen. Ingen konto eller abonnement.

Byggstatus for 1.2 vises i [GitHub Actions](https://github.com/Berlartwitch/matlager-android/actions). Testresultatene for 1.1 er bevart på [versjonsgrenen](https://github.com/Berlartwitch/matlager-android/blob/v1.1.0/TESTSTATUS.md).

## Matlager 1.7 for Android

Du kan fortsatt legge inn varer, skanne, ta bilder, sjekke datoer og bruke lageret helt uten nett. Telefonene kan også dele direkte når de er på samme lokalnett, selv om ruteren har mistet internett.

### Flytt lageret én gang

1. La den gamle gruppen synke ferdig. Velg **Innstillinger → Lagre sikkerhetskopi** på telefonen med riktig beholdning.
2. Installer 1.7 på alle telefonene. Den åpnes som en egen app. Behold den gamle til du har kontrollert innholdet.
3. Gjenopprett ZIP-filen på **én** telefon. Bruk en ny gruppe i 1.7. Gamle delingskoder virker bare i den gamle versjonen.

### Koble sammen telefonene uten internett

1. Koble begge til samme Wi-Fi. Velg å bli på nettverket hvis Android sier at det mangler internett. Åpne **Innstillinger** på begge.
2. Velg **Kun lokalnett** på hver telefon hvis dere aldri vil bruke en server til lagersynk. Direkte deling på lokalnettet er også aktiv med standardinnstillingene.
3. Eieren velger **Opprett gruppe → Opprett delingskode → Vis QR-kode**.
4. Den andre velger **Bruk en kode → Skann QR-kode → Be om tilgang**. Dere kan også kopiere koden som tekst.
5. Sammenlign kontrollkoden og godkjenn telefonen hos eieren. Alle godkjente medlemmer kan lese og endre hele lageret. Eieren kan fjerne en telefon uten å slette den lokale kopien.

La appene stå åpne samtidig for rask lokal synk. Eieren formidler endringer mellom de andre. Hvis telefonen ikke finner eieren automatisk, skann QR-koden ved oppsett eller skriv adressen som vises hos eieren i **Finner du ikke eieren på lokalnettet?**. Bruk den nye adressen om ruteren har byttet den. Gjestenett kan blokkere kontakt mellom telefoner. Lokal deling bruker IPv4, Androids tjenestesøk og en kryptert forbindelse med eieren. Du trenger ingen portåpning i ruteren.

### Innstillinger → Synkronisering

- **Når skal appen synke?** Standard er mens appen er åpen. Velg 15, 30 eller 60 minutter for å be Android prøve også i bakgrunnen. Gjør det på hver telefon, også hos eieren. Batterisparing og tvangsstopp kan utsette synk. «Siste bakgrunnsforsøk» viser når appen forsøkte, uten å garantere levering.
- **Kun Wi-Fi for synk over internett** begrenser nettdeling på denne telefonen. **Kun lokalnett** kobler helt fra meldingsserverne. Dette gjelder lagersynk. Navnesøk ved skanning kan fortsatt bruke nett.
- **Mellomlagre krypterte oppdateringer** er på som standard ved nettdeling. Appen ber serveren beholde siste krypterte oppdatering i opptil 24 timer per sending. La dette stå på hos alle hvis dere vil synke på forskjellige tidspunkter. Eieren må fortsatt synke innimellom for å videresende endringer. Store bilder kan kreve flere runder. Bare tidligere sendte data kan nå en fjernet telefon.
- **Synk nå** ber appen prøve med en gang. Ved strømbrudd hos nettleverandøren må det lokale Wi-Fi-nettet fortsatt være i drift. Uten noen forbindelse blir endringer liggende på telefonen.
- Standardserverne er offentlige testtjenester. Meldinger kan forsvinne før fristen. Telefonene beholder lageret og kan sende på nytt. Du kan også sette opp [egen server](relay/README.md). Mellomlagring erstatter aldri ZIP-sikkerhetskopien.

Se [teststatus](TESTSTATUS.md) og [personvern](app/src/main/assets/privacy.txt).

## Eldre versjon · Matlager Familie 1.6 for Android

### Fra en tidligere versjon

1. La den gamle gruppen synke ferdig. Velg **Innstillinger → Lagre sikkerhetskopi** på telefonen med det oppdaterte lageret. Behold ZIP-filen utenfor appen.
2. Installer Familie på alle telefonene. Den kan stå ved siden av den gamle appen. Gjenopprett ZIP-filen på **én** telefon. Bruk Familie for nye endringer.
3. Velg et visningsnavn under **Innstillinger**. På hver varegruppe ser du hvem som registrerte den, med dato og klokkeslett fra telefonen. Navn er selvvalgte. Gamle varer uten navn viser «ukjent». Navn og dato følger ZIP, CSV og synk, også etter navnebytte. Når hele varegruppen er brukt opp, forsvinner den fra varevisningen.

### Deling

1. Eieren velger **Innstillinger → Opprett gruppe → Opprett delingskode → Send kode**. Bruk en ny kode. Alle som blir godkjent, kan lese og endre hele lageret.
2. De andre velger **Bruk en kode → Be om tilgang**. La begge apper stå åpne. Varer som allerede ligger på den nye telefonen, blir også delt.
3. Sammenlign kontrollkoden på telefonene. Velg **Godkjenn** ved riktig person. Medlemslisten lagres selv om noen er frakoblet. Én telefon tilsvarer ett medlemskap.
4. Velg **Fjern** ved en telefon for å stanse nye oppdateringer begge veier. Enheten beholder alt den allerede har fått. Neste gang den kontakter eieren, får den beskjed om fjerningen. Den gamle invitasjonen alene gir ingen lesetilgang. Et nytt medlemskap krever ny godkjenning.

Eieren formidler endringer mellom telefonene og kontrollerer tilgang ved hver overføring. Eieren og mottakeren må ha appen åpen med nett samtidig. De andre trenger ikke være pålogget samtidig med hverandre. Alle kan arbeide uten nett. Appen prøver igjen ved tilkobling, ved endringer og omtrent hvert 15. sekund. Etter at en deltaker selv har forlatt gruppen, kan eieren rydde den gamle oppføringen med **Fjern**.

Appen bruker egne krypteringsnøkler mellom eieren og hver telefon. En mottaker kan fortsatt videresende opplysninger manuelt. Standardvalget bruker offentlige MQTT-testtjenester uten garanti for tilgjengelighet. Gruppen kan i stedet velge [egen server](relay/README.md) ved opprettelse. Eieren må være tilgjengelig også med egen server.

### Kopier og sletting

- Appen oppdaterer dagens lokale ZIP ved endringer og beholder opptil sju dager med kopier. Bruk **Vis lokale kopier** for å gjenopprette. Avslutt deling før gjenoppretting.
- **Slett lager** krever at du skriver **SLETT**. Telefonen kobles fra før lageret tømmes lokalt. Hvis eieren sletter, stopper deling for hele gruppen. De andre beholder sine data.
- Standardvalget beholder lokale kopier og lager en egen kopi før sletting. Den erstatter forrige kopi fra sletting. Fjern avkrysningen for å slette også appens lokale kopier. Eksporterte filer berøres aldri.
- Automatiske kopier forsvinner ved avinstallering eller tap av telefonen. Eksporter ZIP separat. Kopiene gir ingen tilgang til gruppen.

Se [personvern i betaen](app/src/main/assets/privacy.txt) og [status før eventuell publisering](PLAY.md).

## Eldre versjon · Matlager Gruppe 1.5 for Android

1. Installer **Matlager Gruppe** på alle Android-telefonene. Den åpnes som en egen app ved siden av den gamle.
2. Vil du ta med det gamle lageret, velg **Innstillinger → Lagre sikkerhetskopi** i den gamle appen. Bruk **Gjenopprett sikkerhetskopi** i gruppebetaen på én telefon. Behold sikkerhetskopien.
3. På denne telefonen velger du **Innstillinger → Del lager → Opprett delingskode → Send kode**. Lag en ny kode selv om dere har brukt 1.4 før.
4. De andre velger **Innstillinger → Del lager → Bruk en kode**, limer inn koden og trykker **Bli med i gruppen**. Varer som allerede ligger i gruppebetaen på telefonen, deles også.
5. La appen stå åpen til den viser at dere er synkronisert. Prøv gjerne med én telefon på mobildata og en annen på Wi-Fi.

**Hold koden privat.** Alle med koden kan lese, endre og dele lageret videre. For å bytte kode må de som skal fortsette, forlate gruppen og bli med i en ny. Tidligere medlemmer beholder kopien de allerede har fått.

Telefoner med appen åpen utveksler endringer og bilder over internett. To medlemmer kan synke selv om den som opprettet gruppen er frakoblet. Hver telefon beholder sitt lager uten nett og kan sende oppdateringer videre senere. Varselvalg og angrehistorikk er lokale.

Betaen sender AES-GCM-krypterte meldinger via offentlige MQTT-testtjenester hos EMQX og Eclipse Mosquitto. De kan se forbindelsesdata og trafikkmengde. Levering avhenger av at minst én tjeneste er tilgjengelig for begge telefonene samtidig. Appen sammenligner lagrene når noe endres og omtrent hvert 20. sekund mens den er åpen og tilkoblet. Hvis noe mangler, prøver den igjen. Telefonene bekrefter mottak ved å sammenligne kontrollsummer etter lokal lagring. Samtidige uttak summeres. Ved to endringer av samme tekstfelt velges én verdi etter logisk klokke og enhets-ID.

### Testet 3. desember 2026

[Android-testen](https://github.com/Berlartwitch/matlager-android/actions/runs/47206964229) kjørte tre separate lagre i en Android 15-emulator. Alle mottok fire enheter og endte med tre etter ett uttak. En egen test dekker blant annet frakobling, bilder og ny sending. [Nettprøven](https://github.com/Berlartwitch/matlager-android/actions/runs/47206964186) brukte tre separate maskiner. Fysiske telefoner gjenstår å teste.

Du finner APK-en i Android-kjøringen ovenfor under **Matlager-test-apk**. Pakk ut ZIP-filen. Bygget har en midlertidig testsignatur. Ta sikkerhetskopi før du bytter testbygg.

## Prøv 1.4 synkbeta på Android

Installer Matlager Synk på begge telefonene. Den har eget lager og kan importere en Matlager-sikkerhetskopi. Åpne **Innstillinger → Del lager**. Den første oppretter en kode og sender den privat til den andre. Velg **Bruk en kode** på den andre. Begge deler hele lageret, inkludert produktbilder. Varselvalg, utseende og angrehistorikk er lokale.

Telefonene finner hverandre gjennom PeerJS og utveksler lagerdata med WebRTC. Koden er en hemmelig, tilfeldig 128-bits nøkkel. AES-GCM beskytter meldinger i begge retninger. Begge apper må være åpne samtidig med nett. Ved brudd beholdes lagerendringer, siste bekreftede kopi og en påbegynt sending lokalt. Ubekreftede endringer prøves igjen ved neste endring, tilkobling og omtrent hvert 20. sekund mens forbindelsen er oppe. Kvittering sendes etter at lageret og bildene er lagret.

Samtidige uttak fra samme varegruppe summeres ned til null. Når begge endrer samme tekstfelt før synk, brukes verdien fra telefonen som laget koden. Like strekkoder og hyller samles. **Avslutt deling** beholder det lokale lageret. Enkelte nett kan blokkere forbindelsen. Android-betaen deler med én annen Android-telefon.

## Prøv 1.3 beta

Matlager Beta installeres ved siden av Matlager og har eget lager. Bruk **Lagre sikkerhetskopi** i Matlager og **Gjenopprett sikkerhetskopi** i betaen for å teste med en kopi av lageret ditt.

En ukjent produktstrekkode slås opp automatisk i [Open Food Facts](https://world.openfoodfacts.org/data) (ODbL). Bare strekkoden sendes. Du kan rette navnet eller skrive det selv med en gang. Lagrede navn gjenkjennes også uten nett. Sist brukte hylle foreslås for alle nye registreringer. En gyldig sekssifret dato lukker tastaturet. I **Innstillinger** kan du velge datotype, om passerte datoer skal tas med, antall dager før dato og hvor ofte du får en påminnelse.

## Installer appen

Last ned `Matlager.apk` fra leveransen, åpne den på Android-telefonen og velg **Installer**. Minimum Android 8.0. Tillat installasjon fra filbehandleren hvis Android ber om det. Dette er en signert testversjon.

### Fra første APK til versjon 1.1

Den opprinnelige testnøkkelen ble ikke bevart av byggingen. Versjon 1.1 har derfor en annen signatur og kan ikke installeres oppå den første APK-en.

1. Åpne den gamle appen: **Innstillinger → Lagre sikkerhetskopi**. Lagre ZIP-filen i for eksempel Nedlastinger og vent på meldingen om at sikkerhetskopien er lagret.
2. Avinstaller den gamle appen, og installer den nye APK-en. Avinstallering sletter lageret som ligger i appen; ta sikkerhetskopien først.
3. Åpne **Innstillinger → Gjenopprett sikkerhetskopi** i den nye appen og velg ZIP-filen. Hele lageret og bildene følger med sikkerhetskopien.

Versjon 1.1 bruker en fast nøkkel. Senere APK-er må bruke denne samme nøkkelen for å kunne installeres som vanlige oppdateringer.

Hvis GitHub Actions har oppdateringsnøkkelen satt opp, finner du oppdateringen under **Actions → Android APK og tester → Matlager-debug-apk**. Pakk ut ZIP-filen for å få `Matlager.apk`. Artefakten `Matlager-test-apk` bruker en midlertidig nøkkel og er ment for testing på en ny installasjon.

## Åpne og bygge

1. Installer [Android Studio](https://developer.android.com/studio).
2. Pakk ut ZIP-filen. Velg **Open** og åpne mappen `Matlager` (mappen med `settings.gradle.kts`).
3. La Gradle synkronisere. Installer **Android SDK Platform 36** og **Build Tools 35.0.0** hvis Studio ber om det. Bruk Gradle JDK **17 eller 21**.
4. Koble til en Android-telefon med USB-feilsøking, eller start en emulator. Velg **Run app**.
5. For en installerbar APK: kjør `gradlew.bat assembleDebug` i prosjektmappen. Filen ligger i `app/build/outputs/apk/debug/app-debug.apk`.

På Windows kan du også høyreklikke `Bygg-APK.ps1` og velge **Kjør med PowerShell**, eller kjøre `./Bygg-APK.ps1` i en PowerShell-terminal. Skriptet bruker Android Studios Java og SDK, kjører enhetstester og lint, bygger APK og kopierer den til `Matlager-debug.apk`.

På macOS/Linux: `bash ./gradlew testDebugUnitTest lintDebug assembleDebug`.

**Første bygg krever nett for å hente byggeverktøy og biblioteker. Selve appen er laget for å virke uten nett, også første strekkodeskanning.** Minimum Android 8.0 (API 26).

For å installere APK manuelt: overfør den til telefonen, åpne filen og tillat installering fra den aktuelle filbehandleren når Android ber om det. En debug-APK er til lokal utprøving. Videre oppdateringer må signeres med samme nøkkel for å kunne installeres over den gamle appen.

## Bruk

1. Åpne **Hyller** → **Ny hylle**. Lag for eksempel området Matbod og Hylle 1.
2. Velg **Legg til vare** for å åpne kameraet. **Legg til uten strekkode** finnes både på hjemskjermen og øverst til høyre ved kameraet. Du kan fortsatt skrive en kjent strekkode manuelt.
3. Første gang: legg inn navn, eventuelt bilde, antall og hylle. Dato kan stå tomt. Tast seks sifre, for eksempel `121229`. Feltet viser `12.12.29`, og appen lagrer 12. desember 2029. Tosifrede år gjelder 2000–2099. Du kan fortsatt lime inn firesifrede datoer eller trykke **Kalender**. Kryssknappen i datofeltet fjerner datoen.
4. Neste gang huskes navn, bilde, datotype og sist brukte hylle. **Datoen er alltid tom ved en ny registrering.**
5. Åpne produktet for å se varegruppene. **Legg til** registrerer flere av samme produkt, også produkter uten strekkode. **Ta ut** foreslår eldste kjente dato først og bruker varer uten dato etterpå. Du kan også velge en bestemt varegruppe.
6. **Angre siste uttak** legger tilbake akkurat de enhetene som ble trukket fra. Det siste uttaket kan også angres etter at appen er lukket og åpnet.
7. **Endre / flytt** på en varegruppe endrer antall, dato, kommentar eller hylle. Den flytter hele varegruppen.

## Funksjoner i koden

- CameraX + innebygd ML Kit-modell for EAN-13, EAN-8, UPC-A, UPC-E og Code 128. Kameratillatelse, lys og manuell kode.
- Separat produktregister og beholdning i Room. En registrert strekkode er unik; varer uten strekkode har egne produkt-ID-er. UPC-A og tilsvarende EAN-13 normaliseres til samme kode.
- Flere datoer og hyller for samme produkt; antall summeres i oversikten.
- Transaksjonelle uttak som avviser for store eller negative antall. Nullbeholdning fjernes; produktet beholdes.
- Endring av navn, bilde og standardvalg. Endring og sletting av varegrupper. Tomme produkter kan slettes fra registeret.
- Egne områder og hyller, navneendring, sletting av tomme plasser og hyllefilter.
- Søk på produktnavn, strekkode og hylle. Sortering etter navn, dato, plass og antall.
- Datovisning for passert dato, 7 dager, 30 dager, over 30 dager og uten dato. Best før og siste forbruksdag er separate verdier. Varer uten dato utløser ikke datovarsler.
- Lys modus, mørk modus og telefonens tema.
- Bakgrunnskontroll hver dag, hver tredje dag eller ukentlig med WorkManager og justerbar grense på 1–365 dager. Android kan forsinke varsler ved batterisparing.
- Bilder fra kamera eller galleri kopieres til appens private lagring. Bildestørrelse reduseres og EXIF-rotasjon brukes.
- CSV-eksport/import og full ZIP-sikkerhetskopi med bilder, innstillinger, beholdning, registre og siste angremulighet.

## CSV og sikkerhetskopier

CSV er UTF-8 med BOM, semikolon, siterte felt og ISO-datoer (`2027-06-15`). Ledende nuller i strekkoder beskyttes med apostrof. Tekst som kan tolkes som Excel-formler, escapes. CSV bruker disse kolonnene i rekkefølge:

`varegruppe_id;strekkode;produktnavn;antall;datotype;dato;omrade;hylle;kommentar;registrert_ms;produkt_id`

Tomme strekkode- og datofelt betyr at opplysningen mangler. `produkt_id` bevarer identiteten til varer uten strekkode; to ulike produkter med samme navn slås ikke sammen. Import støtter også tidligere eksportfiler med ti kolonner. Sikkerhetskopiformat 2 støtter manglende kode/dato; sikkerhetskopier fra versjon 1 kan fortsatt gjenopprettes.

Importer en fil eksportert fra Matlager, eller bruk nøyaktig disse overskriftene. Importen er tillegg, ikke en oppdatering av eksisterende rader. Bevar `varegruppe_id` ved vanlig eksport/import. Tidligere brukte ID-er huskes selv etter at varen er brukt opp; import av en gammel fil skal ikke gjenopplive forbrukte varer. Identiske rader kontrolleres også. Nye varer bør normalt registreres i appen.

CSV inneholder aktiv beholdning. Bilder, tomme produkter, tomme hyller og innstillinger følger bare med den fulle sikkerhetskopien. En vilkårlig eksisterende Excel-liste kan ikke importeres direkte uten å tilpasses kolonnene.

ZIP-sikkerhetskopien inneholder en konsistent, versjonert JSON-eksport av hele det logiske databaseinnholdet og bildene. Dette unngår å kopiere en åpen SQLite/WAL-fil. Gjenoppretting validerer filen først, viser en bekreftelse, kopierer bilder med nye filnavn og erstatter data i én databasetransaksjon. Gamle data beholdes hvis validering eller transaksjon feiler. Maksimal utpakket størrelse er 300 MB; CSV-grensen er 10 MB.

Sikkerhetskopier er vanlige ZIP-filer uten kryptering. Lagre dem der du selv vil oppbevare dem. Avinstallering fjerner lokale data; ta backup før telefonbytte.

## Kode og videre utvikling

| Mappe | Innhold |
| --- | --- |
| `app/src/main/java/no/berlar/matlager/data` | Entiteter, Room, regler, import/eksport og bilder |
| `app/src/main/java/no/berlar/matlager/ui` | Compose-skjermer og ViewModel |
| `app/src/main/java/no/berlar/matlager/reminders` | Daglige påminnelser |
| `app/src/test` | JVM-tester for uttaksregler, CSV og sikkerhetskopiformat |
| `app/src/androidTest` | Room-, transaksjons-, import-, backup- og persistensintegrasjonstester |
| `.github/workflows/android.yml` | Valgfritt bygg av APK og test-/lint-rapporter i GitHub Actions |

Teknologi: Kotlin 2.1.20, AGP 8.9.2, Gradle 8.11.1, Compose BOM 2025.04.01, Room 2.7.1, CameraX 1.4.2, ML Kit 17.3.0 og WorkManager 2.10.1. Versjonene er festet for et forutsigbart første bygg.

Room-skjemaene for databaseversjon 1 og 2 er inkludert i `app/schemas`. Migreringen fra 1 til 2 beholder eksisterende data og tillater manglende kode/dato. Øk databaseversjonen og lag migreringer før senere databaseendringer; ikke bruk destruktiv migrering. UUID-er for produkter, hyller og varegrupper gir et utgangspunkt for senere synkronisering. Nettverk, kontoer, konfliktløsing og synkronisering er ikke implementert i denne versjonen.

Koden ligger på [GitHub](https://github.com/Berlartwitch/matlager-android). GitHub Actions bygger og tester begge plattformene ved relevante kodeendringer. For APK-er som kan oppdatere Matlager 1.1 og nyere, kan eieren legge den eksisterende nøkkelen som Base64 i Actions-hemmeligheten `MATLAGER_KEYSTORE_BASE64`. Den brukes bare ved signering etter at testene har bestått på hovedgrenen. Behold en privat, separat sikkerhetskopi av nøkkelen. For lokal signering legges `debug.keystore` i `.ci-signing/` i prosjektroten.

## Tester

```text
gradlew.bat testDebugUnitTest lintDebug assembleDebug
gradlew.bat connectedDebugAndroidTest
```

Siste kommando krever tilkoblet telefon eller emulator. Se teststatus og telefonkontroll i `TESTSTATUS.md`.

Dokumentasjon: [AGP og JDK/Gradle](https://developer.android.com/build/releases/agp-8-9-0-release-notes), [ML Kit offline-skanning](https://developers.google.com/ml-kit/vision/barcode-scanning/android), [Room](https://developer.android.com/jetpack/androidx/releases/room), [Compose BOM](https://android-developers.googleblog.com/2025/04/whats-new-in-jetpack-compose-april-25.html), [CameraX](https://developer.android.com/jetpack/androidx/releases/camera), [WorkManager](https://developer.android.com/jetpack/androidx/releases/work).
