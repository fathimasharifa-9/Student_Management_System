# Student Management Platform

A clean, light-weight, and portable Student Management Platform built strictly using Java (with an embedded HTTP server) and SQL (via SQLite).

This platform requires no complex global installations (like a separate database engine or globally installed JDK) and runs entirely in user space on your local machine.

## Prerequisites

1. Windows Operating System (Powershell enabled).
2. Python 3.x installed (used only for running the one-time dependency download script).

## Installation and Setup

1. Open PowerShell in this project folder.
2. Run the environment setup script to download the portable Java Development Kit (JDK 21) and the SQLite JDBC driver jar:
   ```powershell
   python setup_env.py
   ```
3. Once the setup script completes, compile the Java files and boot the local server:
   ```powershell
   .\compile_and_run.ps1
   ```
4. Open your web browser and navigate to:
   ```
   http://localhost:8080
   ```

## Demo Credentials

You can sign up using a new account on the portal, or log in immediately using these pre-configured demo users:

* **Administrator role**: Username: `admin` | Password: `admin123`
* **Teacher role**: Username: `teacher` | Password: `teacher123`

---

## Database Architecture and SQL Schema

The application uses an SQLite database file named `students.db`. The tables are created automatically when the server runs for the first time, and it populates itself with default mock records to allow immediate navigation.

Here is a breakdown of the tables and how they play a role in the system:

### 1. `users` Table
Stores authentication details for users accessing the portal.
* **Fields**:
  * `id` (INTEGER, Primary Key): Unique auto-incrementing ID.
  * `username` (TEXT, Unique): Credentials identifier.
  * `password_hash` (TEXT): SHA-256 hashed password.
  * `role` (TEXT): The access level (e.g. 'ADMIN', 'TEACHER').
* **Role**: Authenticates login requests, maps usernames to permissions, and protects REST API endpoints.

### 2. `students` Table
Stores basic biographical records for the students.
* **Fields**:
  * `id` (INTEGER, Primary Key): Unique identifier for each student.
  * `name` (TEXT): Full name of the student.
  * `email` (TEXT, Unique): Student's primary contact email.
  * `enrollment_date` (TEXT): ISO date when the student enrolled.
* **Role**: Serves as the central entity to which attendance, submissions, and grades are linked.

### 3. `attendance` Table
Tracks daily roll-call records for enrolled students.
* **Fields**:
  * `id` (INTEGER, Primary Key): Unique row identifier.
  * `student_id` (INTEGER): Reference to the student.
  * `date` (TEXT): Date of class session (YYYY-MM-DD).
  * `status` (TEXT): Status value checking against 'Present', 'Absent', or 'Late'.
* **Role**: Logs student presence on specific days. Integrates with foreign keys to students. Aggregate SQL queries calculate overall student-by-student attendance percentages for the infographic dashboard.

### 4. `assignments` Table
Manages coursework assignments issued by teachers.
* **Fields**:
  * `id` (INTEGER, Primary Key): Unique assignment identifier.
  * `title` (TEXT): Assignment title.
  * `due_date` (TEXT): Deadline date.
  * `max_points` (INTEGER): The highest possible score for the assignment.
* **Role**: Represents coursework deliverables. Links with submissions to compute class score averages.

### 5. `submissions` Table
Maintains grades and submission logs for coursework assignments.
* **Fields**:
  * `id` (INTEGER, Primary Key): Unique row identifier.
  * `student_id` (INTEGER): Reference to the student.
  * `assignment_id` (INTEGER): Reference to the assignment.
  * `score` (INTEGER): Grade score earned by the student.
  * `submission_date` (TEXT): Date score was logged.
* **Role**: Links students and assignments (many-to-many relationship). Keeps track of student grades on course tasks. Aggregate SQL queries compute student course averages and completion rates.

### 6. `assessments` Table
Tracks tests, exams, and quizzes.
* **Fields**:
  * `id` (INTEGER, Primary Key): Unique assessment identifier.
  * `title` (TEXT): Exam/test description.
  * `date` (TEXT): Examination date.
  * `max_points` (INTEGER): The highest possible score.
* **Role**: Represents structured examinations. Used to calculate grade averages and distributions.

### 7. `grades` Table
Maintains score records for tests and examinations.
* **Fields**:
  * `id` (INTEGER, Primary Key): Unique grade identifier.
  * `student_id` (INTEGER): Reference to the student.
  * `assessment_id` (INTEGER): Reference to the assessment.
  * `score` (INTEGER): Grade score earned by the student.
* **Role**: Connects students to exams (many-to-many relationship). Enables the system to generate overall letter grade distributions (A, B, C, D, F) for the visual dashboard analytics.

---

## Technical Details

* **Embedded Web Server**: Built using standard JDK class `com.sun.net.httpserver.HttpServer`. Serves static files from the `/web` directory and JSON endpoints from `/api`.
* **Database Access**: Uses standard Java Database Connectivity (JDBC) with SQLite driver in raw SQL. No ORM framework is used, maintaining maximum code transparency.
* **Interactive Infographics**: Renders high-performance, dynamic HTML5 canvas charts using the Chart.js library directly, connected to aggregate backend queries (`GROUP BY`, `AVG`, `COUNT`).
* **Visual Styling**: Clean, modern dark mode using flexible vanilla CSS grid and flexbox interfaces. Absolutely zero emojis are utilized to preserve a professional, premium dashboard aesthetic.
