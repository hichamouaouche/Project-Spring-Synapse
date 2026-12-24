<div align="center">

# E-Bank : Application bancaire en microservices avec assistant intelligent

### Spring Cloud · Spring AI · MCP (Model Context Protocol) · Angular

<br>

**Rapport de projet**

Module : *Systèmes Distribués et DevOps*

<br>

| | |
|---|---|
| **Réalisé par** | Hicham OUAOUCHE |
| **Filière** | Master SDIA (Systèmes Distribués et Intelligence Artificielle), 2ème année |
| **Établissement** | ENSET Mohammedia, Université Hassan II de Casablanca |
| **Encadré par** | Pr. Mohamed YOUSSFI |
| **Année universitaire** | 2026 / 2027 |

</div>

---

## Table des matières

1. [Introduction](#1-introduction)
2. [Objectifs du projet](#2-objectifs-du-projet)
3. [Architecture globale](#3-architecture-globale)
4. [Technologies utilisées](#4-technologies-utilisées)
5. [Structure du projet](#5-structure-du-projet)
6. [Description des microservices](#6-description-des-microservices)
   - 6.1 [Discovery Service (Eureka)](#61-discovery-service-eureka)
   - 6.2 [Customer Service](#62-customer-service)
   - 6.3 [Ebank Service](#63-ebank-service)
   - 6.4 [Gateway Service](#64-gateway-service)
   - 6.5 [Ebank Bot (agent IA)](#65-ebank-bot-agent-ia)
7. [Le protocole MCP dans le projet](#7-le-protocole-mcp-dans-le-projet)
8. [Frontend Angular](#8-frontend-angular)
9. [Installation et exécution](#9-installation-et-exécution)
10. [Tests et résultats](#10-tests-et-résultats)
11. [Problèmes rencontrés et solutions](#11-problèmes-rencontrés-et-solutions)
12. [Conclusion et perspectives](#12-conclusion-et-perspectives)

---

## 1. Introduction

Les architectures monolithiques montrent vite leurs limites lorsqu'une application grandit : un seul déploiement pour tout le code, une montée en charge globale, et une panne d'un module qui peut faire tomber l'ensemble. L'architecture **microservices** répond à ces problèmes en découpant l'application en petits services indépendants, chacun responsable d'un domaine métier, déployable séparément et communiquant avec les autres via le réseau.

Ce projet, **E-Bank**, applique cette approche à un cas simple de banque : la gestion des **clients** et de leurs **comptes bancaires**. En plus de l'architecture microservices classique (annuaire de services, passerelle, communication inter-services, tolérance aux pannes), le projet intègre un **assistant conversationnel** basé sur un grand modèle de langage (LLM). Cet assistant ne se contente pas de discuter : grâce au protocole **MCP (Model Context Protocol)**, il peut appeler directement les fonctions métier des microservices pour lire ou créer des données réelles.

L'assistant est accessible depuis trois canaux : l'interface web Angular, une API REST, et un bot **Discord** (un bot **Telegram** est également prêt dans le code).

---

## 2. Objectifs du projet

- Mettre en place une architecture microservices avec **Spring Boot** et **Spring Cloud**.
- Utiliser un **annuaire de services** (Netflix Eureka) pour l'enregistrement et la découverte dynamique.
- Exposer tous les services derrière une **API Gateway** unique (Spring Cloud Gateway) avec routage dynamique.
- Faire communiquer les services entre eux de façon déclarative avec **OpenFeign**.
- Rendre le système résilient grâce à un **Circuit Breaker** (Resilience4j).
- Documenter et tester les API REST avec **Swagger / OpenAPI**.
- Transformer les services métier en **serveurs MCP** pour qu'un LLM puisse les utiliser comme outils.
- Construire un **agent IA** avec **Spring AI** : client MCP, mémoire de conversation et prompt système.
- Connecter l'agent à **Discord** (et Telegram).
- Développer un **frontend Angular** moderne qui consomme l'ensemble via la Gateway, avec page de connexion, gestion des rôles et mode sombre.

---

## 3. Architecture globale

```mermaid
flowchart LR
    subgraph Clients
        A[Angular<br/>:4200]
        D[Discord]
        T[Telegram]
    end

    A -->|HTTP| G[Gateway Service<br/>:9999]

    G -->|/CUSTOMER-SERVICE/**| C[Customer Service<br/>:8056]
    G -->|/EBANK-SERVICE/**| E[Ebank Service<br/>:8057]
    G -->|/EBANK-BOT/**| B[Ebank Bot<br/>:8058]

    D --> B
    T --> B

    E -->|OpenFeign + Circuit Breaker| C

    B -->|MCP streamable HTTP| C
    B -->|MCP streamable HTTP| E
    B -->|API compatible OpenAI| L[(LLM<br/>gpt-oss-120b)]

    C --- DB1[(H2<br/>customer-db)]
    E --- DB2[(H2<br/>accounts-db)]

    R[Discovery Service<br/>Eureka :8761]
    C -. enregistrement .-> R
    E -. enregistrement .-> R
    G -. enregistrement / découverte .-> R
    B -. enregistrement .-> R
```

| Service | Port | Rôle |
|---|---|---|
| `discovery-service` | **8761** | Annuaire Eureka : tous les services s'y enregistrent |
| `gateway-service` | **9999** | Point d'entrée unique, routage dynamique à partir d'Eureka, CORS |
| `customer-service` | **8056** | Gestion des clients + serveur MCP (3 outils) |
| `ebank-service` | **8057** | Gestion des comptes bancaires + serveur MCP (3 outils) |
| `ebank-bot` | **8058** | Agent IA : client MCP, mémoire, API `/chat`, bots Discord et Telegram |
| `angular-front` | **4200** | Interface web (tableau de bord, clients, comptes, assistant) |

**Fonctionnement d'une requête à l'assistant :**

1. L'utilisateur pose une question (« Quels sont les comptes du client 1 ? ») depuis Angular, Discord ou Swagger.
2. `ebank-bot` envoie la question au LLM, accompagnée de la liste des outils MCP disponibles.
3. Le LLM décide d'appeler l'outil adéquat (par exemple `getAllBankAccounts`).
4. Spring AI exécute l'appel MCP vers `ebank-service` et renvoie le résultat au LLM.
5. Le LLM rédige la réponse finale en langage naturel, qui est retournée à l'utilisateur.

---

## 4. Technologies utilisées

| Catégorie | Technologies |
|---|---|
| Langage / runtime | Java 21, TypeScript |
| Framework backend | Spring Boot 4.1.1 |
| Microservices | Spring Cloud 2025.1.3 : Netflix Eureka, Spring Cloud Gateway (WebFlux), OpenFeign, Resilience4j |
| Intelligence artificielle | Spring AI 2.0.x : `spring-ai-starter-model-openai`, `spring-ai-starter-mcp-client`, `spring-ai-starter-mcp-server-webmvc` |
| Modèle de langage | `openai/gpt-oss-120b` via l'API compatible OpenAI de Groq |
| Persistance | Spring Data JPA, base H2 en mémoire |
| Documentation API | springdoc-openapi (Swagger UI) |
| Bots | Discord (JDA + `spring-boot-starter-discord`), Telegram (`telegrambots` 10.3.0) |
| Frontend | Angular 22 (composants standalone, signals), Bootstrap 5.3, Bootstrap Icons, marked (rendu Markdown), Vitest (tests unitaires) |
| Outils | Maven, IntelliJ IDEA, Postman, Git / GitHub |

---

## 5. Structure du projet

```
ebank-ms-app/
├── discovery-service/        # Serveur Eureka
├── gateway-service/          # Spring Cloud Gateway
├── customer-service/         # Microservice clients + serveur MCP
│   └── src/main/java/.../customerservice/
│       ├── entities/Customer.java
│       ├── repository/CustomerRepository.java
│       ├── service/CustomerService.java          (@McpTool)
│       └── controllers/CustomerRestController.java
├── ebank-service/            # Microservice comptes + serveur MCP
│   └── src/main/java/.../ebankservice/
│       ├── entities/BankAccount.java
│       ├── model/Customer.java
│       ├── repository/BankAccountRepository.java
│       ├── feign/CustomerRestClient.java         (OpenFeign + Circuit Breaker)
│       ├── service/EbankService.java             (@McpTool)
│       └── controllers/EbankRestController.java
├── ebank-bot/                # Agent IA
│   └── src/main/java/.../ebankbot/
│       ├── agents/EbankAIAgent.java              (ChatClient Spring AI)
│       ├── config/ChatMemoryConfig.java          (mémoire de conversation)
│       ├── controllers/EbankChatbotController.java
│       ├── discord/DiscordBot.java
│       └── telegram/TelegramBot.java
├── angular-front/            # Application Angular
│   └── src/app/
│       ├── login/                                (page de connexion)
│       ├── home/  customers/  new-customer/
│       ├── accounts/  account-details/  new-account/
│       ├── chat/
│       ├── guards/                               (authGuard, adminGuard, guestGuard)
│       ├── services/  model/  config/  utils/
└── Scren/                    # Captures d'écran utilisées dans ce rapport
```

---

## 6. Description des microservices

### 6.1 Discovery Service (Eureka)

Le service de découverte est un serveur **Netflix Eureka**. Chaque microservice s'y enregistre au démarrage avec son nom logique (`CUSTOMER-SERVICE`, `EBANK-SERVICE`…), son adresse et son port. Les autres composants n'ont donc pas besoin de connaître les adresses réelles : ils demandent à Eureka.

```java
@SpringBootApplication
@EnableEurekaServer
public class DiscoveryServiceApplication { ... }
```

```properties
server.port=8761
eureka.client.register-with-eureka=false
eureka.client.fetch-registry=false
```

Le serveur lui-même ne s'enregistre pas (il est l'annuaire).

![Tableau de bord Eureka](Scren/01-eureka-dashboard.png)

*Figure 1 : Les quatre services (CUSTOMER-SERVICE, EBANK-SERVICE, GATEWAY-SERVICE, EBANK-BOT) sont enregistrés et à l'état UP.*

---

### 6.2 Customer Service

Ce microservice gère les clients de la banque.

**Entité :**

```java
@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Customer {
    @Id @GeneratedValue
    private Long id;
    private String name;
    private String email;
}
```

**Couche service et outils MCP :** les méthodes métier sont annotées `@McpTool`. Elles sont à la fois utilisées par le contrôleur REST et exposées automatiquement comme **outils MCP** utilisables par le LLM.

```java
@McpTool(description = "Get all customers")
public List<Customer> getAllCustomers() { ... }

@McpTool(description = "Get customer by id")
public Customer findCustomerById(@McpToolParam(description = "The Customer id") Long id) { ... }

@McpTool(description = "Save a new customer. The id is generated automatically.")
public Customer saveCustomer(@McpToolParam(description = "The customer name") String name,
                             @McpToolParam(description = "The customer email") String email) { ... }
```

**API REST :**

| Méthode | Endpoint | Description |
|---|---|---|
| GET | `/customers` | Liste de tous les clients |
| GET | `/customers/{id}` | Un client par son identifiant |
| POST | `/customers` | Création d'un client |

Au démarrage, un `CommandLineRunner` insère trois clients de test : *Hicham*, *Omar* et *Nadir*. Le serveur MCP est exposé en mode **streamable HTTP** sur `/mcp` (`spring.ai.mcp.server.protocol=streamable`).

---

### 6.3 Ebank Service

Ce microservice gère les comptes bancaires.

**Entité :**

```java
@Entity
public class BankAccount {
    @Id
    private String id;          // UUID généré à la création
    private Date creationAt;
    private double balance;
    private String type;        // CURRENT-ACCOUNT ou SAVING-ACCOUNT
    private long customerId;
    @Transient
    private Customer customer;  // récupéré depuis customer-service
}
```

**Communication inter-services avec OpenFeign et Circuit Breaker :**

Un compte ne stocke que l'identifiant du client. Pour afficher le titulaire, `ebank-service` appelle `customer-service` via un client **OpenFeign** déclaratif. Le nom `customer-service` est résolu par Eureka, sans aucune adresse en dur.

```java
@FeignClient(name = "customer-service")
public interface CustomerRestClient {

    @GetMapping("/customers/{id}")
    @CircuitBreaker(name = "customerservice", fallbackMethod = "getDefaultCustomer")
    Customer getCustomerById(@PathVariable Long id);

    default Customer getDefaultCustomer(Long id, Exception e) {
        return new Customer(id, "Not available", "Not available");
    }
}
```

Si `customer-service` est indisponible, le **Circuit Breaker** (Resilience4j) s'ouvre et la méthode de repli renvoie un client « Not available » au lieu de faire échouer toute la requête. C'est ce qui garantit la résilience du système.

**Outils MCP et API REST :**

| Méthode | Endpoint | Outil MCP | Description |
|---|---|---|---|
| GET | `/accounts` | `getAllBankAccounts` | Liste de tous les comptes |
| GET | `/accounts/{id}` | `getBankAccountById` | Un compte avec les informations de son titulaire |
| POST | `/accounts` | `save` | Création d'un compte (id UUID et date générés) |

Au démarrage, 15 comptes aléatoires sont créés (5 par client, type et solde aléatoires).

---

### 6.4 Gateway Service

La passerelle est le **point d'entrée unique** de l'application. Le frontend ne connaît qu'une seule adresse : `http://localhost:9999`.

Plutôt que de déclarer les routes à la main, la Gateway utilise un **routage dynamique** basé sur Eureka : chaque service enregistré devient automatiquement accessible via `/<NOM-DU-SERVICE>/**`.

```java
@Bean
DiscoveryClientRouteDefinitionLocator routes(ReactiveDiscoveryClient rdc,
                                             DiscoveryLocatorProperties dp) {
    return new DiscoveryClientRouteDefinitionLocator(rdc, dp);
}
```

Exemples :
- `http://localhost:9999/CUSTOMER-SERVICE/customers` → `customer-service` `/customers`
- `http://localhost:9999/EBANK-SERVICE/accounts` → `ebank-service` `/accounts`
- `http://localhost:9999/EBANK-BOT/chat?query=...` → `ebank-bot` `/chat`

La configuration **CORS** globale (`application.yml`) autorise le frontend Angular à appeler la Gateway depuis un autre port.

Une première version avec des routes statiques (`Path=/customers/**` vers `http://localhost:8056`) est conservée en commentaire dans `application.yml`. Elle a été remplacée par le routage dynamique, plus souple.

---

### 6.5 Ebank Bot (agent IA)

`ebank-bot` est le cœur de la partie intelligente. Il s'appuie sur **Spring AI** et joue trois rôles : **client MCP**, **agent conversationnel avec mémoire**, et **passerelle vers Discord et Telegram**.

#### Configuration du modèle et des serveurs MCP

```properties
spring.ai.openai.base-url=https://api.groq.com/openai/v1
spring.ai.openai.chat.options.model=openai/gpt-oss-120b

spring.ai.mcp.client.streamable-http.connections.customer.url=http://localhost:8056/mcp
spring.ai.mcp.client.streamable-http.connections.ebank.url=http://localhost:8057/mcp
```

Le starter `spring-ai-starter-model-openai` est utilisé avec un fournisseur **compatible OpenAI** : il suffit de changer l'URL et le modèle pour passer d'un fournisseur à un autre (Ollama, Groq, OpenAI…). La clé d'API est placée dans `application-local.properties`, fichier exclu de Git.

#### L'agent

```java
@Service
public class EbankAIAgent {
    private ChatClient chatClient;

    public EbankAIAgent(ChatClient.Builder chatClient,
                        ChatMemory chatMemory, ToolCallbackProvider tools) {
        this.chatClient = chatClient
                .defaultSystem("""
                    Vous un assistant qui se charge de repondre aux questions
                    de l'utilisateur a propos des clients et des comptes bancaires, en fonction du context fourni.
                    Si aucun contexte n'est fourni, repond avec JE NE SAIS PAS.
                    """)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .defaultAdvisors(a -> a.param(ChatMemory.CONVERSATION_ID, "default"))
                .defaultTools(tools)
                .defaultOptions(OpenAiChatOptions.builder()
                        .extraBody(Map.of("include_reasoning", false)))
                .build();
    }
    ...
}
```

- **Prompt système** : limite l'assistant au domaine bancaire. Toute question hors sujet reçoit la réponse « JE NE SAIS PAS ».
- **`ToolCallbackProvider`** : injecté automatiquement par le client MCP, il contient les 6 outils découverts sur les deux serveurs MCP.
- **`MessageChatMemoryAdvisor`** : ajoute l'historique de la conversation à chaque requête.
- **`include_reasoning=false`** : voir la section [Problèmes rencontrés](#11-problèmes-rencontrés-et-solutions).

Une surcharge `chat(Prompt, conversationId)` permet d'avoir **une mémoire séparée par utilisateur** (utilisée par Telegram avec l'identifiant `telegram:<chatId>`).

#### Mémoire de conversation

`ChatMemoryConfig` définit une mémoire à **fenêtre glissante de 20 messages**, stockée en mémoire. Un décorateur nettoie les messages de l'assistant avant leur stockage : seul le texte est conservé, sans les métadonnées internes du modèle, afin que l'historique renvoyé au LLM reste propre.

#### API REST

```java
@GetMapping(value = "/chat", produces = "text/plain;charset=UTF-8")
public ResponseEntity<String> chat(@RequestParam(name = "query", defaultValue = "Bonjour") String query) {
    try {
        return ResponseEntity.ok(ebankAIAgent.chat(new Prompt(query)));
    } catch (Exception e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body("Assistant indisponible : " + e.getMessage());
    }
}
```

En cas d'erreur du fournisseur LLM ou d'un serveur MCP, la cause réelle est renvoyée au client (code 502) au lieu d'une erreur 500 générique, ce qui facilite beaucoup le diagnostic depuis le frontend.

#### Bot Discord

```java
@DiscordController
public class DiscordBot {
    @DiscordMapping
    private void perform(MessageReceivedEvent event) {
        if (event.getAuthor().isBot()) return;
        String query = event.getMessage().getContentRaw();
        String response = ebankAIAgent.chat(new Prompt(query));
        event.getChannel().sendMessage(response).queue();
    }
}
```

Chaque message reçu (hors messages de bots) est transmis à l'agent, et la réponse est renvoyée dans le même canal.

#### Bot Telegram

Le bot Telegram (long polling) est activable avec `telegram.enabled=true`. Il gère :
- les messages texte **et les photos** (la plus grande résolution est téléchargée et envoyée au modèle comme `Media`) ;
- une mémoire de conversation **propre à chaque chat** ;
- le découpage automatique des réponses de plus de 4096 caractères (limite Telegram) ;
- un indicateur « en train d'écrire » pendant le traitement.

---

## 7. Le protocole MCP dans le projet

Le **Model Context Protocol (MCP)** est un protocole standard qui permet à un modèle de langage d'utiliser des outils externes. Dans ce projet :

| Rôle MCP | Composant | Détail |
|---|---|---|
| **Serveur MCP** | `customer-service` | outils `getAllCustomers`, `findCustomerById`, `saveCustomer` |
| **Serveur MCP** | `ebank-service` | outils `getAllBankAccounts`, `getBankAccountById`, `save` |
| **Client MCP** | `ebank-bot` | se connecte aux deux serveurs en *streamable HTTP* et fournit les outils au LLM |

L'intérêt de cette approche : **aucun code spécifique à l'IA n'est écrit dans les services métier**. Il suffit d'annoter les méthodes existantes avec `@McpTool` et de décrire leurs paramètres avec `@McpToolParam`. Les descriptions servent au LLM pour choisir le bon outil et construire les bons arguments.

Les outils exposés ont été vérifiés avec le client MCP de **Postman** :

![Outils MCP de customer-service dans Postman](Scren/17-postman-mcp-customer-tools.png)

*Figure 2 : Connexion à `http://localhost:8056/mcp` : les trois outils de customer-service sont découverts.*

---

## 8. Frontend Angular

Le frontend est développé avec **Angular 22** (composants standalone, signals, nouveau control flow `@if` / `@for`) et **Bootstrap 5.3**. Toutes les requêtes passent par la Gateway :

```typescript
export const GATEWAY_URL = 'http://localhost:9999';

export const API = {
  accounts:  `${GATEWAY_URL}/EBANK-SERVICE/accounts`,
  customers: `${GATEWAY_URL}/CUSTOMER-SERVICE/customers`,
  chat:      `${GATEWAY_URL}/EBANK-BOT/chat`,
};
```

**Routes de l'application :**

| Route | Composant | Accès | Rôle |
|---|---|---|---|
| `/login` | `Login` | public | Page de connexion |
| `/` | `Home` | connecté | Tableau de bord (statistiques) |
| `/customers` | `Customers` | connecté | Liste et recherche des clients |
| `/customers/new` | `NewCustomer` | **ADMIN** | Formulaire de création d'un client |
| `/accounts` | `Accounts` | connecté | Liste et recherche des comptes |
| `/accounts/new` | `NewAccount` | **ADMIN** | Formulaire de création d'un compte |
| `/accounts/:id` | `AccountDetails` | connecté | Détail d'un compte et de son titulaire |
| `/chat` | `Chat` | connecté | Assistant IA |

**Organisation du code :**
- `services/` : `CustomerService`, `AccountService`, `ChatService` (appels HTTP), `AuthService` (session et rôles), `ThemeService` (mode clair / sombre), `Loading` (indicateur de chargement global) ;
- `guards/auth.guard.ts` : `authGuard`, `adminGuard` et `guestGuard` (protection des routes) ;
- `model/` : interfaces `Customer`, `Account`, `AppUser`, et un type générique `DataState<T>` (LOADING / SUCCESS / ERROR) pour gérer l'état de chaque requête ;
- `utils/http-error.ts` : transforme les erreurs HTTP en messages clairs (service injoignable, service non enregistré dans Eureka, message renvoyé par le backend…) ;
- `utils/markdown.pipe.ts` : convertit en HTML les réponses Markdown de l'assistant (librairie `marked`).

### 8.1 Authentification et rôles

Le backend ne disposant pas encore d'un serveur d'identité, l'authentification est gérée **côté frontend** avec deux comptes de démonstration définis dans `config/users.config.ts` :

| Utilisateur | Mot de passe | Rôle | Droits |
|---|---|---|---|
| `admin` | `admin123` | ADMIN | Consultation + création de clients et de comptes |
| `user` | `user123` | USER | Consultation uniquement |

Le fonctionnement repose sur trois éléments :

- **`AuthService`** : garde l'utilisateur connecté dans un *signal* et le sauvegarde dans le `sessionStorage`, pour que la session survive à un rechargement de la page ;
- **les guards** : `authGuard` protège toutes les pages et redirige vers `/login?returnUrl=...` ; après connexion, l'utilisateur revient sur la page demandée. `adminGuard` réserve les pages de création au rôle ADMIN, et `guestGuard` évite d'afficher le login à un utilisateur déjà connecté ;
- **l'interface** : les boutons de création (« Nouveau client », « Nouveau compte », « + Compte ») ne sont affichés que pour un ADMIN.

```typescript
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  return auth.isAuthenticated()
    ? true
    : inject(Router).createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
};
```

> Cette authentification protège la navigation dans l'interface mais pas les API elles-mêmes. Une sécurisation complète passerait par Keycloak (OAuth2 / JWT) au niveau de la Gateway (voir [Perspectives](#12-conclusion-et-perspectives)).

![Page de connexion](Scren/28-front-login.png)

*Figure 3 : Page de connexion. Les comptes de démonstration peuvent être sélectionnés d'un clic.*

![Erreur de connexion](Scren/29-front-login-erreur.png)

*Figure 4 : Message affiché en cas d'identifiants incorrects.*

![Menu utilisateur](Scren/30-front-menu-utilisateur.png)

*Figure 5 : Une fois connecté, la barre de navigation affiche le nom de l'utilisateur, son rôle et le bouton de déconnexion.*

![Utilisateur en lecture seule](Scren/33-front-user-clients-lecture-seule.png)

*Figure 6 : Connecté avec le rôle USER : les boutons de création ont disparu de la liste des clients.*

### 8.2 Tableau de bord

![Accueil](Scren/21-front-accueil.png)

*Figure 7 : Statistiques calculées à partir des données des microservices : nombre de clients, de comptes, solde total, répartition courant / épargne.*

### 8.3 Gestion des clients

![Liste des clients](Scren/22-front-liste-clients.png)

*Figure 8 : Liste des clients avec recherche, nombre de comptes par client et accès rapide à leurs comptes.*

![Nouveau client](Scren/23-front-nouveau-client.png)

*Figure 9 : Formulaire de création d'un client (réservé à l'ADMIN), avec validation des champs.*

### 8.4 Gestion des comptes

![Liste des comptes](Scren/24-front-liste-comptes.png)

*Figure 10 : Liste des comptes bancaires avec recherche, filtre par type et total des soldes.*

![Détail d'un compte](Scren/25-front-detail-compte.png)

*Figure 11 : Détail d'un compte. Les informations du titulaire sont récupérées par ebank-service via OpenFeign.*

![Nouveau compte](Scren/26-front-nouveau-compte.png)

*Figure 12 : Formulaire de création d'un compte (réservé à l'ADMIN), avec le client présélectionné.*

### 8.5 Assistant IA

L'interface de chat affiche les réponses de l'assistant **au format Markdown** : les tableaux, le gras et les listes produits par le LLM sont rendus en HTML grâce au pipe `markdown`. Le HTML généré est injecté via `[innerHTML]`, qu'Angular nettoie automatiquement (protection contre l'injection de scripts).

Autres fonctionnalités : suggestions de questions, heure de chaque message, copie d'une réponse dans le presse-papiers, bouton pour démarrer une nouvelle conversation, et animation pendant que l'assistant prépare sa réponse.

![Assistant IA](Scren/27-front-chat-assistant.png)

*Figure 13 : L'assistant répond à « Quel est le solde total des comptes épargne du client 1 ? » en appelant les outils MCP d'ebank-service ; la réponse contient un vrai tableau.*

### 8.6 Mode sombre

Un bouton de la barre de navigation bascule entre thème clair et thème sombre, en s'appuyant sur l'attribut `data-bs-theme` de Bootstrap 5.3. Le choix est mémorisé dans le navigateur ; par défaut, le thème du système est utilisé.

![Accueil en mode sombre](Scren/31-front-accueil-mode-sombre.png)

*Figure 14 : Tableau de bord en mode sombre.*

![Assistant en mode sombre](Scren/32-front-chat-mode-sombre.png)

*Figure 15 : Assistant en mode sombre.*

---

## 9. Installation et exécution

### Prérequis

- Java 21
- Maven 3.9+ (ou le wrapper `mvnw` fourni)
- Node.js 20+ et Angular CLI
- Une clé d'API d'un fournisseur compatible OpenAI (Groq, OpenAI, Ollama…)
- *(optionnel)* un token de bot Discord et/ou Telegram

### Configuration des secrets

Créer le fichier `ebank-bot/src/main/resources/application-local.properties` (il est ignoré par Git) :

```properties
spring.ai.openai.api-key=VOTRE_CLE_API
discord.token=VOTRE_TOKEN_DISCORD
telegram.token=
telegram.enabled=false
```

### Ordre de démarrage

L'ordre est important, en particulier pour `ebank-bot`, qui ouvre ses sessions MCP au démarrage :

```bash
# 1. Annuaire
cd discovery-service && ../mvnw spring-boot:run
# 2. Services métier (serveurs MCP)
cd customer-service  && ../mvnw spring-boot:run
cd ebank-service     && ../mvnw spring-boot:run
# 3. Passerelle
cd gateway-service   && ../mvnw spring-boot:run
# 4. Agent IA (toujours en dernier)
cd ebank-bot         && ../mvnw spring-boot:run
# 5. Frontend
cd angular-front && npm install && ng serve
```

### Accès

| Interface | URL |
|---|---|
| Application Angular | http://localhost:4200 (connexion : `admin` / `admin123` ou `user` / `user123`) |
| Tableau de bord Eureka | http://localhost:8761 |
| Swagger customer-service | http://localhost:8056/swagger-ui/index.html |
| Swagger ebank-service | http://localhost:8057/swagger-ui/index.html |
| Swagger ebank-bot | http://localhost:8058/swagger-ui/index.html |
| Console H2 (comptes) | http://localhost:8057/h2-console |

---

## 10. Tests et résultats

Tous les endpoints ont été testés avec **Swagger UI** (bouton *Try it out* puis *Execute*). Chaque capture montre la requête envoyée, la commande `curl` équivalente, le code de retour et le corps de la réponse.

### 10.1 Customer Service

![Swagger customer-service](Scren/02-customer-service-swagger.png)

*Figure 16 : Documentation OpenAPI de customer-service.*

![GET /customers](Scren/03-customer-service-GET-customers.png)

*Figure 17 : `GET /customers` : liste des clients (HTTP 200).*

![GET /customers/{id}](Scren/04-customer-service-GET-customer-by-id.png)

*Figure 18 : `GET /customers/1` : un client par identifiant (HTTP 200).*

![POST /customers](Scren/05-customer-service-POST-customer.png)

*Figure 19 : `POST /customers` : création de la cliente « Sara » ; l'identifiant 4 est généré automatiquement (HTTP 200).*

### 10.2 Ebank Service

![Swagger ebank-service](Scren/06-ebank-service-swagger.png)

*Figure 20 : Documentation OpenAPI d'ebank-service.*

![GET /accounts](Scren/07-ebank-service-GET-accounts.png)

*Figure 21 : `GET /accounts` : liste des comptes (HTTP 200).*

![GET /accounts/{id}](Scren/08-ebank-service-GET-account-by-id.png)

*Figure 22 : `GET /accounts/{id}` : le compte est renvoyé avec l'objet `customer` complété via OpenFeign (HTTP 200).*

![POST /accounts](Scren/09-ebank-service-POST-account.png)

*Figure 23 : `POST /accounts` : création d'un compte épargne pour le client 1 ; l'UUID et la date sont générés côté serveur (HTTP 200).*

### 10.3 Gateway

![Clients via la Gateway](Scren/13-gateway-customers.png)

*Figure 24 : Accès aux clients via `http://localhost:9999/CUSTOMER-SERVICE/customers` : la Gateway route la requête grâce à Eureka.*

![Comptes via la Gateway](Scren/14-gateway-accounts.png)

*Figure 25 : Accès aux comptes via `http://localhost:9999/EBANK-SERVICE/accounts`.*

### 10.4 Ebank Bot : API de l'assistant

![Swagger ebank-bot](Scren/10-ebank-bot-swagger.png)

*Figure 26 : Documentation OpenAPI d'ebank-bot.*

![Chat : liste des clients](Scren/11-ebank-bot-GET-chat-clients.png)

*Figure 27 : « Liste tous les clients » : le LLM appelle l'outil MCP `getAllCustomers` de customer-service et met le résultat en forme dans un tableau.*

![Chat : comptes d'un client](Scren/12-ebank-bot-GET-chat-comptes.png)

*Figure 28 : « Quels sont les comptes du client 1 ? » : appel de l'outil MCP d'ebank-service et filtrage par client.*

### 10.5 Mémoire de conversation

![Présentation](Scren/15-ebank-bot-memoire-presentation.png)

*Figure 29 : Premier message : l'utilisateur se présente.*

![Rappel du nom](Scren/16-ebank-bot-memoire-rappel-nom.png)

*Figure 30 : Deuxième message, dans une requête séparée : l'assistant se souvient du nom grâce à `MessageChatMemoryAdvisor`.*

### 10.6 Bot Discord

![Discord : clients](Scren/18-discord-liste-clients.png)

*Figure 31 : Conversation privée avec `ebank-bot` sur Discord : liste des clients, puis la même liste demandée sous forme de tableau.*

![Discord : comptes](Scren/19-discord-liste-comptes.png)

*Figure 32 : Liste des comptes bancaires de tous les clients.*

![Discord : hors sujet](Scren/20-discord-question-hors-sujet.png)

*Figure 33 : À la question hors sujet « je veux manger », l'assistant répond « JE NE SAIS PAS », comme le demande son prompt système.*

---

## 11. Problèmes rencontrés et solutions

Plusieurs difficultés sont apparues pendant l'intégration de la partie IA. Elles sont documentées ici, car leur résolution a permis de mieux comprendre le fonctionnement interne de Spring AI et de MCP.

| # | Symptôme | Cause | Solution |
|---|---|---|---|
| 1 | Erreur **500** sans détail dans le chat Angular | L'exception du fournisseur LLM n'était pas gérée par le contrôleur | `try/catch` dans `EbankChatbotController` : la vraie cause est renvoyée (code 502) et affichée par le frontend |
| 2 | **402** « Add usage credits » | Le quota gratuit du fournisseur cloud initial (Ollama Cloud) était épuisé. Le quota est lié au compte, pas à la clé | Passage à **Groq**, compatible OpenAI : seuls l'URL, le modèle et la clé changent, le code reste identique |
| 3 | **404** « Unknown request URL: POST /openai/chat/completions » | Spring AI 2.0 ajoute seulement `/chat/completions` à la `base-url` | `base-url` doit inclure `/v1` : `https://api.groq.com/openai/v1` |
| 4 | **400** « property `reasoning_content` is unsupported » | `gpt-oss` est un modèle à raisonnement. Spring AI conserve le raisonnement renvoyé par le modèle et le réinjecte dans le message d'appel d'outil, champ que Groq refuse | Option `include_reasoning=false` envoyée via `extraBody` : le raisonnement n'est plus renvoyé, donc plus réinjecté |
| 5 | « **MCP session with server terminated** » | `customer-service` / `ebank-service` redémarrés après `ebank-bot` : les identifiants de session MCP détenus par le bot ne sont plus valides | Respecter l'ordre de démarrage (bot en dernier) ou redémarrer `ebank-bot` après un redémarrage d'un service métier |

---

## 12. Conclusion et perspectives

Ce projet a permis de mettre en œuvre, de bout en bout, une application distribuée complète :

- une **architecture microservices** fonctionnelle avec annuaire, passerelle dynamique, communication déclarative et tolérance aux pannes ;
- une **documentation et des tests** des API avec Swagger ;
- l'intégration d'un **agent IA** capable d'agir sur les données réelles grâce au protocole **MCP**, sans modifier la logique métier des services ;
- trois canaux d'accès à cet agent : **web**, **REST** et **Discord**, plus **Telegram** prêt à activer ;
- un **frontend Angular** qui consomme l'ensemble via un point d'entrée unique, avec connexion, rôles ADMIN / USER, rendu Markdown des réponses de l'assistant et mode sombre.

L'un des enseignements principaux concerne la portabilité : grâce à l'API compatible OpenAI, changer de fournisseur de LLM n'a demandé que de la configuration. Les erreurs rencontrées ont aussi montré l'importance de bien comprendre ce que le framework envoie réellement sur le réseau.

**Perspectives d'amélioration :**

- **Sécurité** : remplacer l'authentification de démonstration du frontend par Keycloak (OAuth2 / JWT), avec vérification des jetons au niveau de la Gateway et des microservices.
- **Configuration centralisée** : Spring Cloud Config Server (la dépendance est déjà présente mais désactivée).
- **Persistance** : remplacer H2 par MySQL ou PostgreSQL.
- **Conteneurisation** : un `Dockerfile` par service et un `docker-compose.yml`, puis un déploiement Kubernetes.
- **CI/CD** : pipeline GitHub Actions (build, tests, images Docker).
- **Observabilité** : traces distribuées (Micrometer Tracing, Zipkin) et métriques (Prometheus, Grafana).
- **Frontend** : harmoniser la devise affichée (MAD dans l'interface, € dans certaines réponses du bot) et alléger le bundle (chargement différé des pages).
- **Mémoire** : persister l'historique des conversations dans une base plutôt qu'en mémoire.

---

<div align="center">

**Hicham OUAOUCHE**, Master SDIA, ENSET Mohammedia
Encadré par **Pr. Mohamed YOUSSFI**

</div>
