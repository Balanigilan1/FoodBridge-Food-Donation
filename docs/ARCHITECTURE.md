# FoodBridge — AWS Architecture

## 1. Architecture Overview

FoodBridge uses AWS services to host the frontend, backend, and database, with GitHub Actions automating deployments.

## 2. Architecture Diagram

```mermaid
flowchart TB
    DEV["Developer"]
    GH["GitHub Repository<br/>FoodBridge"]
    GHA["GitHub Actions<br/>CI/CD"]

    CF["Amazon CloudFront<br/>HTTPS Delivery"]

    S3["Private Amazon S3<br/>React / Vite Frontend"]

    EC2["Amazon EC2<br/>Ubuntu + Java 17"]
    NGINX["Nginx Reverse Proxy"]
    APP["Spring Boot Application<br/>Port 8080"]

    RDS[("Amazon RDS<br/>MySQL Database")]

    DEV --> GH
    GH --> GHA

    GHA -->|"Frontend build and deploy"| S3
    GHA -->|"Backend deployment through AWS SSM"| EC2

    CF -->|"Frontend origin via OAC"| S3
    CF -->|"/api/* requests"| NGINX

    EC2 --> NGINX
    NGINX --> APP
    APP --> RDS
```

## 3. Deployment Flow

### Frontend deployment
1. Developer pushes frontend changes to the GitHub `main` branch.
2. GitHub Actions installs dependencies and builds the React/Vite application.
3. Build files are synchronized to the private S3 bucket.
4. CloudFront cache invalidation makes the latest frontend available.

### Backend deployment
1. Developer pushes backend changes to the GitHub `main` branch.
2. GitHub Actions configures AWS credentials.
3. The workflow invokes AWS Systems Manager on the EC2 instance.
4. EC2 retrieves the latest backend source, builds it using Maven, and restarts the Spring Boot service.

### Application request flow
1. Users access the website through CloudFront over HTTPS.
2. CloudFront serves frontend files from private S3 using OAC.
3. API requests matching `/api/*` are forwarded to the EC2 backend through Nginx.
4. Spring Boot communicates with the private RDS MySQL database.

## 4. Security Boundaries

- S3 blocks public access and uses CloudFront OAC.
- RDS is not publicly accessible.
- EC2 database connectivity is restricted through security groups.
- Backend application traffic is proxied internally through Nginx.
- GitHub deployment credentials are stored in GitHub Secrets.
- EC2 uses an IAM role for Systems Manager access.

## 5. AWS Region

Asia Pacific (Sydney): `ap-southeast-2`

## 6. Deployment Status

Frontend and backend CI/CD workflows completed successfully. The live FoodBridge website and the tested application workflows were verified after deployment.