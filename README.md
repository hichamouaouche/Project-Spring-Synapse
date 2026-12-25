# E-Bank : demandes de crédit sécurisées (Angular, Telegram/MCP, Kafka, Keycloak)

Projet de groupe, module **Systèmes Distribués et DevOps** (Master SDIA, ENSET Mohammedia), encadré par Pr. Mohamed YOUSSFI.
Il complète l'application E-Bank (voir le rapport initial : [docs/rapport-ebank-v1.md](docs/rapport-ebank-v1.md)) avec un parcours
de demande de crédit : dépôt par le client, décision du conseiller, notifications et journal d'audit.

## 1. Architecture

```mermaid
flowchart LR
    subgraph Clients
        NG["Angular :4200"]
        TG["Telegram"]
    end

    KC[("Keycloak :8180<br/>realm ebank<br/>OIDC + PKCE")]
    GW["API Gateway :9999<br/>valide le JWT, filtre /mcp"]
    EU["Eureka :8761"]

    subgraph Services
        CR["credit-service :8060<br/>(Postgres credit_db)"]
        NO["notification-service :8061<br/>(Postgres notification_db)"]
        AU["audit-service :8062<br/>(Postgres audit_db)"]
        CU["customer-service :8056"]
        EB["ebank-service :8057"]
    end

    BOT["ebank-bot :8058<br/>agent IA (Spring AI)"]
    K{{"Kafka :9092<br/>credit.created<br/>credit.decided"}}

    NG -- "1. login (code + PKCE)" --> KC
    NG -- "2. API + Bearer JWT" --> GW
    GW -- "routes via Eureka" --> CR
    GW --> NO
    GW --> AU
    GW --> CU
    GW --> EB
    GW --> BOT

    TG --> BOT
    BOT -- "outils MCP telegram_*<br/>(apres confirmation explicite)" --> CR
    BOT -. "client_credentials<br/>(role BOT)" .-> KC

    CR -- "evenements (cle = reference)" --> K
    K -- "credit.decided" --> NO
    K -- "credit.created + credit.decided" --> AU

    CR -. "verifie le JWT (JWK)" .-> KC
    NO -.-> KC
    AU -.-> KC
    GW -.-> KC
    CR --> EU
    NO --> EU
    AU --> EU
    GW --> EU
```

Les deux parcours de dépôt aboutissent au **même** `credit-service` :

| Parcours | Chemin | Identité du client |
|---|---|---|
| Angular | Angular → Gateway → `POST /credits` | JWT Keycloak (claim `sub`) |
| Telegram | Telegram → ebank-bot → outil MCP → `credit-service` | compte Telegram associé à l'identité Keycloak (voir §9) |

> Le parcours Telegram est détaillé au §9. Le client est toujours retrouvé par l'association Telegram ↔ identité Keycloak enregistrée
> en base : le bot et le LLM ne transmettent jamais d'identifiant de client.

### Rôle de chaque composant

| Composant | Rôle |
|---|---|
| **Keycloak** | Authentification (OpenID Connect, Authorization Code + PKCE), rôles `CLIENT` / `CONSEILLER`, et compte de service `ebank-bot` (rôle `BOT`) pour l'appel MCP. |
| **Gateway** | Point d'entrée unique, rejette toute requête sans JWT valide, réserve clients/comptes aux conseillers, **bloque `/mcp`**. |
| **credit-service** | Demandes de crédit, base propre, API REST, publication des événements Kafka, association Telegram et **outils MCP** (`/mcp`, réservé au rôle `BOT`). |
| **ebank-bot** | Chatbot : conversation Telegram de dépôt (machine à états, appelle l'outil MCP après confirmation) et assistant IA pour les conseillers. |
| **notification-service** | Consomme `credit.decided`, crée une notification par événement (idempotent). |
| **audit-service** *(extension)* | Consommateur Kafka indépendant : historique des dépôts et décisions, consultable par référence. |
| **Kafka** | Bus d'événements : `credit.created`, `credit.decided` (3 partitions, clé = référence). |

## 2. Prérequis

Java 21, Maven 3.9+, Node 20+ (npm), Docker + Docker Compose. Ports utilisés : 4200, 5432, 8056–8062, 8180, 8761, 9092, 9999.

## 3. Lancement

```bash
./scripts/start-all.sh --with-bot   # Docker (Postgres, Kafka, Keycloak) + microservices + Angular (+ chatbot)
# ~3 minutes la premiere fois (compilation des jars), ~1 minute ensuite
# puis ouvrir http://localhost:4200
./scripts/stop-all.sh               # arret des services (docker compose down pour arreter l'infrastructure)
```

Options : `--with-bot` demarre aussi le chatbot (cle LLM requise, voir ci-dessous) ; `--rebuild` force la recompilation.
Les jars ne sont recompiles que si une source a change.

**Machine modeste (7 Go de RAM)** : le script compile les jars une seule fois, lance chaque service avec un tas Java limite
(`-Xmx220m`), les demarre l'un apres l'autre et sert Angular en fichiers statiques (sans `ng serve`). Fermer les applications
gourmandes (IDE, navigateur) pendant le demarrage. Ne pas utiliser `mvn spring-boot:run` pour tous les services en meme temps
(deux JVM par service : la machine sature).

Logs : dossier `logs/`. Etat des services : http://localhost:8761 (Eureka).

### Chatbot (ebank-bot)

Le bot utilise un LLM via l'API compatible OpenAI de Groq (modele `openai/gpt-oss-120b`) et appelle les outils MCP de
`customer-service` et `ebank-service`. Il a besoin d'une cle API : copier
[ebank-bot/src/main/resources/application-local.properties.example](ebank-bot/src/main/resources/application-local.properties.example)
en `application-local.properties` (ignore par git) et renseigner `spring.ai.openai.api-key`.
Le bot doit etre demarre **apres** `customer-service` et `ebank-service` (le script respecte cet ordre).

Test rapide (conseiller) :
`curl -H "Authorization: Bearer <jeton>" -G --data-urlencode "query=Donne la liste des clients" http://localhost:9999/EBANK-BOT/chat`,
ou la page **Assistant IA** de l'application.

Lancement manuel : `docker compose up -d`, puis pour chaque dossier (`discovery-service` en premier)
`mvn -q package -DskipTests && java -Xmx220m -jar target/*.jar`, et `npm install && npx ng serve` dans `angular-front`.

## 4. Configuration de Kafka

Broker unique en mode **KRaft** (sans ZooKeeper), défini dans [docker-compose.yml](docker-compose.yml), accessible sur `localhost:9092`.

| Élément | Valeur |
|---|---|
| Topics | `credit.created`, `credit.decided` (créés automatiquement par `credit-service`, 3 partitions) |
| Clé du message | **référence de la demande** : les événements d'une même demande restent ordonnés |
| Contenu | JSON avec un `eventId` (UUID unique), `type`, `reference`, `customerId`, `amount`, `status`, `decisionReason`, dates… |
| Publication | **après le commit** en base (`@TransactionalEventListener(AFTER_COMMIT)`) : jamais d'événement pour une demande non enregistrée |
| Producteur | `acks=all`, idempotence activée |
| Consommateurs | groupes distincts : `notification-service` et `audit-service` ; `auto-offset-reset=earliest`, offsets validés après traitement |
| Idempotence | table `notification` avec contrainte `UNIQUE(event_id)` (idem pour l'audit) |

Observer les messages :

```bash
docker exec ebank-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 \
  --topic credit.decided --from-beginning --property print.key=true
```

## 5. Comptes de démonstration (Keycloak, realm `ebank`)

| Utilisateur | Mot de passe | Rôle |
|---|---|---|
| `hicham` | `hicham123` | CLIENT (Hicham Ouaouche) |
| `yassmine` | `yassmine123` | CLIENT (Yassmine Ouaouche) |
| `aziz` | `aziz123` | CLIENT (Aziz Ouaouche) |
| `hajar` | `hajar123` | CLIENT (Hajar Rammache) |
| `youssef` | `youssef123` | CLIENT (Youssef Gouttai) |
| `conseiller1` | `conseiller1123` | CONSEILLER (Karim Alaoui) |

Console d'administration Keycloak : http://localhost:8180 (`admin` / `admin`). Le realm est importé automatiquement depuis
[infra/keycloak/ebank-realm.json](infra/keycloak/ebank-realm.json). Ces comptes sont des **données fictives de démonstration**.

## 6. API (via la Gateway `http://localhost:9999`)

| Méthode | Route | Droit |
|---|---|---|
| POST | `/CREDIT-SERVICE/credits` | CLIENT : dépose une demande (`amount`, `durationMonths`) |
| GET | `/CREDIT-SERVICE/credits/me` | CLIENT : ses propres demandes |
| GET | `/CREDIT-SERVICE/credits/{ref}` | propriétaire ou CONSEILLER (sinon **403**) |
| GET | `/CREDIT-SERVICE/credits?status=&from=&to=` | CONSEILLER |
| PUT | `/CREDIT-SERVICE/credits/{ref}/decision` | CONSEILLER : `ACCEPTED` ou `REFUSED` (+ motif obligatoire si refus) |
| GET | `/CREDIT-SERVICE/credits/stats?from=&to=` | CONSEILLER : compteurs + délai moyen |
| GET | `/NOTIFICATION-SERVICE/notifications/me` | CLIENT : ses notifications |
| GET | `/AUDIT-SERVICE/audit/{ref}` | CONSEILLER : historique d'une demande |

### Mise à jour en temps réel

Les écrans se mettent à jour sans rechargement grâce aux Server-Sent Events :

| Flux (via la Gateway) | Qui reçoit |
|---|---|
| `GET /CREDIT-SERVICE/credits/stream` | conseiller : toutes les demandes ; client : les siennes uniquement |
| `GET /NOTIFICATION-SERVICE/notifications/stream` | client : ses nouvelles notifications |

L'événement est diffusé après le commit en base. Le jeton Keycloak est envoyé dans l'en-tête `Authorization` (lecture avec `fetch`), et la connexion est rétablie automatiquement après une coupure. Les abonnements sont gardés en mémoire : avec plusieurs instances d'un service, il faudrait les alimenter depuis Kafka.

## 7. Sécurité

- **Gateway** : resource server OAuth2, `401` sans jeton valide ; `/CUSTOMER-SERVICE/**` et `/EBANK-SERVICE/**` réservés au rôle CONSEILLER ; `/*/mcp` jamais exposé.
- **Chaque service** (credit, notification, audit) revalide le JWT et applique ses droits avec `@PreAuthorize` : la sécurité ne dépend pas uniquement de la Gateway.
- **Identité** : le propriétaire d'une demande est le `sub` du JWT (canal Angular) ou le client associé au compte Telegram (canal Telegram). Il n'est jamais lu dans le corps d'une requête ni fourni par le bot ou le LLM.
- **Endpoint MCP** : `/mcp` de `credit-service` exige le rôle `BOT` (compte de service Keycloak `ebank-bot`, flux `client_credentials`). Sans jeton : 401 ; jeton d'un client ou d'un conseiller : 403 ; la Gateway ne l'expose pas.
- **Assistant IA** : il dispose des outils clients/comptes de la banque, donc `/EBANK-BOT/**` est réservé aux conseillers. Les outils de dépôt (`telegram_*`) sont **masqués au LLM** (`McpToolFilter`) : seul le code Java du bot les appelle, après confirmation.
- **Angular** : connexion par redirection vers Keycloak (aucun mot de passe dans l'application), jeton ajouté par un intercepteur HTTP. Les gardes de routes ne servent qu'à l'affichage, les droits réels sont côté serveur.

Limites connues :
- Le bot **Discord** (code du projet précédent) utilise toujours l'agent IA avec les outils clients/comptes et n'est pas authentifié : ne l'activer qu'en environnement de démonstration.
- Le secret du compte de service (`ebank-bot-secret-demo`) est un secret de démonstration à changer hors démo.
- `customer-service` et `ebank-service` (existants) ne valident pas eux-mêmes le JWT ; ils sont protégés par la Gateway et leur endpoint `/mcp` sert uniquement à l'agent IA en réseau interne.

## 8. Scénarios à tester

**Automatique** (API, services démarrés) : `./scripts/test-scenarios.sh` exécute 23 vérifications : dépôt, validation des montants,
isolation entre clients (403), accès refusés (tableau de bord, décision, audit, `/mcp`), refus sans motif (400), décision définitive (409),
notification reçue et historique d'audit.

**Parcours Telegram côté serveur** : `python3 scripts/test-telegram.py` (28 vérifications) : sécurité de `/mcp`, association du compte (code à usage unique),
validation, dépôt, isolation entre clients, décision, notification, audit et dissociation. Il appelle les outils MCP comme le fait le bot.
La conversation (confirmation explicite, annulation, expiration, interruption) est couverte par `ebank-bot` : `mvn test` (11 tests unitaires).

**Manuel (démonstration)** :

1. Connectez-vous en `hicham`, onglet **Mes demandes** : renseignez montant et durée, vérifiez le récapitulatif, **Confirmer**. Notez la référence.
2. Connectez-vous en `conseiller1` : la demande apparaît dans **Demandes de crédit**. Cliquez sur **Traiter**, acceptez ou refusez (motif obligatoire pour un refus).
3. **Tableau de bord** : compteurs (en attente / acceptées / refusées), délai moyen, filtre sur la période de dépôt.
4. Retour en `hicham` : le statut est à jour dans **Mes demandes** et une notification apparaît (badge dans le menu).
5. **Isolation** : `yassmine` ne voit pas cette demande ; `GET /credits/{ref}` avec son jeton renvoie 403 ; `hicham` obtient 403 sur le tableau de bord et sur la décision.
6. **Consommateur arrêté** : arrêtez `notification-service`, traitez une demande, redémarrez-le (`cd notification-service && mvn spring-boot:run`) : la notification est créée au redémarrage (offsets Kafka conservés).
7. **Rejeu** : `./scripts/replay-event.sh <référence>` republie le même événement. Le log affiche « Doublon ignoré » et le client n'a toujours qu'une notification.
8. **Telegram (voir §9)** : associez le compte, envoyez `/credit`, confirmez par OUI ; la demande apparaît dans l'espace Angular et chez le conseiller (canal « Telegram »).
9. **Extension (audit)** : bouton « historique » d'une demande côté conseiller, ou `GET /AUDIT-SERVICE/audit/{ref}`.

## 9. Parcours Telegram (MCP)

### Fonctionnement

1. **Association** : le client connecté à Angular ouvre **Mon Telegram** et génère un code à usage unique (8 caractères, valable 10 minutes).
   La page affiche un **QR code** (lien profond `https://t.me/<bot>?start=CODE`) : le client le scanne avec l'appareil photo de son téléphone, Telegram s'ouvre sur le bot, un appui sur **Démarrer** envoie `/start CODE`.
   Sans QR code, il envoie `/lier CODE` au bot. Dans les deux cas, `credit-service` associe l'identifiant Telegram à l'identité Keycloak (`sub`) de ce client et la page Angular passe à « Associé » (interrogation toutes les 3 s).
   Le nom du bot utilisé pour le lien se règle par `telegram.bot-username` (variable d'environnement `TELEGRAM_BOT_USERNAME`).
2. **Dépôt** : `/credit` → le bot demande le montant, puis la durée, affiche un **récapitulatif** et attend **OUI** (explicite).
   `NON`, `/annuler`, un message ambigu, un délai de 10 minutes ou un redémarrage du bot : **aucune demande n'est créée**.
3. **Appel MCP** : après le OUI, le bot appelle l'outil `telegram_submit_credit_request` de `credit-service` (jeton Keycloak du compte de service `ebank-bot`)
   et renvoie la **référence** au client. Le même `CreditService` que pour Angular valide la demande, l'enregistre et publie l'événement Kafka.
   Une fois le compte associé, la page **Mon Telegram** affiche directement le **chat du bot** (même conversation et même brouillon que dans Telegram) :
   le client peut déposer sa demande sans quitter l'application bancaire (`POST /EBANK-BOT/web-chat/message`, JWT du client validé par le bot, rôle CLIENT, identité retrouvée par l'association enregistrée ; capture : `docs/screens/telegram-chat-angular.jpg`).
4. La demande apparaît dans l'**espace Angular du client** et chez le conseiller (canal « Telegram »), alimente le tableau de bord, les notifications et l'audit.

La conversation est une **machine à états déterministe** (pas de LLM) : un modèle de langage ne peut pas déposer une demande sans confirmation.
Seules les conversations privées sont acceptées (dans un groupe, l'identifiant de conversation est partagé).

Outils MCP exposés par `credit-service` (rôle `BOT`) : `telegram_link_status`, `telegram_link_account`, `telegram_submit_credit_request`.
Aucun n'accepte d'identifiant de client.

### Configuration du bot

1. Sur Telegram, créer un bot avec **@BotFather** (`/newbot`) et copier son token.
2. Dans `ebank-bot/src/main/resources/application-local.properties` (ignoré par git, voir le fichier `.example`) :
   ```properties
   telegram.enabled=true
   telegram.token=<token du bot>
   ```
   Ne jamais committer ce fichier ni partager le token.
3. `./scripts/start-all.sh --with-bot`, puis dans Telegram : `/start`.

Le dépôt Telegram ne nécessite **aucune clé LLM** (la clé `spring.ai.openai.api-key` ne sert qu'à l'assistant IA des conseillers).

### Scénario de démonstration à deux canaux

1. `hicham` (Angular) : **Mes demandes** → déposer 50 000 MAD / 24 mois, noter la référence.
2. `hicham` (Angular) : **Mon Telegram** → générer un code, scanner le QR code (ou Telegram : `/lier CODE`), puis `/credit`, `50000`, `36`, `OUI`.
3. `conseiller1` : **Demandes de crédit** : les deux demandes de `hicham` sont listées, avec les canaux Angular et Telegram. Traiter celle de Telegram.
4. Tableau de bord mis à jour ; côté client, le statut et la notification apparaissent. `yassmine` ne voit rien de tout cela (403).
5. Arrêter `notification-service`, traiter une demande, le redémarrer : la notification arrive. `./scripts/replay-event.sh <référence>` : pas de doublon.

## 10. Extension choisie : journal d'audit

`audit-service` est un consommateur Kafka **indépendant** (groupe propre, base propre) qui enregistre chaque événement de dépôt et de décision.
Le conseiller consulte l'historique d'une demande par sa référence (page *Demandes de crédit* > icône horloge, ou `GET /audit/{ref}`).
Les événements rejoués ne sont pas dupliqués (contrainte d'unicité sur `eventId`).

## 11. Captures d'écran

| | |
|---|---|
| Page de connexion (thème Keycloak `ebank`) | ![connexion](docs/screens/00-connexion.jpg) |
| Espace client : dépôt et historique | ![client](docs/screens/01-client-demandes.jpg) |
| Conseiller : demandes à traiter | ![conseiller](docs/screens/02-conseiller-demandes.jpg) |
| Conseiller : tableau de bord | ![dashboard](docs/screens/03-conseiller-dashboard.jpg) |

### Design

Interface réalisée sans ressource externe : barre latérale claire par rôle, recherche rapide en haut (référence ou client), polices IBM Plex Sans
auto-hébergées (chiffres tabulaires pour les montants), statuts lisibles par leur libellé (jamais par la seule couleur), montants au format français
(`50 000,00 MAD`), mode sombre, menu repliable sur mobile.
Le tableau de bord du conseiller suit une maquette de tableau de bord bancaire : indicateurs avec icônes, courbe des demandes déposées par jour,
anneau de répartition (acceptées, en attente, refusées), dernières demandes et panneau « À traiter » ; le filtre de période alimente tous les éléments.
La page de connexion est un thème Keycloak personnalisé (`infra/keycloak/themes/ebank`, monté par `docker-compose.yml`, activé par le realm) :
panneau de marque, formulaire en français, message d'erreur explicite. Il s'applique après `docker compose up -d keycloak`.

## 12. Structure du dépôt

```
docker-compose.yml          Postgres, Kafka (KRaft), Keycloak
infra/                      realm Keycloak, script d'initialisation des bases
discovery-service/          Eureka
gateway-service/            Spring Cloud Gateway + sécurité JWT
customer-service/  ebank-service/   services existants (clients, comptes)
credit-service/             demandes de crédit, événements Kafka
notification-service/       notifications (consommateur idempotent)
audit-service/              journal d'audit (extension)
ebank-bot/                  agent IA (Discord, Telegram)
angular-front/              application Angular (Keycloak)
scripts/                    start/stop, scénarios de test, rejeu d'événement
docs/                       rapport initial, captures d'écran
```
