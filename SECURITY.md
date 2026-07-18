# Security Policy

## Supported versions

This project is maintained on a best-effort basis. Please report issues against the latest `main` / default branch.

## Reporting a vulnerability

Please open a [GitHub Security Advisory](https://docs.github.com/en/code-security/security-advisories) on this repository, or contact the maintainer via GitHub ([wyvern-ai](https://github.com/wyvern-ai)).

Do **not** open a public issue for vulnerabilities that could lead to remote cluster takeover, credential theft, or unauthenticated admin access.

## Important security notes

This console is aimed at **local / LAN / offline appliance** use. Defaults favor easy demos over hardened multi-tenant production.

### Authentication

- Default: `AUTH_ENABLED=false` — all APIs run as a fixed `dev-user`. Suitable only for localhost or fully trusted networks.
- When `AUTH_ENABLED=true`, identity is taken from request headers `X-User-Id` / `X-User-Name`. These headers are **not signed**; anyone who can reach the port can spoof them.
- Production recommendation: put the console behind a reverse proxy / SSO that strips client-supplied user headers and injects trusted ones; do not expose the app port directly to untrusted networks.

### Stored credentials

Git tokens, SSH private keys, Harbor passwords, and kubeconfig / cluster tokens are stored in the application database. Treat DB backups as secret material. Prefer disk encryption / DB-level encryption for production.

API list/detail responses are designed to **omit** secret fields; still protect the database and admin UI.

### Observability surfaces

Depending on profile/config:

- Druid console (`/druid/**`) may be enabled and is not covered by the API auth interceptor. Keep `DRUID_ALLOW` restricted (default `127.0.0.1`) or disable it for production.
- Swagger UI / OpenAPI and Actuator health details are useful for development. Disable or restrict them when the service is reachable beyond a trusted admin network.

### Image build context download

`/api/v1/image-builds/context/**` is intentionally reachable without the user interceptor so Kaniko pods can download build context via one-time URLs. Keep tokens short-lived and high-entropy; do not publish the service without network controls.

### Default passwords

`docker-compose.yml` and docs ship demo Postgres passwords (for example `ai_station_pass`). Change them before any real deployment. Prefer `.env` (see `.env.example`) and never commit real secrets.

## Hardening checklist (production / shared LAN)

1. Set a strong `POSTGRES_PASSWORD` (and rotate demo defaults).
2. Set `AUTH_ENABLED=true` and terminate auth at a reverse proxy.
3. Bind or firewall so only admin networks can reach port `8000` / DB `5432`.
4. Disable or lock down Druid, Swagger, and detailed Actuator health.
5. Encrypt disks / backups that hold the application database.
6. Rotate Git / SSH / Harbor / kubeconfig credentials stored in the console after any suspected leak.
