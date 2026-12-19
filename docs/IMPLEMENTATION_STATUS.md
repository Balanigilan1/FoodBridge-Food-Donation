# FoodBridge — Implementation Status

**Project:** FoodBridge Full-Stack Food Donation Platform  
**Repository:** `Balanigilan1/FoodBridge-Food-Donation`  
**Deployment region:** AWS Asia Pacific (Sydney) — `ap-southeast-2`  
**Status:** Live deployment completed; documentation and public-repository preparation in progress.

## 1. Technology Stack

| Layer | Technology |
|---|---|
| Frontend | React, Vite, JavaScript |
| Backend | Java 17, Spring Boot |
| API | REST APIs |
| Database | MySQL on Amazon RDS |
| Authentication | JWT-based authentication |
| Password security | BCrypt password hashing |
| Web server | Nginx |
| Frontend hosting | Private Amazon S3 bucket |
| Content delivery | Amazon CloudFront |
| Backend hosting | Amazon EC2 |
| Deployment | GitHub Actions and AWS Systems Manager (SSM) |
| Version control | Git and GitHub |

## 2. Application Functionality

The following functionality was verified during application testing:

- User login and dashboard access.
- Profile navigation and profile editing.
- Creating and editing food donations.
- Updating donation availability.
- Viewing incoming food requests.
- Forgot-password and password-reset flow using email.
- Logging in successfully with the updated password.
- Navigation and page refresh without breaking the tested flows.

The live website was tested after deployment, and the tested workflows operated successfully.

## 3. AWS Deployment Implementation

FoodBridge is deployed using the following architecture:

### Frontend

- Production React/Vite build generated successfully.
- Frontend files deployed to a private Amazon S3 bucket.
- CloudFront uses Origin Access Control (OAC) to access the private bucket.
- CloudFront provides HTTPS delivery.

### Backend

- Spring Boot application runs on an Ubuntu EC2 instance using Java 17.
- Nginx acts as a reverse proxy to the backend application.
- The backend service is managed using systemd.
- Backend deployment is triggered through AWS Systems Manager.

### Database

- Amazon RDS hosts the MySQL database.
- Database name: `foodbridge`.
- Public accessibility is disabled.
- Database access is restricted to the EC2 security group.

### CI/CD

Two GitHub Actions workflows are configured:

1. **Frontend deployment:** Installs dependencies, builds the frontend, uploads the build to S3, and invalidates the CloudFront cache.
2. **Backend deployment:** Uses AWS credentials stored in GitHub Secrets, invokes SSM, and deploys the latest backend code on EC2.

Both workflows completed successfully, and the deployed application was tested.

## 4. Security Measures Implemented

- Application secrets are supplied through environment variables rather than committed application configuration.
- Private S3 frontend bucket with CloudFront OAC.
- RDS is not publicly accessible.
- EC2 security-group rules restrict SSH access to the configured source IP.
- Backend application port is not exposed publicly; Nginx proxies requests internally.
- EC2 uses an IAM role for Systems Manager access.
- Deployment credentials are stored as GitHub Actions Secrets.
- Git ignore rules exclude local environment files and build artifacts.
- Passwords are hashed using BCrypt.
- JWT is used for authenticated API access.

**Deployment authentication note:** GitHub Actions currently uses dedicated IAM user credentials stored in GitHub Secrets. GitHub OIDC is not configured.

## 5. Features Requiring Separate Verification

The following items should not be advertised as completed until their implementation and operation have been checked:

- Google sign-in integration.
- Location-based donation discovery and distance-radius filtering.
- Food-image uploads through Amazon S3.
- Atomic donation reservation and concurrency handling.
- Handover OTP verification.
- Automated food-expiry scheduling.
- Any additional workflow not included in the live application tests listed above.

These items require separate verification against the current source code and application behavior.

## 6. Deployment Verification

| Verification | Result |
|---|---|
| Frontend production build | Successful |
| Frontend GitHub Actions workflow | Successful |
| Backend GitHub Actions workflow | Successful |
| AWS SSM deployment | Successful |
| Live website access | Successful |
| Tested application workflows | Successful |

## 7. Remaining Project Preparation

- Complete documentation consistency review.
- Add an AWS architecture diagram.
- Add selected application screenshots.
- Run a full Git history secret scan.
- Review the repository for public-release readiness.
- Publish the GitHub repository publicly after final approval.
- Prepare resume and interview explanations of the project architecture and deployment.

---

**Current project status:** FoodBridge is deployed on AWS, both CI/CD workflows are operational, and the tested live application workflows are working. Remaining work focuses on documentation, security verification, and portfolio preparation.