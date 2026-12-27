# Résultats sport international

Un réceptacle pour les résultats des sports qui n'ont pas leur propre appli : **rugby, handball, basketball,
hockey sur glace, natation, MMA, badminton, tennis de table, athlétisme et volleyball**. La veille sportive hebdomadaire les
écrit par l'API ; le frontend sert à les consulter et à les filtrer par sport et par période.
Backend Java 21 / Spring Boot 3, frontend Vue 3 + Vite, base PostgreSQL.

Ports : backend **8093**, front **8193** (nginx) ; HTTPS via Tailscale : **8393** et **8293** ; en dev, Vite sur 5184.

## 1. Un résultat

Deux formats :

- **MATCH** : deux camps (`side1`, `side2`), un score facultatif (`score1`, `score2`, ensemble ou pas du tout).
  `winner` (1, 2, ou 0 pour un nul) est déduit du score s'il manque ; il sert surtout sans score (MMA).
  `scoreDetail` est libre : « 21-18 19-21 21-15 », « KO, 2e round », « a.p. 3-2 »…
- **RANKING** : un classement (natation, athlétisme…), une liste de `{position, name, country, performance}`.

Toujours : `sport`, `competition`, `date` (AAAA-MM-JJ). Facultatifs : `stage` (tour, journée, épreuve),
`summary`, `sourceUrl` (http(s) seulement), `externalRef`.

**`externalRef`** : une référence choisie par la veille (ex. `veille-2026-52:rugby:fra-irl`). Renvoyer un
résultat avec la même référence **le met à jour** au lieu de créer un doublon. Une veille relancée ne duplique
donc rien.

```json
{
  "sport": "RUGBY",
  "competition": "Tournoi des Six Nations",
  "date": "2026-02-07",
  "stage": "J1",
  "format": "MATCH",
  "side1": "France", "side2": "Irlande", "score1": 27, "score2": 20,
  "summary": "…",
  "sourceUrl": "https://…",
  "externalRef": "veille-2026-06:rugby:fra-irl"
}
```

```json
{
  "sport": "NATATION",
  "competition": "Championnats du monde",
  "date": "2026-07-20",
  "stage": "100 m nage libre messieurs, finale",
  "format": "RANKING",
  "ranking": [
    {"position": 1, "name": "…", "country": "ROU", "performance": "46.71"},
    {"position": 2, "name": "…", "country": "FRA", "performance": "46.92"}
  ]
}
```

Codes de sport : `RUGBY`, `HANDBALL`, `BASKETBALL`, `HOCKEY`, `NATATION`, `MMA`, `BADMINTON`, `TENNIS_DE_TABLE`,
`ATHLETISME`, `VOLLEYBALL`.

## 2. API

Les écritures (POST, PUT, DELETE) exigent l'en-tête **`X-Api-Token`** avec la valeur de la variable
`API_WRITE_TOKEN` du serveur. Sans cette variable, les écritures sont ouvertes (un avertissement est journalisé
au démarrage) : à éviter sur le serveur. La lecture est libre ; le frontend ne fait que lire.

| Méthode | URL | Description |
|---|---|---|
| POST | `/api/results` | Un résultat : 201 créé, 200 mis à jour (même `externalRef`) |
| POST | `/api/results/batch` | Toute la veille (500 au plus) : tout ou rien, l'erreur dit quel résultat est en cause. Renvoie `{created, updated, ids}` |
| GET | `/api/results?sport=RUGBY&sport=MMA&from=2026-12-01&to=2026-12-31&q=france&competition=…&page=0&size=50` | Recherche, les plus récents d'abord : `{items, total}` |
| GET / PUT / DELETE | `/api/results/{id}` | Lire / remplacer / supprimer |
| GET | `/api/sports?from=&to=` | Les 10 sports et leur nombre de résultats sur la période |
| GET | `/api/competitions?sport=` | Compétitions d'un sport (filtre du frontend) |

```bash
curl -X POST https://serveur-foyer.tail0af124.ts.net:8393/api/results/batch \
  -H "Content-Type: application/json" -H "X-Api-Token: $API_WRITE_TOKEN" --data-binary @veille.json
```

## 3. Frontend

Une page : les sports en pastilles avec leur nombre de résultats (plusieurs à la fois), la période (7 ou
30 derniers jours, cette année, tout, ou deux dates), la compétition quand un seul sport est choisi, et une
recherche (équipe, athlète, pays, résumé). Les résultats sont groupés par jour. Un classement montre les
3 premiers, avec « Tout le classement » pour le reste.

## 4. Configuration

| Variable | Défaut | Rôle |
|---|---|---|
| `DB_HOST`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | localhost, resultats_sport, resultats_user, resultats_password | Base PostgreSQL |
| `API_WRITE_TOKEN` | (vide) | Jeton exigé pour écrire |
| `CORS_ALLOWED_ORIGINS` | Vite 5184, nginx 8193, Tailscale | Origines autorisées |

## 5. Lancer en local

```bash
cd backend
mvn spring-boot:test-run      # PostgreSQL temporaire, rien à installer (effacé à l'arrêt)
cd ../frontend
npm install
npm run dev                   # http://localhost:5184
```

## 6. Serveur

```sql
CREATE USER resultats_user WITH PASSWORD '...';
CREATE DATABASE resultats_sport OWNER resultats_user;
```

```yaml
  resultats-sport-backend:
    build: ./resultats-sport-international/backend
    container_name: resultats-sport-backend
    restart: unless-stopped
    mem_limit: 512m
    ports: ["8093:8093"]
    environment:
      DB_HOST: <hote postgres>
      DB_PASSWORD: <mot de passe>
      API_WRITE_TOKEN: <jeton long et aleatoire>
  resultats-sport-frontend:
    build: ./resultats-sport-international/frontend
    container_name: resultats-sport-frontend
    restart: unless-stopped
    ports: ["8193:80"]
```

```bash
sudo tailscale serve --bg --https=8393 http://localhost:8093
sudo tailscale serve --bg --https=8293 http://localhost:8193
```

## 7. Qualité

`mvn verify` (Spotless, tests sur un vrai PostgreSQL embarqué, JaCoCo), `npm run lint`, `npm run build` ; la CI
GitHub Actions lance les deux, puis SonarQube Cloud si le secret `SONAR_TOKEN` existe.
