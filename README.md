# CampusFlow — Smart College LMS

A starter full-stack Learning Management System built with Java 17, Spring Boot, MySQL, HTML, CSS and JavaScript.

## Included in this first milestone
- Modern responsive sign-in and student registration UI
- BCrypt password hashing and JWT authentication
- Role-aware navigation for students, teachers and administrators
- Course listing and teacher/admin course creation
- Assignment listing and teacher/admin assignment creation
- Announcement listing and teacher/admin announcement creation
- MySQL persistence through Spring Data JPA

## Requirements
- Java 17+
- Maven 3.8+
- MySQL 8+

## 1. Create the database
You can let MySQL create the database automatically, or run:

```sql
CREATE DATABASE smart_lms;
```

## 2. Configure database credentials
The defaults in `application.properties` are:
- database: `smart_lms`
- username: `root`
- password: YOUR_LOCAL_MYSQL_PASSWORD_HERE

Change them to match your local MySQL installation. You can also set environment variables:
- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`
- `JWT_SECRET` (use a random secret of at least 32 characters)

## 3. Run the application
From this folder:

```bash
mvn spring-boot:run
```

Open http://localhost:8080

The Spring Boot server serves the frontend and the REST API from the same origin.

## 4. Create staff accounts
Public registration intentionally creates STUDENT accounts only. This prevents a visitor from registering as an administrator or teacher.

For local development, create a staff user directly in the database after generating a BCrypt password hash, or add an administrator-only user-management endpoint in the next milestone. Never expose a public role selector for privileged accounts.

## API overview
- `POST /api/auth/register` — register student
- `POST /api/auth/login` — sign in
- `GET /api/auth/me` — current signed-in user
- `GET /api/courses` — list courses
- `POST /api/courses` — teacher/admin only
- `DELETE /api/courses/{id}` — admin only
- `GET /api/assignments` — list assignments
- `POST /api/assignments` — teacher/admin only
- `GET /api/announcements` — list announcements
- `POST /api/announcements` — teacher/admin only

Protected API requests use `Authorization: Bearer <token>`.

## Important security notes
This is a learning-project starter, not a production-ready deployment. Before production:
- Replace the development JWT secret.
- Add rate limiting, email verification and password reset.
- Add upload validation, malware scanning and storage limits before enabling file uploads.
- Add audit logging, backups, HTTPS and stricter authorization checks.
- Add pagination and input-size limits.
- Review CORS, token storage and deployment configuration.

## Planned next milestone
1. Course enrolment and student-specific course access
2. Assignment file submission and teacher grading
3. MCQ quiz creation, attempts and automatic scoring
4. Admin user management and staff account provisioning
5. Better validation, tests and deployment guide
