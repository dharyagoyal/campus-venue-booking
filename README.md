# Campus Venue and Event Booking

A Java 17 desktop application (Swing + FlatLaf + plain JDBC + MySQL 8) for managing campus venue reservations and event bookings.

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
