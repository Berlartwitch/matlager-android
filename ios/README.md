# Matlager for iPhone og iPad

Åpne `Matlager.xcodeproj` i Xcode på Mac. Appen støtter iOS og iPadOS 17 eller nyere. Første bygg henter ZIPFoundation 0.9.20. Lageret og strekkodeskanneren fungerer lokalt, uten konto eller nett.

## Kjør på iPhone

1. Logg inn med Apple-kontoen din i Xcode under **Settings → Accounts**.
2. Velg **Matlager → Signing & Capabilities** og velg teamet ditt under **Team**. Endre Bundle Identifier hvis Xcode sier at den allerede er i bruk.
3. Koble til iPhone, velg den som mål i Xcode og trykk **Run**. Slå på utviklermodus på telefonen hvis Xcode ber om det.

GitHub Actions bygger og tester prosjektet uten en Apple-konto. Simulatorbygget kan åpnes i Simulator på Mac. Appen må signeres med et Apple-team for å kunne kjøres på en fysisk iPhone. TestFlight og App Store bruker et team i Apple Developer Program.

## Flytt lageret fra Android

Velg **Innstillinger → Lagre sikkerhetskopi** på Android. Overfør ZIP-filen til Filer på iPhone. Velg deretter **Innstillinger → Gjenopprett sikkerhetskopi** i iPhone-appen. Sjekk forhåndsvisningen før du erstatter lageret. Kopien kan inneholde produktbilder, hyller, datoer og beholdning. Både sikkerhetskopiformat 1 og 2 støttes. CSV kan også brukes til å flytte varegrupper uten bilder.

## Bruk

**Legg til vare** åpner skanneren. Bruk **Legg til uten strekkode** eller skriv inn koden hvis kameraet ikke kan brukes. Du kan legge til både mat og andre ting med navn og valgfritt bilde. Velg eller lag en hylle i registreringen. Dato kan stå tom eller velges med **Kalender**. Tast `121229` for å få `12.12.29`, som lagres som 12. desember 2029. Tosifrede år gjelder 2000–2099. Firesifrede år og tidligere datoformater støttes fortsatt.

Lageroversikten viser antall per produkt. Åpne et produkt for å fylle på, flytte eller ta ut varer. Du kan også skanne varen fra **Ta ut varer** på Hjem. Uttak bruker tidligste dato først, og du kan angre siste uttak fra Hjem. Varsler om dato aktiveres i Innstillinger. iOS planlegger varsler lokalt, og appen oppdaterer planen når den åpnes eller lageret endres. Android- og iPhone-versjonene utveksler lagerdata via sikkerhetskopier og CSV-filer.

[Apple – kjør appen på en fysisk enhet](https://developer.apple.com/documentation/xcode/running-your-app-on-simulated-or-physical-devices)

