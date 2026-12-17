# FoodBridge AWS deployment — secure beginner sequence

This guide follows the order you requested: GitHub → MFA → EC2 → RDS → S3 → CloudFront → CI/CD → deployment. Keep RDS private. Do not repeat the earlier public-database configuration.

## 0. Before AWS

- Push frontend and backend into separate GitHub repositories (or a monorepo if preferred).
- Remove passwords, SMTP credentials, OAuth secrets, JWT secrets and database URLs from source code and Git history.
- Use `.env.example` with placeholders only.
- Create a budget alert. AWS resources can incur charges.

## 1. Secure the AWS account

- Enable MFA for the root user; do not create access keys for root.
- Create an IAM Identity Center user for daily administration and use least-privilege permission sets.
- Keep recovery methods secure. Do not share credentials in screenshots or chat.
- Choose one AWS region and keep EC2, RDS and S3 close to each other unless a reason requires otherwise.

## 2. EC2 backend (Ubuntu)

- Launch Ubuntu LTS EC2.
- Use a dedicated security group. Inbound SSH (22) should be restricted to your current IP or use Systems Manager Session Manager. Do not expose SSH to `0.0.0.0/0`.
- Do not open backend port 8080 to the world. Later, allow application traffic only from the reverse proxy/load balancer or CloudFront/API layer as appropriate.
- Install Java 17, Git and required build tools. Connect to GitHub using a deploy key or GitHub Actions deployment key, not a personal password.
- Store runtime secrets in AWS Systems Manager Parameter Store or Secrets Manager.

## 3. RDS MySQL (private)

- Create MySQL RDS in the same VPC; Public access = **No**.
- Use private DB subnets across availability zones and a dedicated DB security group.
- DB security group inbound: MySQL TCP 3306 from the EC2 backend security group only, never from `0.0.0.0/0` or your laptop's public internet IP.
- Create a dedicated database and application DB user with only required privileges. Do not use the master account in Spring Boot.
- Connect from EC2 (or a temporary SSH/SSM tunnel) rather than making RDS public for MySQL Workbench.
- Enable automated backups, encryption at rest and deletion protection for production.

## 4. S3 frontend and donation images

Use separate buckets or prefixes for frontend build assets and user-uploaded food images. Keep buckets private. For a static website, use CloudFront Origin Access Control (OAC) to access the private frontend bucket. For uploads, backend issues short-lived pre-signed URLs and validates file type, size and ownership. Do not make the entire upload bucket public-write.

## 5. CloudFront and HTTPS

- Request an ACM certificate in `us-east-1` for CloudFront custom domains.
- Create CloudFront distribution with S3 origin and OAC.
- Configure SPA fallback so client routes such as `/login`, `/dashboard`, `/verify-email` and `/reset-password` resolve to `index.html` (but ensure API paths are not rewritten to the frontend).
- Enforce HTTPS and set appropriate cache policies.

## 6. CI/CD

- Use GitHub Actions with AWS OIDC federation instead of long-lived AWS access keys.
- Frontend pipeline: install → test → `npm run build` → sync build output to private S3 → CloudFront invalidation.
- Backend pipeline: test → Maven package → deploy artifact/container to EC2 (or a managed compute service) → restart service safely.
- Store GitHub deployment configuration as repository variables/secrets only where required; use OIDC for AWS permissions.

## 7. Production hardening

- Put API behind HTTPS reverse proxy or load balancer; configure CORS to exact frontend origin.
- Use CloudWatch logs/metrics and alarms; never log OTPs, passwords, reset tokens or full authorization headers.
- Configure SMTP provider and SPF/DKIM/DMARC for reliable mail delivery.
- Configure Google OAuth authorized origins/redirect URIs.
- Test backups and restore procedures; document rollback.
- Review costs and remove unused resources.

## Workbench connectivity

Because RDS stays private, Workbench on your Windows laptop cannot connect directly over the public internet. Use an SSH tunnel or Systems Manager port forwarding through the EC2 instance. Do not change RDS Public access to Yes just to make Workbench connect.
