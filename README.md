# WorkSphere ERP | Employee Management System

[**Live Demo**](https://worksphere-adarsh.vercel.app/login.html)

WorkSphere brings employee records, attendance, leave and payroll into one HR dashboard. The hosted dashboard requires an account. To explore all roles with sample data, run the local demo below.

## Core workflows

- Maintain a paginated employee directory, assign departments and store employee documents.
- Clock employees in and out, prevent duplicate shifts and check for overlapping leave before approval.
- Calculate pay from basic salary, allowances and deductions. Export employee records to CSV in batches of 500.

## Architecture and access

The HTML, CSS and JavaScript frontend calls a Java 21 and Spring Boot REST API. Spring Data JPA uses H2 for local demos and PostgreSQL for persistent deployments. Spring Security checks JWTs and current account permissions on each request.

Admins manage accounts and permissions. HR staff manage employee workflows. Sub-admins see assigned modules, while employees can record attendance and request leave for themselves.

## Run locally

Install Java 21 and Maven, then start the API from the repository root.

```sh
cd backend/worksphere-backend
mvn spring-boot:run
```

Open [login.html](frontend/worksphere-frontend/login.html) from your local checkout. The frontend connects to port 8080. The default in-memory database resets when the API stops.

**Local H2 demo only** | Sign in with `admin` and `admin123`. Create an employee, then enable their login under **User Management**. The employee changes the temporary password at first sign-in.

## Testing and deployment

Run `mvn test` from `backend/worksphere-backend`. See the [workflow checks and PostgreSQL setup](QA_Deployment_Guide.md) for API routes, environment variables and hosting instructions.
