# Campus Venue and Event Booking

A Java 17 desktop application for managing college campus venue reservations and event bookings. Club leads and faculty members create events and request venues, while administrators manage venues and approve or reject requests with capacity and time-slot rules enforced by the application's service layer using database transactions and row locks.

## Features by Role

- **ADMIN**
  - Manage campus venues (create, edit, and delete `AUDITORIUM`, `SEMINAR_HALL`, and `LAB` venues; prevents unsafe capacity reductions, type changes with active future bookings, or deleting venues with booking history).
  - Review all booking requests with status filtering (`ALL`, `PENDING`, `APPROVED`, `REJECTED`, `CANCELLED`), double-click detail view, approve (optional remarks) or reject (required remarks), and CSV export of filtered/sorted rows.
  - Live pending-request counter in the dashboard header powered by a background monitor.
- **CLUB_LEAD and FACULTY**
  - Create, edit, and delete their own events (preventing edits while active future bookings exist or deleting events with booking history).
  - Request venue bookings with minute-precision start/end times, capacity validation, and clash checks against existing `APPROVED` bookings (back-to-back bookings are allowed).
  - View their own bookings and admin remarks, cancel `PENDING` or `APPROVED` bookings before start time, and export filtered/sorted rows to CSV.

## Tech Stack

- **Language**: Java 17
- **Desktop UI**: Swing with FlatLaf (`3.5.4`) light theme
- **Database**: MySQL `8.0.16` or newer (for `CHECK` constraint enforcement)
- **Data Access**: Plain JDBC (`mysql-connector-j` `8.4.0`, no Spring/Hibernate/ORM)
- **Password Hashing**: JDK `PBKDF2WithHmacSHA256` (600,000 iterations, random per-password salt)
- **Build Tool**: Maven (`exec-maven-plugin`)

## Project Structure

```text
.
├── database/
│   ├── schema.sql              # MySQL schema (users, venues, events, bookings)
│   └── seed.sql                # Sample venues
├── docs/
│   └── requirements.md         # Problem statement, roles, and constraints
├── db.properties.example       # Template for local MySQL credentials
├── pom.xml                     # Maven build and exec configuration
└── src/main/java/com/campusbooking/
    ├── Main.java               # Swing entry point, FlatLaf setup, Cmd+Q & shutdown handling
    ├── CreateUser.java         # Interactive terminal tool to create user accounts
    ├── ModelCheck.java         # Offline model & overlap checks
    ├── DaoCheck.java           # JDBC DAO integration checks
    ├── ServiceCheck.java       # Service rule & concurrency checks
    ├── AuthCheck.java          # Password hashing & login checks
    ├── ShutdownCheck.java      # BackgroundTaskTracker shutdown checks
    ├── model/                  # User, Venue, CampusEvent, Booking, BookingDetails, enums
    ├── dao/                    # CrudDao<T>, UserDao, VenueDao, EventDao, BookingDao
    ├── service/                # AuthService, VenueService, EventService, BookingService, PendingRequestMonitor
    ├── ui/                     # LoginFrame, dashboards, management panels, TableSupport
    ├── exception/              # BookingException hierarchy & DataAccessException
    └── util/                   # DBConnection, PasswordUtil, CsvExporter, BackgroundTaskTracker
```

## Prerequisites
- **Java 17** (or newer JDK)
- **Maven 3.8+**
- **MySQL 8.0.16 or newer**

## Setup Steps

### 1. Create the Database and Sample Venues
Run the schema and seed SQL scripts in MySQL:

```bash
mysql -u root -p < database/schema.sql
mysql -u root -p < database/seed.sql
```

### 2. Configure Database Credentials
Copy `db.properties.example` to `db.properties` in the project root:

```bash
cp db.properties.example db.properties
```

Edit `db.properties` and replace the placeholder values with your local MySQL username and password:

```properties
db.url=jdbc:mysql://localhost:3306/campus_booking
db.username=your_mysql_username
db.password=your_mysql_password
```

> `db.properties` is listed in `.gitignore` so your credentials are never committed to Git.

### 3. Create User Accounts
Run the interactive terminal tool to create `ADMIN`, `CLUB_LEAD`, or `FACULTY` accounts (password input is hidden and requires at least 8 characters):

```bash
mvn compile exec:java -Dexec.mainClass=com.campusbooking.CreateUser
```

### 4. Run the Desktop Application
From the project root, run:

```bash
mvn compile exec:java
```

This launches the Swing login window and opens the role-specific dashboard after authentication.

## Verification Checks

The database-backed checks (`DaoCheck`, `ServiceCheck`, `AuthCheck`) use the local database configured in `db.properties` and clean up their own temporary test records on completion.

```bash
# Offline model, capacity, and time-overlap checks
mvn compile exec:java -Dexec.mainClass=com.campusbooking.ModelCheck

# JDBC DAO CRUD and query checks (uses local MySQL database)
mvn compile exec:java -Dexec.mainClass=com.campusbooking.DaoCheck

# Service rules, transactions, and concurrency checks (uses local MySQL database)
mvn compile exec:java -Dexec.mainClass=com.campusbooking.ServiceCheck

# Password hashing and login checks (uses local MySQL database)
mvn compile exec:java -Dexec.mainClass=com.campusbooking.AuthCheck

# Offline background-task shutdown tracker checks
mvn compile exec:java -Dexec.mainClass=com.campusbooking.ShutdownCheck
```
