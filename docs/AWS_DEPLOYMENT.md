# FoodBridge – AWS Deployment Architecture

## 1. Deployment Overview

FoodBridge is deployed on Amazon Web Services (AWS) using a full-stack architecture.

**AWS Region:** Asia Pacific (Sydney) – `ap-southeast-2`

## 2. AWS Infrastructure

| Component | AWS Service | Purpose |
|---|---|---|
| Frontend hosting | Amazon S3 | Private frontend build storage |
| Content delivery | Amazon CloudFront | HTTPS frontend delivery and API routing |
| Backend hosting | Amazon EC2 | Spring Boot application |
| Reverse proxy | Nginx | Routes requests to Spring Boot |
| Database | Amazon RDS MySQL | Private relational database |
| Deployment | AWS Systems Manager | Backend deployment commands |
| Automation | GitHub Actions | Frontend and backend CI/CD |

## 3. Network and Security

- The frontend S3 bucket blocks public access.
- CloudFront uses Origin Access Control (OAC).
- RDS is configured without public accessibility.
- RDS inbound MySQL access is restricted to the backend EC2 security group.
- EC2 SSH access is restricted to the authorized administrator IP.
- Backend port 8080 is not publicly exposed.
- Nginx handles incoming HTTP traffic from CloudFront.
- Runtime credentials are supplied through the EC2 environment configuration file.
- AWS IAM deployment permissions are separated between frontend and backend.

## 4. Frontend Deployment

The frontend uses React and Vite.

GitHub Actions:
1. Checks out the repository.
2. Installs Node.js dependencies using `npm ci`.
3. Builds the production frontend.
4. Uploads build files to the private S3 bucket.
5. Invalidates the CloudFront cache.

The production API base URL is `/api`.

## 5. Backend Deployment

The backend uses Java 17 and Spring Boot.

GitHub Actions:
1. Configures AWS credentials using GitHub Secrets.
2. Sends a deployment command through AWS Systems Manager.
3. The EC2 instance retrieves the latest application source from GitHub.
4. Maven builds the backend application.
5. The Spring Boot systemd service is restarted.
6. Deployment status is checked through SSM.

The backend is served through Nginx and listens internally on port 8080.

## 6. GitHub and AWS Authentication

The deployment currently uses dedicated IAM users with restricted custom policies and credentials stored in GitHub Actions Secrets.

The EC2 instance has an IAM role with `AmazonSSMManagedInstanceCore`.

GitHub OIDC federation is not currently configured.

## 7. Database

Amazon RDS MySQL is deployed privately.

- Database name: `foodbridge`
- Public accessibility: Disabled
- Encryption at rest: Enabled
- Automated backup retention: One day
- Database access: Restricted to the EC2 security group

## 8. Operational Considerations

- Review AWS costs regularly.
- Maintain secure backups.
- Test database restoration.
- Review IAM permissions periodically.
- Consider migrating GitHub authentication to OIDC.
- Consider longer database backup retention.
- Review CloudWatch monitoring and alarms.
- Maintain a tested deployment rollback procedure.

## 9. Deployment Verification

The deployment was verified through successful GitHub Actions workflows and live application testing.

Frontend and backend deployment pipelines completed successfully, and the live application was tested for login, profile navigation, donation management, incoming requests and password-reset functionality.