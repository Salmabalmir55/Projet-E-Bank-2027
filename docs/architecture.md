# Architecture – demande de crédit E-Bank

## Vue d'ensemble

```mermaid
flowchart LR
    subgraph Clients
        A["Angular (4200)<br/>client / conseiller"]
        T["Telegram<br/>client"]
    end

    KC[("Keycloak 8180<br/>realm ebank<br/>rôles CLIENT / ADVISOR")]
    GW["API Gateway 9999<br/>(Eureka)"]
    BOT["ebank-bot 8058<br/>dialogue + client MCP"]

    subgraph Services
        CR["credit-service 8068<br/>API REST + serveur MCP /mcp"]
        NO["notification-service 8069"]
        EB["ebank-service 8067"]
        CU["customer-service 8066"]
    end

    K{{"Kafka 9092<br/>credit.request.created<br/>credit.request.decided"}}
    DB1[("credit_db")]
    DB2[("notification_db")]

    A -- "1. OIDC code + PKCE" --> KC
    A -- "2. JWT Bearer" --> GW
    GW --> CR
    GW --> NO
    GW --> EB
    GW --> CU

    T <--> BOT
    BOT -- "outils MCP + X-Service-Key<br/>(liaison, dépôt, suivi)" --> CR

    CR -- "valide le JWT (issuer Keycloak)" --> KC
    NO -- "valide le JWT" --> KC
    CR --> DB1
    CR -- "publie APRÈS commit<br/>clé = référence" --> K
    K -- "decided (+created)" --> NO
    NO --> DB2
```

## Deux parcours de dépôt, une seule règle métier

Les deux canaux aboutissent au **même service** (`credit-service`), avec les mêmes
validations (montant 1 000 – 10 000 000, durée 6 – 360 mois) et le même statut
initial « En attente ».

### Parcours 1 – formulaire Angular

```mermaid
sequenceDiagram
    actor C as Client (client1)
    participant A as Angular
    participant K as Keycloak
    participant G as Gateway
    participant S as credit-service
    participant Q as Kafka
    C->>A: ouvre « Nouvelle demande »
    A->>K: connexion OIDC (code + PKCE)
    K-->>A: jeton JWT (sub, rôle CLIENT)
    C->>A: saisit montant + durée, vérifie le récapitulatif, confirme
    A->>G: POST /CREDIT-SERVICE/credits (Bearer JWT)
    G->>S: transmet
    S->>S: identité = sub du JWT (jamais du corps), enregistre « En attente »
    S->>Q: credit.request.created (après commit, clé = référence)
    S-->>A: 201 + référence CR-aaaammjj-XXXXXX
```

### Parcours 2 – chatbot Telegram via MCP

```mermaid
sequenceDiagram
    actor C as Client
    participant A as Angular (session Keycloak)
    participant S as credit-service
    participant B as ebank-bot
    participant T as Telegram
    Note over C,S: Liaison unique (compte Telegram ↔ identité E-Bank)
    C->>A: page « Telegram » (connecté)
    A->>S: POST /telegram/link-code (JWT CLIENT)
    S-->>A: code à usage unique, valable 10 min
    C->>T: /lier CODE
    T->>B: message
    B->>S: MCP linkTelegramAccount(code, chatId) + X-Service-Key
    S-->>B: compte lié au client du code
    Note over C,S: Dépôt avec confirmation explicite
    C->>T: /credit puis montant, durée
    B->>S: MCP prepareCreditRequest (ne crée RIEN)
    B-->>C: récapitulatif, « répondez oui pour confirmer »
    C->>T: oui
    B->>S: MCP confirmCreditRequest(jeton à usage unique)
    S->>S: crée la demande (canal TELEGRAM) pour le client lié
    S-->>B: référence
    Note over C,S: Extension : suivi
    C->>T: /mes_demandes
    B->>S: MCP myCreditRequests(chatId)
    S-->>B: uniquement les demandes du client lié (statut, motif)
```

Un échange interrompu (abandon, « non », `/annuler`, 10 min d'inactivité, jeton expiré
après 5 min) ne crée **aucune** demande : seule la confirmation appelle
`confirmCreditRequest`.

### Traitement par le conseiller et notification

```mermaid
sequenceDiagram
    actor V as Conseiller (conseiller1)
    participant A as Angular
    participant S as credit-service
    participant Q as Kafka
    participant N as notification-service
    actor C as Client
    V->>A: « Traiter » une demande en attente
    A->>S: POST /credits/{ref}/decision (rôle ADVISOR, motif obligatoire)
    S->>S: décision enregistrée (verrou optimiste, 409 si déjà décidée)
    S->>Q: credit.request.decided (après commit, clé = référence, eventId unique)
    Q->>N: consomme l'événement
    N->>N: eventId déjà vu ? oui → ignoré ; non → notification stockée
    C->>A: « Notifications » (badge non lues)
    A->>N: GET /notifications/mine (JWT CLIENT)
```

## Droits (appliqués côté serveur)

| Ressource | CLIENT | ADVISOR | Bot (clé de service) |
| --- | :---: | :---: | :---: |
| `POST /credits`, `GET /credits/mine` | ✔ | ✘ | ✘ |
| `GET /credits`, `POST /credits/{ref}/decision`, `GET /credits/dashboard` | ✘ | ✔ | ✘ |
| `GET /credits/{ref}` | la sienne (403 sinon) | ✘ | ✘ |
| `/telegram/**` (code de liaison) | ✔ | ✘ | ✘ |
| `/mcp` (outils MCP) | ✘ | ✘ | ✔ |
| `/notifications/mine` | ✔ (les siennes) | ✘ | ✘ |

Le bot n'a **aucun jeton utilisateur** : il s'authentifie par `X-Service-Key` (variable
`BOT_SERVICE_KEY`, serveur fermé si elle est vide) et l'identité du client vient
exclusivement de la liaison Telegram établie depuis une session Keycloak.

## Événements Kafka

| Topic | Émis quand | Clé | Contenu |
| --- | --- | --- | --- |
| `credit.request.created` | après enregistrement d'une demande | référence | `eventId`, type, référence, client, montant, durée, canal |
| `credit.request.decided` | après la décision du conseiller | référence | idem + décision et motif |

Publication via `@TransactionalEventListener(AFTER_COMMIT)` : jamais d'événement pour
une demande qui n'a pas été enregistrée. Même clé = même partition = ordre conservé
pour une demande. Le consommateur est idempotent (contrainte d'unicité sur `eventId`).
