package no.berlar.matlager.language

import java.util.Locale

enum class Language(val tag: String, val nativeName: String) {
    NB("nb", "Norsk bokmål"), EN("en", "English"), SV("sv", "Svenska"), DA("da", "Dansk");

    companion object {
        @Volatile var current = NB
            internal set

        fun resolve(choice: String, phone: Locale): Language {
            val tag = if (choice == "system") phone.language else choice
            return entries.firstOrNull { it.tag == tag } ?: NB
        }
    }
}

// Only format trusted templates. Product names, shelf names and other user data
// are arguments and never looked up, translated or interpreted as format strings.
enum class Words(val nb: String, val en: String, val sv: String, val da: String) {
    BACKUP_FAILED(
        "Automatisk kopi mislyktes. Sjekk ledig plass og lag en manuell kopi.",
        "Automatic backup failed. Check free space and make a manual backup.",
        "Automatisk säkerhetskopiering misslyckades. Kontrollera ledigt utrymme och gör en manuell kopia.",
        "Automatisk sikkerhedskopiering mislykkedes. Tjek ledig plads, og lav en manuel kopi."
    ),
    COULD_NOT_OPEN_THE_FILE(
        "Kunne ikke åpne filen.",
        "Could not open the file.",
        "Kunde inte öppna filen.",
        "Kunne ikke åbne filen."
    ),
    BATCH_ID_CONFLICT(
        "En varegruppe-ID tilhører et annet produkt. Importen ble avbrutt.",
        "A batch ID belongs to another product. Import stopped.",
        "Ett parti-ID tillhör en annan produkt. Importen avbröts.",
        "Et parti-id tilhører et andet produkt. Importen blev afbrudt."
    ),
    THIS_PRODUCT_ID_BELONGS_TO_A(
        "Produkt-ID-en tilhører en annen strekkode.",
        "This product ID belongs to a different barcode.",
        "Produktens ID hör till en annan streckkod.",
        "Produktets id hører til en anden stregkode."
    ),
    BACKUP_MISSING_PHOTO(
        "Produktbildet %s mangler. Sikkerhetskopien ble ikke fullført.",
        "Photo %s is missing. Backup incomplete.",
        "Bilden %s saknas. Kopian är ofullständig.",
        "Billedet %s mangler. Kopien er ufuldstændig."
    ),
    INVALID_BACKUP(
        "Ugyldig sikkerhetskopi.",
        "Invalid backup.",
        "Ogiltig säkerhetskopia.",
        "Ugyldig sikkerhedskopi."
    ),
    INVALID_FILE_IN_BACKUP(
        "Ugyldig fil i sikkerhetskopien.",
        "Invalid file in backup.",
        "Ogiltig fil i säkerhetskopian.",
        "Ugyldig fil i sikkerhedskopien."
    ),
    BACKUP_EXCEEDS_300_MB_UNPACKED(
        "Sikkerhetskopien er for stor (maks 300 MB utpakket).",
        "Backup exceeds 300 MB unpacked.",
        "Kopian överstiger 300 MB uppackad.",
        "Kopien overstiger 300 MB udpakket."
    ),
    A_PRODUCT_PHOTO_IS_MISSING_FROM(
        "Sikkerhetskopien mangler et produktbilde.",
        "A product photo is missing from the backup.",
        "En produktbild saknas i kopian.",
        "Der mangler et produktbillede i kopien."
    ),
    STOP_BEFORE_RESTORE(
        "Avslutt deling før du gjenoppretter. Det beskytter de andres lager.",
        "Stop sharing before restoring to protect everyone’s inventory.",
        "Avsluta delningen före återställning för att skydda andras lager.",
        "Stop deling før gendannelse for at beskytte de andres lager."
    ),
    COULD_NOT_SAVE_A_LOCAL_BACKUP(
        "Kunne ikke lagre lokal kopi.",
        "Could not save a local backup.",
        "Kunde inte spara en lokal kopia.",
        "Kunne ikke gemme en lokal kopi."
    ),
    CLEAR_PARTIAL(
        "Lageret er tømt, men enkelte lokale filer kunne ikke fjernes.",
        "Inventory cleared. Some local files could not be removed.",
        "Lagret är tömt. Vissa lokala filer kunde inte tas bort.",
        "Lageret er tømt. Nogle lokale filer kunne ikke fjernes."
    ),
    FILE_TOO_LARGE(
        "Filen er større enn tillatt.",
        "File too large.",
        "Filen är för stor.",
        "Filen er for stor."
    ),
    CSV_EXCEEDS_10_MB(
        "CSV-filen er for stor (maks 10 MB).",
        "CSV exceeds 10 MB.",
        "CSV-filen överstiger 10 MB.",
        "CSV-filen overstiger 10 MB."
    ),
    CSV_HEADER_ERROR(
        "Bruk CSV-formatet fra Matlager. Kolonneoverskriftene stemmer ikke.",
        "Use the Matlager CSV format. Column headings do not match.",
        "Använd Matlagers CSV-format. Kolumnrubrikerna stämmer inte.",
        "Brug Matlagers CSV-format. Kolonneoverskrifterne stemmer ikke."
    ),
    CSV_PRODUCT_ID_REQUIRED(
        "Varer uten strekkode må ha produkt_id fra Matlager-eksporten.",
        "Items without barcodes need produkt_id from the Matlager export.",
        "Varor utan streckkod behöver produkt_id från Matlager-exporten.",
        "Varer uden stregkode kræver produkt_id fra Matlager-eksporten."
    ),
    CSV_ROW_ERROR(
        "Ugyldig innhold på CSV-rad %s. %s",
        "Invalid CSV row %s. %s",
        "Ogiltig CSV-rad %s. %s",
        "Ugyldig CSV-række %s. %s"
    ),
    DUPLICATE_BATCH_IDS_IN_CSV(
        "CSV-filen har duplikate varegruppe-ID-er.",
        "Duplicate batch IDs in CSV.",
        "Dubbla parti-ID:n i CSV-filen.",
        "Dublerede parti-id’er i CSV-filen."
    ),
    INVALID_TEXT_AFTER_A_QUOTATION_MARK(
        "Ugyldig tekst etter anførselstegn.",
        "Invalid text after a quotation mark.",
        "Ogiltig text efter citattecken.",
        "Ugyldig tekst efter anførselstegn."
    ),
    UNCLOSED_TEXT_FIELD_IN_CSV(
        "CSV-filen har et uavsluttet tekstfelt.",
        "Unclosed text field in CSV.",
        "Oavslutat textfält i CSV-filen.",
        "Uafsluttet tekstfelt i CSV-filen."
    ),
    DATE_HINT(
        "Skriv dato som dd.mm.åå, for eksempel 15.06.27.",
        "Enter the date as DD.MM.YY, for example 15.06.27.",
        "Ange datum som DD.MM.ÅÅ, till exempel 15.06.27.",
        "Skriv datoen som DD.MM.ÅÅ, fx 15.06.27."
    ),
    UNKNOWN_BACKUP_VERSION(
        "Ukjent sikkerhetskopiversjon.",
        "Unknown backup version.",
        "Okänd version av säkerhetskopian.",
        "Ukendt version af sikkerhedskopien."
    ),
    DUPLICATE_OR_INVALID_IDS(
        "Duplikate eller ugyldige ID-er.",
        "Duplicate or invalid IDs.",
        "Dubbla eller ogiltiga ID:n.",
        "Dublerede eller ugyldige id’er."
    ),
    DUPLICATE_BARCODES(
        "Duplikate strekkoder.",
        "Duplicate barcodes.",
        "Dubbla streckkoder.",
        "Dublerede stregkoder."
    ),
    DUPLICATE_AREAS(
        "Duplikate områder.",
        "Duplicate areas.",
        "Dubbla områden.",
        "Dublerede områder."
    ),
    DUPLICATE_SHELVES(
        "Duplikate hyller.",
        "Duplicate shelves.",
        "Dubbla hyllor.",
        "Dublerede hylder."
    ),
    A_SHELF_HAS_NO_AREA(
        "En hylle mangler område.",
        "A shelf has no area.",
        "En hylla saknar område.",
        "En hylde mangler et område."
    ),
    INVALID_BARCODE(
        "Ugyldig strekkode.",
        "Invalid barcode.",
        "Ogiltig streckkod.",
        "Ugyldig stregkode."
    ),
    INVALID_PHOTO_FILE(
        "Ugyldig bildefil.",
        "Invalid photo file.",
        "Ogiltig bildfil.",
        "Ugyldig billedfil."
    ),
    AN_ITEM_HAS_NO_PRODUCT_OR(
        "En vare mangler produkt eller lagerplass.",
        "An item has no product or location.",
        "En vara saknar produkt eller plats.",
        "En vare mangler produkt eller placering."
    ),
    CHOOSE_1_TO_365_DAYS(
        "Velg mellom 1 og 365 dager.",
        "Choose 1 to 365 days.",
        "Välj 1 till 365 dagar.",
        "Vælg 1 til 365 dage."
    ),
    DEFAULT_PROFILE(
        "Telefon %s",
        "Phone %s",
        "Telefon %s",
        "Telefon %s"
    ),
    USE_A_NAME_WITH_1_40(
        "Velg et navn med 1–40 tegn.",
        "Use a name with 1–40 characters.",
        "Ange ett namn med 1–40 tecken.",
        "Vælg et navn på 1–40 tegn."
    ),
    NOTE_TOO_LONG(
        "Kommentaren er for lang.",
        "Note too long.",
        "Kommentaren är för lång.",
        "Kommentaren er for lang."
    ),
    CHOOSE_A_STORAGE_LOCATION(
        "Velg en lagerplass.",
        "Choose a storage location.",
        "Välj en förvaringsplats.",
        "Vælg en lagerplads."
    ),
    THIS_PRODUCT_NO_LONGER_EXISTS(
        "Produktet finnes ikke lenger.",
        "This product no longer exists.",
        "Produkten finns inte längre.",
        "Produktet findes ikke længere."
    ),
    THIS_BARCODE_BELONGS_TO_ANOTHER_PRODUCT(
        "Strekkoden tilhører et annet produkt.",
        "This barcode belongs to another product.",
        "Streckkoden tillhör en annan produkt.",
        "Stregkoden tilhører et andet produkt."
    ),
    THIS_BATCH_NO_LONGER_EXISTS(
        "Varegruppen finnes ikke lenger.",
        "This batch no longer exists.",
        "Partiet finns inte längre.",
        "Partiet findes ikke længere."
    ),
    THIS_LOCATION_NO_LONGER_EXISTS(
        "Lagerplassen finnes ikke lenger.",
        "This location no longer exists.",
        "Platsen finns inte längre.",
        "Placeringen findes ikke længere."
    ),
    INVALID_PRODUCT(
        "Ugyldig produkt.",
        "Invalid product.",
        "Ogiltig produkt.",
        "Ugyldigt produkt."
    ),
    NOTHING_TO_UNDO(
        "Ingen uttak å angre.",
        "Nothing to undo.",
        "Inget uttag att ångra.",
        "Intet udtag at fortryde."
    ),
    THE_BARCODE_CHANGED_CANNOT_UNDO_REMOVAL(
        "Strekkoden er endret. Uttaket kan ikke angres.",
        "The barcode changed. Cannot undo removal.",
        "Streckkoden har ändrats. Uttaget kan inte ångras.",
        "Stregkoden er ændret. Udtaget kan ikke fortrydes."
    ),
    REMOVE_ALL_STOCK_BEFORE_DELETING_THE(
        "Ta ut alle varene før produktet slettes.",
        "Remove all stock before deleting the product.",
        "Ta ut alla varor innan du tar bort produkten.",
        "Tag alle varer ud, før du sletter produktet."
    ),
    AREA_ALREADY_EXISTS(
        "Området finnes allerede.",
        "Area already exists.",
        "Området finns redan.",
        "Området findes allerede."
    ),
    SHELF_ALREADY_EXISTS(
        "Hyllen finnes allerede.",
        "Shelf already exists.",
        "Hyllan finns redan.",
        "Hylden findes allerede."
    ),
    THIS_AREA_NO_LONGER_EXISTS(
        "Området finnes ikke lenger.",
        "This area no longer exists.",
        "Området finns inte längre.",
        "Området findes ikke længere."
    ),
    MOVE_THE_ITEMS_FIRST_ONLY_EMPTY(
        "Flytt varene først. Bare tomme hyller kan slettes.",
        "Move the items first. Only empty shelves can be deleted.",
        "Flytta varorna först. Bara tomma hyllor kan tas bort.",
        "Flyt varerne først. Kun tomme hylder kan slettes."
    ),
    DELETE_THE_EMPTY_SHELVES_FIRST(
        "Slett de tomme hyllene først.",
        "Delete the empty shelves first.",
        "Ta bort de tomma hyllorna först.",
        "Slet de tomme hylder først."
    ),
    BEST_BEFORE(
        "Best før",
        "Best before",
        "Bäst före",
        "Bedst før"
    ),
    USE_BY(
        "Siste forbruksdag",
        "Use by",
        "Sista förbrukningsdag",
        "Sidste anvendelsesdato"
    ),
    UNKNOWN_DATE_TYPE(
        "Ukjent datotype: %s",
        "Unknown date type (%s).",
        "Okänd datumtyp (%s).",
        "Ukendt datotype (%s)."
    ),
    CHOOSE_LOCATION(
        "Velg lagerplass",
        "Choose location",
        "Välj plats",
        "Vælg placering"
    ),
    ENTER_A_VALID_BARCODE(
        "Skriv en gyldig strekkode.",
        "Enter a valid barcode.",
        "Ange en giltig streckkod.",
        "Skriv en gyldig stregkode."
    ),
    USE_1_200_CHARACTERS_FOR_THE(
        "Navnet må ha 1–200 tegn.",
        "Use 1–200 characters for the name.",
        "Namnet måste ha 1–200 tecken.",
        "Navnet skal have 1–200 tegn."
    ),
    QUANTITY_MUST_BE_BETWEEN_1_AND(
        "Antall må være mellom 1 og %s.",
        "Quantity must be between 1 and %s.",
        "Antalet måste vara mellan 1 och %s.",
        "Antallet skal være mellem 1 og %s."
    ),
    CHOOSE_A_VALID_DATE(
        "Velg en gyldig dato.",
        "Choose a valid date.",
        "Välj ett giltigt datum.",
        "Vælg en gyldig dato."
    ),
    NOT_ENOUGH_IN_STOCK(
        "Det er ikke så mange varer på lager.",
        "Not enough in stock.",
        "Det finns inte så många i lager.",
        "Der er ikke så mange på lager."
    ),
    COULD_NOT_READ_PHOTO(
        "Kunne ikke lese bildet.",
        "Could not read photo.",
        "Kunde inte läsa bilden.",
        "Kunne ikke læse billedet."
    ),
    COULD_NOT_OPEN_PHOTO(
        "Kunne ikke åpne bildet.",
        "Could not open photo.",
        "Kunde inte öppna bilden.",
        "Kunne ikke åbne billedet."
    ),
    COULD_NOT_SAVE_PHOTO(
        "Kunne ikke lagre bildet.",
        "Could not save photo.",
        "Kunde inte spara bilden.",
        "Kunne ikke gemme billedet."
    ),
    EXPIRY_REMINDERS(
        "Holdbarhet",
        "Expiry reminders",
        "Hållbarhet",
        "Holdbarhed"
    ),
    REMINDER_TITLE(
        "Varer du bør sjekke · %s",
        "Items to check · %s",
        "Varor att kontrollera · %s",
        "Varer til tjek · %s"
    ),
    REMINDER_BODY(
        "Se varer med passert dato eller dato innen %s dager.",
        "Check dates that have passed or fall within %s days.",
        "Kontrollera passerade datum och datum inom %s dagar.",
        "Tjek overskredne datoer og datoer inden for %s dage."
    ),
    INVALID_INVITE(
        "Bruk en ny delingskode fra Matlager 1.7–1.9.",
        "Use a new sharing code from Matlager 1.7–1.9.",
        "Använd en ny delningskod från Matlager 1.7–1.9.",
        "Brug en ny delingskode fra Matlager 1.7–1.9."
    ),
    USE_A_SECURE_SERVER_ADDRESS_STARTING(
        "Bruk en sikker serveradresse som begynner med wss://",
        "Use a secure server address starting with wss://",
        "Använd en säker serveradress som börjar med wss://",
        "Brug en sikker serveradresse, der starter med wss://"
    ),
    CONNECTING_TO_SERVER(
        "Kobler til server",
        "Connecting to server",
        "Ansluter till servern",
        "Opretter forbindelse til serveren"
    ),
    CONNECTED_TO_SERVER(
        "Kontakt med server",
        "Connected to server",
        "Ansluten till servern",
        "Forbundet til serveren"
    ),
    WAITING_FOR_SERVER(
        "Venter på server",
        "Waiting for server",
        "Väntar på servern",
        "Venter på serveren"
    ),
    SYNC_INTERRUPTED(
        "Avbrutt synk. Endringene ligger på telefonen.",
        "Sync interrupted. Changes are saved on this phone.",
        "Synkningen avbröts. Ändringar finns på telefonen.",
        "Synkronisering afbrudt. Ændringer er gemt på telefonen."
    ),
    QUANTITY_TOO_HIGH_IN_A_SHARED(
        "For høyt antall i en delt varegruppe.",
        "Quantity too high in a shared batch.",
        "För stort antal i ett delat parti.",
        "For højt antal i et delt parti."
    ),
    WAITING_FOR_THE_GROUP(
        "Venter på andre i gruppen",
        "Waiting for the group",
        "Väntar på gruppen",
        "Venter på gruppen"
    ),
    STOP_EXISTING_SHARING_FIRST(
        "Avslutt eksisterende deling først.",
        "Stop existing sharing first.",
        "Avsluta befintlig delning först.",
        "Stop den nuværende deling først."
    ),
    OWNER(
        "Eier",
        "Owner",
        "Ägare",
        "Ejer"
    ),
    WAITING_FOR_MEMBERS(
        "Venter på medlemmer",
        "Waiting for members",
        "Väntar på medlemmar",
        "Venter på medlemmer"
    ),
    WAITING_FOR_OWNER_APPROVAL(
        "Venter på godkjenning fra eieren",
        "Waiting for owner approval",
        "Väntar på ägarens godkännande",
        "Venter på ejerens godkendelse"
    ),
    ONLY_THE_OWNER_CAN_CHANGE_ACCESS(
        "Bare eieren kan endre tilgang.",
        "Only the owner can change access.",
        "Bara ägaren kan ändra behörigheter.",
        "Kun ejeren kan ændre adgang."
    ),
    REMOVED(
        "Fjernet",
        "Removed",
        "Borttagen",
        "Fjernet"
    ),
    MEMBER_APPROVED(
        "Medlem godkjent",
        "Member approved",
        "Medlem godkänd",
        "Medlem godkendt"
    ),
    ACCESS_REMOVED(
        "Tilgangen er fjernet",
        "Access removed",
        "Åtkomst borttagen",
        "Adgang fjernet"
    ),
    SHARING_STOPPED(
        "Deling avsluttet",
        "Sharing stopped",
        "Delningen avslutad",
        "Deling stoppet"
    ),
    NEW_REQUEST_UNDER_SHARE_INVENTORY(
        "Ny forespørsel under Del lager",
        "New request under Share inventory",
        "Ny förfrågan under Dela lager",
        "Ny anmodning under Del lager"
    ),
    ACCESS_ENDED(
        "Tilgangen er avsluttet. Du beholder lageret på telefonen.",
        "Access ended. Your inventory stays on this phone.",
        "Åtkomsten har upphört. Du behåller lagret på telefonen.",
        "Adgangen er ophørt. Du beholder lageret på telefonen."
    ),
    COULD_NOT_SAVE_SYNC_DATA(
        "Kunne ikke lagre synkdata.",
        "Could not save sync data.",
        "Kunde inte spara synkdata.",
        "Kunne ikke gemme synkdata."
    ),
    INVENTORY_TOO_LARGE_FOR_GROUP_SYNC(
        "Lageret er for stort for gruppesynk.",
        "Inventory too large for group sync.",
        "Lagret är för stort för gruppsynk.",
        "Lageret er for stort til gruppesynkronisering."
    ),
    PHOTO_TOO_LARGE_TO_SYNC(
        "Bildet er for stort for synk.",
        "Photo too large to sync.",
        "Bilden är för stor för synkning.",
        "Billedet er for stort til synkronisering."
    ),
    WAITING_FOR_MEMBERS_TO_CONFIRM(
        "Venter på bekreftelse fra medlemmene.",
        "Waiting for members to confirm.",
        "Väntar på bekräftelse från medlemmarna.",
        "Venter på bekræftelse fra medlemmerne."
    ),
    WAITING_FOR_OWNER_CHANGES_SAVED_ON(
        "Venter på eieren. Endringer er lagret på telefonen.",
        "Waiting for owner. Changes saved on this phone.",
        "Väntar på ägaren. Ändringar sparade på telefonen.",
        "Venter på ejeren. Ændringer gemt på telefonen."
    ),
    FETCHING_PHOTOS(
        "Henter bilder …",
        "Fetching photos …",
        "Hämtar bilder …",
        "Henter billeder …"
    ),
    SYNC_PROGRESS(
        "Synkroniserer med gruppen · %s av %s har bekreftet",
        "Syncing · %s of %s confirmed",
        "Synkar · %s av %s har bekräftat",
        "Synkroniserer · %s af %s har bekræftet"
    ),
    ONE_PHONE_CONFIRMED_THE_SAME_INVENTORY(
        "Én telefon har bekreftet samme lager",
        "One phone confirmed the same inventory",
        "En telefon har bekräftat samma lager",
        "Én telefon har bekræftet samme lager"
    ),
    PHONES_CONFIRMED_THE_SAME_INVENTORY(
        "%s telefoner har bekreftet samme lager",
        "%s phones confirmed the same inventory",
        "%s telefoner har bekräftat samma lager",
        "%s telefoner har bekræftet samme lager"
    ),
    WAITING_FOR_WI_FI_OR_ETHERNET(
        "Venter på Wi-Fi eller kabelnett",
        "Waiting for Wi-Fi or Ethernet",
        "Väntar på wifi eller kabelnät",
        "Venter på wi-fi eller kabelnet"
    ),
    LOCAL_CONNECTIONS(
        "Lokale forbindelser · %s",
        "Local connections · %s",
        "Lokala anslutningar · %s",
        "Lokale forbindelser · %s"
    ),
    SEARCHING_LOCAL_NETWORK(
        "Søker på lokalnettet",
        "Searching local network",
        "Söker i det lokala nätverket",
        "Søger på lokalnetværket"
    ),
    RETRYING_LOCAL_NETWORK(
        "Prøver lokalnettet på nytt",
        "Retrying local network",
        "Försöker igen på det lokala nätverket",
        "Prøver lokalnetværket igen"
    ),
    SERVER_SHARING_IS_OFF(
        "Serverdeling er slått av",
        "Server sharing is off",
        "Serverdelning är avstängd",
        "Serverdeling er slået fra"
    ),
    WAITING_FOR_WI_FI(
        "Venter på Wi-Fi",
        "Waiting for Wi-Fi",
        "Väntar på wifi",
        "Venter på wi-fi"
    ),
    NO_INTERNET_CONNECTION(
        "Ingen internettforbindelse",
        "No internet connection",
        "Ingen internetanslutning",
        "Ingen internetforbindelse"
    ),
    RETRYING_SERVER(
        "Prøver serveren på nytt",
        "Retrying server",
        "Försöker ansluta till servern igen",
        "Prøver serveren igen"
    ),
    NO_DATE(
        "Uten dato",
        "No date",
        "Utan datum",
        "Uden dato"
    ),
    PRODUCT_PHOTO(
        "Produktbilde",
        "Product photo",
        "Produktbild",
        "Produktbillede"
    ),
    CHOOSE(
        "Velg …",
        "Choose …",
        "Välj …",
        "Vælg …"
    ),
    DATE_OPTIONAL(
        "Dato (valgfritt)",
        "Date (optional)",
        "Datum (valfritt)",
        "Dato (valgfri)"
    ),
    DD_MM_YY(
        "DD.MM.ÅÅ",
        "DD.MM.YY",
        "DD.MM.ÅÅ",
        "DD.MM.ÅÅ"
    ),
    LEAVE_BLANK_TO_ADD_WITHOUT_A(
        "La feltet stå tomt for å legge til uten dato.",
        "Leave blank to add without a date.",
        "Lämna tomt för att lägga till utan datum.",
        "Lad feltet stå tomt for at tilføje uden dato."
    ),
    CLEAR_DATE(
        "Fjern dato",
        "Clear date",
        "Ta bort datum",
        "Fjern dato"
    ),
    CALENDAR(
        "Kalender",
        "Calendar",
        "Kalender",
        "Kalender"
    ),
    CONFIRM(
        "Bekreft",
        "Confirm",
        "Bekräfta",
        "Bekræft"
    ),
    CANCEL(
        "Avbryt",
        "Cancel",
        "Avbryt",
        "Annuller"
    ),
    PRODUCT_NOT_FOUND(
        "Produktet finnes ikke",
        "Product not found",
        "Produkten finns inte",
        "Produktet findes ikke"
    ),
    RETURN_TO_YOUR_INVENTORY(
        "Gå tilbake til lageroversikten.",
        "Return to your inventory.",
        "Gå tillbaka till lageröversikten.",
        "Gå tilbage til lageroversigten."
    ),
    STOCK_COUNT(
        "%s stk på lager",
        "%s in stock",
        "%s st i lager",
        "%s stk. på lager"
    ),
    NO_BARCODE(
        "Uten strekkode",
        "No barcode",
        "Utan streckkod",
        "Uden stregkode"
    ),
    ADD(
        "Legg til",
        "Add",
        "Lägg till",
        "Tilføj"
    ),
    TAKE_OUT(
        "Ta ut",
        "Take out",
        "Ta ut",
        "Tag ud"
    ),
    EDIT_NAME_PHOTO_AND_DEFAULTS(
        "Endre navn, bilde og standardvalg",
        "Edit name, photo and defaults",
        "Ändra namn, bild och standardval",
        "Rediger navn, billede og standardvalg"
    ),
    REMOVAL_UNDONE(
        "Uttaket er angret",
        "Removal undone",
        "Uttaget har ångrats",
        "Udtaget er fortrudt"
    ),
    UNDO_LAST_REMOVAL(
        "Angre siste uttak",
        "Undo last removal",
        "Ångra senaste uttaget",
        "Fortryd seneste udtag"
    ),
    OUT_OF_STOCK(
        "Tomt akkurat nå",
        "Out of stock",
        "Tillfälligt slut",
        "Ikke på lager"
    ),
    WE_LL_REMEMBER_THIS_PRODUCT_NEXT(
        "Produktet huskes neste gang du legger til flere.",
        "We’ll remember this product next time you add it.",
        "Produkten finns kvar nästa gång du fyller på.",
        "Appen husker produktet, næste gang du fylder op."
    ),
    DELETE_FROM_PRODUCT_LIST(
        "Slett produkt fra registeret",
        "Delete from product list",
        "Ta bort ur produktregistret",
        "Slet fra produktlisten"
    ),
    USE_FIRST(
        "Bruk først",
        "Use first",
        "Använd först",
        "Brug først"
    ),
    UNIT_COUNT(
        "%s stk",
        "Qty %s",
        "%s st",
        "%s stk."
    ),
    UNKNOWN_DATE(
        "Ukjent dato",
        "Unknown date",
        "Okänt datum",
        "Ukendt dato"
    ),
    AUTHOR_AND_TIME(
        "Lagt til av %s · %s",
        "Added by %s · %s",
        "Tillagd av %s · %s",
        "Tilføjet af %s · %s"
    ),
    EDIT_MOVE(
        "Endre / flytt",
        "Edit / move",
        "Ändra / flytta",
        "Rediger / flyt"
    ),
    DELETE_BATCH(
        "Slett varegruppe",
        "Delete batch",
        "Ta bort parti",
        "Slet parti"
    ),
    DELETE_THIS_BATCH(
        "Slette varegruppen?",
        "Delete this batch?",
        "Ta bort partiet?",
        "Slet partiet?"
    ),
    DELETE_BATCH_BODY(
        "Dette fjerner %s varer (%s). Produktet blir beholdt.",
        "Quantity to remove · %s (%s). The product stays in your list.",
        "Du tar bort %s st (%s). Produkten finns kvar.",
        "Du fjerner %s stk. (%s). Produktet bevares."
    ),
    DELETE(
        "Slett",
        "Delete",
        "Ta bort",
        "Slet"
    ),
    BATCH_DELETED(
        "Varegruppen er slettet",
        "Batch deleted",
        "Partiet har tagits bort",
        "Partiet er slettet"
    ),
    DELETE_PRODUCT(
        "Slette produktet?",
        "Delete product?",
        "Ta bort produkten?",
        "Slet produktet?"
    ),
    THIS_REMOVES_THE_NAME_BARCODE_AND(
        "Navnet, strekkoden og standardvalgene fjernes fra produktregisteret.",
        "This removes the name, barcode and defaults from your product list.",
        "Namn, streckkod och standardval tas bort från produktregistret.",
        "Navn, stregkode og standardvalg fjernes fra produktlisten."
    ),
    PRODUCT_DELETED(
        "Produktet er slettet",
        "Product deleted",
        "Produkten har tagits bort",
        "Produktet er slettet"
    ),
    TAKE_PRODUCT(
        "Ta ut %s",
        "Take out %s",
        "Ta ut %s",
        "Tag %s ud"
    ),
    QUANTITY(
        "Antall",
        "Quantity",
        "Antal",
        "Antal"
    ),
    TAKE_FROM(
        "Trekk fra",
        "Take from",
        "Ta från",
        "Tag fra"
    ),
    EARLIEST_DATE_FIRST_AUTOMATIC(
        "Eldste dato først (automatisk)",
        "Earliest date first (automatic)",
        "Tidigaste datum först (automatiskt)",
        "Tidligste dato først (automatisk)"
    ),
    BATCH_OPTION(
        "%s · %s · %s stk",
        "%s · %s · Qty %s",
        "%s · %s · %s st",
        "%s · %s · %s stk."
    ),
    AVAILABLE_COUNT(
        "Tilgjengelig: %s stk",
        "Available · %s",
        "Tillgängligt · %s st",
        "Tilgængeligt · %s stk."
    ),
    WITHDRAW_PLAN(
        "%s stk fra %s (%s)",
        "%s from %s (%s)",
        "%s st från %s (%s)",
        "%s stk. fra %s (%s)"
    ),
    CHOOSE_A_QUANTITY_YOU_HAVE_IN(
        "Velg et antall som finnes på lager.",
        "Choose a quantity you have in stock.",
        "Välj ett antal som finns i lager.",
        "Vælg et antal, du har på lager."
    ),
    WITHDRAW_DONE(
        "%s varer tatt ut. Uttaket kan angres.",
        "Removed %s. You can undo this.",
        "Tog ut %s st. Du kan ångra uttaget.",
        "Tog %s stk. ud. Du kan fortryde udtaget."
    ),
    INVENTORY_OVERVIEW(
        "Oversikt i matboden",
        "Inventory overview",
        "Lageröversikt",
        "Lageroversigt"
    ),
    WHAT_YOU_HAVE_AND_WHERE_TO(
        "Det du har. Der du har det.",
        "What you have and where to find it.",
        "Vad du har och var det finns.",
        "Hvad du har, og hvor det står."
    ),
    PRODUCTS(
        "Produkter",
        "Products",
        "Produkter",
        "Produkter"
    ),
    ITEMS_IN_STOCK(
        "Varer på lager",
        "Items in stock",
        "Varor i lager",
        "Varer på lager"
    ),
    WITHIN_DAYS(
        "Innen %s dager",
        "Within %s days",
        "Inom %s dagar",
        "Inden for %s dage"
    ),
    PAST_DATE(
        "Passert dato",
        "Past date",
        "Passerat datum",
        "Dato overskredet"
    ),
    ADD_ITEM(
        "Legg til vare",
        "Add item",
        "Lägg till vara",
        "Tilføj vare"
    ),
    ADD_WITHOUT_BARCODE(
        "Legg til uten strekkode",
        "Add without barcode",
        "Lägg till utan streckkod",
        "Tilføj uden stregkode"
    ),
    TAKE_OUT_ITEMS(
        "Ta ut varer",
        "Take out items",
        "Ta ut varor",
        "Tag varer ud"
    ),
    START_WITH_A_STORAGE_LOCATION(
        "Start med en lagerplass",
        "Start with a storage location",
        "Börja med en förvaringsplats",
        "Start med en lagerplads"
    ),
    CREATE_AN_AREA_SUCH_AS_PANTRY(
        "Lag et område, for eksempel Matbod, og gi hyllene navn.",
        "Create an area such as Pantry and name your shelves.",
        "Skapa ett område, till exempel Skafferi, och namnge hyllorna.",
        "Opret et område, fx Spisekammer, og giv hylderne navne."
    ),
    CREATE_AREA_AND_SHELF(
        "Lag område og hylle",
        "Create area and shelf",
        "Skapa område och hylla",
        "Opret område og hylde"
    ),
    VIEW_INVENTORY(
        "Se matlager",
        "View inventory",
        "Visa lager",
        "Se lager"
    ),
    EXPIRY_DATES(
        "Utløpsdatoer",
        "Expiry dates",
        "Hållbarhetsdatum",
        "Udløbsdatoer"
    ),
    STORAGE_LOCATIONS(
        "Lagerplasser",
        "Storage locations",
        "Förvaringsplatser",
        "Lagerpladser"
    ),
    SEARCH(
        "Søk",
        "Search",
        "Sök",
        "Søg"
    ),
    SEARCH_BY_NAME_BARCODE_OR_SHELF(
        "Søk navn, strekkode eller hylle",
        "Search by name, barcode or shelf",
        "Sök på namn, streckkod eller hylla",
        "Søg på navn, stregkode eller hylde"
    ),
    LOCATION(
        "Lagerplass",
        "Location",
        "Plats",
        "Placering"
    ),
    ALL_LOCATIONS(
        "Alle lagerplasser",
        "All locations",
        "Alla platser",
        "Alle placeringer"
    ),
    SORT_BY(
        "Sorter etter",
        "Sort by",
        "Sortera efter",
        "Sortér efter"
    ),
    ALPHABETICAL(
        "Alfabetisk",
        "Alphabetical",
        "Alfabetiskt",
        "Alfabetisk"
    ),
    EARLIEST_DATE(
        "Nærmeste dato",
        "Earliest date",
        "Tidigaste datum",
        "Nærmeste dato"
    ),
    INCLUDE_OUT_OF_STOCK_PRODUCTS(
        "Vis også produkter uten beholdning",
        "Include out-of-stock products",
        "Visa även produkter som är slut",
        "Vis også udsolgte produkter"
    ),
    NO_ITEMS_HERE(
        "Ingen varer her",
        "No items here",
        "Inga varor här",
        "Ingen varer her"
    ),
    ADD_AN_ITEM_OR_CHANGE_YOUR(
        "Legg til en vare, eller endre søket.",
        "Add an item or change your search.",
        "Lägg till en vara eller ändra sökningen.",
        "Tilføj en vare, eller ændr din søgning."
    ),
    NOTHING_IN_STOCK(
        "Ingen varer på lager",
        "Nothing in stock",
        "Inget i lager",
        "Intet på lager"
    ),
    PAST(
        "Passert",
        "Past",
        "Passerat",
        "Overskredet"
    ),
    DAYS_7_DAYS(
        "7 dager",
        "7 days",
        "7 dagar",
        "7 dage"
    ),
    DAYS_30_DAYS(
        "30 dager",
        "30 days",
        "30 dagar",
        "30 dage"
    ),
    OVER_30_DAYS(
        "Over 30 dager",
        "Over 30 days",
        "Över 30 dagar",
        "Over 30 dage"
    ),
    ALL(
        "Alle",
        "All",
        "Alla",
        "Alle"
    ),
    STOCK_SUMMARY(
        "%s varer · %s varegrupper",
        "Items · %s   Batches · %s",
        "Varor · %s   Partier · %s",
        "Varer · %s   Partier · %s"
    ),
    BEST_BEFORE_REFERS_TO_QUALITY_USE(
        "Best før gjelder kvalitet. Siste forbruksdag gjelder trygghet. Merkingen vises separat for hver varegruppe.",
        "Best before refers to quality. Use by refers to safety. Each batch shows its own label.",
        "Bäst före gäller kvalitet. Sista förbrukningsdag gäller säkerhet. Märkningen visas för varje parti.",
        "Bedst før handler om kvalitet. Sidste anvendelsesdato handler om sikkerhed. Mærkningen vises for hvert parti."
    ),
    NO_MATCHING_ITEMS(
        "Ingen varer i dette utvalget",
        "No matching items",
        "Inga varor i urvalet",
        "Ingen varer i dette udvalg"
    ),
    CHOOSE_ANOTHER_DATE_RANGE_TO_SEE(
        "Velg et annet tidsrom for å se flere varer.",
        "Choose another date range to see more items.",
        "Välj en annan period för att se fler varor.",
        "Vælg en anden periode for at se flere varer."
    ),
    QUANTITY_AND_LOCATION(
        "%s stk · %s",
        "Qty %s · %s",
        "%s st · %s",
        "%s stk. · %s"
    ),
    PAST_USE_BY_DATE(
        "Siste forbruksdag er passert",
        "Past use-by date",
        "Sista förbrukningsdag har passerat",
        "Sidste anvendelsesdato er overskredet"
    ),
    PAST_BEST_BEFORE_DATE(
        "Best før-datoen er passert",
        "Past best-before date",
        "Bäst före-datumet har passerat",
        "Bedst før-datoen er overskredet"
    ),
    HIDE_QR_CODE(
        "Skjul QR-kode",
        "Hide QR code",
        "Dölj QR-kod",
        "Skjul QR-kode"
    ),
    SHOW_QR_CODE(
        "Vis QR-kode",
        "Show QR code",
        "Visa QR-kod",
        "Vis QR-kode"
    ),
    PRIVATE_INVENTORY_INVITATION(
        "Privat invitasjon til lageret",
        "Private inventory invitation",
        "Privat inbjudan till lagret",
        "Privat invitation til lageret"
    ),
    QR_HELP(
        "På den andre telefonen velger du Bruk en kode og deretter Skann QR-kode. Dette fungerer også uten internett.",
        "On the other phone, select Use a code, then Scan QR code. This works offline too.",
        "Välj Använd en kod på den andra telefonen och sedan Skanna QR-kod. Det fungerar även utan internet.",
        "Vælg Brug en kode på den anden telefon og derefter Scan QR-kode. Det virker også uden internet."
    ),
    ALLOW_CAMERA_ACCESS_OR_PASTE_THE(
        "Gi kameratilgang eller lim inn koden.",
        "Allow camera access or paste the code.",
        "Ge kameraåtkomst eller klistra in koden.",
        "Giv kameraadgang, eller indsæt koden."
    ),
    CLOSE_CAMERA(
        "Lukk kamera",
        "Close camera",
        "Stäng kameran",
        "Luk kamera"
    ),
    SCAN_QR_CODE(
        "Skann QR-kode",
        "Scan QR code",
        "Skanna QR-kod",
        "Scan QR-kode"
    ),
    USE_THE_QR_CODE_ON_THE(
        "Bruk QR-koden som vises hos eieren.",
        "Use the QR code on the owner’s phone.",
        "Använd QR-koden på ägarens telefon.",
        "Brug QR-koden på ejerens telefon."
    ),
    NEW_SHELF(
        "Ny hylle",
        "New shelf",
        "Ny hylla",
        "Ny hylde"
    ),
    NEW_AREA(
        "Nytt område",
        "New area",
        "Nytt område",
        "Nyt område"
    ),
    GIVE_YOUR_ITEMS_A_PLACE(
        "Gi matvarene en plass",
        "Give your items a place",
        "Ge varorna en plats",
        "Giv varerne en plads"
    ),
    CREATE_AN_AREA_SUCH_AS_PANTRY_DETAIL(
        "Opprett et område som Matbod eller Kjøkken, og lag dine egne hyller.",
        "Create an area such as Pantry or Kitchen and add your own shelves.",
        "Skapa ett område som Skafferi eller Kök och lägg till egna hyllor.",
        "Opret et område som Spisekammer eller Køkken, og tilføj dine egne hylder."
    ),
    RENAME_AREA(
        "Endre områdenavn",
        "Rename area",
        "Byt namn på området",
        "Omdøb område"
    ),
    DELETE_NAMED_AREA(
        "Slette området %s?",
        "Delete area %s?",
        "Ta bort området %s?",
        "Slet området %s?"
    ),
    AREA_DELETED(
        "Området er slettet",
        "Area deleted",
        "Området har tagits bort",
        "Området er slettet"
    ),
    DELETE_EMPTY_AREA(
        "Slett tomt område",
        "Delete empty area",
        "Ta bort tomt område",
        "Slet tomt område"
    ),
    NO_SHELVES_YET(
        "Ingen hyller ennå",
        "No shelves yet",
        "Inga hyllor ännu",
        "Ingen hylder endnu"
    ),
    ITEM_COUNT(
        "%s varer",
        "Items · %s",
        "Varor · %s",
        "Varer · %s"
    ),
    RENAME_SHELF(
        "Endre hyllenavn",
        "Rename shelf",
        "Byt namn på hyllan",
        "Omdøb hylde"
    ),
    DELETE_NAMED_SHELF(
        "Slette hyllen %s?",
        "Delete shelf %s?",
        "Ta bort hyllan %s?",
        "Slet hylden %s?"
    ),
    SHELF_DELETED(
        "Hyllen er slettet",
        "Shelf deleted",
        "Hyllan har tagits bort",
        "Hylden er slettet"
    ),
    DELETE_EMPTY_SHELF(
        "Slett tom hylle",
        "Delete empty shelf",
        "Ta bort tom hylla",
        "Slet tom hylde"
    ),
    AREA_CREATED(
        "Området er opprettet",
        "Area created",
        "Området har skapats",
        "Området er oprettet"
    ),
    NAME_UPDATED(
        "Navnet er oppdatert",
        "Name updated",
        "Namnet har uppdaterats",
        "Navnet er opdateret"
    ),
    YOU_CAN_ONLY_DELETE_EMPTY_SHELVES(
        "Bare tomme hyller og områder uten hyller kan slettes.",
        "You can only delete empty shelves and areas without shelves.",
        "Du kan bara ta bort tomma hyllor och områden utan hyllor.",
        "Du kan kun slette tomme hylder og områder uden hylder."
    ),
    NAME(
        "Navn",
        "Name",
        "Namn",
        "Navn"
    ),
    SAVE(
        "Lagre",
        "Save",
        "Spara",
        "Gem"
    ),
    AREA(
        "Område",
        "Area",
        "Område",
        "Område"
    ),
    CREATE_NEW_AREA(
        "Opprett nytt område",
        "Create new area",
        "Skapa nytt område",
        "Opret nyt område"
    ),
    AREA_NAME(
        "Områdenavn",
        "Area name",
        "Områdets namn",
        "Områdenavn"
    ),
    SHELF_NAME(
        "Hyllenavn",
        "Shelf name",
        "Hyllans namn",
        "Hyldenavn"
    ),
    SHELF_CREATED(
        "Hyllen er opprettet",
        "Shelf created",
        "Hyllan har skapats",
        "Hylden er oprettet"
    ),
    CREATE(
        "Opprett",
        "Create",
        "Skapa",
        "Opret"
    ),
    YOUR_INVENTORY(
        "Matlageret ditt",
        "Your inventory",
        "Ditt lager",
        "Dit lager"
    ),
    ITEMS_ON_SHELF(
        "Varer på hyllen",
        "Items on shelf",
        "Varor på hyllan",
        "Varer på hylden"
    ),
    SETTINGS(
        "Innstillinger",
        "Settings",
        "Inställningar",
        "Indstillinger"
    ),
    SCAN_TO_TAKE_OUT(
        "Skann for uttak",
        "Scan to take out",
        "Skanna för uttag",
        "Scan for at tage ud"
    ),
    PRODUCT(
        "Produkt",
        "Product",
        "Produkt",
        "Produkt"
    ),
    BACK(
        "Tilbake",
        "Back",
        "Tillbaka",
        "Tilbage"
    ),
    HOME(
        "Hjem",
        "Home",
        "Hem",
        "Hjem"
    ),
    STOCK(
        "Lager",
        "Stock",
        "Lager",
        "Lager"
    ),
    DATES(
        "Datoer",
        "Dates",
        "Datum",
        "Datoer"
    ),
    SHELVES(
        "Hyller",
        "Shelves",
        "Hyllor",
        "Hylder"
    ),
    IMPORT_CSV(
        "Importer CSV",
        "Import CSV",
        "Importera CSV",
        "Importér CSV"
    ),
    CSV_PREVIEW(
        "Filen inneholder %s varegrupper. Eksisterende varegruppe-ID-er og identiske rader hoppes over. Varer som allerede er registrert, overskrives ikke.",
        "Batches in file · %s. Existing batch IDs and identical rows are skipped. Existing items stay unchanged.",
        "Partier i filen · %s. Befintliga parti-ID:n och identiska rader hoppas över. Befintliga varor ändras inte.",
        "Partier i filen · %s. Eksisterende parti-id’er og identiske rækker springes over. Eksisterende varer ændres ikke."
    ),
    IMPORT(
        "Importer",
        "Import",
        "Importera",
        "Importér"
    ),
    RESTORE_QUESTION(
        "Gjenopprett sikkerhetskopi?",
        "Restore backup?",
        "Återställ säkerhetskopia?",
        "Gendan sikkerhedskopi?"
    ),
    RESTORE_WARNING(
        "Dette erstatter hele matlageret på telefonen med %s produkter og %s varegrupper fra sikkerhetskopien. Avslutt eventuell deling før du gjenoppretter. Ta en kopi av dagens lager først dersom du vil beholde det.",
        "This replaces the entire inventory on this phone. Products in backup · %s. Batches · %s. Stop sharing first. Back up your current inventory if you want to keep it.",
        "Hela lagret på telefonen ersätts. Produkter i kopian · %s. Partier · %s. Avsluta delningen först. Spara en kopia av ditt nuvarande lager om du vill behålla det.",
        "Hele lageret på telefonen erstattes. Produkter i kopien · %s. Partier · %s. Stop deling først. Gem en kopi af dit nuværende lager, hvis du vil beholde det."
    ),
    REPLACE_AND_RESTORE(
        "Erstatt og gjenopprett",
        "Replace and restore",
        "Ersätt och återställ",
        "Erstat og gendan"
    ),
    COULD_NOT_OPEN_INVENTORY(
        "Kunne ikke åpne matlageret. %s",
        "Could not open inventory. %s",
        "Kunde inte öppna lagret. %s",
        "Kunne ikke åbne lageret. %s"
    ),
    COULD_NOT_COMPLETE_THE_ACTION_TRY(
        "Handlingen kunne ikke fullføres. Prøv igjen.",
        "Could not complete the action. Try again.",
        "Åtgärden misslyckades. Försök igen.",
        "Handlingen mislykkedes. Prøv igen."
    ),
    THIS_ITEM_HAS_NOT_BEEN_REGISTERED(
        "Denne varen er ikke registrert ennå.",
        "This item has not been registered yet.",
        "Varan är inte registrerad ännu.",
        "Varen er endnu ikke registreret."
    ),
    ITEM_ADDED(
        "Varen er lagt til",
        "Item added",
        "Varan har lagts till",
        "Varen er tilføjet"
    ),
    IMPORT_RESULT(
        "%s varegrupper importert. %s duplikater hoppet over.",
        "Batches imported · %s. Duplicates skipped · %s.",
        "Importerade partier · %s. Överhoppade dubbletter · %s.",
        "Importerede partier · %s. Dubletter sprunget over · %s."
    ),
    BACKUP_RESTORED(
        "Sikkerhetskopien er gjenopprettet",
        "Backup restored",
        "Kopian har återställts",
        "Kopien er gendannet"
    ),
    COULD_NOT_OPEN_CAMERA_CHOOSE_A(
        "Kunne ikke åpne kameraet. Velg et bilde fra galleriet.",
        "Could not open camera. Choose a photo from your gallery.",
        "Kunde inte öppna kameran. Välj en bild från galleriet.",
        "Kunne ikke åbne kameraet. Vælg et billede fra galleriet."
    ),
    CAMERA_ACCESS_DENIED_YOU_CAN_CHOOSE(
        "Kameratilgang ble ikke gitt. Du kan velge fra galleriet.",
        "Camera access denied. You can choose a photo from your gallery.",
        "Ingen kameraåtkomst. Du kan välja en bild från galleriet.",
        "Ingen kameraadgang. Du kan vælge et billede fra galleriet."
    ),
    TAKE_PHOTO(
        "Ta bilde",
        "Take photo",
        "Ta foto",
        "Tag billede"
    ),
    CHOOSE_PHOTO(
        "Velg bilde",
        "Choose photo",
        "Välj bild",
        "Vælg billede"
    ),
    REMOVE_PHOTO(
        "Fjern bilde",
        "Remove photo",
        "Ta bort bild",
        "Fjern billede"
    ),
    LOOKING_UP_PRODUCT_NAME(
        "Søker etter produktnavn …",
        "Looking up product name …",
        "Söker efter produktnamn …",
        "Søger efter produktnavn …"
    ),
    NO_NAME_FOUND_ONLINE_ENTER_IT(
        "Fant ikke navn på nett. Skriv inn navnet selv.",
        "No name found online. Enter it yourself.",
        "Inget namn hittades på nätet. Skriv in det själv.",
        "Fandt ikke navnet på nettet. Skriv det selv."
    ),
    NAME_FROM_OPEN_FOOD_FACTS(
        "Navn fra Open Food Facts",
        "Name from Open Food Facts",
        "Namn från Open Food Facts",
        "Navn fra Open Food Facts"
    ),
    NEW_PRODUCT(
        "Nytt produkt",
        "New product",
        "Ny produkt",
        "Nyt produkt"
    ),
    PRODUCT_RECOGNISED(
        "Produktet er gjenkjent",
        "Product recognised",
        "Produkten känns igen",
        "Produkt genkendt"
    ),
    BARCODE(
        "Strekkode: %s",
        "Barcode · %s",
        "Streckkod · %s",
        "Stregkode · %s"
    ),
    PRODUCT_NAME(
        "Produktnavn",
        "Product name",
        "Produktnamn",
        "Produktnavn"
    ),
    DATE_TYPE(
        "Datotype",
        "Date type",
        "Datumtyp",
        "Datotype"
    ),
    CREATE_NEW_SHELF(
        "Opprett ny hylle",
        "Create new shelf",
        "Skapa ny hylla",
        "Opret ny hylde"
    ),
    NOTE_OPTIONAL(
        "Kommentar (valgfritt)",
        "Note (optional)",
        "Kommentar (valfritt)",
        "Kommentar (valgfri)"
    ),
    ADDED_BY(
        "Lagt til av",
        "Added by",
        "Tillagd av",
        "Tilføjet af"
    ),
    WE_LL_REMEMBER_THIS_NAME_LEAVE(
        "Navnet huskes til neste gang. Lar du feltet stå tomt, brukes %s.",
        "We’ll remember this name. Leave blank to use %s.",
        "Namnet sparas. Lämna tomt för att använda %s.",
        "Navnet huskes. Lad feltet stå tomt for at bruge %s."
    ),
    EDIT_AUTHOR(
        "Lagt til av %s · Endre",
        "Added by %s · Edit",
        "Tillagd av %s · Ändra",
        "Tilføjet af %s · Rediger"
    ),
    ENTER_THE_PRODUCT_NAME(
        "Skriv produktnavnet.",
        "Enter the product name.",
        "Ange produktnamnet.",
        "Skriv produktnavnet."
    ),
    ENTER_A_QUANTITY_BETWEEN_1_AND(
        "Skriv et antall mellom 1 og %s.",
        "Enter a quantity between 1 and %s.",
        "Ange ett antal mellan 1 och %s.",
        "Skriv et antal mellem 1 og %s."
    ),
    CHOOSE_OR_CREATE_A_LOCATION(
        "Velg eller opprett en lagerplass.",
        "Choose or create a location.",
        "Välj eller skapa en plats.",
        "Vælg eller opret en placering."
    ),
    SAVE_TO_INVENTORY(
        "Lagre på lager",
        "Save to inventory",
        "Spara i lagret",
        "Gem på lager"
    ),
    EDIT_PRODUCT(
        "Endre produkt",
        "Edit product",
        "Ändra produkt",
        "Rediger produkt"
    ),
    DEFAULT_DATE_TYPE(
        "Standard datotype",
        "Default date type",
        "Förvald datumtyp",
        "Standarddatotype"
    ),
    PREFERRED_SHELF(
        "Foretrukket hylle",
        "Preferred shelf",
        "Förvald hylla",
        "Foretrukken hylde"
    ),
    PRODUCT_UPDATED(
        "Produktet er oppdatert",
        "Product updated",
        "Produkten har uppdaterats",
        "Produktet er opdateret"
    ),
    EDIT_OR_MOVE_ITEMS(
        "Endre eller flytt varer",
        "Edit or move items",
        "Ändra eller flytta varor",
        "Rediger eller flyt varer"
    ),
    NOTE(
        "Kommentar",
        "Note",
        "Kommentar",
        "Kommentar"
    ),
    ITEMS_UPDATED(
        "Varene er oppdatert",
        "Items updated",
        "Varorna har uppdaterats",
        "Varerne er opdateret"
    ),
    SCAN_THE_ITEM_TO_TAKE_OUT(
        "Skann varen du vil ta ut",
        "Scan the item to take out",
        "Skanna varan du vill ta ut",
        "Scan den vare, du vil tage ud"
    ),
    HOLD_THE_BARCODE_IN_FRONT_OF(
        "Hold strekkoden foran kameraet",
        "Hold the barcode in front of the camera",
        "Håll streckkoden framför kameran",
        "Hold stregkoden foran kameraet"
    ),
    ALLOW_CAMERA_ACCESS_TO_SCAN_YOU(
        "Gi tilgang til kameraet for å skanne. Du kan også skrive strekkoden under.",
        "Allow camera access to scan. You can also enter the barcode below.",
        "Ge kameraåtkomst för att skanna. Du kan också skriva streckkoden nedan.",
        "Giv kameraadgang for at scanne. Du kan også skrive stregkoden nedenfor."
    ),
    ALLOW_CAMERA_ACCESS(
        "Gi kameratilgang",
        "Allow camera access",
        "Ge kameraåtkomst",
        "Giv kameraadgang"
    ),
    OPEN_PHONE_APP_SETTINGS(
        "Åpne telefonens appinnstillinger",
        "Open phone app settings",
        "Öppna telefonens appinställningar",
        "Åbn telefonens appindstillinger"
    ),
    ENTER_BARCODE(
        "Skriv inn strekkode",
        "Enter barcode",
        "Ange streckkod",
        "Skriv stregkode"
    ),
    BARCODE_ON_PACKAGE(
        "Strekkoden på pakken",
        "Barcode on package",
        "Streckkod på förpackningen",
        "Stregkode på pakken"
    ),
    FIND_PRODUCT_AND_TAKE_OUT(
        "Finn produkt og ta ut",
        "Find product and take out",
        "Hitta produkt och ta ut",
        "Find produkt og tag ud"
    ),
    CONTINUE(
        "Fortsett",
        "Continue",
        "Fortsätt",
        "Fortsæt"
    ),
    EAN_13_EAN_8_AND_UPC(
        "EAN-13, EAN-8 og UPC. Skanningen virker uten internett.",
        "EAN-13, EAN-8 and UPC. Scanning works offline.",
        "EAN-13, EAN-8 och UPC. Skanningen fungerar utan internet.",
        "EAN-13, EAN-8 og UPC. Scanning virker uden internet."
    ),
    COULD_NOT_READ_CAMERA_TRY_AGAIN(
        "Kunne ikke lese kameraet. Prøv igjen eller skriv koden manuelt.",
        "Could not read camera. Try again or enter the code.",
        "Kunde inte läsa kamerabilden. Försök igen eller skriv koden.",
        "Kunne ikke læse kamerabilledet. Prøv igen, eller skriv koden."
    ),
    CAMERA_COULD_NOT_START_ENTER_THE(
        "Kameraet kunne ikke startes. Du kan skrive koden manuelt.",
        "Camera could not start. Enter the code manually.",
        "Kameran kunde inte starta. Skriv koden manuellt.",
        "Kameraet kunne ikke starte. Skriv koden manuelt."
    ),
    RETRY_CAMERA(
        "Prøv kameraet igjen",
        "Retry camera",
        "Försök med kameran igen",
        "Prøv kameraet igen"
    ),
    LIGHT_OFF(
        "Slå av lys",
        "Light off",
        "Släck lampan",
        "Sluk lys"
    ),
    LIGHT_ON(
        "Slå på lys",
        "Light on",
        "Tänd lampan",
        "Tænd lys"
    ),
    NOTIFICATIONS_ARE_BLOCKED_ENABLE_THEM_IN(
        "Varsling er ikke tillatt. Du kan aktivere det i telefonens innstillinger.",
        "Notifications are blocked. Enable them in your phone settings.",
        "Aviseringar är blockerade. Aktivera dem i telefonens inställningar.",
        "Notifikationer er blokeret. Slå dem til i telefonens indstillinger."
    ),
    CSV_SAVED(
        "CSV-filen er lagret",
        "CSV saved",
        "CSV-filen har sparats",
        "CSV-filen er gemt"
    ),
    BACKUP_SAVED(
        "Sikkerhetskopien er lagret",
        "Backup saved",
        "Kopian har sparats",
        "Kopien er gemt"
    ),
    APPEARANCE(
        "Utseende",
        "Appearance",
        "Utseende",
        "Udseende"
    ),
    THEME(
        "Fargetema",
        "Theme",
        "Färgtema",
        "Farvetema"
    ),
    FOLLOW_PHONE(
        "Følg telefonen",
        "Follow phone",
        "Följ telefonen",
        "Følg telefonen"
    ),
    LIGHT_MODE(
        "Lys modus",
        "Light mode",
        "Ljust läge",
        "Lys tilstand"
    ),
    DARK_MODE(
        "Mørk modus",
        "Dark mode",
        "Mörkt läge",
        "Mørk tilstand"
    ),
    EXPIRY_NOTIFICATIONS(
        "Varsler om holdbarhet",
        "Expiry notifications",
        "Aviseringar om hållbarhet",
        "Notifikationer om holdbarhed"
    ),
    DATE_REMINDERS(
        "Påminnelser om dato",
        "Date reminders",
        "Datumpåminnelser",
        "Datopåmindelser"
    ),
    HOW_OFTEN(
        "Hvor ofte",
        "How often",
        "Hur ofta",
        "Hvor ofte"
    ),
    DAILY(
        "Hver dag",
        "Daily",
        "Varje dag",
        "Hver dag"
    ),
    EVERY_THREE_DAYS(
        "Hver tredje dag",
        "Every three days",
        "Var tredje dag",
        "Hver tredje dag"
    ),
    WEEKLY(
        "Hver uke",
        "Weekly",
        "Varje vecka",
        "Hver uge"
    ),
    INCLUDE_ITEMS_PAST_THEIR_DATE(
        "Ta med varer med passert dato",
        "Include items past their date",
        "Ta med varor med passerat datum",
        "Medtag varer med overskredet dato"
    ),
    DAYS_OF_ADVANCE_NOTICE(
        "Varsle antall dager før dato",
        "Days of advance notice",
        "Antal dagar i förväg",
        "Antal dage i forvejen"
    ),
    DAYS_1_365_DAYS(
        "1–365 dager.",
        "1–365 days.",
        "1–365 dagar.",
        "1–365 dage."
    ),
    SAVE_REMINDER_WINDOW(
        "Lagre varslingsgrense",
        "Save reminder window",
        "Spara tidsgräns",
        "Gem varslingsfrist"
    ),
    YOUR_PHONE_CHOOSES_THE_EXACT_TIME(
        "Telefonen bestemmer nøyaktig tidspunkt. Batterisparing kan forsinke varsler.",
        "Your phone chooses the exact time. Battery saving may delay notifications.",
        "Telefonen väljer tidpunkt. Batterisparläge kan fördröja aviseringar.",
        "Telefonen vælger tidspunktet. Strømbesparelse kan forsinke notifikationer."
    ),
    CHECKING_NOW_REMINDERS_MUST_BE_ON(
        "Varselsjekk startet. Varsler må være på, og lageret må ha varer innen grensen.",
        "Checking now. Reminders must be on and items must match your settings.",
        "Kontrollen har startat. Påminnelser måste vara på och varor måste matcha dina val.",
        "Kontrollen er startet. Påmindelser skal være slået til, og varer skal matche dine valg."
    ),
    CHECK_REMINDERS_NOW(
        "Kontroller varsler nå",
        "Check reminders now",
        "Kontrollera påminnelser nu",
        "Tjek påmindelser nu"
    ),
    PHONE_NOTIFICATION_SETTINGS(
        "Telefonens varslingsinnstillinger",
        "Phone notification settings",
        "Telefonens aviseringsinställningar",
        "Telefonens notifikationsindstillinger"
    ),
    BACKUP(
        "Sikkerhetskopi",
        "Backup",
        "Säkerhetskopia",
        "Sikkerhedskopi"
    ),
    TRANSFER_STOCK_PRODUCTS_PHOTOS_SHELVES_AND(
        "Ta med hele lageret, produktregisteret, bildene, hyllene og innstillingene til en annen telefon.",
        "Transfer stock, products, photos, shelves and inventory settings to another phone.",
        "Flytta lager, produkter, bilder, hyllor och lagerinställningar till en annan telefon.",
        "Flyt lager, produkter, billeder, hylder og lagerindstillinger til en anden telefon."
    ),
    SAVE_BACKUP(
        "Lagre sikkerhetskopi",
        "Save backup",
        "Spara säkerhetskopia",
        "Gem sikkerhedskopi"
    ),
    RESTORE_BACKUP(
        "Gjenopprett sikkerhetskopi",
        "Restore backup",
        "Återställ säkerhetskopia",
        "Gendan sikkerhedskopi"
    ),
    UNINSTALLING_REMOVES_LOCAL_DATA_SAVE_A(
        "Avinstallering fjerner lokale data. Lagre sikkerhetskopien utenfor appen før telefonbytte.",
        "Uninstalling removes local data. Save a backup outside the app before switching phones.",
        "Avinstallation tar bort lokala data. Spara en kopia utanför appen innan du byter telefon.",
        "Afinstallation fjerner lokale data. Gem en kopi uden for appen før telefonskift."
    ),
    EXPORT_STOCK_TO_EXCEL_CSV_OMITS(
        "Eksporter beholdningen til Excel. CSV har ikke bilder og erstatter ikke en full sikkerhetskopi.",
        "Export stock to Excel. CSV omits photos. Keep a full backup too.",
        "Exportera lagret till Excel. CSV saknar bilder. Spara också en fullständig säkerhetskopia.",
        "Eksportér lageret til Excel. CSV mangler billeder. Gem også en fuld sikkerhedskopi."
    ),
    EXPORT_CSV(
        "Eksporter CSV",
        "Export CSV",
        "Exportera CSV",
        "Eksportér CSV"
    ),
    IMPORT_USES_MATLAGER_COLUMNS_EXISTING_BATCH(
        "Import bruker Matlagers kolonner. Eksisterende varegruppe-ID-er hoppes over. Bruk redigering i appen for å endre eksisterende antall.",
        "Import uses Matlager columns. Existing batch IDs are skipped. Edit quantities in the app.",
        "Importen använder Matlagers kolumner. Befintliga parti-ID:n hoppas över. Ändra antal i appen.",
        "Import bruger Matlagers kolonner. Eksisterende parti-id’er springes over. Rediger antal i appen."
    ),
    ABOUT(
        "Matlager 1.9 · Produktnavn fra Open Food Facts (ODbL)",
        "Matlager 1.9 · Product names from Open Food Facts (ODbL)",
        "Matlager 1.9 · Produktnamn från Open Food Facts (ODbL)",
        "Matlager 1.9 · Produktnavne fra Open Food Facts (ODbL)"
    ),
    AUTOMATIC_BACKUPS(
        "Automatiske kopier",
        "Automatic backups",
        "Automatiska kopior",
        "Automatiske kopier"
    ),
    CHANGES_UPDATE_TODAY_S_BACKUP_ON(
        "Ved endringer oppdateres dagens kopi på telefonen. Appen beholder de siste sju dagene med kopier. Lagre også en ZIP utenfor appen før avinstallering eller telefonbytte.",
        "Changes update today’s backup on this phone. The last seven days with backups are kept. Save a ZIP outside the app before uninstalling or changing phones.",
        "Ändringar uppdaterar dagens kopia på telefonen. De senaste sju dagarna med kopior sparas. Spara en ZIP utanför appen före avinstallation eller telefonbyte.",
        "Ændringer opdaterer dagens kopi på telefonen. De seneste syv dage med kopier gemmes. Gem en ZIP uden for appen før afinstallation eller telefonskift."
    ),
    HIDE_BACKUPS(
        "Skjul kopier",
        "Hide backups",
        "Dölj kopior",
        "Skjul kopier"
    ),
    SHOW_LOCAL_BACKUPS(
        "Vis lokale kopier (%s)",
        "Show local backups (%s)",
        "Visa lokala kopior (%s)",
        "Vis lokale kopier (%s)"
    ),
    BEFORE_DELETION(
        "Før sletting",
        "Before deletion",
        "Före borttagning",
        "Før sletning"
    ),
    RESTORE(
        "Gjenopprett",
        "Restore",
        "Återställ",
        "Gendan"
    ),
    DELETE_INVENTORY(
        "Slett lager",
        "Delete inventory",
        "Ta bort lager",
        "Slet lager"
    ),
    DELETE_INVENTORY_ON_THIS_PHONE(
        "Slette lageret på denne telefonen?",
        "Delete inventory on this phone?",
        "Ta bort lagret på den här telefonen?",
        "Slet lageret på denne telefon?"
    ),
    DELETE_WARNING(
        "Du fjerner %s produkter, bilder, hyller og angrehistorikk. Deling avsluttes. Hvis du eier gruppen, stopper synk for alle. Andre beholder sine kopier.",
        "This removes %s products, photos, shelves and undo history. Sharing stops. If you own the group, sync stops for everyone. Others keep their copies.",
        "Du tar bort %s produkter, bilder, hyllor och ångrahistorik. Delningen avslutas. Om du äger gruppen stoppas synkningen för alla. Övriga behåller sina kopior.",
        "Du fjerner %s produkter, billeder, hylder og fortrydelseshistorik. Deling stopper. Ejer du gruppen, stopper synkronisering for alle. Andre beholder deres kopier."
    ),
    KEEP_LOCAL_BACKUPS_AND_MAKE_ONE(
        "Behold lokale kopier og ta en kopi før sletting",
        "Keep local backups and make one before deleting",
        "Behåll lokala kopior och gör en kopia före borttagning",
        "Behold lokale kopier, og lav en kopi før sletning"
    ),
    ALL_AUTOMATIC_BACKUPS_IN_THE_APP(
        "Alle automatiske kopier i appen slettes også.",
        "All automatic backups in the app will also be deleted.",
        "Alla automatiska kopior i appen tas också bort.",
        "Alle automatiske kopier i appen slettes også."
    ),
    EXPORTED_FILES_ARE_KEPT(
        "Eksporterte filer beholdes.",
        "Exported files are kept.",
        "Exporterade filer behålls.",
        "Eksporterede filer bevares."
    ),
    DELETE_PROMPT(
        "Skriv SLETT",
        "Type DELETE",
        "Skriv RADERA",
        "Skriv SLET"
    ),
    INVENTORY_DELETED_ON_THIS_PHONE(
        "Lageret på telefonen er slettet",
        "Inventory deleted on this phone",
        "Lagret på telefonen har tagits bort",
        "Lageret på telefonen er slettet"
    ),
    DELETE_WORD(
        "SLETT",
        "DELETE",
        "RADERA",
        "SLET"
    ),
    HIDE_PRIVACY_INFORMATION(
        "Skjul personvern",
        "Hide privacy information",
        "Dölj integritetsinformation",
        "Skjul privatlivsoplysninger"
    ),
    PRIVACY_AND_SHARING(
        "Personvern og deling",
        "Privacy and sharing",
        "Integritet och delning",
        "Privatliv og deling"
    ),
    YOUR_NAME(
        "Navnet ditt",
        "Your name",
        "Ditt namn",
        "Dit navn"
    ),
    DISPLAY_NAME(
        "Visningsnavn",
        "Display name",
        "Visningsnamn",
        "Visningsnavn"
    ),
    YOUR_NAME_APPEARS_IN_THE_GROUP(
        "Navnet vises i gruppen og på nye varer. Gamle registreringer beholder navnet.",
        "Your name appears in the group and on new items. Older entries keep their original name.",
        "Namnet visas i gruppen och på nya varor. Äldre poster behåller sitt namn.",
        "Navnet vises i gruppen og på nye varer. Ældre poster beholder deres navn."
    ),
    NAME_SAVED(
        "Navnet er lagret",
        "Name saved",
        "Namnet har sparats",
        "Navnet er gemt"
    ),
    SAVE_NAME(
        "Lagre navn",
        "Save name",
        "Spara namn",
        "Gem navn"
    ),
    SHARE_INVENTORY(
        "Del lager",
        "Share inventory",
        "Dela lager",
        "Del lager"
    ),
    THE_OWNER_APPROVES_EACH_PHONE_AND(
        "Eieren godkjenner hver telefon og sender endringer videre. Uten internett kan dere synke på samme lokalnett. Åpne begge appene for raskest kontakt.",
        "The owner approves each phone and forwards changes. Without internet you can sync on the same local network. Open both apps for the fastest connection.",
        "Ägaren godkänner varje telefon och skickar ändringar vidare. Utan internet kan ni synka på samma lokala nätverk. Öppna båda apparna för snabbast kontakt.",
        "Ejeren godkender hver telefon og sender ændringer videre. Uden internet kan I synkronisere på samme lokalnetværk. Åbn begge apps for hurtigst kontakt."
    ),
    ALL_APPROVED_MEMBERS_CAN_VIEW_AND(
        "Når du deler, kan alle godkjente medlemmer se og endre hele lageret, inkludert egne varer du allerede har lagt inn.",
        "All approved members can view and edit the entire inventory, including items you already added.",
        "Alla godkända medlemmar kan se och ändra hela lagret, även varor som du redan lagt in.",
        "Alle godkendte medlemmer kan se og ændre hele lageret, også varer du allerede har tilføjet."
    ),
    INTERNET_SHARING_SENDS_ENCRYPTED_MESSAGES_VIA(
        "Ved nettdeling går krypterte meldinger via offentlige testservere eller gruppens egen server. Du kan velge kun lokalnett ovenfor.",
        "Internet sharing sends encrypted messages via public test servers or the group’s own server. You can choose local network only above.",
        "Vid internetdelning skickas krypterade meddelanden via offentliga testservrar eller gruppens egen server. Du kan välja enbart lokalt nätverk ovan.",
        "Ved internetdeling sendes krypterede beskeder via offentlige testservere eller gruppens egen server. Du kan vælge kun lokalnetværk ovenfor."
    ),
    CREATE_GROUP(
        "Opprett gruppe",
        "Create group",
        "Skapa grupp",
        "Opret gruppe"
    ),
    USE_A_CODE(
        "Bruk en kode",
        "Use a code",
        "Använd en kod",
        "Brug en kode"
    ),
    USE_OWN_SERVER(
        "Bruk egen server",
        "Use own server",
        "Använd egen server",
        "Brug egen server"
    ),
    SERVER_ADDRESS_WSS(
        "Serveradresse (wss://)",
        "Server address (wss://)",
        "Serveradress (wss://)",
        "Serveradresse (wss://)"
    ),
    CREATE_SHARING_CODE(
        "Opprett delingskode",
        "Create sharing code",
        "Skapa delningskod",
        "Opret delingskode"
    ),
    LOCAL_ADDRESS_FROM_QR_CODE(
        "Lokal adresse fra QR-koden · %s",
        "Local address from QR code · %s",
        "Lokal adress från QR-koden · %s",
        "Lokal adresse fra QR-koden · %s"
    ),
    PASTE_SHARING_CODE(
        "Lim inn delingskoden",
        "Paste sharing code",
        "Klistra in delningskoden",
        "Indsæt delingskoden"
    ),
    CUSTOM_SERVER_AT_ONLY_JOIN_IF(
        "Egen server hos %s. Bli bare med hvis du stoler på eieren.",
        "Custom server at %s. Only join if you trust the owner.",
        "Egen server hos %s. Gå bara med om du litar på ägaren.",
        "Egen server hos %s. Deltag kun, hvis du stoler på ejeren."
    ),
    THIS_GROUP_USES_PUBLIC_TEST_SERVERS(
        "Gruppen bruker de offentlige testserverne.",
        "This group uses public test servers.",
        "Gruppen använder offentliga testservrar.",
        "Gruppen bruger offentlige testservere."
    ),
    USE_THE_FULL_CODE_FROM_VERSION(
        "Bruk hele koden fra versjon 1.7–1.9.",
        "Use the full code from version 1.7–1.9.",
        "Använd hela koden från version 1.7–1.9.",
        "Brug hele koden fra version 1.7–1.9."
    ),
    REQUEST_ACCESS(
        "Be om tilgang",
        "Request access",
        "Begär åtkomst",
        "Anmod om adgang"
    ),
    YOUR_VERIFICATION_CODE(
        "Din kontrollkode · %s",
        "Your verification code · %s",
        "Din kontrollkod · %s",
        "Din kontrolkode · %s"
    ),
    YOU_OWN_THIS_INVENTORY_SEND_THE(
        "Du eier lageret. Send delingskoden privat og sammenlign kontrollkoden med den andre telefonen før du godkjenner.",
        "You own this inventory. Send the sharing code privately and compare verification codes with the other phone before approving.",
        "Du äger lagret. Skicka delningskoden privat och jämför kontrollkoden med den andra telefonen innan du godkänner.",
        "Du ejer lageret. Send delingskoden privat, og sammenlign kontrolkoden med den anden telefon, før du godkender."
    ),
    CODE_COPIED(
        "Koden er kopiert",
        "Code copied",
        "Koden har kopierats",
        "Koden er kopieret"
    ),
    COPY_CODE(
        "Kopier kode",
        "Copy code",
        "Kopiera kod",
        "Kopiér kode"
    ),
    SEND_SHARING_CODE(
        "Send delingskoden",
        "Send sharing code",
        "Skicka delningskoden",
        "Send delingskoden"
    ),
    SEND_CODE(
        "Send kode",
        "Send code",
        "Skicka kod",
        "Send kode"
    ),
    SHOW_YOUR_VERIFICATION_CODE_TO_THE(
        "Vis kontrollkoden til eieren. Du kan fortsette å bruke lageret mens du venter.",
        "Show your verification code to the owner. You can use your inventory while you wait.",
        "Visa kontrollkoden för ägaren. Du kan använda lagret medan du väntar.",
        "Vis ejeren din kontrolkode. Du kan bruge lageret, mens du venter."
    ),
    MEMBERS(
        "Medlemmer",
        "Members",
        "Medlemmar",
        "Medlemmer"
    ),
    OWNER_NAME(
        "%s · Du er eier",
        "%s · You own this group",
        "%s · Du är ägare",
        "%s · Du er ejer"
    ),
    REQUESTING_ACCESS(
        "Ber om tilgang",
        "Requesting access",
        "Begär åtkomst",
        "Anmoder om adgang"
    ),
    YOU(
        "Deg",
        "You",
        "Du",
        "Dig"
    ),
    MEMBER(
        "Medlem",
        "Member",
        "Medlem",
        "Medlem"
    ),
    APPROVE(
        "Godkjenn",
        "Approve",
        "Godkänn",
        "Godkend"
    ),
    DECLINE(
        "Avvis",
        "Decline",
        "Avvisa",
        "Afvis"
    ),
    REMOVE(
        "Fjern",
        "Remove",
        "Ta bort",
        "Fjern"
    ),
    STOP_SHARING_FOR_EVERYONE(
        "Avslutt deling for alle",
        "Stop sharing for everyone",
        "Avsluta delning för alla",
        "Stop deling for alle"
    ),
    LEAVE_GROUP(
        "Forlat gruppen",
        "Leave group",
        "Lämna gruppen",
        "Forlad gruppen"
    ),
    APPROVE_QUESTION(
        "Gi %s tilgang?",
        "Give %s access?",
        "Ge %s åtkomst?",
        "Giv %s adgang?"
    ),
    REMOVE_QUESTION(
        "Fjerne %s?",
        "Remove %s?",
        "Ta bort %s?",
        "Fjern %s?"
    ),
    VERIFY_MEMBER(
        "Kontroller at %s stemmer på telefonen. Denne personen får lese og endre hele lageret.",
        "Check that %s matches the other phone. This person will be able to view and edit the entire inventory.",
        "Kontrollera att %s stämmer på den andra telefonen. Personen får se och ändra hela lagret.",
        "Tjek at %s stemmer på den anden telefon. Personen får adgang til at se og ændre hele lageret."
    ),
    THIS_PHONE_WILL_STOP_RECEIVING_UPDATES(
        "Telefonen får ingen nye oppdateringer. Den beholder det den allerede har mottatt. Ny tilgang krever ny godkjenning.",
        "This phone will stop receiving updates and keep what it already received. Rejoining requires approval.",
        "Telefonen slutar få uppdateringar och behåller det den redan fått. Ny åtkomst kräver godkännande.",
        "Telefonen får ingen nye opdateringer og beholder det, den allerede har modtaget. Ny adgang kræver godkendelse."
    ),
    GRANT_ACCESS(
        "Gi tilgang",
        "Grant access",
        "Ge åtkomst",
        "Giv adgang"
    ),
    REMOVE_ACCESS(
        "Fjern tilgang",
        "Remove access",
        "Ta bort åtkomst",
        "Fjern adgang"
    ),
    STOP_SHARING_QUESTION(
        "Avslutte deling?",
        "Stop sharing?",
        "Avsluta delningen?",
        "Stop deling?"
    ),
    SYNC_STOPS_FOR_THE_WHOLE_GROUP(
        "Hele gruppen slutter å synke. Alle beholder hver sin kopi.",
        "Sync stops for the whole group. Everyone keeps a copy.",
        "Synkningen stoppas för hela gruppen. Alla behåller sin kopia.",
        "Synkronisering stopper for hele gruppen. Alle beholder en kopi."
    ),
    YOUR_INVENTORY_STAYS_ON_THIS_PHONE(
        "Du beholder lageret på telefonen. Eieren kan fjerne deg fra listen.",
        "Your inventory stays on this phone. The owner can remove you from the list.",
        "Du behåller lagret på telefonen. Ägaren kan ta bort dig från listan.",
        "Du beholder lageret på telefonen. Ejeren kan fjerne dig fra listen."
    ),
    STOP_SHARING(
        "Avslutt deling",
        "Stop sharing",
        "Avsluta delning",
        "Stop deling"
    ),
    SYNC(
        "Synkronisering",
        "Sync",
        "Synkronisering",
        "Synkronisering"
    ),
    WHEN_SHOULD_THE_APP_SYNC(
        "Når skal appen synke?",
        "When should the app sync?",
        "När ska appen synka?",
        "Hvornår skal appen synkronisere?"
    ),
    ONLY_WHEN_THE_APP_IS_OPEN(
        "Kun når appen er åpen",
        "Only when the app is open",
        "Bara när appen är öppen",
        "Kun når appen er åben"
    ),
    ALSO_IN_BACKGROUND_15_MIN(
        "Også i bakgrunnen · 15 min",
        "Also in background · 15 min",
        "Även i bakgrunden · 15 min",
        "Også i baggrunden · 15 min"
    ),
    ALSO_IN_BACKGROUND_30_MIN(
        "Også i bakgrunnen · 30 min",
        "Also in background · 30 min",
        "Även i bakgrunden · 30 min",
        "Også i baggrunden · 30 min"
    ),
    ALSO_IN_BACKGROUND_60_MIN(
        "Også i bakgrunnen · 60 min",
        "Also in background · 60 min",
        "Även i bakgrunden · 60 min",
        "Også i baggrunden · 60 min"
    ),
    BACKGROUND_HELP(
        "Android kan utsette bakgrunnssynk for å spare batteri. Velg bakgrunnssynk på hver telefon, også hos eieren.",
        "Android may delay background sync to save battery. Enable it on each phone, including the owner’s.",
        "Android kan skjuta upp bakgrundssynk för att spara batteri. Aktivera den på varje telefon, även ägarens.",
        "Android kan udskyde baggrundssynkronisering for at spare strøm. Slå det til på hver telefon, også ejerens."
    ),
    LAST_BACKGROUND_ATTEMPT(
        "Siste bakgrunnsforsøk · ",
        "Last background attempt · ",
        "Senaste bakgrundsförsök · ",
        "Seneste baggrundsforsøg · "
    ),
    LOCAL_NETWORK_ONLY(
        "Kun lokalnett",
        "Local network only",
        "Enbart lokalt nätverk",
        "Kun lokalnetværk"
    ),
    SERVER_SYNC_IS_OFF_BOTH_PHONES(
        "Ingen lagersynk via server. Telefonene må nå hverandre på lokalnettet samtidig.",
        "Server sync is off. Both phones must be reachable on the local network at the same time.",
        "Serversynk är avstängd. Telefonerna måste kunna nå varandra på det lokala nätverket samtidigt.",
        "Serversynkronisering er slået fra. Telefonerne skal kunne nå hinanden på lokalnetværket samtidig."
    ),
    WI_FI_ONLY_FOR_INTERNET_SYNC(
        "Kun Wi-Fi for synk over internett",
        "Wi-Fi only for internet sync",
        "Endast wifi för internetsynk",
        "Kun wi-fi til internetsynkronisering"
    ),
    TEMPORARILY_STORE_ENCRYPTED_UPDATES(
        "Mellomlagre krypterte oppdateringer",
        "Temporarily store encrypted updates",
        "Mellanlagra krypterade uppdateringar",
        "Gem krypterede opdateringer midlertidigt"
    ),
    MAILBOX_HELP(
        "Serveren bes om å beholde oppdateringer i opptil 24 timer. Da kan dere synke på ulike tidspunkt. Aktiver på begge telefonene. Eieren må fortsatt synke innimellom.",
        "The server is asked to keep updates for up to 24 hours so you can sync at different times. Enable on both phones. The owner still needs to sync occasionally.",
        "Servern ombeds spara uppdateringar i upp till 24 timmar så att ni kan synka vid olika tider. Aktivera på båda telefonerna. Ägaren måste fortfarande synka ibland.",
        "Serveren bedes gemme opdateringer i op til 24 timer, så I kan synkronisere på forskellige tidspunkter. Slå det til på begge telefoner. Ejeren skal stadig synkronisere indimellem."
    ),
    DIRECT_HELP(
        "Denne telefonen sender bare direkte. Allerede sendte meldinger og meldinger andre har mellomlagret, kan fortsatt komme fram.",
        "This phone only sends live updates. Previously sent messages and updates stored by others may still arrive.",
        "Telefonen skickar bara direkt. Tidigare skickade meddelanden och uppdateringar som andra mellanlagrat kan fortfarande komma fram.",
        "Telefonen sender kun direkte. Tidligere sendte beskeder og opdateringer, som andre har gemt midlertidigt, kan stadig nå frem."
    ),
    LOOKING_FOR_A_LOCAL_NETWORK(
        "Ser etter lokalnett …",
        "Looking for a local network …",
        "Söker efter lokalt nätverk …",
        "Søger efter lokalnetværk …"
    ),
    TRYING_TO_SYNC_NOW(
        "Prøver å synke nå",
        "Trying to sync now",
        "Försöker synka nu",
        "Prøver at synkronisere nu"
    ),
    SYNC_NOW(
        "Synk nå",
        "Sync now",
        "Synka nu",
        "Synkroniser nu"
    ),
    CAN_T_FIND_THE_OWNER_ON(
        "Finner du ikke eieren på lokalnettet?",
        "Can’t find the owner on the local network?",
        "Hittar du inte ägaren på det lokala nätverket?",
        "Kan du ikke finde ejeren på lokalnetværket?"
    ),
    ENTER_THE_ADDRESS_ON_THE_OWNER(
        "Skriv adressen som vises hos eieren, for eksempel 192.168.1.45:41737. Tøm feltet for automatisk søk.",
        "Enter the address on the owner’s phone, for example 192.168.1.45:41737. Clear the field for automatic discovery.",
        "Ange adressen som visas hos ägaren, till exempel 192.168.1.45:41737. Töm fältet för automatisk sökning.",
        "Skriv adressen fra ejerens telefon, fx 192.168.1.45:41737. Ryd feltet for automatisk søgning."
    ),
    OWNER_S_LOCAL_ADDRESS(
        "Eierens lokale adresse",
        "Owner’s local address",
        "Ägarens lokala adress",
        "Ejerens lokale adresse"
    ),
    SAVE_ADDRESS(
        "Lagre adresse",
        "Save address",
        "Spara adress",
        "Gem adresse"
    ),
    INVALID_QUOTATION_MARKS_IN_CSV(
        "Ugyldige anførselstegn i CSV.",
        "Invalid quotation marks in CSV.",
        "Ogiltiga citattecken i CSV.",
        "Ugyldige anførselstegn i CSV."
    ),
    UNKNOWN_AUTHOR(
        "ukjent",
        "unknown",
        "okänd",
        "ukendt"
    ),
    LANGUAGE(
        "Språk",
        "Language",
        "Språk",
        "Sprog"
    ),
    SYNC_START_FAILED(
        "Kunne ikke starte gruppesynk",
        "Could not start group sync",
        "Kunde inte starta gruppsynk",
        "Kunne ikke starte gruppesynkronisering"
    ),
    MAILBOX_REJECTED(
        "Serveren avviste mellomlagring. Prøver direkte.",
        "Server declined storage. Trying direct delivery.",
        "Servern nekade mellanlagring. Försöker skicka direkt.",
        "Serveren afviste lagring. Prøver at sende direkte."
    ),
    SEND_RETRY(
        "Avbrutt sending. Prøver igjen.",
        "Send interrupted. Retrying.",
        "Sändningen avbröts. Försöker igen.",
        "Afsendelsen blev afbrudt. Prøver igen."
    ),
    LANGUAGE_HELP(
        "Velg språk for denne telefonen.",
        "Choose the language for this phone.",
        "Välj språk för den här telefonen.",
        "Vælg sprog for denne telefon."
    ),
    ONE_REMINDER(
        "Én vare bør sjekkes",
        "One item needs checking",
        "Kontrollera en vara",
        "Tjek én vare"
    ),
    WITHIN_DAY(
        "Innen én dag",
        "Within one day",
        "Inom en dag",
        "Inden for én dag"
    ),
    LOOKUP(
        "Automatisk navnesøk",
        "Automatic name lookup",
        "Automatisk namnsökning",
        "Automatisk navnesøgning"
    ),
    LOOKUP_INFO(
        "Hvis du tillater det, sender Matlager strekkoden for ukjente varer til Open Food Facts for å finne navnet. Tjenesten ser også IP-adressen din. Valget huskes på denne telefonen og kan endres i Innstillinger.",
        "If you allow it, Matlager sends unknown barcodes to Open Food Facts to find product names. The service also sees your IP address. This phone remembers your choice. You can change it in Settings.",
        "Om du tillåter det skickar Matlager okända streckkoder till Open Food Facts för att hitta produktnamn. Tjänsten ser även din IP-adress. Valet sparas på telefonen och kan ändras i Inställningar.",
        "Hvis du tillader det, sender Matlager ukendte stregkoder til Open Food Facts for at finde produktnavne. Tjenesten ser også din IP-adresse. Valget gemmes på telefonen og kan ændres i Indstillinger."
    ),
    LOOKUP_ALLOW(
        "Tillat navnesøk",
        "Allow lookup",
        "Tillåt namnsökning",
        "Tillad navnesøgning"
    ),
    LOOKUP_LOCAL(
        "Skriv navn selv",
        "Enter names manually",
        "Ange namn själv",
        "Skriv navne selv"
    ),
    LOOKUP_ASK(
        "Spør ved ukjent vare",
        "Ask for unknown items",
        "Fråga vid okänd vara",
        "Spørg ved ukendt vare"
    ),
    POLICY(
        "Personvernerklæring",
        "Privacy policy",
        "Integritetspolicy",
        "Privatlivspolitik"
    ),
    ONLINE_POLICY(
        "Åpne på nett",
        "Open online",
        "Öppna på webben",
        "Åbn på nettet"
    ),
    SCAN_PRIVACY(
        "Skanningen skjer på telefonen. Google ML Kit kan sende tekniske bruksdata, installasjons-ID og feildata til Google når du har nett.",
        "Scanning runs on this phone. Google ML Kit may send technical usage data, installation IDs and diagnostics to Google when online.",
        "Skanningen sker på telefonen. Google ML Kit kan skicka tekniska användningsdata, installations-ID och diagnostik till Google när du har internet.",
        "Scanning sker på telefonen. Google ML Kit kan sende tekniske brugsdata, installations-id og fejldata til Google, når du har internet."
    ),
    RELAY_INFO(
        "Ved nettdeling går krypterte oppdateringer via de offentlige testserverne EMQX og Eclipse Mosquitto, eller gruppens egen server. Serverne ser blant annet IP-adresse og tidspunkt. Testserverne kan være ustabile. Velg «Kun lokalnett» for å unngå dem.",
        "Online sharing routes encrypted updates through the public EMQX and Eclipse Mosquitto test servers or your group’s server. Servers see details including IP address and time. Test servers can be unreliable. Select Local network only to avoid them.",
        "Vid internetdelning skickas krypterade uppdateringar via de offentliga testservrarna EMQX och Eclipse Mosquitto eller gruppens egen server. Servrarna ser bland annat IP-adress och tidpunkt. Testservrarna kan vara instabila. Välj Enbart lokalt nätverk för att undvika dem.",
        "Ved internetdeling sendes krypterede opdateringer via de offentlige testservere EMQX og Eclipse Mosquitto eller gruppens egen server. Serverne ser blandt andet IP-adresse og tidspunkt. Testserverne kan være ustabile. Vælg Kun lokalnetværk for at undgå dem."
    ),
    ONE_DAY_BODY(
        "Se varer med passert dato eller dato innen i morgen.",
        "Check dates up to and including tomorrow.",
        "Kontrollera datum till och med i morgon.",
        "Tjek datoer til og med i morgen."
    );

    fun template(language: Language) = when (language) {
        Language.NB -> nb
        Language.EN -> en
        Language.SV -> sv
        Language.DA -> da
    }

    operator fun invoke(vararg args: Any?): String {
        val pattern = template(Language.current)
        return if (args.isEmpty()) pattern else String.format(Locale.ROOT, pattern, *args)
    }

    fun notice(vararg args: Any?) = Notice(this, args.toList())
}

// Keep long-lived sync and backup status translatable after a language change.
data class Notice(val key: Words? = null, val args: List<Any?> = emptyList(), val suffix: String = "") {
    fun render() = (key?.invoke(*args.toTypedArray()) ?: "") + suffix
}
