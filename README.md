# AffiliateLink — API sécurisée

Plateforme d'affiliation : des **advertisers** publient des offres et des campagnes, des **publishers** parcourent le catalogue pour les promouvoir, et un **administrateur** modère les comptes.

Ce document explique comment lancer et utiliser l'API, et surtout **pourquoi** la sécurité est construite ainsi. Chaque choix renvoie à la documentation consultée.

## Sommaire

1. [Stack](#1-stack)
2. [Lancer le projet](#2-lancer-le-projet)
3. [Utiliser l'API](#3-utiliser-lapi)
4. [Choix de sécurité](#4-choix-de-sécurité)
5. [La chaîne de filtres](#5-la-chaîne-de-filtres)
6. [Matrice des autorisations](#6-matrice-des-autorisations)
7. [User stories et critères d'acceptation](#7-user-stories-et-critères-dacceptation)
8. [Diagramme de classes](#8-diagramme-de-classes)
9. [Limites connues](#9-limites-connues)
10. [Tests](#10-tests)
11. [Déploiement](#11-déploiement)
12. [Sources](#12-sources)

---

## 1. Stack

| Élément | Version | Rôle |
|---|---|---|
| Java | 17 | |
| Spring Boot | 4.1.1 | Web MVC, Data JPA, Validation |
| Spring Security | 7.1.1 | chaîne de filtres, authentification, autorisation |
| JJWT (`io.jsonwebtoken`) | 0.13.0 | signature et vérification des access tokens (HS256) |
| Spring Modulith | 2.1.1 | modules `profile`, `offre`, `security`, `common` et leurs frontières vérifiées par test |
| PostgreSQL | 17 (Docker) | base de données ; schéma versionné par Flyway (V1 à V8) |
| Testcontainers, JUnit 5, Mockito, JaCoCo | | tests et couverture |

## 2. Lancer le projet

### Variables d'environnement

Copier `.env.example` vers `.env`, qui n'est **jamais commité** et que Spring lit grâce à `spring.config.import`, puis remplir :

| Variable | Rôle |
|---|---|
| `POSTGRES_PASSWORD` | mot de passe de la base |
| `JWT_SECRET` | clé HMAC de signature des JWT, en **Base64**, d'au moins **32 octets aléatoires**. Générer avec `openssl rand -base64 32`. L'application refuse de démarrer avec une clé plus courte. |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | compte administrateur créé au démarrage s'il n'existe pas. Laisser vides pour n'en créer aucun. |

### Démarrage

```powershell
docker compose -f compose.dev.yaml up -d
```

```powershell
./mvnw spring-boot:run
```

L'API écoute sur `http://localhost:8080`.

### Tests

```powershell
./mvnw verify
```

Les tests d'intégration démarrent leur propre PostgreSQL avec Testcontainers, donc Docker doit tourner.

## 3. Utiliser l'API

Toutes les erreurs suivent le format **ProblemDetail** (RFC 9457), avec un code métier stable dans le champ `error` :

```json
{ "status": 403, "title": "Forbidden", "detail": "Vous n'avez pas le droit d'effectuer cette action",
  "instance": "/api/offres/12", "error": "ACCESS_DENIED" }
```

### 3.1 S'inscrire (public)

```bash
curl -X POST http://localhost:8080/api/advertisers -H "Content-Type: application/json" \
  -d '{"email":"contact@youcode.ma","password":"MotDePasse123","companyName":"YouCode","sector":"TECH","website":"https://youcode.ma"}'
```

Le compte est créé en `PENDING` et ne peut pas se connecter avant qu'un administrateur l'active.

### 3.2 Activer un compte (administrateur)

```bash
curl -X PATCH http://localhost:8080/api/admin/profiles/42/activate -H "Authorization: Bearer $ADMIN_ACCESS_TOKEN"
```

### 3.3 Se connecter

```bash
curl -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"email":"contact@youcode.ma","password":"MotDePasse123"}'
```

```json
{ "accessToken": "eyJhbGciOiJIUzI1NiJ9...", "refreshToken": "q3V...43 caractères", "tokenType": "Bearer", "expiresIn": 900 }
```

La réponse porte `Cache-Control: no-store` : un token ne doit être gardé par aucun cache.

### 3.4 Appeler une route protégée

```bash
curl http://localhost:8080/api/offres -H "Authorization: Bearer $ACCESS_TOKEN"
```

### 3.5 Créer une offre (advertiser)

L'annonceur n'est **pas** dans le corps : il est lu dans le token.

```bash
curl -X POST http://localhost:8080/api/offres -H "Authorization: Bearer $ACCESS_TOKEN" -H "Content-Type: application/json" \
  -d '{"title":"Formation Java","description":"...","landingUrl":"https://youcode.ma","niche":"TECH","tags":["java"]}'
```

### 3.6 Renouveler les tokens (quand l'access token a expiré)

```bash
curl -X POST http://localhost:8080/api/auth/refresh -H "Content-Type: application/json" \
  -d '{"refreshToken":"'"$REFRESH_TOKEN"'"}'
```

La réponse contient une **nouvelle paire**. L'ancien refresh token est désormais inutilisable (rotation).

### 3.7 Se déconnecter

```bash
curl -X POST http://localhost:8080/api/auth/logout -H "Content-Type: application/json" \
  -d '{"refreshToken":"'"$REFRESH_TOKEN"'"}'
```

La réponse est toujours `204 No Content`.

### Codes de réponse de sécurité

| Situation | Statut | `error` | En-tête |
|---|---|---|---|
| Aucun token sur une route protégée | 401 | `AUTHENTICATION_REQUIRED` | `WWW-Authenticate: Bearer` |
| Token invalide, falsifié ou expiré | 401 | `INVALID_TOKEN` | `WWW-Authenticate: Bearer error="invalid_token"` |
| Mauvais e-mail ou mot de passe | 401 | `INVALID_CREDENTIALS` | |
| Bon mot de passe, compte `PENDING` ou `SUSPENDED` | 403 | `ACCOUNT_NOT_ACTIVE` | |
| Refresh token inconnu, expiré, révoqué ou réutilisé | 401 | `INVALID_REFRESH_TOKEN` | |
| Identité connue, mais rôle ou propriété insuffisants | 403 | `ACCESS_DENIED` | |

**401 ou 403 ?** Un 401 veut dire « je ne sais pas qui tu es » : le client doit (re)prouver son identité. Un 403 veut dire « je sais qui tu es, et c'est non » : renvoyer le même token ne changera rien (RFC 9110 §15.5.2 et §15.5.4).

## 4. Choix de sécurité

### 4.1 Mots de passe : BCrypt

Les mots de passe sont hachés avec `BCryptPasswordEncoder` : lent et salé, donc résistant à la force brute. Ils ne sont jamais stockés ni renvoyés en clair. Les DTO masquent le mot de passe dans `toString()` pour qu'il n'arrive pas dans un log par accident.
*Sources : OWASP Password Storage Cheat Sheet ; Spring Security Reference, « Password Storage ».*

### 4.2 Connexion : `DaoAuthenticationProvider` et contrôle du statut

`AuthService.login` délègue à l'`AuthenticationManager`, qui appelle notre `UserDetailsService` puis BCrypt. Le statut du compte est vérifié **après** le mot de passe (*post-authentication checks*) : un mauvais mot de passe sur un compte `PENDING` donne 401, comme sur un compte actif. Sans cela, la réponse révélerait qu'un compte existe sans même connaître son mot de passe (énumération).
*Source : Spring Security, `AbstractUserDetailsAuthenticationProvider`, `setPreAuthenticationChecks` / `setPostAuthenticationChecks`.*

### 4.3 Access token : JWT signé HS256 avec JJWT, 15 minutes

- C'est un **JWS** (signé, non chiffré) : son contenu est lisible par tous, mais sa signature HMAC-SHA256 garantit qu'il n'a pas été modifié. Le token ne contient donc rien de sensible : `iss`, `sub` (identifiant du profil), `role`, `iat`, `exp`.
- La clé est une `SecretKey` de 256 bits au moins, décodée depuis le Base64 de `JWT_SECRET` (RFC 7518 §3.2 : la clé doit avoir au moins la taille de l'empreinte).
- À la vérification, `parseSignedClaims` refuse `alg: none` et tout token non signé ; la clé impose l'algorithme ; on exige `iss = affiliatelink` et la présence de `exp`, que JJWT ne rend pas obligatoire par défaut.
- **Pourquoi JJWT plutôt qu'OAuth2 Resource Server ?** Le Resource Server est la solution standard quand un serveur d'autorisation externe émet les tokens. Ici, l'application émet elle-même ses tokens, et l'objectif pédagogique était de comprendre et d'écrire chaque étape : signature, vérification, filtre.
- **Durée courte (15 minutes)** : un access token volé ne sert pas longtemps, et c'est la seule protection pendant sa durée de vie (voir la section 9).

*Sources : RFC 7519 (JWT), RFC 7515 (JWS), RFC 7518 ; OWASP JSON Web Token Cheat Sheet for Java ; documentation JJWT (README GitHub jwtk/jjwt).*

### 4.4 Refresh token : opaque, haché, rotation et détection de réutilisation

| Décision | Raison |
|---|---|
| Valeur **opaque** de 32 octets aléatoires (`SecureRandom`, Base64URL) | Il ne transporte aucune donnée : seul le serveur sait ce qu'il vaut. |
| Stocké en base sous forme de **hash SHA-256** uniquement | Une fuite de la base ne donne aucun token utilisable. SHA-256 suffit, sans BCrypt, parce que la valeur est déjà aléatoire et longue : il n'y a rien à deviner. |
| Durée **7 jours**, glissante | Tant que l'utilisateur est actif, sa session se prolonge sans ressaisir le mot de passe, ce que demande le brief. |
| **Rotation** : usage unique, chaque refresh émet un nouveau token | Un token volé et déjà utilisé ne sert plus. |
| **Famille** (`family_id`) par session, et **réutilisation détectée** : toute la famille est révoquée | Si un token déjà consommé revient, soit le voleur, soit la victime l'a rejoué. On ne sait pas qui, donc on coupe la session des deux. |
| Verrou pessimiste (`SELECT … FOR UPDATE`) | Deux refresh simultanés du même token ne peuvent pas réussir tous les deux. |
| `@Transactional(noRollbackFor = …)` | Les révocations faites juste avant le refus doivent rester en base. |
| Statut du compte **relu** à chaque refresh | Un compte suspendu entre-temps n'obtient plus de token, et sa session est révoquée. |

*Sources : RFC 6749 §10.4 ; OAuth 2.0 Security Best Current Practice (RFC 9700) §4.14, « Refresh Token Protection » (rotation et détection de réutilisation) ; OWASP JWT Cheat Sheet.*

### 4.5 Déconnexion

`POST /api/auth/logout` révoque la **famille** du refresh token. La route est publique, car il faut pouvoir se déconnecter même avec un access token expiré : posséder le refresh token suffit. Elle répond `204` dans tous les cas, ce qui la rend idempotente et ne révèle pas si un token existe.
*Source : RFC 7009 (Token Revocation) §2.2.*

### 4.6 API stateless, sans CSRF

Il n'y a ni session HTTP ni cookie d'authentification : le token voyage dans l'en-tête `Authorization`, que le navigateur n'ajoute jamais tout seul. La protection CSRF, qui vise les cookies envoyés automatiquement, est donc désactivée, tout comme `httpBasic`, `formLogin` et `logout`.
*Source : Spring Security Reference, « CSRF — When to use CSRF protection ».*

### 4.7 Autorisation en deux niveaux

1. **Par rôle, sur l'URL** (`SecurityConfig`, `AuthorizationFilter`) : « un advertiser peut-il modifier une offre ? ». Tout ce qui n'est pas listé est refusé (`denyAll`).
2. **Par propriété, sur la donnée** (`OwnershipGuard` dans les services) : « *cette* offre est-elle la sienne ? ». L'identité vient du token (`@AuthenticationPrincipal`), **jamais du corps de la requête**.

*Sources : OWASP API Security Top 10 2023, API1 (BOLA) et API5 (BFLA) ; OWASP Authorization Cheat Sheet (deny by default).*

### 4.8 Ce qu'on ne logge jamais

Aucun token, mot de passe ni e-mail n'apparaît dans les logs (loi 09-08 sur les données personnelles). On logge seulement des identifiants techniques et des types d'exception.

## 5. La chaîne de filtres

```mermaid
flowchart TD
    C[Client HTTP] --> T[Tomcat]
    T --> D[DelegatingFilterProxy]
    D --> F[FilterChainProxy<br/>SecurityFilterChain]
    subgraph Chaîne Spring Security
        F --> H[HeaderWriterFilter...]
        H --> J["<b>JwtAuthenticationFilter</b><br/>lit Authorization: Bearer<br/>vérifie le JWT (JJWT)<br/>remplit le SecurityContext"]
        J --> A[AnonymousAuthenticationFilter<br/>pas d'identité → anonyme]
        A --> E[ExceptionTranslationFilter]
        E --> Z["AuthorizationFilter<br/>règles de SecurityConfig"]
    end
    Z -- autorisé --> DS[DispatcherServlet] --> CT[Contrôleur] --> S["Service<br/>contrôle de propriété"]
    Z -- "refusé" --> E
    E -- anonyme --> EP["AuthenticationEntryPoint<br/>401 + WWW-Authenticate"]
    E -- identité connue --> AD["AccessDeniedHandler<br/>403"]
    S -- "AccessDeniedException" --> GH["GlobalExceptionHandler<br/>403 ACCESS_DENIED"]
    EP --> GH2[HandlerExceptionResolver<br/>→ GlobalExceptionHandler<br/>ProblemDetail]
    AD --> GH2
```

Le `JwtAuthenticationFilter` est inséré avec `addFilterBefore(…, UsernamePasswordAuthenticationFilter.class)`. Il n'est **pas** déclaré en `@Component`, sinon Spring Boot l'enregistrerait une deuxième fois dans le conteneur de servlets, hors de la chaîne de sécurité.

### Trajet d'une requête autorisée : `GET /api/offres` avec un token valide

1. Le `JwtAuthenticationFilter` trouve `Bearer …` et `JwtService.parseAccessToken` vérifie la signature, l'émetteur et l'expiration. Le filtre place dans le `SecurityContext` une `Authentication` dont le principal est un `AccessTokenClaims(profileId, role)` et l'autorité `ROLE_<role>`.
2. L'`AnonymousAuthenticationFilter` voit une identité et ne fait rien.
3. L'`AuthorizationFilter` applique la règle `GET /api/offres → authenticated()`, qui est accordée.
4. Le `DispatcherServlet` appelle le contrôleur, puis la réponse est `200`.

### Trajet d'une requête refusée

- **Sans token** : le filtre JWT ne fait rien, l'`AnonymousAuthenticationFilter` pose un anonyme, et l'`AuthorizationFilter` refuse en levant une `AccessDeniedException`. L'`ExceptionTranslationFilter` voit un anonyme et appelle l'entry point : réponse **401** `AUTHENTICATION_REQUIRED`.
- **Token falsifié ou expiré** : le filtre JWT attrape la `JwtException`, vide le contexte et marque la requête. Elle continue en anonyme, puis le même chemin donne **401** `INVALID_TOKEN`. Une route publique, elle, reste accessible.
- **Publisher sur `POST /api/offres`** : l'identité est connue mais la règle `hasRole(ADVERTISER)` échoue. L'`ExceptionTranslationFilter` appelle l'`AccessDeniedHandler` : réponse **403** `ACCESS_DENIED`, avant même d'atteindre le contrôleur.
- **Advertiser B sur `PUT /api/offres/{id}` de A** : la règle de rôle passe. Le service charge l'offre et `OwnershipGuard` lève une `AccessDeniedException`, que `GlobalExceptionHandler` transforme en **403** `ACCESS_DENIED`.

Les exceptions des filtres surviennent **avant** le `DispatcherServlet` : `@RestControllerAdvice` ne les voit pas. L'entry point et l'access denied handler les transmettent donc au `HandlerExceptionResolver` de Spring MVC, ce qui donne le même format ProblemDetail partout.

## 6. Matrice des autorisations

| Route | Anonyme | Publisher | Advertiser | Admin |
|---|---|---|---|---|
| `POST /api/advertisers`, `POST /api/publishers` | ✅ | ✅ | ✅ | ✅ |
| `POST /api/auth/login`, `/refresh`, `/logout` | ✅ | ✅ | ✅ | ✅ |
| `PATCH /api/admin/profiles/{id}/activate`, `/suspend` | 401 | 403 | 403 | ✅ |
| `GET /api/advertisers`, `GET /api/publishers` | 401 | 403 | 403 | ✅ |
| `GET /api/advertisers/{id}`, `GET /api/publishers/{id}` | 401 | sa fiche seulement | sa fiche seulement | ✅ |
| `GET /api/offres`, `GET /api/offres/{id}` | 401 | ✅ | ✅ | ✅ |
| `POST /api/offres` | 401 | 403 | ✅ (pour lui-même) | 403 |
| `PUT /api/offres/{id}` | 401 | 403 | ✅ si propriétaire, sinon 403 | 403 |
| `POST /api/offres/{id}/campaigns` | 401 | 403 | ✅ si propriétaire, sinon 403 | 403 |
| `PATCH /api/campaigns/{id}/status` | 401 | 403 | ✅ si propriétaire, sinon 403 | 403 |
| `GET /api/campaigns` | 401 | 403 | ses campagnes | toutes |
| Toute autre route | 401 | 403 | 403 | 403 |

## 7. User stories et critères d'acceptation

**US1 — Inscription.** *En tant que visiteur, je veux créer un compte advertiser ou publisher afin d'utiliser la plateforme.*
- Les données invalides donnent `400 VALIDATION_ERROR` avec le détail par champ.
- Un e-mail déjà utilisé donne `409 EMAIL_ALREADY_EXISTS`.
- Le mot de passe est stocké haché en BCrypt et n'apparaît jamais dans une réponse.
- Le compte est créé `PENDING`.

**US2 — Connexion.** *En tant qu'utilisateur, je veux me connecter avec mon e-mail et mon mot de passe afin d'obtenir mes tokens.*
- Des identifiants valides sur un compte `ACTIVE` donnent `200` avec `accessToken`, `refreshToken`, `tokenType` et `expiresIn = 900`.
- Un e-mail inconnu ou un mauvais mot de passe donnent `401 INVALID_CREDENTIALS`, avec le même message dans les deux cas.
- Un bon mot de passe sur un compte `PENDING` ou `SUSPENDED` donne `403 ACCOUNT_NOT_ACTIVE`, et aucun token n'est émis.

**US3 — Accès protégé.** *En tant que plateforme, je veux qu'aucune route protégée ne réponde sans access token valide.*
- Sans token, la réponse est `401 AUTHENTICATION_REQUIRED` avec `WWW-Authenticate: Bearer`.
- Un token falsifié, mal formé, expiré ou signé avec une autre clé donne `401 INVALID_TOKEN`.
- Avec un token valide, la requête atteint le contrôleur.

**US4 — Renouvellement.** *En tant qu'utilisateur, je veux que ma session se prolonge sans retaper mon mot de passe.*
- Un refresh token valide donne une nouvelle paire, et l'ancien refresh token est révoqué.
- Un refresh token inconnu, expiré ou révoqué donne `401 INVALID_REFRESH_TOKEN`.
- Réutiliser un refresh token déjà consommé révoque toute la session.
- Un compte suspendu entre-temps reçoit `403` et sa session est révoquée.
- Seul le hash du token est stocké en base.

**US5 — Déconnexion.** *En tant qu'utilisateur, je veux me déconnecter afin que ma session ne puisse plus être prolongée.*
- Après un logout, le refresh token et ses successeurs donnent `401`.
- La réponse est toujours `204`, même pour un token inconnu (idempotence).
- Les autres sessions du même utilisateur restent valides.

**US6 — Autorisation par rôle.** *En tant que plateforme, je veux que chaque rôle n'accède qu'aux routes prévues.*
- La matrice de la section 6 est respectée : `403 ACCESS_DENIED` pour une identité connue, `401` pour un anonyme.
- Une route non déclarée est refusée par défaut.

**US7 — Propriété des données.** *En tant qu'advertiser, je veux être le seul à pouvoir gérer mes offres et mes campagnes.*
- L'offre est créée pour l'annonceur du token ; un `advertiserId` glissé dans le corps est ignoré.
- Modifier l'offre d'un autre, y ajouter une campagne ou changer le statut de ses campagnes donne `403` sans rien modifier en base.
- `GET /api/campaigns` ne renvoie à un advertiser que ses campagnes ; l'admin les voit toutes.

## 8. Diagramme de classes

```mermaid
classDiagram
    direction LR
    class Profile {
        <<abstract>>
        Long id
        String email
        String passwordHash
        ProfileStatus status
        Instant createdAt
    }
    class Advertiser {
        String companyName
        String sector
        String website
    }
    class Publisher {
        String firstName
        String lastName
        Niche niche
        String bio
        String country
    }
    class Admin
    Profile <|-- Advertiser
    Profile <|-- Publisher
    Profile <|-- Admin

    class Offre {
        Long id
        Long advertiserId
        String title
        String description
        String landingUrl
        Niche niche
        Instant createdAt
        appartientA(Long) boolean
    }
    class Campagne {
        Long id
        String name
        LocalDate startDate
        LocalDate endDate
        BigDecimal budget
        PayoutModel payoutModel
        BigDecimal payoutValue
        CampagneStatus status
    }
    class Tag {
        Long id
        String name
    }
    Offre "1" --> "*" Campagne : campagnes
    Offre "*" -- "*" Tag : tags
    Advertiser "1" ..> "*" Offre : advertiserId (référence par id, entre modules)

    class RefreshToken {
        Long id
        Long profileId
        String tokenHash
        UUID familyId
        Instant expiresAt
        Instant revokedAt
        Instant createdAt
    }
    Profile "1" ..> "*" RefreshToken : profileId

    class AccessTokenClaims {
        <<record>>
        Long profileId
        ProfileRole role
    }
    class JwtService {
        generateAccessToken(Long, ProfileRole) String
        parseAccessToken(String) AccessTokenClaims
    }
    class RefreshTokenService {
        issue(Long) String
        consume(String) ConsumedRefreshToken
        revokeFamily(UUID)
        revokeSessionOf(String)
    }
    class AuthService {
        login(LoginRequestDTO) LoginResponseDTO
        refresh(String) LoginResponseDTO
        logout(String)
    }
    class JwtAuthenticationFilter
    AuthService --> JwtService
    AuthService --> RefreshTokenService
    JwtAuthenticationFilter --> JwtService
    JwtService ..> AccessTokenClaims
    RefreshTokenService --> RefreshToken

    class ProfileStatus {
        <<enumeration>>
        PENDING
        ACTIVE
        SUSPENDED
    }
    class ProfileRole {
        <<enumeration>>
        ADMIN
        ADVERTISER
        PUBLISHER
    }
    class CampagneStatus {
        <<enumeration>>
        DRAFT
        ACTIVE
        PAUSED
        ENDED
    }
    class PayoutModel {
        <<enumeration>>
        CPC
        CPL
        CPA_FIXED
        CPA_PERCENT
    }
```

Les modules ne partagent pas d'entités : `offre` et `security` référencent un profil par son **identifiant** et passent par l'API publique du module `profile` (`ProfileApi`, `ProfileAuthenticationApi`). Spring Modulith vérifie ces frontières dans `ModularityTest`.

## 9. Limites connues

- **L'access token n'est pas révocable.** Après un logout ou une suspension, l'access token déjà émis reste valable jusqu'à son `exp`, soit 15 minutes au plus. C'est le prix d'un JWT stateless. Une liste noire par `jti` réintroduirait un état partagé interrogé à chaque requête. Le compromis retenu est une durée courte, plus la révocation du refresh token, qui empêche toute prolongation.
- **Le détail d'une offre** (`GET /api/offres/{id}`) montre ses campagnes, budget compris, à tout utilisateur connecté. Réserver ce détail au propriétaire et à l'admin est une évolution possible.
- **La clé HS256 est symétrique** : qui peut vérifier un token peut aussi en signer un. C'est adapté à une application unique. Si d'autres services devaient vérifier les tokens, il faudrait passer à RS256 ou ES256 (clé privée pour signer, clé publique pour vérifier).
- **Pas de limitation de débit** sur `/api/auth/login` : la force brute en ligne n'est freinée que par BCrypt. Un rate limiting par IP et par compte serait à ajouter avant la production.

## 10. Tests

`./mvnw verify` lance **180 tests unitaires** et **104 tests d'intégration**, avec PostgreSQL réel via Testcontainers :

- `JwtServiceTest` : signature, expiration, `alg none`, mauvaise clé, émetteur, claims manquants ou invalides.
- `JwtAuthenticationFilterTest`, `RefreshTokenServiceTest` (horloge fixe), `AuthServiceTest`, `SelfOrAdminAuthorizationManagerTest`.
- `SecurityIT` : la vraie chaîne de filtres avec de vrais tokens, regroupée en `Authentication`, `Refresh`, `Logout` et `Authorization`.
- `AffiliateLinkEndToEndIT` : les parcours complets, dont le contrôle de propriété entre deux advertisers.
- `ModularityTest` : les frontières entre modules.

## 11. Déploiement

Production : **https://amine.173-212-238-44.sslip.io** (état : [`/actuator/health`](https://amine.173-212-238-44.sslip.io/actuator/health))

### 11.1 Architecture

```mermaid
flowchart LR
    V[Visiteur] -->|HTTPS 443| P[Reverse proxy]
    subgraph VPS Ubuntu 24.04
        P -->|127.0.0.1:8101| A[app<br/>Spring Boot]
        subgraph Réseau Docker backend
            A -->|db:5432| D[(db<br/>PostgreSQL 17)]
        end
        D --- S[/volume db_data/]
    end
    J[Jenkins] -->|push| H[Docker Hub]
    H -->|pull| A
    J -->|SSH par clé| A
```

| Choix | Raison |
|---|---|
| Seul le reverse proxy est exposé (80, 443) | l'application n'écoute que sur `127.0.0.1` et la base n'a aucun port publié |
| `SERVER_FORWARD_HEADERS_STRATEGY=native` | derrière un proxy, l'application doit lire l'IP réelle du visiteur : un clic n'est facturable qu'une fois par IP |
| Données dans le volume `db_data` | les clics et les commissions survivent à `docker compose down` |
| Image multi-stage, JRE, utilisateur `spring` | ni code source, ni Maven, ni root en production |
| Docker rootless, un compte Linux par application | un conteneur compromis n'obtient pas les droits root du serveur |

### 11.2 Fichiers

| Fichier | Rôle |
|---|---|
| `Dockerfile`, `.dockerignore` | construire l'image |
| `compose.yaml` | production : application et base |
| `compose.dev.yaml` | développement : base et Grafana |
| `deploy/deploy.sh` | changer de version, avec retour arrière automatique |
| `deploy/affiliatelink.service` | lancement sans Docker, avec systemd |
| `Jenkinsfile` | pipeline |

### 11.3 Lancer la production

Sur le serveur, dans un dossier qui contient `compose.yaml`, `deploy.sh` et `.env` (`chmod 600 .env`) :

```bash
docker compose pull
docker compose up -d --no-build --wait
docker compose ps
```

`docker compose down` arrête tout et garde les données. `docker compose down -v` **supprime aussi la base**.

### 11.4 Variables d'environnement

`.env.example` liste les noms, sans valeur. Compose refuse de démarrer si une variable obligatoire manque.

| Variable | Obligatoire | Rôle |
|---|---|---|
| `POSTGRES_PASSWORD` | oui | mot de passe de la base |
| `JWT_SECRET` | oui | signature des JWT |
| `IP_HASH_SECRET` | oui | hachage des IP des clics |
| `APP_IMAGE`, `APP_TAG` | en production | image et version déployées ; `APP_TAG` est modifiée par `deploy.sh` |
| `APP_PORT` | non (8080) | port local lu par le reverse proxy |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | non | administrateur créé au démarrage |
| `POSTGRES_DB`, `POSTGRES_USER` | non (`affiliatelink`) | base et utilisateur |

### 11.5 Pipeline

| Étape | Branches | Rôle |
|---|---|---|
| Build | toutes | compiler, prendre le commit comme version |
| Tests | toutes | tests unitaires et d'intégration, rapport JUnit et couverture JaCoCo |
| Image | toutes | construire l'image Docker |
| Publication | `main` | envoyer l'image sur Docker Hub |
| Déploiement | `main` | exécuter `deploy.sh` sur le serveur en SSH |
| Test de fumée | `main` | appeler `/actuator/health` en HTTPS |

Un test qui échoue arrête le pipeline : rien n'est publié ni déployé. Les identifiants `registre` (Docker Hub) et `vps-ssh` (clé SSH) sont stockés dans Jenkins et masqués dans les logs.

### 11.6 Retour arrière

`deploy.sh` attend que la nouvelle version soit `healthy`. Sinon, il remet la précédente et le pipeline échoue. Pour revenir à la main à une version publiée :

```bash
bash deploy.sh 33eff5f
```

Le retour arrière ne défait pas les migrations Flyway : une migration doit donc rester compatible avec la version précédente de l'application.

## 12. Sources

- Spring Security Reference 7.x : *Architecture*, *Authorize HttpServletRequests*, *Handling Exceptions* (`ExceptionTranslationFilter`), *Password Storage*, *CSRF*.
- JJWT : https://github.com/jwtk/jjwt
- RFC 7519 (JWT), RFC 7515 (JWS), RFC 7518 (JWA), RFC 6750 (Bearer Token Usage), RFC 6749 (OAuth 2.0), RFC 7009 (Token Revocation), RFC 9700 (OAuth 2.0 Security BCP), RFC 9110 (HTTP Semantics), RFC 9457 (Problem Details).
- OWASP : JSON Web Token Cheat Sheet for Java, Password Storage Cheat Sheet, Authorization Cheat Sheet, API Security Top 10 2023.
