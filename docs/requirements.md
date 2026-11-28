# Campus Venue and Event Booking — Requirements

## 1. Problem Statement
In a college campus, clubs and faculty members regularly organize workshops, seminars, guest lectures, and lab sessions. Managing venue reservations manually through emails, paper forms, or spreadsheets often leads to double-bookings, capacity mismatches, and slow approval turnaround.

The **Campus Venue and Event Booking** desktop application solves this by providing a centralized system where organizers can create events and request venues, and administrators can manage campus venues and review booking requests while enforcing scheduling and capacity rules.

## 2. Users and Roles
- **ADMIN**: Campus facility administrators who add/manage venues and approve or reject booking requests.
- **CLUB_LEAD**: Student club leaders who create events and submit venue booking requests.
- **FACULTY**: Faculty members who create academic/departmental events and submit venue booking requests.

## 3. Functional Requirements
1. **Authentication & Role-Based Access**: Users log in with their email and password, and see features appropriate to their role (`ADMIN`, `CLUB_LEAD`, `FACULTY`).
2. **Venue Management (Admin)**:
   - Create, view, and update campus venues.
   - Supported venue types: `AUDITORIUM`, `SEMINAR_HALL`, `LAB`.
   - Each venue has a unique name and a positive seating capacity.
3. **Event Creation (Club Lead & Faculty)**:
   - Create events with a title, description, and expected number of attendees.
4. **Booking Requests (Club Lead & Faculty)**:
   - Request a venue for an event for a specific `start_time` and `end_time`.
   - View the status of submitted booking requests (`PENDING`, `APPROVED`, `REJECTED`, `CANCELLED`) and any reviewer remarks.
   - Cancel pending/upcoming bookings if needed.
5. **Booking Review (Admin)**:
   - View pending booking requests.
   - Approve or reject requests with optional remarks, recording which admin reviewed the request.

## 4. Non-Functional Requirements
- **Technology Stack**: Java 17, Swing (desktop UI), MySQL 8, plain JDBC (no Spring, Hibernate, or ORM), Maven.
- **Code Maintainability**: Clean layered architecture (`model`, `dao`, `service`, `ui`, `exception`, `util`) using object-oriented principles so the codebase is easy to read, test, and explain.
- **Security**: Database credentials stored in a local `db.properties` file excluded from version control; passwords stored as hashes (`password_hash`), never plaintext.
- **Resource Safety**: All JDBC connections, statements, and result sets closed reliably using `try-with-resources`.
- **Reliability**: Clear error messages shown when database connectivity or validation fails.

## 5. Business Rules & Constraints
- **No Overlapping Approved Bookings**: Two `APPROVED` bookings for the same venue must never overlap in time.
- **Back-to-Back Bookings Allowed**: A booking ending at `14:00` and another starting at `14:00` for the same venue do not overlap and are allowed.
- **Valid Time Range**: Every booking's `end_time` must be strictly after its `start_time`.
- **Capacity Check**: An event's `expected_attendees` must be positive and must not exceed the target venue's `capacity`.
- **Positive Venue Capacity**: Venue `capacity` must be greater than zero.
