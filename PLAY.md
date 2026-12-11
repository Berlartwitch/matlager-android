# Matlager 1.9.1 i Google Play

## Når du oppretter appen

Bruk **Matlager**, pakkenavn `no.berlar.matlager.app`, norsk bokmål og en offentlig e-postadresse du følger med på. Velg app og gratis hvis du vil tilby den gratis. Det er du som utvikler som godtar erklæringene. «Opprett app» oppretter oppføringen. Publisering skjer senere.

1. **Programretningslinjer.** Les [reglene](https://play.google.com/about/developer-content-policy/) og bekreft bare det du kan stå inne for. Fullfør butikkoppføring, personvern, datasikkerhet, tilgang, målgruppe, reklame og aldersmerking før innsending til aktuell test eller publisering.
2. **Play-appsignering.** Godta hvis du er enig i vilkårene. Ved første utgave kan Google opprette og forvalte appsigneringsnøkkelen. Last opp den signerte `Matlager-1.9.1.aab`. Oppbevar den separate opplastingsnøkkelen og passordet privat. Versjon 1.9.1 bruker versjonskode 11 og samme opplastingsnøkkel som 1.9.0.
3. **USAs eksportregler.** Matlager fører varebeholdning. Kryptering beskytter bare appens egne delingsmeldinger. Appen tilbyr verken generell filkryptering, fri meldingsutveksling, VPN eller et kryptografibibliotek for andre apper. [BIS, eksempel 4 og listen over lagerstyring](https://www.bis.gov/learn-support/encryption-controls/5a002-a.1-a.5) taler for at denne funksjonen faller utenfor de omtalte kontrollene. Dette er en vurdering av formålet, ingen formell klassifisering. Sjekk også distribusjonsland, sanksjoner, mottakere og sluttbruk. Ved tvil kan du be BIS om veiledning før du bekrefter. Se [Googles eksportveiledning](https://support.google.com/googleplay/android-developer/answer/113770).

## Punktene i Play Console

| Punkt | Hva du fyller ut for Matlager |
| --- | --- |
| Angi personvernregler | Kopier den offentlige adressen under **Personvern** nedenfor. |
| Påloggingsinformasjon | Lageret åpnes uten konto. En delt gruppe krever godkjenning fra den som eier gruppa. Bruk den engelske teksten under **Tilgang for Google ved gjennomgang** for å forklare hvordan to testtelefoner får tilgang. |
| Annonser | Velg **Nei**. |
| Innholdsvurdering | Fyll ut spørreskjemaet for en vanlig bruksapp. Oppgi at godkjente gruppemedlemmer kan dele egne produktbilder, navn og notater privat med hverandre når det spørres om slikt innhold. |
| Målgruppe | Velg alderen du faktisk lager og markedsfører appen for. Hvis målgruppen er voksne som holder styr på hjemmelageret, velg **18 år og eldre**. |
| Datasikkerhet | Start med **Ja**. Se tabellen nedenfor for skanneren, valgfritt navnesøk og gruppedeling. |
| Offentlige apper | Velg **Nei** på om appen er fra eller representerer en offentlig myndighet. |
| Økonomifunksjoner | Velg **Ingen**. Å ta betalt for nedlasting gjør ikke lageroversikten til en finanstjeneste. |
| Helse | Velg at appen **ikke har helsefunksjoner**. Den registrerer varer, antall og datoer. |
| Appkategori og kontaktinformasjon | Velg **App → Hus og hjem**. Oppgi en offentlig e-postadresse du følger med på. Du kan også legge til GitHub som nettsted. |
| Butikkoppføring | Bruk **Matlager** som navn. Kort og lang beskrivelse står nederst. Legg ved appikon, funksjonsgrafikk og skjermbilder fra appen. |
| Opprett en selgerkonto | Sett opp betalingsprofilen hvis du skal ta betalt for appen. |
| Angi prisen | Velg ønsket pris hvis du skal selge den. Når appen først er tilbudt gratis, krever Google et nytt pakkenavn for senere å ta betalt for nedlasting. |

Googles veiledninger om [appinnhold](https://support.google.com/googleplay/android-developer/answer/9859455), [butikkoppføring og kontakt](https://support.google.com/googleplay/android-developer/answer/9859152) og [priser](https://support.google.com/googleplay/android-developer/answer/6334373).

## Personvern

Lim inn denne offentlige adressen i feltet for personvernerklæring.

https://raw.githubusercontent.com/Berlartwitch/matlager-android/refs/heads/beta/1.9/PRIVACY.txt

Den samme teksten ligger under **Innstillinger → Personvernerklæring**, også uten nett. Hold nettversjonen oppdatert på denne adressen ved senere utgaver. Følg med på GitHub Issues. Gi også brukerne en privat kontaktmulighet via butikkens e-postadresse. Kontroller at utviklerinformasjon og kontakt er riktige før innsending.

## Datasikkerhet for 1.9

**Start med ja på om appen samler inn eller deler opplysningstyper.** Google ML Kit kan overføre tekniske data selv om lageret er lokalt. Sjekk de endelige svarene mot alle versjoner som distribueres med dette pakkenavnet og leverandørenes faktiske praksis. Skjemaet skiller mellom innsamling og deling.

| Funksjon | Hva du må vurdere i skjemaet |
| --- | --- |
| Skanning | Kamera leser koder lokalt. Den innebygde ML Kit-skanneren kan sende installasjons-ID, enhets- og appinformasjon, funksjonsbruk, ytelse og feilkoder til Google over HTTPS. Vurder enhets-ID eller andre ID-er, appinteraksjoner og diagnostikk/ytelse. Formålet er analyse og feilsøking. Appen har ingen egen bryter for denne telemetrien. |
| Navnesøk | Valgfritt, avventer aktivt valg. Open Food Facts mottar strekkode, produktfelter, appversjon og IP-adresse over HTTPS. Formålet er appfunksjonalitet. Vurder søkehistorikk i appen og identifikatorer. Kontroller leverandørens bruk og lagring før du eventuelt oppgir kortvarig behandling eller unntak fra deling. |
| Gruppedeling | Valgfritt. Visningsnavn, vareopplysninger, kommentarer, bilder, tidspunkt og gruppeinformasjon deles med brukere. Eieren mottar og videreformidler endringer. Vurder navn, bilder, brukergenerert innhold og identifikatorer. Meldinger krypteres før overføring. Serverne kan se metadata som IP-adresse, tidspunkt og kanal. Nettsynk bruker WSS. Lokalnettet bruker krypterte meldinger og lokal oppdagelse. |
| Kopier og sletting | Lokale data alene regnes normalt ikke som innsamling. Brukeren velger hvor eksporten lagres. ZIP og CSV er uten passord. Sletting på telefonen fjerner ikke andres kopier, eksport eller eksterne logger. Ikke lov sletting hos tredjepart uten grunnlag. |

Bruk bare unntak for brukerinitiert deling eller ende-til-ende-kryptering når vilkårene gjelder for den enkelte overføringen. Vurder lesbare metadata separat. Avklar om noen leverandør utleder posisjon fra IP før du besvarer posisjonsspørsmål. Ingen konto opprettes i Matlager. Appen viser ingen reklame. Den bruker kamera og systemets filvelger. Den ber ikke om GPS-posisjon. En hylle er et brukerskrevet navn.

- [Googles skjema for datasikkerhet](https://support.google.com/googleplay/android-developer/answer/10787469)
- [Opplysninger fra Google ML Kit](https://developers.google.com/ml-kit/android-data-disclosure)
- [Krav til personvern](https://support.google.com/googleplay/android-developer/answer/10144311)

## Test og innsending

Last opp AAB til intern test først. Prøv butikkversjonen på to telefoner med testdata, kamera, varsler, avvist navnesøk, gjenoppretting, lokalnett uten internett og fjerning av et medlem. Kontroller rapporten fra Google. Offentlige meldingsservere er testtjenester med usikker tilgjengelighet. Avklar vilkår og drift før bred lansering. Egen server eller kun lokalnett kan velges i appen.

Legg til ekte skjermbilder, ikon, funksjonsgrafikk og kontaktopplysninger. Kontroller målgruppe og innholdsregler for gruppedeling. For nyere personlige utviklerkontoer krever Google normalt [lukket test](https://support.google.com/googleplay/android-developer/answer/14151465) med minst 12 påmeldte testere sammenhengende i 14 dager før du kan søke om produksjonstilgang. Følg kravene i din konsoll.

### Tilgang for Google ved gjennomgang

No account, subscription or login is required. Create a shelf, then add an item manually or scan a barcode. Product lookup is optional. To test sharing, use two phones on the same Wi-Fi. On both, open Settings and select English. Enable Local network only on both. On the first phone choose Create group, Create sharing code and Show QR code. On the second choose Use a code, Scan QR code and Request access. Compare verification codes and approve on the first phone. Reviewers can create their own group.

## Kort beskrivelse

Hold styr på varer, hyller og datoer uten nett. Del lageret med familien.

## Butikktekst

Skann strekkoden eller legg inn en vare med navn og bilde. Velg hylle, antall og eventuell dato. Matlager passer til mat, beredskapslager og andre ting du vil holde oversikt over.

Se hva du bør bruke først, og velg hvilke varsler du vil ha. Du kan registrere og ta ut varer uten internett. Med nett kan du velge å få forslag til produktnavn.

Del lageret med familien. Du godkjenner hver telefon og kan fjerne tilgangen senere. Se hvem som la inn varene og når. Dere kan synkronisere over lokalnettet selv når internett er nede. Nettdeling og bakgrunnssynk er valgfritt.

Appen lagrer automatiske kopier på telefonen. Eksporter en sikkerhetskopi med bilder når du skal bytte telefon.
