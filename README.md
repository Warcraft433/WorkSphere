# WorkSphere ERP

WorkSphere is a Java 21 and Spring Boot 4 application for managing employee records, departments, leave, attendance, and payroll. The REST API uses Spring Security and Spring Data JPA. A vanilla JavaScript frontend connects to the API.

## HR workflows

| Module | Business operations | API |
| --- | --- | --- |
| Employees | Maintain employee records and browse the directory with server-side pagination | `/api/employees` |
| Departments | Maintain departments and locations | `/api/departments` |
| Leave | Submit, approve, or reject requests. Approval checks for overlapping approved dates. | `/api/leaverequests` |
| Attendance | Clock in and out, prevent duplicate active shifts, and record attendance status based on hours worked | `/api/attendances` |
| Payroll | Generate payroll entries using basic pay, allowances, and deductions | `/api/payrolls` |

## Access control

The API authenticates requests with stateless JWTs and evaluates permissions against the current account on each request.

- **Admin** manages all modules and user accounts. Department and payroll deletion are admin-only.
- **HR** can work across the HR modules. Admin and authorized sub-admin accounts can delete employee records.
- **Sub-admin** can use the modules assigned by an admin. Permission changes apply on the next API request.
- **Employee** can clock in and out and submit leave for their own employee record. Staff with leave access review requests.

Create an employee record before enabling its login from **User Management**. Enable or reset login to generate a temporary password. The account must change it at first sign-in to unlock its assigned modules.

## Documents and CSV exports

- **Documents** accepts multipart uploads up to 10 MB. It saves the employee link, original filename, uploader, document type, and upload time. The PostgreSQL profile stores the file itself in a separate database table. The local demo stores files on disk under generated names. The API supports authenticated downloads and deletion.
- **Reports** exports employee records through `GET /api/reports/employees/export`. OpenCSV writes UTF-8 rows to the response while the database is read in batches of 500. Spreadsheet formula prefixes in text fields are escaped.

## Run locally

From the repository root, start the API with Java 21 and Maven:

```sh
cd backend/worksphere-backend
mvn spring-boot:run
```

Open `frontend/worksphere-frontend/login.html` in a browser or serve that directory from localhost. The frontend uses the API on port 8080. The local demo starts with an H2 in-memory database and seeds departments and an admin account. Sign in with `admin` and `admin123`, then add employee records from the dashboard.

Run the backend tests from `backend/worksphere-backend` with `mvn test`.

## Deployment configuration

Set `WORKSPHERE_ADMIN_PASSWORD` before the first startup against an empty database to choose the seeded admin password. Set `JWT_SECRET` to a shared random secret of at least 32 bytes if tokens must survive a restart or work across backend instances. The backend generates a signing key in memory when this value is absent.

To use PostgreSQL, set these environment variables on the **backend** service.

| Variable | Value |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `postgres` |
| `WORKSPHERE_DB_JDBC_URL` | JDBC URL such as `jdbc:postgresql://host:5432/database?sslmode=verify-full` |
| `WORKSPHERE_DB_USER` | Database role used by the API |
| `WORKSPHERE_DB_PASSWORD` | Password for that database role |
| `WORKSPHERE_ADMIN_PASSWORD` | Initial WorkSphere admin password, used on the first start against an empty database |

The PostgreSQL profile stores business records and document files together. Switching databases starts with the records in the configured PostgreSQL database. Data in the local H2 demo is separate.

For a hosted frontend, set its backend URL in `frontend/worksphere-frontend/script.js` and configure the allowed frontend origin in `SecurityConfig.java`.
