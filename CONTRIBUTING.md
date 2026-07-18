# Contributing

Thanks for your interest in AI Station Console.

## Development setup

**Requirements:** JDK 17, Maven 3.6+, Node.js (optional if you use the Maven-bundled Node via `frontend-maven-plugin`).

```bash
# Backend + frontend into one JAR
mvn clean package -DskipTests
java -jar ai-station-service/target/ai-station-service-1.0.0-SNAPSHOT.jar
```

Or split mode:

```bash
# Terminal 1 — API
mvn spring-boot:run -pl ai-station-service -Dskip.installnodenpm=true -Dskip.npm=true

# Terminal 2 — UI
cd ai-station-frontend && npm install && npm run dev
```

Docker Compose (Postgres + app): see `DEPLOY.md` and `.env.example`.

## Pull requests

1. Fork and create a branch from `main` named `feature/<short-name>` (direct pushes to `main` are blocked).
2. Keep changes focused; match existing code style and package layout (`adapter` / `app` / `infrastructure` / `common`).
3. Add or update tests when changing API behavior.
4. Do not commit secrets, `.env`, kubeconfigs, or build artifacts (`target/`, `node_modules/`).
5. Ensure CI is green: GitHub Actions runs Maven tests and the frontend Vite build on every PR.
6. Describe the motivation and test plan in the PR (template is applied automatically).

## Reporting bugs

Use GitHub Issues with steps to reproduce, expected vs actual behavior, and environment (OS, JDK, k3s version). For security issues, see [SECURITY.md](SECURITY.md).

## License

By contributing, you agree that your contributions are licensed under the MIT License (see [LICENSE](LICENSE)).
