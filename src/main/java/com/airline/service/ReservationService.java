
package com.airline.service;

import com.airline.dao.*;
import com.airline.model.*;
import com.airline.util.connection.DatabaseConnection;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;

public class ReservationService {

    private final ReservationDAO reservationDAO;
    private final BookingSegmentDAO bookingSegmentDAO;
    private final SeatDAO seatDao;
    private final PassengerDAO passengerDAO;
    private final FlightDAO flightDAO;
    private final FareDAO fareDAO;
    private final AuthorizationService authorizationService;
    private final TicketDAO ticketDAO;

    public ReservationService() {
        this.reservationDAO = new ReservationDAO();
        this.bookingSegmentDAO = new BookingSegmentDAO();
        this.seatDao = new SeatDAO();
        this.passengerDAO = new PassengerDAO();
        this.flightDAO = new FlightDAO();
        this.fareDAO = new FareDAO();
        this.authorizationService = new AuthorizationService();
        this.ticketDAO = new TicketDAO();
    }

    public ReservationService(
            ReservationDAO reservationDAO,
            BookingSegmentDAO bookingSegmentDAO,
            SeatDAO seatDao,
            PassengerDAO passengerDAO,
            FlightDAO flightDAO,
            FareDAO fareDAO
    ) {
        this.reservationDAO = reservationDAO;
        this.bookingSegmentDAO = bookingSegmentDAO;
        this.seatDao = seatDao;
        this.passengerDAO = passengerDAO;
        this.flightDAO = flightDAO;
        this.fareDAO = fareDAO;
        this.authorizationService = new AuthorizationService();
        this.ticketDAO = new TicketDAO();
    }

    /**
     * Creates one reservation containing one or more booking segments.
     *
     * The incoming BookingSegment objects must contain:
     * passenger_id, flight_id, seat_id, and fare_id.
     *
     * reservation_id and aircraft_id are assigned by this service.
     *
     * @param createdBy ID of the customer/user creating the reservation
     * @param requestedSegments segments requested by the customer
     * @return the generated reservation ID
     */
    public Reservation createReservation(
            long createdBy,
            List<BookingSegment> requestedSegments
    ) throws SQLException {

        if (createdBy <= 0) {
            throw new IllegalArgumentException(
                    "createdBy must be a valid positive ID."
            );
        }

        validateRequest( requestedSegments);

        try (Connection connection = DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {
                BigDecimal totalAmount = BigDecimal.ZERO;
                Set<String> passengerFlightPairs = new HashSet<>();

                /*
                 * Validate every requested segment before inserting
                 * the reservation or any booking segments.
                 */
                for (BookingSegment segment : requestedSegments) {

                    long passengerId = segment.getPassengerId();
                    long flightId = segment.getFlightId();
                    long seatId = segment.getSeatId();

                    String pairKey = passengerId + ":" + flightId;

                    if (!passengerFlightPairs.add(pairKey)) {
                        throw new IllegalArgumentException(
                                "The same passenger cannot be booked "
                                        + "twice on the same flight in one reservation."
                        );
                    }

                    if (!passengerExists(connection, passengerId)) {
                        throw new IllegalArgumentException(
                                "Passenger does not exist: " + passengerId
                        );
                    }

                    Flight flight =
                            getFlightDetails(connection, flightId);

                    if (flight == null) {
                        throw new IllegalArgumentException(
                                "Flight does not exist: " + flightId
                        );
                    }

                    if (hasActiveBooking(
                            connection, passengerId, flightId)) {
                        throw new IllegalArgumentException(
                                "This passenger already has an active "
                                        + "booking for flight " + flightId
                        );
                    }

                    if (!isSeatAvailable(
                            connection,
                            flightId,
                            seatId
                    )) {
                        throw new IllegalArgumentException(
                                "Seat " + seatId
                                        + " is unavailable for flight " + flightId
                        );
                    }

                    Fare fare = getFare(connection, flightId, seatId);

                    if (fare == null) {
                        throw new IllegalArgumentException(
                                "No fare exists for seat " + seatId
                                        + " on flight " + flightId
                        );
                    }
                    if(fare.getTotalFare() == null){
                        throw new IllegalArgumentException(
                                "Total fare for " + fare.getFareId()
                                        + "does not exist"
                                );
                    }

                    segment.setFareId(fare.getFareId());
                    totalAmount = totalAmount.add(fare.getTotalFare());

                }

                Reservation reservation = new Reservation();

                reservation.setBookingReference(
                        generateBookingReference()
                );
                reservation.setReservationDate(LocalDateTime.now());
                reservation.setStatus("PENDING");
                reservation.setTotalAmount(totalAmount);
                reservation.setCreatedBy(createdBy);

                long reservationId =
                        reservationDAO.createReservation(
                                connection, reservation
                        );

                /*
                 * Every segment belongs to the newly created reservation.
                 * If any insertion fails, the entire transaction rolls back.
                 */
                for (BookingSegment segment : requestedSegments) {

                    segment.setReservationId(reservationId);

                    bookingSegmentDAO.addBookingSegment(
                            connection, segment
                    );
                }

                connection.commit();


                return getReservationById(createdBy, reservationId);

            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }
        }
    }


    public Reservation createReservation(
            Employee employee,
            List<BookingSegment> requestedSegments
    ) throws SQLException, IllegalAccessException {

        validateRequest(requestedSegments);
        if(!authorizationService.isAdministrator(employee) &&
        !authorizationService.isReservationAgent(employee)){
            throw new IllegalAccessException("Unauthorized");
        }

        try (Connection connection = DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {
                BigDecimal totalAmount = BigDecimal.ZERO;
                Set<String> passengerFlightPairs = new HashSet<>();

                /*
                 * Validate every requested segment before inserting
                 * the reservation or any booking segments.
                 */
                for (BookingSegment segment : requestedSegments) {

                    long passengerId = segment.getPassengerId();
                    long flightId = segment.getFlightId();
                    long seatId = segment.getSeatId();

                    String pairKey = passengerId + ":" + flightId;

                    if (!passengerFlightPairs.add(pairKey)) {
                        throw new IllegalArgumentException(
                                "The same passenger cannot be booked "
                                        + "twice on the same flight in one reservation."
                        );
                    }

                    if (!passengerExists(connection, passengerId)) {
                        throw new IllegalArgumentException(
                                "Passenger does not exist: " + passengerId
                        );
                    }

                    Flight flight =
                            getFlightDetails(connection, flightId);

                    if (flight == null) {
                        throw new IllegalArgumentException(
                                "Flight does not exist: " + flightId
                        );
                    }

                    if (hasActiveBooking(
                            connection, passengerId, flightId)) {
                        throw new IllegalArgumentException(
                                "This passenger already has an active "
                                        + "booking for flight " + flightId
                        );
                    }

                    if (!isSeatAvailable(
                            connection,
                            flightId,
                            seatId
                    )) {
                        throw new IllegalArgumentException(
                                "Seat " + seatId
                                        + " is unavailable for flight " + flightId
                        );
                    }

                    Fare fare = getFare(connection, flightId, seatId);

                    if (fare == null) {
                        throw new IllegalArgumentException(
                                "No fare exists for seat " + seatId
                                        + " on flight " + flightId
                        );
                    }
                    if(fare.getTotalFare() == null){
                        throw new IllegalArgumentException(
                                "Total fare for " + fare.getFareId()
                                        + "does not exist"
                        );
                    }

                    segment.setFareId(fare.getFareId());
                    totalAmount = totalAmount.add(fare.getTotalFare());

                }

                Reservation reservation = new Reservation();

                reservation.setBookingReference(
                        generateBookingReference()
                );
                reservation.setReservationDate(LocalDateTime.now());
                reservation.setStatus("PENDING");
                reservation.setTotalAmount(totalAmount);

                long reservationId =
                        reservationDAO.createReservation(
                                connection, reservation
                        );

                /*
                 * Every segment belongs to the newly created reservation.
                 * If any insertion fails, the entire transaction rolls back.
                 */
                for (BookingSegment segment : requestedSegments) {

                    segment.setReservationId(reservationId);

                    bookingSegmentDAO.addBookingSegment(
                            connection, segment
                    );
                }

                connection.commit();


                return getReservationById(reservationId);

            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                throw exception;
            }
        }
    }


    public long addSegment(
            long accountId,
            long reservationId,
            BookingSegment segment
    ) throws SQLException {

        if (accountId <= 0 || reservationId <= 0) {
            throw new IllegalArgumentException(
                    "Account ID and reservation ID must be positive."
            );
        }

        if (segment == null
                || segment.getPassengerId() <= 0
                || segment.getFlightId() <= 0
                || segment.getSeatId() <= 0) {
            throw new IllegalArgumentException(
                    "Valid passenger, flight, and seat IDs are required."
            );
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);

            try {
                // 1. Verify that this reservation belongs to the account.
                Reservation reservation =
                        reservationDAO.getReservationByIdAndCreatedBy(
                                connection, reservationId, accountId
                        );

                if (reservation == null) {
                    throw new ReservationNotFoundException(
                            "Reservation not found."
                    );
                }

                // 2. Only allow adding segments to pending reservations.
                if (!"PENDING".equals(reservation.getStatus())) {
                    throw new IllegalStateException(
                            "Segments can only be added to pending reservations."
                    );
                }

                long passengerId = segment.getPassengerId();
                long flightId = segment.getFlightId();
                long seatId = segment.getSeatId();

                // 3. Verify that the passenger exists.
                if (!passengerExists(connection, passengerId)) {
                    throw new IllegalArgumentException(
                            "Passenger does not exist."
                    );
                }

                // 4. Verify that the flight exists.
                Flight flight = getFlightDetails(connection, flightId);

                if (flight == null) {
                    throw new IllegalArgumentException(
                            "Flight does not exist."
                    );
                }

                // 5. Check whether this passenger already has
                // an active booking for this flight.
                if (hasActiveBooking(
                        connection, passengerId, flightId)) {
                    throw new IllegalStateException(
                            "Passenger already has an active booking for this flight."
                    );
                }

                // 6. Check seat availability, as in createReservation().
                if (!isSeatAvailable(connection, flightId, seatId)) {
                    throw new IllegalStateException(
                            "The selected seat is not available."
                    );
                }

                // 7. Retrieve the fare for this flight and seat.
                Fare fare = getFare(connection, flightId, seatId);

                if (fare == null || fare.getTotalFare() == null) {
                    throw new IllegalStateException(
                            "No valid fare was found for this flight and seat."
                    );
                }

                if (fare.getTotalFare().signum() < 0) {
                    throw new IllegalStateException(
                            "The fare cannot be negative."
                    );
                }

                // 8. Associate the new segment with the existing reservation.
                segment.setReservationId(reservationId);
                segment.setFareId(fare.getFareId());

                // 9. Insert the segment.
                bookingSegmentDAO.addBookingSegment(connection, segment);

                // 10. Add the new fare to the existing reservation total.
                reservationDAO.updateTotalAmount(
                        connection,
                        reservationId,
                        accountId,
                        fare.getTotalFare()
                );

                connection.commit();

                return reservationId;

            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }
        }
    }

    public long addSegment(
            Employee employee,
            long reservationId,
            BookingSegment segment
    ) throws SQLException, IllegalAccessException {

        if(!authorizationService.isAdministrator(employee)
                && !authorizationService.isReservationAgent(employee)){
            throw new IllegalAccessException("You do not have access to these features");
        }

        if (segment == null
                || segment.getPassengerId() <= 0
                || segment.getFlightId() <= 0
                || segment.getSeatId() <= 0) {
            throw new IllegalArgumentException(
                    "Valid passenger, flight, and seat IDs are required."
            );
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);

            try {
                // 1. Verify that this reservation belongs to the account.
                Reservation reservation =
                        reservationDAO.getReservationById(
                                connection, reservationId
                        );

                if (reservation == null) {
                    throw new ReservationNotFoundException(
                            "Reservation not found."
                    );
                }

                // 2. Only allow adding segments to pending reservations.
                if (!"PENDING".equals(reservation.getStatus())) {
                    throw new IllegalStateException(
                            "Segments can only be added to pending reservations."
                    );
                }

                long passengerId = segment.getPassengerId();
                long flightId = segment.getFlightId();
                long seatId = segment.getSeatId();

                // 3. Verify that the passenger exists.
                if (!passengerExists(connection, passengerId)) {
                    throw new IllegalArgumentException(
                            "Passenger does not exist."
                    );
                }

                // 4. Verify that the flight exists.
                Flight flight = getFlightDetails(connection, flightId);

                if (flight == null) {
                    throw new IllegalArgumentException(
                            "Flight does not exist."
                    );
                }

                // 5. Check whether this passenger already has
                // an active booking for this flight.
                if (hasActiveBooking(
                        connection, passengerId, flightId)) {
                    throw new IllegalStateException(
                            "Passenger already has an active booking for this flight."
                    );
                }

                // 6. Check seat availability, as in createReservation().
                if (!isSeatAvailable(connection, flightId, seatId)) {
                    throw new IllegalStateException(
                            "The selected seat is not available."
                    );
                }

                // 7. Retrieve the fare for this flight and seat.
                Fare fare = getFare(connection, flightId, seatId);

                if (fare == null || fare.getTotalFare() == null) {
                    throw new IllegalStateException(
                            "No valid fare was found for this flight and seat."
                    );
                }

                if (fare.getTotalFare().signum() < 0) {
                    throw new IllegalStateException(
                            "The fare cannot be negative."
                    );
                }

                // 8. Associate the new segment with the existing reservation.
                segment.setReservationId(reservationId);
                segment.setFareId(fare.getFareId());

                // 9. Insert the segment.
                bookingSegmentDAO.addBookingSegment(connection, segment);

                // 10. Add the new fare to the existing reservation total.
                reservationDAO.updateTotalAmount(
                        connection,
                        reservationId,
                        fare.getTotalFare()
                );

                connection.commit();

                return reservationId;

            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }
        }
    }



    public long removeSegment(
            long accountId,
            long reservationId,
            long segmentId
    ) throws SQLException {

        if (accountId <= 0 || reservationId <= 0 || segmentId <= 0) {
            throw new IllegalArgumentException(
                    "Account, reservation, and segment IDs must be positive."
            );
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);

            try {
                // 1. Lock the reservation and verify ownership.
                Reservation reservation =
                        reservationDAO.getReservationByIdAndCreatedByForUpdate(
                                connection, reservationId, accountId
                        );

                if (reservation == null) {
                    throw new ReservationNotFoundException(
                            "Reservation not found."
                    );
                }

                // 2. Only allow removal from pending reservations.
                if (!"PENDING".equals(reservation.getStatus())) {
                    throw new IllegalStateException(
                            "Segments can only be removed from pending reservations."
                    );
                }

                // 3. Find the segment within this reservation.
                BookingSegment segment =
                        bookingSegmentDAO.getBookingSegmentByIdAndReservationId(
                                connection, segmentId, reservationId
                        );

                if (segment == null) {
                    throw new IllegalArgumentException(
                            "Segment not found in this reservation."
                    );
                }

                // 4. Do not allow the reservation to become empty.
                int segmentCount =
                        bookingSegmentDAO.countSegmentsByReservationId(
                                connection, reservationId
                        );

                if (segmentCount <= 1) {
                    throw new IllegalStateException(
                            "Cannot remove the only segment. "
                                    + "Cancel the reservation instead."
                    );
                }

                // 5. Get the fare associated with this segment.
                Fare fare = getFare(
                        connection,
                        segment.getFlightId(),
                        segment.getSeatId()
                );

                if (fare == null || fare.getTotalFare() == null) {
                    throw new IllegalStateException(
                            "Could not determine the segment fare."
                    );
                }

                // 6. Delete the segment.
                bookingSegmentDAO.deleteBookingSegment(
                        connection, segmentId, reservationId
                );

                // 7. Subtract its fare from the reservation total.
                reservationDAO.subtractTotalAmount(
                        connection,
                        reservationId,
                        accountId,
                        fare.getTotalFare()
                );

                connection.commit();

                return reservationId;

            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }
        }
    }

    public long removeSegment(
            Employee employee,
            long reservationId,
            long segmentId
    ) throws SQLException, IllegalAccessException {

        if(!authorizationService.isAdministrator(employee)
                && !authorizationService.isReservationAgent(employee)){
            throw new IllegalAccessException("You do not have access to these features");
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);

            try {
                // 1. Lock the reservation and verify ownership.
                Reservation reservation =
                        reservationDAO.getReservationByIdForUpdate(
                                connection, reservationId
                        );

                if (reservation == null) {
                    throw new ReservationNotFoundException(
                            "Reservation not found."
                    );
                }

                // 2. Only allow removal from pending reservations.
                if (!"PENDING".equals(reservation.getStatus())) {
                    throw new IllegalStateException(
                            "Segments can only be removed from pending reservations."
                    );
                }

                // 3. Find the segment within this reservation.
                BookingSegment segment =
                        bookingSegmentDAO.getBookingSegmentByIdAndReservationId(
                                connection, segmentId, reservationId
                        );

                if (segment == null) {
                    throw new IllegalArgumentException(
                            "Segment not found in this reservation."
                    );
                }

                // 4. Do not allow the reservation to become empty.
                int segmentCount =
                        bookingSegmentDAO.countSegmentsByReservationId(
                                connection, reservationId
                        );

                if (segmentCount <= 1) {
                    throw new IllegalStateException(
                            "Cannot remove the only segment. "
                                    + "Cancel the reservation instead."
                    );
                }

                // 5. Get the fare associated with this segment.
                Fare fare = getFare(
                        connection,
                        segment.getFlightId(),
                        segment.getSeatId()
                );

                if (fare == null || fare.getTotalFare() == null) {
                    throw new IllegalStateException(
                            "Could not determine the segment fare."
                    );
                }

                // 6. Delete the segment.
                bookingSegmentDAO.deleteBookingSegment(
                        connection, segmentId, reservationId
                );

                // 7. Subtract its fare from the reservation total.
                reservationDAO.subtractTotalAmount(
                        connection,
                        reservationId,
                        fare.getTotalFare()
                );

                connection.commit();

                return reservationId;

            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                throw e;
            }
        }
    }

    public void updateReservationStatus(
            Employee employee,
            long reservationId,
            String newStatus
    ) throws SQLException, IllegalAccessException {
        if(!authorizationService.canChangeReservationStatus(employee)){
            throw new IllegalAccessException("You are not allowed to perform this operation");
        }

        newStatus = newStatus.toUpperCase().trim();

        if (!List.of("PENDING", "CONFIRMED", "CANCELLED", "COMPLETED")
                .contains(newStatus)) {
            throw new IllegalArgumentException("Invalid reservation status.");
        }

        try (Connection connection = DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {
                // Lock the reservation to prevent concurrent status changes.
                Reservation reservation =
                        reservationDAO.getReservationByIdForUpdate(
                                connection, reservationId
                        );

                if (reservation == null) {
                    throw new ReservationNotFoundException(
                            "Reservation not found."
                    );
                }

                String currentStatus = reservation.getStatus();

                // Validate transition.
                boolean validTransition =
                        (currentStatus.equals("PENDING") &&
                                (newStatus.equals("CONFIRMED") ||
                                        newStatus.equals("CANCELLED"))) ||

                                (currentStatus.equals("CONFIRMED") &&
                                        (newStatus.equals("CANCELLED") ||
                                                newStatus.equals("COMPLETED")));

                if (!validTransition) {
                    throw new IllegalStateException(
                            "Invalid status transition from " +
                                    currentStatus + " to " + newStatus
                    );
                }

                // Generate tickets only when transitioning to CONFIRMED.
                if (currentStatus.equals("PENDING") &&
                        newStatus.equals("CONFIRMED")) {

                    List<BookingSegment> segments =
                            bookingSegmentDAO.getBookingSegmentsListByReservationId(
                                    connection, reservationId
                            );

                    if (segments == null || segments.isEmpty()) {
                        throw new IllegalStateException(
                                "Cannot confirm a reservation without booking segments."
                        );
                    }

                    for (BookingSegment segment : segments) {

                        Ticket ticket = new Ticket(
                                generateTicketNumber(),
                                segment.getSegmentId(),
                                LocalDateTime.now(),
                                "ISSUED"
                        );

                        ticketDAO.createTicket(connection, ticket);
                    }
                }

                // Update reservation status.
                boolean statusUpdated = reservationDAO.updateStatus(
                        connection, reservationId, newStatus
                );
                if(!statusUpdated){
                    throw new RuntimeException("Reservation not found");
                }

                // If cancelled, void previously issued tickets.
                if (newStatus.equals("CANCELLED")) {
                    ticketDAO.voidTicketsByReservationId(
                            connection, reservationId
                    );
                }

                connection.commit();

            } catch (Exception e) {
                connection.rollback();
                throw e;
            }
        }
    }


    public List<Reservation> getReservationsByAccount(long accountId)
            throws SQLException {

        if (accountId <= 0) {
            throw new IllegalArgumentException("Invalid account ID.");
        }

        try (Connection connection = DatabaseConnection.getConnection()) {

            List<Reservation> reservations =
                    reservationDAO.getReservationsByCreatedBy(
                            connection, accountId
                    );

            for (Reservation reservation : reservations) {

                List<BookingSegment> segments =
                        bookingSegmentDAO.getBookingSegmentsListByReservationId(
                                connection,
                                reservation.getReservationId()
                        );

                reservation.setSegments(segments);
            }

            return reservations;
        }
    }

    public List<Reservation> getAllReservations(Employee employee) throws IllegalAccessException, SQLException {
        if(!authorizationService.isReservationAgent(employee)
        && !authorizationService.isAdministrator(employee)){
            throw new IllegalAccessException("You do not have access");
        }
        try(Connection connection = DatabaseConnection.getConnection()){
            return reservationDAO.getAllReservationsList(connection);
        }
    }

    public Reservation getReservationById(
            long accountId,
            long reservationId
    ) throws SQLException {

        if (accountId <= 0 || reservationId <= 0) {
            throw new IllegalArgumentException("Invalid account or reservation ID.");
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            Reservation reservation = reservationDAO.getReservationByIdAndCreatedBy(
                    connection, reservationId, accountId
            );
            List<BookingSegment> segments =
                    bookingSegmentDAO.getBookingSegmentsListByReservationId(
                            connection,
                            reservation.getReservationId()
                    );
            reservation.setSegments(segments);
            return reservation;
        }
    }

    public Reservation getReservationById(
            long reservationId
    ) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            Reservation reservation = reservationDAO.getReservationById(
                    connection, reservationId
            );
            List<BookingSegment> segments =
                    bookingSegmentDAO.getBookingSegmentsListByReservationId(
                            connection,
                            reservation.getReservationId()
                    );
            reservation.setSegments(segments);
            return reservation;
        }
    }


    public void cancelReservation(
            long accountId,
            long reservationId
    ) throws SQLException {

        if (accountId <= 0 || reservationId <= 0) {
            throw new IllegalArgumentException("Invalid account or reservation ID.");
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);

            try {
                Reservation reservation =
                        reservationDAO.getReservationByIdAndCreatedByForUpdate(
                                connection, reservationId, accountId
                        );

                if (reservation == null) {
                    throw new ReservationNotFoundException(
                            "Reservation not found."
                    );
                }

                String status = reservation.getStatus();

                if (!"PENDING".equals(status)
                        && !"CONFIRMED".equals(status)) {
                    throw new IllegalStateException(
                            "Only pending or confirmed reservations can be cancelled."
                    );
                }

                reservationDAO.updateReservationStatusByReservationId(
                        connection, reservationId, "CANCELLED"
                );

                connection.commit();

            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }
                throw exception;
            }
        }
    }

    private void validateRequest(
            List<BookingSegment> requestedSegments
    ) {


        if (requestedSegments == null || requestedSegments.isEmpty()) {
            throw new IllegalArgumentException(
                    "A reservation must contain at least one booking segment."
            );
        }

        for (BookingSegment segment : requestedSegments) {
            if (segment == null) {
                throw new IllegalArgumentException(
                        "A booking segment cannot be null."
                );
            }

            if (segment.getPassengerId() <= 0
                    || segment.getFlightId() <= 0
                    || segment.getSeatId() <= 0) {
                throw new IllegalArgumentException(
                        "Every segment must contain valid passenger, "
                                + "flight, and seat IDs."
                );
            }
        }
    }

    private boolean passengerExists(
            Connection connection,
            long passengerId
    ) throws SQLException {
        Passenger passenger = passengerDAO.getPassengerById(connection, passengerId);
        return passenger != null;
    }

    private Flight getFlightDetails(
            Connection connection,
            long flightId
    ) throws SQLException {
        return flightDAO.findFlightById(connection, flightId);
    }

    private boolean hasActiveBooking(
            Connection connection,
            long passengerId,
            long flightId
    ) throws SQLException {
            return bookingSegmentDAO.hasActiveBookingForPassengerAndFlight(connection
            , passengerId, flightId);
    }

    private boolean isSeatAvailable(
            Connection connection,
            long flightId,
            long seatId
    ) throws SQLException {
        return seatDao.isSeatAvailable(connection, flightId, seatId);
    }

    private Fare getFare(
            Connection connection,
            long flightId,
            long seatId
    ) throws SQLException {
        Fare fare = fareDAO.getFareByFlightIdAndSeatId(connection, flightId, seatId);
        return fare;
    }


    public class ReservationNotFoundException extends RuntimeException {

        public ReservationNotFoundException(String message) {
            super(message);
        }
    }
    private String generateBookingReference() {
        return UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12)
                .toUpperCase(Locale.ROOT);
    }
    private String generateTicketNumber() {
        return "TKT-" + UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12)
                .toUpperCase();
    }
}
