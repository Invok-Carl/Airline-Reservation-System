# Airline Reservation System

## flights API:

### /api/flights
| Enpoints                                                 | Purpose                                   |
|----------------------------------------------------------|-------------------------------------------|
| GET /api/flights                                         | get all available flights                 |
| GET /api/flights/{flightId}                              | get a specifice flight by id              |
| GET api/flights/{FLIGHT_ID}/available-seats              | get available seats on specified flight   |
| GET api/flights/{FLIGHT_ID}/seats                        | get all seats for flight specified flight |
| GET /api/flights?departureCountry=...&arrivalCountry=... | get flights by departure and arrival country|
| POST /api/flights                                        |only happens with a supplied valid session|

    

```bash
    public Flight{
        private long flight_id
        private LocalDate flight_date
        private String departure_airport
        private String arrival_airport
        private long aircraft_id;
        private LocalTime sched_departure
        private LocalTime sched_arrival
        private LocalTime actual_departure
        private LocalTime actual_arrival
        private String flight_status
        private long schedule_id
    }
```

```bash
    
    public record AddFlightRequest(
    LocalDate flight_date,
    Long aircraft_id,
    LocalTime actual_departure,
    LocalTime actual_arrival,
    String flight_status,
    long schedule_id
    ) {}
```


=========================================================================
## reservation API:
=========================================================================
### api/reservations
**NOTE:** all operations require a valid session

| Endpoints                                                    | Purpose                                       |
|--------------------------------------------------------------|-----------------------------------------------|
| POST    /api/reservatoins                                    | create a reservation                          |
| POST    /api/reservations/{id}/segments                      | provide resrvation id for adding segments     |
| DELETE  /api/reservations/{id}/segments/{segmentId}          | delect a segment from reservation             |
| GET     /api/flights/{FLIGHT_ID}/seats                       | get all seats for flight specified flight     |
| GET     /api/flights?departureCountry=...&arrivalCountry=... | get flights by departure and arrival country  |
| GET	   /api/reservations                                     | List the authenticated account's reservations |
| GET	   /api/reservations/{id}                                | Get one reservation with its segments         |                                      
| PATCH   /api/reservations/{id}/cancel    	                   | Cancel a reservation                          |
| PATCH /api/reservations/{reservationId}/status               | { "status": "CONFIRMED" }                     |
```bash
    [{
        "segments": [
                        {
                        "passenger_id": 12,
                        "flight_id": 1,
                        "seat_id": 1653
                        },
                        {
                        "passenger_id": 13,
                        "flight_id": 4,
                        "seat_id": 1532
                        }...
                    ]
    }
```

    

==================================================================
## Employee Auth API:
==================================================================
###  /api/employee-auth
| Enpoints                                                 | Purpose                                      |
|----------------------------------------------------------|----------------------------------------------|
| POST api/employee-auth/login                             | creates a session and returns a cookie       |
| GET api/employee-auth/me                                 | returns cookie for current session           |
| POST api/employee-auth/logout                            | removes session and resets the cookie        |
| POST api/employee-auth/register                          | register an employee                         |



```bash 
    
    public record LoginRequest(
            String username,
            String password
    ) {
    }
```

```bash
    public Employee(
            long employeeId, String firstName, String lastName, String position,
            String phone, String email, String employmentStatus, String userName, String passwordHash
            ) {
        this.employeeId = employeeId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.position = position;
        this.phone = phone;
        this.email = email;
        this.employmentStatus = employmentStatus;
        this.userName = userName;
        this.passwordHash = passwordHash;
    }
```

===================================================================
## Passenger Account auth:
===================================================================
### api/auth

| Enpoints               | Purpose                                            |
|------------------------|----------------------------------------------------|
| POST api/auth/register | registers, creates a session, and returns a cookie |
| GPOST api/auth/login   | creates a session and returns the cookie           |
| POST api/auth/logout   | removes the session                                |
| GET  api/auth/me       | returns session cookie                             |


```bash
   public record LoginRequest(
    String email,
    String password
    ) {}

    public PassengerAccount(long accountId, long passengerId,
    String email, String passwordHash,
    String accountStatus, LocalDateTime createdAt) {
    this.accountId = accountId;
    this.passengerId = passengerId;
    this.email = email;
    this.passwordHash = passwordHash;
    this.accountStatus = accountStatus;
    this.createdAt = createdAt;
    }

```
 

========================================================================
## Passengers API:
==============================================================
### /api/passengers

| Enpoints                          | Purpose                                                                 |
|-----------------------------------|-------------------------------------------------------------------------|
| POST api/passengers{passengerId}  | only admin/passengers with accounts are allowed                         |
| PUT  api/passengers/{passengerId} | only passengers with accounts and admins/reservation agents are allowed |
| GET /api/passengers               | returns all passengers belonging to the account                         |
| GET  api/auth/me                  | returns session cookie                                                  |
     

    **NOTE:** passenger ID must be provided in the URL.

```bash
    public Passenger(Long passengerId, String firstName, String lastName,
    LocalDate dateOfBirth, String gender, String nationality,
    String phone, String email, String address,
    String passportNumber, LocalDate passportExpiry,
    String passportCountry, long createdBy) {

        this.passengerId = passengerId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.dateOfBirth = dateOfBirth;
        this.gender = gender;
        this.nationality = nationality;
        this.phone = phone;
        this.email = email;
        this.address = address;
        this.passportNumber = passportNumber;
        this.passportExpiry = passportExpiry;
        this.passportCountry = passportCountry;
    }
```
    
===================================================================================
## aircraft API
===================================================================================
### /api/aircraft


| Enpoints                      | Purpose                                       |
|-------------------------------|-----------------------------------------------|
| GET  /api/aircraft	           | returns all aircraft. Requires authentication |
| GET	/api/aircraft/{id}	       | returns specific aircraft                     |
| POST	 /api/aircraft           | add a new aircraft                            |
| PUT	     /api/aircraft/{id}	  | update aircraft information                   |

```bash
    private record AircraftRequest(
    String registrationNumber,
    String aircraftModel,
    String manufacturer,
    int capacity,
    String status
    ) {
    }
    
```    
# Employee API
| Enpoints                         | Purpose                |
|----------------------------------|------------------------|
| GET	/api/employees               | Retrieve all employees |
| GET	/api/employees/{employeeId}  | Retrieve one employee  |
| POST	/api/employees              | Add an employee        |
| PUT	/api/employees/{employeeId}  | Update an employee     |


**NOTE:** ID must be provided during insertions


```bash
Employee {
        private long employeeId;
        private String firstName;
        private String lastName;
        private String position;
        private String phone;
        private String email;
        private String employmentStatus;
        private String userName;
        private String passwordHash;
    }
```