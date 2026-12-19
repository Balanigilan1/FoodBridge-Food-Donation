# FoodBridge — Food Donation and Collection Platform

FoodBridge connects people and organizations who have surplus food with people who need it. A single verified account can act as both a donor and a receiver. The dashboard has a mode switch; no second account is needed.

## Technology

- Frontend: React 18, Vite, React Router, native JavaScript `fetch()`
- Backend: Java 17, Spring Boot 3, Spring Security, Spring Data JPA, Bean Validation
- Database: MySQL (local MySQL or private Amazon RDS)
- Authentication: JWT and BCrypt password hashing
- Email: SMTP (for registration OTP and password reset messages)
- Hosting plan: React on private-origin S3 + CloudFront; Spring Boot on EC2; MySQL on private RDS
- Images: store image objects in S3 and keep object URLs/keys in MySQL; do not store image bytes in database rows

## Important status note

This ZIP is a structured development baseline and implementation guide, not an already deployed AWS service. AWS, SMTP, Google OAuth, S3 image storage and domain settings require your own credentials and configuration. Read `docs/IMPLEMENTATION_STATUS.md` before treating every workflow as production-ready. The existing login-page JSX and its visual styles were retained as the design baseline.

## Start locally

### 1. MySQL

Create a database and a dedicated application user (do not use `root` for the application):

```sql
CREATE DATABASE foodbridge;
CREATE USER 'foodbridge_app'@'localhost' IDENTIFIED BY 'Use-A-Strong-Local-Password';
GRANT ALL PRIVILEGES ON foodbridge.* TO 'foodbridge_app'@'localhost';
FLUSH PRIVILEGES;
```

### 2. Backend

Open `backend` as a Maven project in Eclipse. Copy `backend/.env.example` values into your run configuration environment variables, set a long random `FOODBRIDGE_JWT_SECRET`, then run `FoodBridgeApplication.java`. The API uses port 8080 by default.

### 3. Frontend

Open `frontend` in VS Code or a terminal:

```bash
npm install
copy .env.example .env
npm run dev
```

On Windows PowerShell, use `Copy-Item .env.example .env` if `copy` is unavailable. The Vite development server normally uses `http://localhost:5173`.

## Workflow requirements

- Registration collects full name, email, password, confirm password, age, 10-digit phone and address.
- Password must be longer than six characters.
- Registration must lead to email OTP verification; it must not log the user in automatically.
- OTP validity: five minutes. Successful verification returns the user to login.
- Forgot password validates the email, sends a reset link, and the reset token expires after 15 minutes.
- One account can donate and receive; switching modes changes the dashboard, not the account identity.
- Donor chooses a maximum receiver distance for each donation (0–30 km).
- Receiver chooses a search radius (0–30 km).
- A donation is eligible only if the straight-line distance between donor's original coordinates and receiver's coordinates is within BOTH limits. The radiuses are never added together.
- Food request acceptance must be atomic so two receivers cannot reserve the same donation.
- Only a valid handover OTP marks a request completed and places it in completed history.

See `docs/` for the complete flows, API contract, database design, security notes, test plan and AWS deployment order.
