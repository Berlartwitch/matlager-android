# Matlager Familie · utkast til Google Play

Denne grenen er en Android-beta. CI lager en signert test-APK og en usignert Android App Bundle med mål-API 36. Ikke send inn testpakken som endelig utgave. Velg varig pakkenavn og sikker opplastingsnøkkel før første innsending. Oppbevar nøkkelen utenfor Git. Kontroller at tidligere brukere kan flytte lageret med ZIP.

## Kort beskrivelse

Hold styr på varer, hyller og datoer uten nett. Del lageret med familien.

## Butikktekst

Skann strekkoden eller legg inn en vare med navn og bilde. Velg hvor den ligger, hvor mange du har og om du vil registrere en dato. Matlager passer til mat, beredskap og andre ting du vil holde oversikt over.

Se hva du bør bruke først, velg hvilke varsler du vil ha og finn riktig hylle. Du kan registrere og ta ut varer uten internett. Med nett kan appen foreslå navn på ukjente produkter.

Del lageret med familien. Du godkjenner hver telefon og kan fjerne tilgangen senere. På varegruppene ser du navn og tidspunkt for registrering. Skann en QR-kode for å bli med. På samme lokalnett kan dere synke selv uten internett. Med nettdeling kan krypterte oppdateringer vente til neste gang telefonene får kontakt. Du kan også velge bakgrunnssynk.

Appen lagrer automatiske kopier på telefonen. Eksporter en sikkerhetskopi med bilder når du skal bytte telefon.

## Før innsending

- Velg offentlig kontaktadresse og utviklernavn. Fullfør personvernteksten med ansvarlig, kontakt, lagringstid og rutiner for sletting. Legg teksten på en offentlig URL og oppdater appen.
- Kontroller dataflyt og tredjepartsbiblioteker, inkludert ML Kit, Open Food Facts og meldingsserverne. Fyll ut datasikkerhet, målgruppe, reklame og aldersgrense. Forklar godkjenningsflyten for testere.
- Avklar stabil drift av synk. Egen server er valgfri og må settes opp separat.
- Test signert utgave på fysiske telefoner, inkludert kamera, tillatelser, sikkerhetskopier, store lagre, nettbytte og Android med 16 KB minnesider.
- Klargjør butikkikon, grafikk og ekte skjermbilder uten private opplysninger. Fullfør eventuell lukket test i Play Console.
