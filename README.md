# BusRoute

BusRoute has two independently buildable apps. The Spring Boot backend exposes
a JSON API, and the React frontend uses Vite to serve the UI.

## Run locally

Prerequisites are JDK 21 and Node.js 22.12 or later (or Node.js 20.19+ on
the 20.x line). The Maven Wrapper downloads the pinned Maven version.

In one terminal, start the backend from the repository root.

```sh
cd backend
./mvnw spring-boot:run
```

In another terminal, start the frontend from the repository root.

```sh
cd frontend
npm ci
npm run dev
```

Open `http://localhost:3000` for the login screen and use the account creation
link to open the registration form. Both forms validate input in the browser.
Registration saves the account through Spring Boot. Sign in with the email
and password used to register.

Vite forwards `/api` to Spring Boot on port 8084, where
`GET /api/status` provides a health check. Set `BUSROUTE_API_TARGET`
before starting Vite to use another backend URL.

## Build

- Backend from `backend/` — `./mvnw verify`. The executable JAR is generated
  under `backend/target/`.
- Frontend from `frontend/` — `npm ci` followed by `npm run build`. Static
  assets are generated under `frontend/dist/`.

When deploying the built frontend, serve its files and route `/api/*` on
the same origin to the Spring Boot service.


## Account creation API

Send `POST /api/accounts` with a JSON body that includes `username`, `email`, `age`
(a positive integer), `sex` (`male` or `female`), `phone`, `password`, and
`confirmPassword`. Passwords must match and contain 8 to 128 characters.
Phone numbers may include a leading plus sign and common separators, with
7 to 15 digits.

A successful request returns `201 Created` with the account `id` and
`username`. Invalid details return `400 Bad Request`. Usernames and email addresses are
unique regardless of case, and a duplicate returns `409 Conflict`. Accounts
created before email was required keep their records with no email on file.

The backend stores accounts in a local H2 database under `backend/data/`
when launched from `backend/`. Set `BUSROUTE_DATABASE_URL` to use a different
H2 database. The database stores PBKDF2 password hashes.


## Sign-in API

- `POST /api/auth/login` accepts `email` and `password` as JSON. It returns
  the account ID and username and sets a signed JWT in a Secure, HttpOnly,
  SameSite=Lax cookie. Invalid credentials return `401 Unauthorized`.
- `GET /api/auth/me` verifies the session cookie and returns the signed-in
  account. Missing, invalid, or expired sessions return `401 Unauthorized`.
- `POST /api/auth/logout` accepts an empty JSON object and clears the cookie.
  JWTs expire after 30 minutes. Sign-out clears the browser's copy.

For a stable signing key across backend restarts, set `BUSROUTE_JWT_SECRET`
to a Base64-encoded value of at least 32 random bytes. The local default
generates a fresh key at startup. Use HTTPS outside local loopback development.
Accounts that predate the registration email field need an email before they
can sign in.
