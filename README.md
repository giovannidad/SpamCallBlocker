<p align="center"><img src="docs/icon.png" width="120" alt="Icona SpamCallBlocker"></p>

<h1 align="center">SpamCallBlocker</h1>

<p align="center">
App Android che rifiuta in automatico le chiamate dall'estero e dai numeri che scegli tu.<br>
🇮🇹 Italiano · <a href="README.en.md">🇬🇧 English</a>
</p>

---

## Funzionalità

- **Blocco per paese.** Al primo avvio scegli da quali paesi vuoi ricevere chiamate (es. 🇮🇹 Italia). Le chiamate da tutti gli altri prefissi internazionali vengono **rifiutate in automatico**: il telefono non squilla e il chiamante sente occupato.
  - In alternativa puoi bloccare **solo i paesi che selezioni**.
- **Liste personalizzate.** Crea quante liste vuoi e aggiungi numeri a mano, anche se non sono in rubrica:
  - 🚫 **Bloccati**: i numeri vengono sempre rifiutati;
  - ✅ **Consentiti**: i numeri passano sempre, anche se il loro paese è bloccato (es. un amico che vive all'estero).
  - Ogni lista si accende e si spegne con un interruttore.
  - Accetta qualsiasi formato: `333 1234567`, `+39 333 1234567`, `0044 20 7946 0000`…
  - Un numero che termina con `*` blocca un **intero prefisso** (es. `0899*`, `+44*`).
- **Numeri nascosti.** Opzione per rifiutare le chiamate con numero privato.
- **Registro.** Elenco delle chiamate bloccate, con il motivo. Toccando una voce puoi aggiungere quel numero a una lista.
- **Icona nella barra di stato.** Uno scudo 🛡️ in alto indica che la protezione è attiva e quante chiamate sono state bloccate oggi.
- **Privacy.** Nessun accesso a Internet, nessun account: tutti i dati restano sul telefono.

<p align="center">
<img src="docs/screenshot-onboarding.png" width="260" alt="Scelta dei paesi al primo avvio">
&nbsp;&nbsp;
<img src="docs/screenshot-home.png" width="260" alt="Schermata principale">
</p>

## Requisiti

- Android **10 (API 29)** o successivo.

## Installazione

1. Scarica l'APK dalla pagina [Releases](https://github.com/giovannidad/SpamCallBlocker/releases).
2. Aprilo sul telefono e consenti l'installazione da "origini sconosciute" se richiesto.
3. Avvia l'app e scegli i paesi da cui vuoi ricevere chiamate.
4. Quando richiesto, imposta l'app come **"App ID chiamante e spam"** (filtro chiamate) predefinita e consenti le notifiche (servono per lo scudo nella barra di stato).

## Come decide se bloccare una chiamata

Le regole vengono applicate in quest'ordine:

| # | Regola | Esito |
|---|--------|-------|
| 1 | Interruttore generale spento | passa |
| 2 | Numero in una lista **Consentiti** attiva | passa |
| 3 | Numero in una lista **Bloccati** attiva | rifiutata |
| 4 | Numero nascosto (se l'opzione è attiva) | rifiutata |
| 5 | Prefisso di un **paese consentito** | passa |
| 6 | Qualsiasi altro paese | rifiutata (o solo i paesi selezionati, nell'altra modalità) |

I numeri senza prefisso internazionale sono considerati del tuo paese.

## Limiti noti

- **Numeri falsificati (spoofing).** Molte chiamate spam dall'estero usano numeri del tuo paese contraffatti: risultano con il prefisso nazionale e il blocco per paese non può riconoscerle. Per queste usa le liste o i prefissi con `*`.
- **Contatti in rubrica.** Su alcuni telefoni Android non sottopone al filtro le chiamate dai numeri salvati in rubrica.
- **Prefissi condivisi.** Il confronto avviene sul prefisso internazionale: consentire l'Italia (+39) consente anche San Marino e Vaticano; consentire gli Stati Uniti (+1) consente tutto il Nord America.
- Su Android 14+ l'utente può chiudere la notifica dello scudo; ricompare alla successiva apertura dell'app o chiamata bloccata.

## Compilare dal codice sorgente

Servono JDK 17+ e l'Android SDK (compileSdk 37.2).

```bash
git clone https://github.com/giovannidad/SpamCallBlocker.git
cd SpamCallBlocker
./gradlew testDebugUnitTest assembleDebug
```

L'APK viene creato in `app/build/outputs/apk/debug/app-debug.apk`.

### Struttura del progetto

| Percorso | Contenuto |
|----------|-----------|
| `app/src/main/java/it/spamblocker/data/CallDecider.kt` | Logica di decisione (blocca / lascia passare) |
| `app/src/main/java/it/spamblocker/data/PhoneNumbers.kt` | Analisi dei numeri con [libphonenumber](https://github.com/google/libphonenumber) |
| `app/src/main/java/it/spamblocker/data/Repository.kt` | Salvataggio di impostazioni, liste e registro |
| `app/src/main/java/it/spamblocker/service/BlockerScreeningService.kt` | `CallScreeningService` che rifiuta le chiamate |
| `app/src/main/java/it/spamblocker/service/StatusNotifier.kt` | Icona a scudo nella barra di stato |
| `app/src/main/java/it/spamblocker/ui/` | Interfaccia (Jetpack Compose) |
| `app/src/test/` | Test della logica di blocco |

## Tecnologie

Kotlin · Jetpack Compose · Material 3 · Android `CallScreeningService` + `RoleManager` · libphonenumber
