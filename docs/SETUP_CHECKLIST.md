# FoodBridge setup checklist

- [ ] Extract ZIP to a normal folder (do not run directly inside the ZIP).
- [ ] Create MySQL `foodbridge` database and application user.
- [ ] Import only the `backend` folder into Eclipse as an existing Maven project.
- [ ] Set backend environment variables in Eclipse Run Configurations.
- [ ] Start Spring Boot and confirm it starts on port 8080.
- [ ] Open only the `frontend` folder in VS Code.
- [ ] Run `npm install`.
- [ ] Copy `.env.example` to `.env`.
- [ ] Run `npm run dev`.
- [ ] Test donor and receiver accounts and all request flows.
- [ ] Push to GitHub after checking secrets are excluded.
- [ ] Deploy securely using `AWS_DEPLOYMENT.md`.


## Backend structure

- `controller`: REST endpoints and HTTP response handling only.
- `service`: registration/login, donation rules, request rules, ownership checks, and response mapping.
- `repo`: Spring Data JPA database operations.
- `model`: JPA entities and enums.
- `security`: JWT service, JWT filter, and user-details service.
- `config/SecurityConfig.java`: Spring Security, CORS, stateless sessions, and endpoint access rules.
