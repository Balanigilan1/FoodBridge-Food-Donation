# FoodBridge – Full-Stack Food Donation Platform

FoodBridge is a full-stack food donation platform that connects food donors with people who need food. A single registered account can operate in both donor and receiver modes, making food sharing easier and more accessible.

**Live deployment:** AWS-hosted application
**Repository:** `Balanigilan1/FoodBridge-Food-Donation`

## Key Features

- User registration and email OTP verification.
- JWT-based authentication and BCrypt password hashing.
- Forgot-password and password-reset functionality.
- Single-account donor and receiver modes.
- Create, view, edit and manage food donations.
- Browse nearby eligible donations using location and distance filters.
- Send and manage food requests.
- Donation handover verification using OTP.
- User profile management and account deactivation.

## 📧 Email Delivery Notice

FoodBridge uses email notifications for account verification (OTP) and password-reset functionality.

**Important:** Email delivery and inbox placement depend on the recipient's email service provider and its spam-filtering policies. Verification OTPs and password-reset emails may sometimes be delivered to the Spam/Junk folder instead of the Inbox.

If you do not receive an expected email:

1. Check your **Spam/Junk** folder.
2. Search your mailbox for **FoodBridge** or the sender's email address.
3. If the email is in Spam, select **Report not spam** to help your email provider recognize future messages.
4. Check that you entered the correct email address during registration or password reset.
5. Wait a few minutes and check again if the email has not arrived.


## Technology Stack

| Layer | Technologies |
|---|---|
| Frontend | React 18, Vite, JavaScript, React Router |
| Backend | Java 17, Spring Boot 3, Spring Security |
| Database | MySQL, Amazon RDS |
| Authentication | JWT, BCrypt |
| Web server | Nginx |
| Cloud hosting | AWS EC2, S3, CloudFront, RDS |
| CI/CD | GitHub Actions, AWS Systems Manager (SSM) |

## AWS Deployment Architecture

FoodBridge is deployed using AWS services:

- **Amazon S3:** Stores the frontend production build in a private bucket.
- **Amazon CloudFront:** Delivers the frontend over HTTPS and routes `/api/*` requests to the backend.
- **Amazon EC2:** Hosts the Spring Boot backend application.
- **Nginx:** Acts as a reverse proxy to the backend service.
- **Amazon RDS:** Hosts the private MySQL database.
- **AWS Systems Manager:** Supports backend deployment without exposing SSH to GitHub Actions.

## CI/CD with GitHub Actions

Two automated deployment workflows are configured:

**Frontend deployment**
1. Detects frontend changes pushed to `main`.
2. Installs dependencies using `npm ci`.
3. Builds the React application.
4. Uploads the build to the private S3 bucket.
5. Invalidates the CloudFront cache.

**Backend deployment**
1. Detects backend changes pushed to `main`.
2. Authenticates to AWS using GitHub Actions secrets.
3. Starts deployment through AWS Systems Manager.
4. Builds the Spring Boot application on EC2.
5. Restarts the backend service and checks deployment status.

## Running Locally

### Prerequisites

- Java 17
- Maven
- Node.js 20
- MySQL
- Eclipse or another Java IDE
- VS Code or another frontend editor

### Backend

1. Create a local MySQL database named `foodbridge`.
2. Configure the required environment variables using `backend/.env.example` as a reference.
3. Open the backend project in Eclipse as a Maven project.
4. Run `FoodBridgeApplication.java`.

The backend uses port `8080` by default.

### Frontend

Open the `frontend` directory in VS Code.

```bash
npm install
```

Configure the local API URL in your frontend environment file:

```properties
VITE_API_BASE_URL=http://localhost:8080/api
```

Start the development server:

```bash
npm run dev
```

The Vite development server normally runs at `http://localhost:5173`.

## Security Practices

- Sensitive credentials are supplied through environment variables.
- AWS deployment credentials are stored in GitHub Secrets.
- Database access is restricted to the backend infrastructure.
- The RDS database is not publicly accessible.
- EC2 SSH access is restricted to an authorized IP address.
- Frontend files are served through a private S3 origin and CloudFront.
- IAM permissions are separated for frontend and backend deployment.

## Project Documentation

See the `docs/` directory for:

- Database design
- API contract
- Account deactivation
- Implementation status
- Testing checklist
- AWS deployment documentation
- Project structure

## Project Goal

FoodBridge demonstrates full-stack application development, REST API integration, authentication, database management, AWS deployment, and automated CI/CD.

Built as a practical portfolio project to demonstrate Java full-stack and AWS cloud deployment skills.