# LinkUp — Manuel d'utilisation

Guide pratique pour lancer l'environnement local, se connecter, et parcourir
les fonctionnalités disponibles aujourd'hui (backend + frontend web).
Pour la vision produit et le backlog complet : [`docs/PRODUCT.md`](PRODUCT.md).
Pour les règles techniques : [`CLAUDE.md`](../CLAUDE.md).

---

## 1. Démarrer l'environnement local

### 1.1 Prérequis

- Docker + Docker Compose
- Java 21, Maven (`./mvnw` fourni)
- Node 20+, npm (pour le frontend)

### 1.2 Backend

```bash
cd linkup
cp .env.exampl .env          # ajuster si besoin (valeurs par défaut fonctionnelles)
docker compose up -d          # postgres + redis + keycloak + minio
./mvnw spring-boot:run        # démarre l'API sur :8080, profil "dev"
```

Au premier démarrage, Keycloak importe automatiquement le realm `linkup`
(rôles, client, utilisateurs de test) depuis
`infrastructure/keycloak/realms/linkup-realm.json`.

**Option "tout Docker"** (backend inclus, image buildée localement) :
```bash
docker compose --profile app up -d --build
```

**Outils de dev optionnels** (pgAdmin + Mailhog) :
```bash
docker compose --profile tools up -d
```

### 1.3 Frontend web

```bash
cd linkup-web
npm install
npm run start        # ou: ng serve app -o
```

L'app SPA (organisateurs + admins) tourne sur `http://localhost:4200`.
La landing (SEO, visiteurs anonymes) est un projet Angular séparé (`ng serve landing`).

### 1.4 Services et URLs

| Service | URL | Identifiants |
|---------|-----|---------------|
| API backend | http://localhost:8080 | — |
| Swagger UI | http://localhost:8080/swagger-ui.html | — |
| Frontend SPA | http://localhost:4200 | — |
| PostgreSQL | localhost:5432 | `postgres` / `postgres`, db `linkup` |
| Redis | localhost:6379 | — |
| Keycloak (admin console) | http://localhost:8081 | `admin` / `admin` |
| MinIO (S3 API) | http://localhost:9000 | `minioadmin` / `minioadmin` |
| MinIO console | http://localhost:9090 | `minioadmin` / `minioadmin` |
| PgAdmin (profil `tools`) | http://localhost:5050 | `admin@linkup.com` / `admin` |
| Mailhog (profil `tools`) | http://localhost:8025 | — |

---

## 2. Comptes de test (realm Keycloak `linkup`)

| Compte | Mot de passe | Rôles |
|--------|--------------|-------|
| `alice@linkup.io` | `alice123` | `organizer` + `user` |
| `bob@linkup.io` | `bob123` | `user` |

> Il n'existe pas encore de compte `admin` pré-provisionné — le module
> d'administration n'est pas encore développé (voir § 5).

### Obtenir un token JWT pour tester l'API directement

```bash
curl -s -X POST http://localhost:8081/realms/linkup/protocol/openid-connect/token \
  -d 'grant_type=password' -d 'client_id=linkup-web' \
  -d 'username=alice@linkup.io' -d 'password=alice123' | jq -r .access_token
```

Utiliser ce token en `Authorization: Bearer <token>` sur les appels API protégés,
ou se connecter directement via l'écran de login du frontend (`http://localhost:4200`).

---

## 3. Parcours par rôle

### 3.1 Participant (`user`)

Aujourd'hui, l'expérience participant complète (feed personnalisé, réservation,
paiement, ticket QR) est prévue côté **application mobile Flutter** (Sprint S6,
pas encore démarré). Sur le web actuel, un participant peut :

1. **Parcourir le feed d'activités** en anonyme ou connecté — `/activities`
   - Filtres : ville, date (ce soir / demain / week-end), recherche libre
2. **Consulter le détail d'une activité** — titre, description, lieu, places
   restantes, photo de couverture, organisateur
3. **Gérer son profil** — `/profile`
   - Bio, ville, date de naissance, genre
   - Centres d'intérêt (catalogue prédéfini)
   - Photo de profil (upload / suppression)
   - Suppression de compte (soft-delete 30 jours, restaurable)

> ⚠️ La réservation (booking) existe **côté API** (`POST /api/v1/bookings`)
> mais n'a **pas d'écran dédié côté web** — la lib `feature-booking` Angular
> a été mise en pause au profit du futur client Flutter.

### 3.2 Organisateur (`organizer`)

Accessible sur `/organizer` (connecté avec un compte ayant le rôle `organizer`,
ex. `alice@linkup.io`).

1. **Dashboard** — KPI (activités publiées, taux de remplissage), graphique
   des activités les plus réservées
2. **Créer une activité** — titre, description, catégorie *(nouveau — voir
   § 5)*, ville/adresse/coordonnées, date de début, capacité, photo de
   couverture
3. **Modifier une activité** — mêmes champs, plus l'option d'annulation
4. **Annuler une activité** — passe en statut `CANCELLED`, déclenche un
   événement `ActivityCancelledEvent`

### 3.3 Admin

**Non implémenté.** Le rôle `admin` existe dans Keycloak et la route
`/admin` (guardée par `authGuard('admin')`) existe côté frontend, mais elle
pointe vers une page vide (`PlaceholderPage`). Aucun endpoint backend dédié
n'existe. Périmètre proposé (à valider) :

- Modération utilisateurs (suspendre/réactiver, promouvoir organisateur)
- Modération contenus (voir/annuler n'importe quelle activité ou réservation)
- Gestion du catalogue d'intérêts
- Dashboard de métriques plateforme

---

## 4. Référence API (backend)

Base URL : `http://localhost:8080/api/v1`. Documentation interactive complète
sur Swagger UI (`/swagger-ui.html`). Tous les endpoints d'écriture nécessitent
un JWT valide ; certains nécessitent en plus le rôle `organizer`.

### Auth
| Méthode | Endpoint | Description |
|---------|----------|--------------|
| GET | `/auth/me` | Profil JWT courant (provisioning lazy en base au premier appel) |

### Activités
| Méthode | Endpoint | Rôle | Description |
|---------|----------|------|--------------|
| GET | `/activities` | public | Liste paginée, filtrable par ville |
| GET | `/activities/mine` | organizer | Mes activités (dashboard) |
| GET | `/activities/{id}` | public | Détail |
| POST | `/activities` | organizer | Créer (catégorie obligatoire) |
| PUT | `/activities/{id}` | organizer (owner) | Modifier |
| DELETE | `/activities/{id}` | organizer (owner) | Annuler |
| POST | `/activities/{id}/cover` | organizer (owner) | Upload photo de couverture |
| DELETE | `/activities/{id}/cover` | organizer (owner) | Retirer la couverture |

### Réservations
| Méthode | Endpoint | Rôle | Description |
|---------|----------|------|--------------|
| POST | `/bookings` | user | Réserver des places (Idempotency-Key requis) |
| GET | `/bookings/me` | user | Mes réservations |
| GET | `/bookings/{id}` | user (owner) | Détail |
| DELETE | `/bookings/{id}` | user (owner) | Annuler |

### Profil
| Méthode | Endpoint | Rôle | Description |
|---------|----------|------|--------------|
| GET | `/profile/me` | user | Mon profil |
| PUT | `/profile/me` | user | Modifier bio/ville/DOB/genre |
| PUT | `/profile/me/interests` | user | Modifier mes centres d'intérêt |
| POST | `/profile/me/photo` | user | Upload photo |
| DELETE | `/profile/me/photo` | user | Retirer la photo |
| DELETE | `/profile/me` | user | Supprimer mon compte (soft-delete) |
| POST | `/profile/me/restore` | user | Restaurer mon compte (< 30j) |
| GET | `/interests` | public | Catalogue des centres d'intérêt |

---

## 5. Nouveauté — Catégories d'activité

Depuis le Sprint S3.5-A (backend, ✅ mergé), toute activité doit avoir une
**catégorie obligatoire** parmi 9 valeurs fixes :

`CULTURE`, `FORMATION`, `SOIREE`, `TOURISME`, `SPORT`, `FESTIVAL`, `SCIENCE`,
`GASTRONOMIE`, `BUSINESS`

- Envoyée dans le champ `category` du body `POST /activities` et
  `PUT /activities/{id}`
- Retournée dans `ActivityResponse.category`
- Le sélecteur catégorie + le filtre feed côté web ne sont **pas encore
  développés** (S3.5-A frontend, prochaine étape)

---

## 6. Limitations connues (état actuel)

- Pas de paiement réel (Mobile Money) — arrivera au Sprint S4
- Pas de billetterie multi-forfait (VIP/ECO/...) — arrivera au Sprint S3.5-B/C
- Pas de ticket QR — dépend de la billetterie multi-forfait
- Pas d'écran de réservation web — dépend du choix produit (probablement
  Flutter uniquement)
- Pas de module admin fonctionnel
- Pas de notifications (email/push) — module `notification` non démarré
