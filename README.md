# Campus Venue and Event Booking

A Java 17 desktop application (Swing + plain JDBC + MySQL 8) for managing campus venue reservations and event bookings.

## Prerequisites
- **Java 17** (or newer JDK)
- **Maven 3.8+**
- **MySQL 8**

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

### 3. Build and Run (Phase 1 Connection Check)
From the project root, run:

```bash
mvn compile exec:java
```

Expected output when everything is configured:

```text
Connected to campus_booking database successfully.
Number of venues: 5
```

If `db.properties` is missing or MySQL is unreachable, the program prints a clear error message explaining what to check.
