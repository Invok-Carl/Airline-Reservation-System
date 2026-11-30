# Ayoubi Airlines – Airline Reservation System




An airline reservation system developed using Java and Oracle Database.
The application provides functionality for managing flights, passengers,
reservations, tickets, and employee operations through a web-based interface.

## Features

### Passenger
- Passenger registration and authentication.
- View and update personal profile.
- Browse available flights.
- Make and manage flight reservations for a passenger.
- Can also make a reservation for multiple passengers at once.
- assign seats while making a reservation.
- View reservation and ticket information.

### Employee
- Employee authentication.
- Manage passenger information.
- Manage flights and flight schedules.
- Manage reservations and tickets.
- Access employee dashboard.
### Aircraft
- retrieve aircrafts.
- insert an aircraft
- update an aircraft.
### Flight
- get all flights.
- get flights by source and destincation
- get flight by flight id
- insert a flight.
### Seats
- get all seats on a flight.
- get available seats on a flight.
### Reservation
**A multi-step process.**
- can create reservations
- a reservation can have multiple segments (i.e. multiple passengers)
- can add/remove segments.
- can view all the reservations for a passenger

### Backend
- REST-style HTTP API endpoints.
- Java-based business logic.
- JDBC database connectivity.
- Session-based authentication.
- Password hashing and security utilities.

## Technologies Used

| Technology | Purpose |
|---|---|
| Java 21 | Backend development |
| Oracle Database | Relational database |
| JDBC | Database connectivity |
| HTML5 | Frontend structure |
| CSS3 | Frontend styling |
| JavaScript | Frontend functionality |
| Jackson | JSON serialization and deserialization |
| Git & GitHub | Version control |

## Project Structure

```text
Airline-Reservation-System/
│
├── frontend/
│   ├── css/                 # Stylesheets
│   ├── js/                  # Frontend JavaScript
│   └── pages/               # HTML pages
│
├── lib/                     # External Java libraries
│
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/airline/
│   │   │       ├── controller/  # HTTP request handlers
│   │   │       ├── dao/         # Database access layer
│   │   │       ├── model/       # Domain models
│   │   │       ├── service/     # Business logic
│   │   │       └── util/
│   │   │           ├── connection/
│   │   │           │   └── config/
│   │   │           ├── http/
│   │   │           └── security/
│   │   │
│   │   └── resources/           # Application resources
│   │
│   └── test/
│       └── java/
│           └── com/airline/
│               ├── controllertests/
│               ├── daotests/
│               ├── securitytests/
│               ├── servicetests/
│               └── testpassword/
│
└── README.md
```

## Architecture

The application follows a layered architecture:

1. **Controller Layer:** Handles incoming HTTP requests and sends HTTP responses.
2. **Service Layer:** Implements application business logic and coordinates operations.
3. **DAO Layer:** Handles database operations using JDBC.
4. **Model Layer:** Represents application entities and data objects.
5. **Utility Layer:** Provides shared functionality such as database configuration, HTTP utilities, and security.

The frontend communicates with the Java backend through HTTP requests, exchanging data in JSON format.

## Prerequisites

Before running the application, install:

- Java Development Kit (JDK) 21 or later.
- Oracle Database.
- Oracle JDBC driver.
- Git.
- A modern web browser.
**NOTE:** all of these are included in pom.xml you just need use maven to fetch the dependencies

## Database Configuration

1. Install and start Oracle Database.
2. Create the application database user/schema.
3. Execute the project's SQL scripts to create the required tables and database objects.
4. Configure the database connection properties in the application configuration.

**The .sql file is not included right now, will be included in the future.**
Do not commit database passwords or other sensitive credentials to GitHub.

## Running the Application

1. Clone the repository:

```bash
git clone https://github.com/Invok-Carl/Airline-Reservation-System.git
```

2. Navigate into the project directory:

```bash
cd Airline-Reservation-System
```

3. Configure the Oracle database connection.


4. Compile and run the Java backend using the project's configured build/run commands.

5. Open the frontend application through the configured local HTTP server.

**Note:** Exact compilation and startup commands will be documented here once the application's entry point and build configuration are finalized.

## Testing

The project includes tests organized into the following categories:

- Controller tests
- DAO tests
- Service tests
- Security tests
- Password-related tests
**NOTE:** Tests are only written for DAOs and a few models, further tests will be written in the future

## Version Control

The project uses Git for version control.

The main development branch is:

```text
develop
```

## Authors
Naseebullah, Naseer Ahmad Ayoubi, Abdul Sattar, Naveed Ahmed Jibral. 
Developed as an academic software engineering project.

## License

This project is currently intended for educational purposes.
