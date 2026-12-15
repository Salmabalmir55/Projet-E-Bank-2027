# E-Bank – microservices (Spring Cloud, Spring AI, MCP, Angular) + demande de crédit

Projet E-Bank (Pr. Youssfi) complété par la **demande de crédit** : dépôt par formulaire
Angular ou par chatbot Telegram (MCP), traitement par un conseiller, événements Kafka,
notifications idempotentes, authentification Keycloak / OIDC.

Schémas détaillés (parcours, droits, événements) : [docs/architecture.md](docs/architecture.md).

## Architecture en bref

| Service | Port | Rôle |
| --- | ---: | --- |
| `discovery-service` | 8761 | Registre Eureka |
| `gateway-service` | 9999 | API Gateway (routes Eureka : `/{ID-SERVICE-EN-MAJUSCULES}/...`) |
| `customer-service` | 8066 | Clients (REST + outils MCP) |
| `ebank-service` | 8067 | Comptes (REST + outils MCP) |
| `credit-service` | 8068 | **Demandes de crédit** : REST, base propre, Kafka, serveur MCP `/mcp` |
| `notification-service` | 8069 | **Notifications** : consomme Kafka, base propre, idempotent |
| `ebank-bot` | 8058 | Chatbot (Groq + Telegram/Discord) et client MCP |
| `angular-front` | 4200 | Interface client / conseiller |
| Keycloak | 8180 | Realm `ebank`, rôles `CLIENT` et `ADVISOR` |
| PostgreSQL | 5432 | `credit_db`, `notification_db`, `keycloak_db` |
| Kafka (KRaft) | 9092 | Topics `credit.request.created`, `credit.request.decided` |

## Prérequis

Java 21, Node.js (pour Angular), Docker Desktop. Le dépôt contient le Maven wrapper :
`./mvnw` (Linux/Git Bash) ou `.\mvnw.cmd` (PowerShell).

## Lancement pas à pas

Toutes les commandes se lancent depuis la racine du dépôt.

### 1. Infrastructure (PostgreSQL, Kafka, Keycloak)

```powershell
docker compose up -d
```

Puis importer le realm Keycloak (une seule fois, idempotent), quand Keycloak répond
sur <http://localhost:8180> :

```powershell
./infra/keycloak/import-realm.ps1
```

(`./infra/keycloak/import-realm.sh` sous Git Bash.) Les trois bases sont créées
automatiquement. Les topics Kafka sont créés par `credit-service` au démarrage
(3 partitions, `acks=all`, producteur idempotent).

### 2. Clé de service du bot

Le bot n'a pas de jeton utilisateur : il appelle le serveur MCP de `credit-service` avec
une clé partagée. **La même valeur doit être définie pour `credit-service` et
`ebank-bot`** ; si elle est vide, le serveur MCP refuse tout (fermé par défaut).

```powershell
$env:BOT_SERVICE_KEY = "une-valeur-secrete-de-votre-choix"
```

### 3. Services Java (un terminal chacun, dans cet ordre)

```powershell
./mvnw -f discovery-service/pom.xml spring-boot:run
./mvnw -f customer-service/pom.xml spring-boot:run
./mvnw -f ebank-service/pom.xml spring-boot:run
./mvnw -f credit-service/pom.xml spring-boot:run
./mvnw -f notification-service/pom.xml spring-boot:run
./mvnw -f gateway-service/pom.xml spring-boot:run
```

Variables facultatives (valeurs par défaut adaptées à `docker compose`) :
`CREDIT_DB_URL/USER/PASSWORD`, `NOTIFICATION_DB_URL/USER/PASSWORD`,
`KAFKA_BOOTSTRAP_SERVERS` (`localhost:9092`), `KEYCLOAK_ISSUER_URI`
(`http://localhost:8180/realms/ebank`).

### 4. Front Angular

```powershell
cd angular-front
npm install
npm start
```

Ouvrir <http://localhost:4200>. Après une mise à jour du dépôt, **redémarrer
`npm start`** : le proxy de développement (`proxy.conf.json`) n'est lu qu'au lancement.

### 5. Chatbot (facultatif : Telegram / Groq)

Le bot a besoin de `credit-service` démarré (connexion MCP au lancement).

```powershell
$env:BOT_SERVICE_KEY = "la-même-valeur-que-credit-service"
$env:GROQ_API_KEY = "votre-clé-groq"
$env:TELEGRAM_ENABLED = "true"
$env:TELEGRAM_TOKEN = "jeton-de-@BotFather"
./mvnw -f ebank-bot/pom.xml spring-boot:run
```

Les secrets peuvent aussi être placés dans
`ebank-bot/src/main/resources/application-secrets.properties` (ignoré par Git ;
modèle : `application-secrets.properties.example`). **Ne jamais commiter de clé.**
Discord : `DISCORD_ENABLED=true` + `DISCORD_TOKEN`. Autres variables : `AI_MODEL`,
`AI_BASE_URL`, `CUSTOMER_MCP_URL`, `ACCOUNT_MCP_URL`, `CREDIT_MCP_URL`.

Chat HTTP : `GET http://localhost:8058/chat?query=Bonjour`

### Tests

```powershell
./mvnw -f credit-service/pom.xml test
./mvnw -f notification-service/pom.xml test
./mvnw -f ebank-bot/pom.xml test
```

## Comptes de démonstration (realm `ebank`, local uniquement)

| Utilisateur | Mot de passe | Rôle |
| --- | --- | --- |
| `client1` | `client123` | CLIENT |
| `client2` | `client123` | CLIENT |
| `conseiller1` | `conseiller123` | ADVISOR |

Keycloak (console d'administration) : `admin` / `admin`. Ce sont des valeurs de
démonstration locales, à ne jamais réutiliser ailleurs.

## Fonctionnalités et règles

- **Demande de crédit** : référence `CR-aaaammjj-XXXXXX`, statut « En attente »,
  montant 1 000 – 10 000 000, durée 6 – 360 mois, canal `ANGULAR` ou `TELEGRAM`.
- **Conseiller** : liste filtrable par statut, décision *acceptée / refusée* avec
  **motif obligatoire**, décision conservée et non modifiable (409 si déjà décidée).
- **Tableau de bord** (conseiller) : total, en attente, acceptées, refusées, **délai
  moyen entre dépôt et décision**, filtre par période.
- **Identité** : toujours tirée du jeton Keycloak (Angular) ou de la liaison Telegram,
  jamais d'un champ saisi. Un client ne voit que ses demandes.
- **Kafka** : événement à la création et après la décision, publié **après**
  l'enregistrement en base, clé = référence.
- **Notifications** : `notification-service` consomme `credit.request.decided`,
  identifiant d'événement unique : un même événement rejoué ne crée **pas** de doublon.
- **Extension (Suivi Telegram)** : `/mes_demandes` ou `/suivi CR-…` renvoie l'état des
  demandes **du client lié uniquement** (outil MCP `myCreditRequests`).
- **Droits côté serveur** (Spring Security + OAuth2 resource server) : voir le tableau
  de [docs/architecture.md](docs/architecture.md#droits-appliqués-côté-serveur).

## Scénarios de démonstration

**A – Dépôt par Angular puis décision**

1. `client1` se connecte → *Nouvelle demande* → 25 000 sur 60 mois → récapitulatif →
   Confirmer : la référence s'affiche, la demande est « En attente » dans *Mes demandes*.
2. `conseiller1` → *Demandes* → *Traiter* → *Refuser* sans motif (bloqué) → avec
   motif → enregistré. Le *Tableau de bord* se met à jour.
3. `client1` → *Notifications* : badge puis message « refusée — motif… ».

**B – Dépôt par Telegram**

1. `client1` → page *Telegram* → *Générer un code*.
2. Dans Telegram : `/lier CODE`, puis `/credit`, montant, durée, récapitulatif,
   répondre **oui** (toute autre réponse, `/annuler` ou l'inactivité ne crée rien).
3. La demande apparaît dans *Mes demandes* (canal TELEGRAM) ; après la décision,
   `/mes_demandes` affiche statut et motif.

**C – Isolation et sécurité**

1. Sans jeton : 401 · `client1` sur une route conseiller : 403 · `conseiller1` qui dépose : 403.
2. `client2` ne peut ni lire une demande de `client1` (403) ni la voir via `/suivi`.
3. Appel du serveur MCP sans `X-Service-Key` : 401.

**D – Idempotence Kafka**

Rejouer le même événement `credit.request.decided` (même `eventId`) : une seule
notification est stockée, les doublons sont ignorés et le service reste actif.

## Captures d'écran

| | |
| --- | --- |
| Connexion Keycloak (OIDC) | ![connexion](docs/screenshots/01-connexion-keycloak.png) |
| Client : mes demandes | ![mes demandes](docs/screenshots/02-client-mes-demandes.png) |
| Client : notifications | ![notifications](docs/screenshots/03-client-notifications.png) |
| Client : liaison Telegram | ![liaison Telegram](docs/screenshots/04-client-liaison-telegram.png) |
| Conseiller : demandes | ![demandes conseiller](docs/screenshots/05-conseiller-demandes.png) |
| Conseiller : tableau de bord | ![tableau de bord](docs/screenshots/06-conseiller-tableau-de-bord.png) |

Les captures proviennent de l'application réellement lancée (comptes de démo ci-dessus).
Aucune capture de l'échange Telegram n'est fournie : il nécessite un compte et un jeton
Telegram personnels.

## Limites connues

- **Pas d'outbox** : l'événement Kafka est publié après le commit ; si Kafka est
  indisponible à cet instant précis, la demande existe mais l'événement n'est pas
  réémis automatiquement.
- Keycloak tourne en mode développement (`start-dev`) avec des comptes de démonstration.
- Le dialogue Telegram est une machine à états déterministe (pas le LLM) pour garantir
  la confirmation explicite ; l'échange réel avec l'API Telegram n'a pas pu être testé
  automatiquement.

