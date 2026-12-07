# Egen server for Matlager Familie

Dette er valgfritt. Du trenger en maskin med Docker Compose, et domenenavn som peker til maskinen, og tilgang utenfra på TCP 80 og 443. Drift og domene kan koste penger. Appen bruker de to offentlige testtjenestene hvis du lar bryteren for egen server stå av.

Kjør i denne mappen på serveren. Bytt ut domenet og oppbevar filen privat. Lag bare én nøkkel per server.

```sh
umask 077
test ! -e .env && printf 'DOMAIN=sync.example.org\nACCESS_PATH=%s\n' "$(openssl rand -hex 32)" > .env
docker compose up -d
docker compose ps
```

Caddy henter sertifikat og slipper bare WebSocket-trafikk på den hemmelige stien videre til Mosquitto. MQTT-porten skal bare være tilgjengelig i Docker-nettet. Oppdater med `docker compose pull && docker compose up -d`.

Velg **Innstillinger → Opprett gruppe → Bruk egen server**. Lim inn `wss://sync.example.org/HEMMELIG_STI/mqtt` med domenet og verdien av ACCESS_PATH. Koden du sender til gruppen inneholder serveradressen. Alle med koden kan bruke transporten. Eieren må godkjenne hver telefon separat før den får lagerdata.

Fra 1.7 må serveren støtte MQTT 5, WebSocket, abonnement på underemner og meldinger med utløpstid. Oppdater både compose-filen og Mosquitto-konfigurasjonen fra denne grenen hvis du brukte 1.6. Behold din private .env. Start på nytt med `docker compose up -d --force-recreate`.

Når mellomlagring er på, ber telefonene serveren beholde krypterte meldinger i opptil ett døgn per sending. Volumet messages gir Mosquitto lagring mellom omstarter. Driftseieren må selv håndtere logger, eventuelle sikkerhetskopier av volumet og sletting. Ved direkte deling på lokalnettet trengs ingen server. Ved bytte av server må du lage en ny gruppe. Ved lekkasje av stien bør du også skifte ACCESS_PATH og starte proxyen på nytt.
