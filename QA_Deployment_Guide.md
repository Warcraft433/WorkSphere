# WorkSphere verification and deployment

## Local workflow checks

Start the [local demo](README.md#run-locally) and use disposable employee data. Sign in through the UI or send credentials to `POST /api/auth/login`. Use the returned JWT as a bearer token for authenticated requests.

| Action | Route | Expected result |
| --- | --- | --- |
| List employees | `GET /api/employees` | A paginated directory for authorized staff |
| Submit leave | `POST /api/leaverequests` | A pending request |
| Review leave | `PUT /api/leaverequests/{id}` | Approval rejects dates overlapping approved leave |
| Clock in | `POST /api/attendances/clock-in/{employeeId}` | One active shift per employee |
| Clock out | `POST /api/attendances/clock-out/{id}` | The attendance record closes |
| Create payroll | `POST /api/payrolls` | Net pay reflects allowances and deductions |
| Export employees | `GET /api/reports/employees/export` | A UTF-8 CSV download |

Verify that an employee cannot review another employee's leave. Change a sub-admin's module permissions and check the next API request. Upload a small test document and confirm that authorized staff can retrieve it.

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
