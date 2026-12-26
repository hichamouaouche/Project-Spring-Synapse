<p align="center">
  <img src="docs/logos/enset.png" alt="ENSET Mohammedia" width="380">
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="docs/logos/uh2c.png" alt="Université Hassan II de Casablanca" width="170">
</p>

# E-Bank : banque en ligne en microservices

Ouverture de compte, demandes de crédit à double validation, notifications et audit, depuis le web ou Telegram.

[![CI/CD](https://github.com/hichamouaouche/Project-Spring-Synapse/actions/workflows/ci.yml/badge.svg)](https://github.com/hichamouaouche/Project-Spring-Synapse/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-007396) ![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4-6DB33F) ![Angular 22](https://img.shields.io/badge/Angular-22-DD0031) ![Apache Kafka](https://img.shields.io/badge/Apache%20Kafka-3.9-231F20) ![Keycloak](https://img.shields.io/badge/Keycloak-26-4D4D4D) ![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1) ![Docker](https://img.shields.io/badge/Docker-Compose-2496ED)

Projet de groupe, module **Systèmes Distribués et DevOps** (Master SDIA, ENSET Mohammedia), encadré par Pr. Mohamed YOUSSFI.
Il complète une première version de l'application ([rapport initial](docs/rapport-ebank-v1.md)). Toutes les données présentées sont fictives.

## Aperçu

<table>
<tr><td width="50%" valign="top"><a href="docs/screens/10-conseiller-tableau-de-bord.jpg"><img src="docs/screens/10-conseiller-tableau-de-bord.jpg" alt="Tableau de bord du conseiller"></a><br><sub>Tableau de bord du conseiller</sub></td><td width="50%" valign="top"><a href="docs/screens/03-client-accueil.jpg"><img src="docs/screens/03-client-accueil.jpg" alt="Espace client"></a><br><sub>Espace client</sub></td></tr>
<tr><td width="50%" valign="top"><a href="docs/screens/29-admin-examen.jpg"><img src="docs/screens/29-admin-examen.jpg" alt="Contrôle d'un dossier par l'agent conformité"></a><br><sub>Contrôle d'un dossier par l'agent conformité</sub></td><td width="50%" valign="top"><a href="docs/screens/34-analyste-validation.jpg"><img src="docs/screens/34-analyste-validation.jpg" alt="Seconde validation par l'analyste risque"></a><br><sub>Seconde validation par l'analyste risque</sub></td></tr>
</table>

## Vidéos de démonstration

Les deux vidéos se lisent ci-dessous (animations sans son, sous-titrées). Un clic ouvre le fichier MP4, plus net, avec pause et avance rapide.
Elles ont été enregistrées sur l'application avec des données fictives.

### Vidéo 1 : tous les scénarios (3 min 40)

Ouverture de compte, conformité, petit et gros crédit, Telegram, audit, tableau de bord et assistant IA. [Ouvrir le MP4](docs/demo/ebank-demo-scenarios.mp4)

[![Vidéo des scénarios](docs/demo/apercu-scenarios.gif)](docs/demo/ebank-demo-scenarios.mp4)

### Vidéo 2 : démo en direct (53 s)

La cliente et le conseiller côte à côte : chaque action apparaît chez l'autre sans recharger la page. [Ouvrir le MP4](docs/demo/ebank-demo-live.mp4)

[![Démo en direct : cliente et conseiller](docs/demo/apercu-live.gif)](docs/demo/ebank-demo-live.mp4)

## Fonctionnalités par rôle

| Rôle | Ce qu'il peut faire |
|---|---|
| **Visiteur** | créer son accès, déposer son dossier avec sa pièce d'identité, suivre la décision en direct |
| **Client** | demander un crédit (web ou Telegram), suivre ses demandes, recevoir les notifications |
| **Agent conformité** | contrôler les dossiers et la pièce, ouvrir ou refuser un compte |
| **Conseiller** | traiter les crédits, consulter l'audit et le tableau de bord, gérer clients et comptes, interroger l'assistant IA |
| **Analyste risque** | donner la seconde validation des crédits à partir de 100 000 MAD |

**Architecture** : 8 services Spring (Eureka, Gateway et services métier), Apache Kafka, PostgreSQL, Keycloak, Angular, Docker et GitHub Actions.

## Sommaire

1. [Architecture](#1-architecture) · 2. [Prérequis](#2-prérequis) · 3. [Lancement](#3-lancement) · 4. [Kafka](#4-configuration-de-kafka)
5. [Comptes](#5-comptes-de-démonstration-keycloak-realm-ebank) · [Ouverture de compte](#ouverture-de-compte-inscription-et-validation) · 6. [API et temps réel](#6-api-via-la-gateway-httplocalhost9999) · 7. [Sécurité](#7-sécurité)
8. [Scénarios](#8-scénarios-à-tester) · 9. [Telegram](#9-parcours-telegram-mcp) · 10. [Audit](#10-extension-choisie--journal-daudit)
11. [Captures d'écran](#11-captures-décran) · 12. [Structure](#12-structure-du-dépôt) · 13. [DevOps et CI/CD](#13-devops-et-cicd) · 14. [Tests](#14-tests) · [Azure](#15-déploiement-sur-azure-à-préparer)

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
    K{{"Kafka :9092<br/>credit.created, credit.advised<br/>credit.decided, customer.approved"}}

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
    K -- "credit.created, advised, decided" --> AU
    CU -- "customer.approved" --> K
    K -- "customer.approved" --> EB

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
| **Keycloak** | Authentification (OpenID Connect, Authorization Code + PKCE), rôles `CLIENT` / `CONSEILLER` / `ANALYSTE` / `ADMIN`, inscription en ligne, et compte de service `ebank-bot` (rôle `BOT`) pour l'appel MCP. |
| **Gateway** | Point d'entrée unique, rejette toute requête sans JWT valide, réserve clients/comptes aux conseillers et la validation des dossiers à l'administrateur, **bloque `/mcp`**. |
| **credit-service** | Demandes de crédit, base propre, API REST, publication des événements Kafka, association Telegram et **outils MCP** (`/mcp`, réservé au rôle `BOT`). |
| **ebank-bot** | Chatbot : conversation Telegram de dépôt (machine à états, appelle l'outil MCP après confirmation) et assistant IA pour les conseillers. |
| **notification-service** | Consomme `credit.decided`, crée une notification par événement (idempotent). |
| **audit-service** *(extension)* | Consommateur Kafka indépendant : historique des dépôts et décisions, consultable par référence. |
| **customer-service** | Clients et dossiers d'ouverture de compte (pièce d'identité, décision de l'agent conformité). |
| **ebank-service** | Comptes bancaires ; ouvre le compte courant d'un client accepté. |
| **Kafka** | Bus d'événements : `credit.created`, `credit.advised`, `credit.decided`, `customer.approved`. |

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

### Lancement avec Docker (toute l'application en conteneurs, Linux)

```bash
# 1) produire les jars
for s in *-service ebank-bot; do mvn -B -DskipTests -f $s/pom.xml clean package; done
# 2) construire les images et démarrer (infrastructure + microservices + front)
docker compose -f docker-compose.yml -f docker-compose.apps.yml up -d --build
# avec le chatbot (fichier de clés requis, voir plus haut)
docker compose -f docker-compose.yml -f docker-compose.apps.yml --profile bot up -d --build
# arrêt
docker compose -f docker-compose.yml -f docker-compose.apps.yml --profile bot down
```

Les conteneurs applicatifs utilisent le réseau de l'hôte (`network_mode: host`, fonctionnement Linux). Ne pas lancer en même temps
`start-all.sh` : les ports sont les mêmes. Compter environ 2 à 3 minutes de démarrage sur une machine de 7 Go ; le bot peut redémarrer
quelques fois tant que les serveurs MCP ne répondent pas.

### Installation existante (volume PostgreSQL déjà créé)

`infra/postgres/init.sql` ne s'exécute que sur un volume vide. Si vous aviez déjà lancé une version précédente, créez les trois nouvelles bases, sinon Keycloak ne démarre pas :

```bash
docker compose up -d postgres
for db in customer_db ebank_db keycloak_db; do docker exec ebank-postgres psql -U ebank -d postgres -c "CREATE DATABASE $db"; done
```

Le rôle `ANALYSTE` et le compte `analyste1` ne sont importés que dans un Keycloak neuf. Sur un realm existant, créez-les dans la console d'administration.

Autre possibilité : `docker compose down -v` puis relancer (**toutes les données sont effacées**).

## 4. Configuration de Kafka

Broker unique en mode **KRaft** (sans ZooKeeper), défini dans [docker-compose.yml](docker-compose.yml), accessible sur `localhost:9092`.

| Élément | Valeur |
|---|---|
| Topics | `credit.created`, `credit.advised` (accord du conseiller sur un gros crédit), `credit.decided` (créés par `credit-service`, 3 partitions) ; `customer.approved` (ouverture de compte : `customer-service` publie, `ebank-service` consomme) |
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
| `admin1` | `admin1123` | ADMIN, agent conformité (Nadia Bennani) : validation des nouveaux dossiers |
| `analyste1` | `analyste1123` | ANALYSTE, analyste risque (Omar Tazi) : seconde validation des gros crédits |

Console d'administration Keycloak : http://localhost:8180 (`admin` / `admin`). Le realm est importé automatiquement depuis
[infra/keycloak/ebank-realm.json](infra/keycloak/ebank-realm.json). Ces comptes sont des **données fictives de démonstration**.

### Ouverture de compte (inscription et validation)

Le principe suit le parcours « connaître son client » des banques : créer un accès ne donne aucun droit, c'est la validation humaine du dossier qui ouvre le compte.

```mermaid
sequenceDiagram
    actor P as Prospect
    participant K as Keycloak
    participant C as customer-service
    actor A as Agent conformité
    participant E as ebank-service
    P->>K: inscription (identifiant, e-mail, mot de passe)
    Note over P,K: connecté, mais sans aucun rôle
    P->>C: dépôt du dossier (CIN, naissance, téléphone, adresse, pièce d'identité)
    A->>C: accepte, ou refuse avec un motif
    C->>C: crée le client
    C->>K: attribue le rôle CLIENT
    C-->>E: événement Kafka customer.approved
    E->>E: ouvre un compte courant à solde nul
    Note over P: l'espace client s'ouvre sans reconnexion
```

Règles appliquées : demandeur majeur, un seul dossier par utilisateur, CIN unique, motif obligatoire en cas de refus (le demandeur peut corriger et renvoyer),
décision enregistrée avec son auteur et sa date. Si Keycloak est indisponible, l'acceptation est annulée.
La pièce d'identité est obligatoire (JPEG, PNG ou PDF, 2 Mo maximum), son format est lu dans le fichier lui-même et seul l'agent conformité peut la consulter. La protection contre les essais répétés de mot de passe est activée.
La vérification de l'adresse e-mail n'est pas activée (elle demande un serveur SMTP).

### Séparation des tâches et « quatre yeux »

| Rôle | Décide | Ne peut pas |
|---|---|---|
| Agent conformité (`ADMIN`) | ouverture d'un compte | accorder un crédit |
| Conseiller | crédits ; à partir de 100 000 MAD, première validation seulement | valider un dossier d'ouverture |
| Analyste risque | seconde validation des gros crédits | accéder aux clients et aux comptes |

Pour un gros crédit accepté par le conseiller, la demande reste « En attente » pour le client, qui n'est pas notifié avant la décision de l'analyste.
La seconde validation doit venir d'une autre personne, et l'accord comme la décision sont journalisés. Un refus du conseiller est définitif.
Le seuil se règle avec `ebank.credit.second-approval-threshold` (credit-service). Les vérifications réelles d'une banque (biométrie, listes de sanctions, origine des fonds) ne sont pas reproduites.

## 6. API (via la Gateway `http://localhost:9999`)

| Méthode | Route | Droit |
|---|---|---|
| POST | `/CREDIT-SERVICE/credits` | CLIENT : dépose une demande (`amount`, `durationMonths`) |
| GET | `/CREDIT-SERVICE/credits/me` | CLIENT : ses propres demandes |
| GET | `/CREDIT-SERVICE/credits/{ref}` | propriétaire, CONSEILLER ou ANALYSTE (sinon **403**) |
| GET | `/CREDIT-SERVICE/credits?status=&from=&to=` | CONSEILLER, ANALYSTE |
| PUT | `/CREDIT-SERVICE/credits/{ref}/decision` | CONSEILLER, puis ANALYSTE pour un gros crédit : `ACCEPTED` ou `REFUSED` (+ motif obligatoire si refus) |
| GET | `/CREDIT-SERVICE/credits/policy` | CONSEILLER, ANALYSTE : seuil de la seconde validation |
| GET | `/CREDIT-SERVICE/credits/stats?from=&to=` | CONSEILLER : compteurs + délai moyen |
| GET | `/NOTIFICATION-SERVICE/notifications/me` | CLIENT : ses notifications |
| GET | `/AUDIT-SERVICE/audit/{ref}` | CONSEILLER, ANALYSTE : historique d'une demande |
| GET, POST | `/CUSTOMER-SERVICE/onboarding/me` | utilisateur connecté : son dossier (`multipart`, avec `document`) |
| GET | `/CUSTOMER-SERVICE/onboarding/admin/applications/{id}/document` | ADMIN : pièce d'identité |
| GET | `/CUSTOMER-SERVICE/onboarding/admin/applications` | ADMIN : liste des dossiers |
| PUT | `/CUSTOMER-SERVICE/onboarding/admin/applications/{id}/decision` | ADMIN : `approved`, `reason` |

### Mise à jour en temps réel

Les écrans se mettent à jour sans rechargement grâce aux Server-Sent Events :

| Flux (via la Gateway) | Qui reçoit |
|---|---|
| `GET /CREDIT-SERVICE/credits/stream` | conseiller : toutes les demandes ; client : les siennes uniquement |
| `GET /NOTIFICATION-SERVICE/notifications/stream` | client : ses nouvelles notifications |

L'événement est diffusé après le commit en base. Le jeton Keycloak est envoyé dans l'en-tête `Authorization` (lecture avec `fetch`), et la connexion est rétablie automatiquement après une coupure. Les abonnements sont gardés en mémoire : avec plusieurs instances d'un service, il faudrait les alimenter depuis Kafka.

## 7. Sécurité

- **Gateway** : resource server OAuth2, `401` sans jeton valide ; `/CUSTOMER-SERVICE/**` et `/EBANK-SERVICE/**` réservés au rôle CONSEILLER, sauf `/CUSTOMER-SERVICE/onboarding/**` (utilisateur connecté, routes `admin` réservées au rôle ADMIN) ; `/*/mcp` jamais exposé ; toute route non déclarée est refusée. Un utilisateur inscrit mais non validé n'accède ni aux crédits, ni aux notifications, ni aux clients.
- **Chaque service** (credit, notification, audit, et l'ouverture de compte de `customer-service`) revalide le JWT et applique ses droits avec `@PreAuthorize` : la sécurité ne dépend pas uniquement de la Gateway.
- **Identité** : le propriétaire d'une demande est le `sub` du JWT (canal Angular) ou le client associé au compte Telegram (canal Telegram). Il n'est jamais lu dans le corps d'une requête ni fourni par le bot ou le LLM.
- **Endpoint MCP** : `/mcp` de `credit-service` exige le rôle `BOT` (compte de service Keycloak `ebank-bot`, flux `client_credentials`). Sans jeton : 401 ; jeton d'un client ou d'un conseiller : 403 ; la Gateway ne l'expose pas.
- **Assistant IA** : il dispose des outils clients/comptes de la banque, donc `/EBANK-BOT/**` est réservé aux conseillers. Les outils de dépôt (`telegram_*`) sont **masqués au LLM** (`McpToolFilter`) : seul le code Java du bot les appelle, après confirmation.
- **Angular** : connexion par redirection vers Keycloak (aucun mot de passe dans l'application), jeton ajouté par un intercepteur HTTP. Les gardes de routes ne servent qu'à l'affichage, les droits réels sont côté serveur.

Limites connues :
- Le bot **Discord** (code du projet précédent) utilise toujours l'agent IA avec les outils clients/comptes et n'est pas authentifié : ne l'activer qu'en environnement de démonstration.
- Les pièces d'identité sont stockées en base sans chiffrement applicatif ni durée de conservation : n'utiliser que des documents fictifs.
- Le secret du compte de service (`ebank-bot-secret-demo`) est un secret de démonstration à changer hors démo.
- Hors ouverture de compte, `customer-service` et `ebank-service` (existants) ne valident pas eux-mêmes le JWT ; ils sont protégés par la Gateway : leurs ports ne doivent pas être exposés.
- Le secret `ebank-onboarding-secret-demo` (compte de service qui attribue le rôle CLIENT, droit `manage-users`) est un secret de démonstration à remplacer hors démo.
- La politique de mot de passe (7 caractères, 1 chiffre) est alignée sur les comptes de démonstration : à renforcer avant une mise en ligne.

## 8. Scénarios à tester

**Automatique** (API, services démarrés) : `./scripts/test-scenarios.sh` exécute 23 vérifications : dépôt, validation des montants,
isolation entre clients (403), accès refusés (tableau de bord, décision, audit, `/mcp`), refus sans motif (400), décision définitive (409),
notification reçue et historique d'audit.

**Parcours Telegram côté serveur** (attention : le script dissocie à la fin le compte Telegram du client de test) : `python3 scripts/test-telegram.py` : sécurité de `/mcp`, association du compte (code à usage unique),
validation, dépôt, isolation entre clients, décision, notification, audit et dissociation. Il appelle les outils MCP comme le fait le bot.
La conversation (confirmation explicite, annulation, expiration, interruption) est couverte par les tests unitaires de `ebank-bot` (voir §14).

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
   le client peut déposer sa demande sans quitter l'application bancaire (`POST /EBANK-BOT/web-chat/message`, JWT du client validé par le bot, rôle CLIENT, identité retrouvée par l'association enregistrée).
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

Cliquez sur une image pour l'agrandir. Les données sont fictives.

### 11.1 Connexion et inscription

<table>
<tr><td width="50%" valign="top"><a href="docs/screens/01-connexion.jpg"><img src="docs/screens/01-connexion.jpg" alt="Connexion (thème Keycloak)"></a><br><sub>Connexion (thème Keycloak)</sub></td><td width="50%" valign="top"><a href="docs/screens/02-connexion-erreur.jpg"><img src="docs/screens/02-connexion-erreur.jpg" alt="Identifiants incorrects"></a><br><sub>Identifiants incorrects</sub></td></tr>
<tr><td width="50%" valign="top"><a href="docs/screens/24-connexion-inscription.jpg"><img src="docs/screens/24-connexion-inscription.jpg" alt="Lien d'inscription"></a><br><sub>Lien d'inscription</sub></td><td width="50%" valign="top"><a href="docs/screens/25-inscription.jpg"><img src="docs/screens/25-inscription.jpg" alt="Création de l'accès"></a><br><sub>Création de l'accès</sub></td></tr>
</table>

### 11.2 Ouverture de compte

<table>
<tr><td width="50%" valign="top"><a href="docs/screens/26-dossier.jpg"><img src="docs/screens/26-dossier.jpg" alt="Dossier avec pièce d'identité"></a><br><sub>Dossier avec pièce d'identité</sub></td><td width="50%" valign="top"><a href="docs/screens/27-dossier-en-attente.jpg"><img src="docs/screens/27-dossier-en-attente.jpg" alt="Dossier en cours de vérification"></a><br><sub>Dossier en cours de vérification</sub></td></tr>
<tr><td width="50%" valign="top"><a href="docs/screens/28-admin-dossiers.jpg"><img src="docs/screens/28-admin-dossiers.jpg" alt="Agent conformité : dossiers à valider"></a><br><sub>Agent conformité : dossiers à valider</sub></td><td width="50%" valign="top"><a href="docs/screens/29-admin-examen.jpg"><img src="docs/screens/29-admin-examen.jpg" alt="Examen du dossier et de la pièce (carte fictive)"></a><br><sub>Examen du dossier et de la pièce (carte fictive)</sub></td></tr>
<tr><td width="50%" valign="top"><a href="docs/screens/30-dossier-refuse.jpg"><img src="docs/screens/30-dossier-refuse.jpg" alt="Refus avec motif, correction possible"></a><br><sub>Refus avec motif, correction possible</sub></td><td width="50%" valign="top"><a href="docs/screens/37-conformite-decisions.jpg"><img src="docs/screens/37-conformite-decisions.jpg" alt="Décision enregistrée avec son auteur"></a><br><sub>Décision enregistrée avec son auteur</sub></td></tr>
<tr><td width="50%" valign="top"><a href="docs/screens/31-nouveau-client.jpg"><img src="docs/screens/31-nouveau-client.jpg" alt="Compte accepté : espace client ouvert sans reconnexion"></a><br><sub>Compte accepté : espace client ouvert sans reconnexion</sub></td></tr>
</table>

### 11.3 Espace client

<table>
<tr><td width="50%" valign="top"><a href="docs/screens/03-client-accueil.jpg"><img src="docs/screens/03-client-accueil.jpg" alt="Accueil"></a><br><sub>Accueil</sub></td><td width="50%" valign="top"><a href="docs/screens/04-client-demandes.jpg"><img src="docs/screens/04-client-demandes.jpg" alt="Mes demandes de crédit"></a><br><sub>Mes demandes de crédit</sub></td></tr>
<tr><td width="50%" valign="top"><a href="docs/screens/05-client-confirmation.jpg"><img src="docs/screens/05-client-confirmation.jpg" alt="Confirmation avant dépôt"></a><br><sub>Confirmation avant dépôt</sub></td><td width="50%" valign="top"><a href="docs/screens/06-client-notifications.jpg"><img src="docs/screens/06-client-notifications.jpg" alt="Notifications"></a><br><sub>Notifications</sub></td></tr>
<tr><td width="50%" valign="top"><a href="docs/screens/07-telegram-association.jpg"><img src="docs/screens/07-telegram-association.jpg" alt="Association Telegram par QR code"></a><br><sub>Association Telegram par QR code</sub></td><td width="50%" valign="top"><a href="docs/screens/08-telegram-chat.jpg"><img src="docs/screens/08-telegram-chat.jpg" alt="Chat du bot avant confirmation"></a><br><sub>Chat du bot avant confirmation</sub></td></tr>
</table>

### 11.4 Conseiller : crédits

<table>
<tr><td width="50%" valign="top"><a href="docs/screens/09-conseiller-accueil.jpg"><img src="docs/screens/09-conseiller-accueil.jpg" alt="Accueil"></a><br><sub>Accueil</sub></td><td width="50%" valign="top"><a href="docs/screens/10-conseiller-tableau-de-bord.jpg"><img src="docs/screens/10-conseiller-tableau-de-bord.jpg" alt="Tableau de bord"></a><br><sub>Tableau de bord</sub></td></tr>
<tr><td width="50%" valign="top"><a href="docs/screens/11-conseiller-demandes.jpg"><img src="docs/screens/11-conseiller-demandes.jpg" alt="Demandes de crédit"></a><br><sub>Demandes de crédit</sub></td><td width="50%" valign="top"><a href="docs/screens/12-conseiller-decision.jpg"><img src="docs/screens/12-conseiller-decision.jpg" alt="Décision"></a><br><sub>Décision</sub></td></tr>
<tr><td width="50%" valign="top"><a href="docs/screens/13-conseiller-historique-audit.jpg"><img src="docs/screens/13-conseiller-historique-audit.jpg" alt="Historique d'audit"></a><br><sub>Historique d'audit</sub></td><td width="50%" valign="top"><a href="docs/screens/14-temps-reel.jpg"><img src="docs/screens/14-temps-reel.jpg" alt="Nouvelle demande reçue en temps réel"></a><br><sub>Nouvelle demande reçue en temps réel</sub></td></tr>
</table>

### 11.5 Gros crédit : quatre yeux

<table>
<tr><td width="50%" valign="top"><a href="docs/screens/32-conseiller-gros-credit.jpg"><img src="docs/screens/32-conseiller-gros-credit.jpg" alt="1. Le conseiller donne son accord"></a><br><sub>1. Le conseiller donne son accord</sub></td><td width="50%" valign="top"><a href="docs/screens/33-analyste-liste.jpg"><img src="docs/screens/33-analyste-liste.jpg" alt="2. La demande arrive chez l'analyste risque"></a><br><sub>2. La demande arrive chez l'analyste risque</sub></td></tr>
<tr><td width="50%" valign="top"><a href="docs/screens/34-analyste-validation.jpg"><img src="docs/screens/34-analyste-validation.jpg" alt="3. Seconde validation"></a><br><sub>3. Seconde validation</sub></td><td width="50%" valign="top"><a href="docs/screens/35-audit-gros-credit.jpg"><img src="docs/screens/35-audit-gros-credit.jpg" alt="4. Audit : dépôt, accord, décision"></a><br><sub>4. Audit : dépôt, accord, décision</sub></td></tr>
<tr><td width="50%" valign="top"><a href="docs/screens/36-client-notifie.jpg"><img src="docs/screens/36-client-notifie.jpg" alt="5. Le client est notifié"></a><br><sub>5. Le client est notifié</sub></td></tr>
</table>

### 11.6 Clients, comptes et assistant IA

<table>
<tr><td width="50%" valign="top"><a href="docs/screens/15-clients.jpg"><img src="docs/screens/15-clients.jpg" alt="Clients"></a><br><sub>Clients</sub></td><td width="50%" valign="top"><a href="docs/screens/16-nouveau-client.jpg"><img src="docs/screens/16-nouveau-client.jpg" alt="Nouveau client"></a><br><sub>Nouveau client</sub></td></tr>
<tr><td width="50%" valign="top"><a href="docs/screens/17-comptes.jpg"><img src="docs/screens/17-comptes.jpg" alt="Comptes"></a><br><sub>Comptes</sub></td><td width="50%" valign="top"><a href="docs/screens/18-detail-compte.jpg"><img src="docs/screens/18-detail-compte.jpg" alt="Détail d'un compte"></a><br><sub>Détail d'un compte</sub></td></tr>
<tr><td width="50%" valign="top"><a href="docs/screens/19-nouveau-compte.jpg"><img src="docs/screens/19-nouveau-compte.jpg" alt="Nouveau compte"></a><br><sub>Nouveau compte</sub></td><td width="50%" valign="top"><a href="docs/screens/20-assistant-ia.jpg"><img src="docs/screens/20-assistant-ia.jpg" alt="Assistant IA"></a><br><sub>Assistant IA</sub></td></tr>
</table>

### 11.7 Thème sombre, mobile et supervision

<table>
<tr><td width="33%" valign="top"><a href="docs/screens/21-mode-sombre.jpg"><img src="docs/screens/21-mode-sombre.jpg" alt="Thème sombre"></a><br><sub>Thème sombre</sub></td><td width="33%" valign="top"><a href="docs/screens/22-mobile-client.jpg"><img src="docs/screens/22-mobile-client.jpg" alt="Affichage mobile"></a><br><sub>Affichage mobile</sub></td><td width="33%" valign="top"><a href="docs/screens/23-eureka.jpg"><img src="docs/screens/23-eureka.jpg" alt="Registre Eureka"></a><br><sub>Registre Eureka</sub></td></tr>
</table>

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
docker-compose.apps.yml     microservices et front en conteneurs
docker/                     Dockerfiles (service Java, front Angular) et configuration Nginx
.github/workflows/ci.yml    pipeline CI/CD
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
docs/                       rapport initial, captures d'écran, vidéos de démonstration, logos
```

## 13. DevOps et CI/CD

```mermaid
flowchart LR
    P["git push / pull request"] --> B["Java : mvn verify<br/>8 services en parallèle"]
    P --> F["Angular : npm ci,<br/>tests, build"]
    P --> C["Validation<br/>Docker Compose"]
    B --> I["Images Docker<br/>(push sur main)"]
    F --> I
    C --> I
    I --> R["GitHub Container Registry<br/>ghcr.io"]
```

Le workflow [.github/workflows/ci.yml](.github/workflows/ci.yml) s'exécute à chaque `push` et `pull request` sur `main`.

| Étape | Contenu |
|---|---|
| Intégration continue | compilation et tests de chaque microservice (Java 21), tests et build Angular, validation des fichiers Compose |
| Livraison continue | sur `main` uniquement, si tout réussit : images `ebank-<service>` étiquetées `latest` et SHA du commit, publiées sur `ghcr.io` |

Il n'y a pas de serveur cible : le pipeline livre des images, il ne les déploie pas.

| Pratique | Mise en œuvre |
|---|---|
| Infrastructure as code | Docker Compose, realm Keycloak et initialisation PostgreSQL versionnés |
| Conteneurisation | une image par service (utilisateur non root), Angular servi par Nginx |
| Gestion des secrets | `application-local.properties` exclu de Git, du jar et des images ; monté à l'exécution ; publication CI avec `GITHUB_TOKEN` |
| Automatisation | scripts de démarrage, d'arrêt, de scénarios et de rejeu d'événement |
| Observabilité | Actuator (`/actuator/health`), Eureka, logs par service, journal d'audit |

## 14. Tests

| Module | Tests | Ce qui est vérifié |
|---|---|---|
| credit-service | 10 | bornes du montant et de la durée, motif de refus, décision définitive, quatre yeux |
| notification-service | 3 | idempotence, événement incomplet |
| audit-service | 3 | journalisation unique, message illisible |
| ebank-bot | 13 | conversation de dépôt, démarrage sans clés ni serveurs externes |
| customer-service | 8 | majorité, dossier unique, motif de refus, décision unique, attribution du rôle, pièce d'identité |
| discovery, gateway, ebank | 1 chacun | démarrage du contexte |
| angular-front | 9 | menus et accès par rôle, composants |

```bash
mvn -f credit-service/pom.xml verify          # idem pour chaque service
cd angular-front && npm ci && npx ng test --watch=false
./scripts/test-scenarios.sh                   # 23 vérifications de bout en bout (application démarrée)
```

## 15. Déploiement sur Azure (à préparer)

L'application n'est **pas encore accessible à distance** : les adresses sont en `localhost`. L'option la plus simple est une machine virtuelle Linux avec Docker Compose,
derrière un proxy HTTPS. Avant de l'ouvrir sur Internet :

1. N'exposer que les ports 80/443 (SSH limité à votre adresse) ; bases, Kafka, Eureka et microservices restent internes.
2. Supprimer les comptes de démonstration et leur liste sur la page de connexion.
3. Remplacer `admin` / `admin`, les mots de passe des bases et les secrets de démonstration.
4. Lancer Keycloak en mode production avec TLS, restreindre les URI de redirection et les origines CORS, désactiver le flux « password ».
5. Renseigner les adresses publiques dans `angular-front/public/config.js` et dans la configuration des services (émetteur des jetons).
6. Configurer un SMTP (vérification de l'e-mail, mot de passe oublié) et des sauvegardes.

Un même jeton de bot Telegram ne peut pas être interrogé à la fois par l'instance locale et par celle d'Azure.
