# Project structure

```text
FoodBridge_FullStack_Rebuilt/
├── frontend/
│   ├── src/
│   │   ├── components/       # Shared layout and route guards
│   │   ├── context/          # Login state and logout
│   │   ├── pages/            # Login, register, verification, reset, dashboard
│   │   ├── api.js            # Shared fetch helpers and API base URL
│   │   ├── App.jsx           # React routes
│   │   └── styles.css        # Shared visual design
│   ├── .env.example
│   └── package.json
├── backend/
│   ├── src/main/java/com/foodbridge/
│   │   ├── config/           # Spring Security and CORS
│   │   ├── controller/       # HTTP endpoints
│   │   ├── model/            # JPA entities
│   │   ├── repo/             # Database repositories
│   │   ├── security/         # JWT and user authentication
│   │   └── service/          # Business logic
│   ├── src/main/resources/application.properties
│   ├── .env.example
│   └── pom.xml
├── docs/                     # Requirements, API, AWS, DB, tests
└── README.md
```

Keep the request flow layered: React page → controller → service → repository → MySQL. Controllers should validate request shapes; services should enforce business rules; repositories should perform database access. Do not put business rules inside React components or controller methods.
