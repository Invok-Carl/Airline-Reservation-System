
package com.airline.controller;

import com.airline.model.BookingSegment;
import com.airline.model.Employee;
import com.airline.model.Reservation;
import com.airline.service.ReservationService;
import com.airline.service.ReservationService.ReservationNotFoundException;
import com.airline.util.security.EmployeeSessionManager;
import com.airline.util.security.PassengerSessionManager;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ReservationController implements HttpHandler {

    private static final String BASE_PATH = "/api/reservations";
    private static final String COOKIE_NAME = "AIRLINE_SESSION";

    private static final Pattern RESERVATION_ID_PATH =
            Pattern.compile("^/api/reservations/(\\d+)$");

    private static final Pattern ADD_SEGMENT_PATH =
            Pattern.compile("^/api/reservations/(\\d+)/segments$");

    private static final Pattern REMOVE_SEGMENT_PATH =
            Pattern.compile("^/api/reservations/(\\d+)/segments/(\\d+)$");

    private static final Pattern CANCEL_RESERVATION_PATH =
            Pattern.compile("^/api/reservations/(\\d+)/cancel$");
    private static final Pattern UPDATE_STATUS_PATH =
            Pattern.compile("^/api/reservations/(\\d+)/status$");

    private final ReservationService reservationService;
    private final PassengerSessionManager sessionManager;
    private final ObjectMapper objectMapper;
    private final Function<HttpExchange, EmployeeSessionManager.Session> employeeResolver;
    private final Function<HttpExchange, PassengerSessionManager.Session> passengerResolver;

    public ReservationController(
            ReservationService reservationService,
            PassengerSessionManager sessionManager,
            Function<HttpExchange, EmployeeSessionManager.Session> employeeResolver,
            Function<HttpExchange, PassengerSessionManager.Session> passengerResolver
            ) {

        this.reservationService = reservationService;
        this.sessionManager = sessionManager;

        this.objectMapper = new ObjectMapper();
        this.objectMapper.findAndRegisterModules();
        this.employeeResolver = employeeResolver;
        this.passengerResolver = passengerResolver;

    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {

        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        try {
            // Every reservation endpoint requires authentication.
            PassengerSessionManager.Session passengerSession =
                    passengerResolver.apply(exchange);

            EmployeeSessionManager.Session employeeSession =
                    employeeResolver.apply(exchange);

            if (passengerSession == null && employeeSession == null) {
                sendError(exchange, 401, "Authentication required.");
                return;
            }

            long accountId = passengerSession != null
                    ? passengerSession.accountId()
                    : -1L;

            // GET /api/reservations
            if (BASE_PATH.equals(path) && "GET".equals(method)) {
                listReservations(exchange, accountId);
                return;
            }

            // POST /api/reservations
            if (BASE_PATH.equals(path) && "POST".equals(method)) {
                createReservation(exchange, accountId);
                return;
            }

            // GET /api/reservations/{id}
            Matcher reservationMatcher =
                    RESERVATION_ID_PATH.matcher(path);

            if (reservationMatcher.matches()) {
                if ("GET".equals(method)) {
                    long reservationId =
                            parsePositiveId(reservationMatcher.group(1));

                    getReservation(exchange, accountId, reservationId);
                    return;
                }

                sendMethodNotAllowed(exchange, "GET");
                return;
            }

            // POST /api/reservations/{id}/segments
            Matcher addMatcher = ADD_SEGMENT_PATH.matcher(path);

            if (addMatcher.matches()) {
                if ("POST".equals(method)) {
                    long reservationId =
                            parsePositiveId(addMatcher.group(1));

                    addSegment(exchange, accountId, reservationId);
                    return;
                }

                sendMethodNotAllowed(exchange, "POST");
                return;
            }

            // DELETE /api/reservations/{id}/segments/{segmentId}
            Matcher removeMatcher = REMOVE_SEGMENT_PATH.matcher(path);

            if (removeMatcher.matches()) {
                if ("DELETE".equals(method)) {
                    long reservationId =
                            parsePositiveId(removeMatcher.group(1));

                    long segmentId =
                            parsePositiveId(removeMatcher.group(2));

                    removeSegment(
                            exchange,
                            accountId,
                            reservationId,
                            segmentId
                    );
                    return;
                }

                sendMethodNotAllowed(exchange, "DELETE");
                return;
            }
            Matcher updateStatusMatcher = UPDATE_STATUS_PATH.matcher(path);
            if (updateStatusMatcher.matches()) {

                if ("PATCH".equalsIgnoreCase(method)) {
                    updateReservationStatus(exchange);
                    return;
                }

                sendMethodNotAllowed(exchange, "PATCH");
                return;
            }

            // PATCH /api/reservations/{id}/cancel
            Matcher cancelMatcher =
                    CANCEL_RESERVATION_PATH.matcher(path);

            if (cancelMatcher.matches()) {
                if ("PATCH".equals(method)) {
                    long reservationId =
                            parsePositiveId(cancelMatcher.group(1));

                    cancelReservation(
                            exchange,
                            accountId,
                            reservationId
                    );
                    return;
                }

                sendMethodNotAllowed(exchange, "PATCH");
                return;
            }

            sendError(exchange, 404, "Endpoint not found.");

        } catch (ReservationNotFoundException e) {
            sendError(exchange, 404, e.getMessage());

        } catch (IllegalArgumentException e) {
            sendError(exchange, 400, e.getMessage());

        } catch (IllegalStateException e) {
            sendError(exchange, 409, e.getMessage());

        } catch (SQLException e) {
            e.printStackTrace();
            sendError(exchange, 500, "A database error occurred.");

        } catch (Exception e) {
            e.printStackTrace();
            sendError(exchange, 500, "An unexpected server error occurred.");
        }
    }

    // ---------------------------------------------------------
    // GET /api/reservations
    // ---------------------------------------------------------

    private void listReservations(
            HttpExchange exchange,
            long accountId) throws SQLException, IOException, IllegalAccessException {

        PassengerSessionManager.Session passengerSession =
                passengerResolver.apply(exchange);
        EmployeeSessionManager.Session employeeSession = employeeResolver.apply(exchange);

        if(employeeSession == null && passengerSession == null){
            throw new IllegalAccessException("You do not have access");
        }

        try{
            if(passengerSession != null){
                List<Reservation> reservations =
                        reservationService.getReservationsByAccount(passengerSession.accountId());
                ArrayNode result = objectMapper.createArrayNode();

                for (Reservation reservation : reservations) {
                    result.add(reservationToJson(reservation));
                }

                sendJson(exchange, 200, result);
            }else {
                if (employeeSession == null) {
                    sendError(exchange, 401, "Employee authentication required.");
                    return;
                }
                Employee employee = new Employee();
                employee.setUserName(employeeSession.username());
                employee.setPosition(employeeSession.position());
                employee.setEmployeeId(employeeSession.employeeId()) ;
                List<Reservation> reservations =
                        reservationService.getAllReservations(employee);

                ArrayNode result = objectMapper.createArrayNode();
                for (Reservation reservation : reservations) {
                    result.add(reservationToJson(reservation));
                }

                sendJson(exchange, 200, result);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    // ---------------------------------------------------------
    // GET /api/reservations/{id}
    // ---------------------------------------------------------

    private void getReservation(
            HttpExchange exchange,
            long accountId,
            long reservationId) throws SQLException, IOException, IllegalAccessException {

        PassengerSessionManager.Session passengerSession =
                passengerResolver.apply(exchange);
        EmployeeSessionManager.Session employeeSession = employeeResolver.apply(exchange);

        if(employeeSession == null && passengerSession == null){
            throw new IllegalAccessException("You do not have access");
        }

        try{
            if(passengerSession != null){
                Reservation reservation =
                        reservationService.getReservationById(
                                passengerSession.accountId(),
                                reservationId
                        );

                ObjectNode result = reservationToJson(reservation);

                sendJson(exchange, 200, result);
            }else{
                System.out.println(employeeSession.position());
                System.out.println(employeeSession.position());
                System.out.println(employeeSession.position());
                if(!"ADMINISTRATOR".equals(employeeSession.position()) &&
                !"RESERVATION_AGENT".equals(employeeSession.position())){
                    throw new IllegalAccessException("You are not allowed to access this");
                }
                Reservation reservation =
                        reservationService.getReservationById(
                                reservationId
                        );
                ObjectNode result = reservationToJson(reservation);

                sendJson(exchange, 200, result);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }


        Reservation reservation =
                reservationService.getReservationById(
                        accountId,
                        reservationId
                );

        ObjectNode result = reservationToJson(reservation);

        sendJson(exchange, 200, result);
    }

    // ---------------------------------------------------------
    // POST /api/reservations
    // ---------------------------------------------------------

    private void createReservation(
            HttpExchange exchange,
            long accountId) throws IOException, SQLException, IllegalAccessException {

        JsonNode body = objectMapper.readTree(exchange.getRequestBody());

        if (body == null || !body.isObject()) {
            throw new IllegalArgumentException(
                    "Request body must be a JSON object."
            );
        }

        JsonNode segmentsNode = body.get("segments");

        if (segmentsNode == null || !segmentsNode.isArray()) {
            throw new IllegalArgumentException(
                    "The 'segments' field must be an array."
            );
        }

        if (segmentsNode.isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one booking segment is required."
            );
        }

        List<BookingSegment> segments = new java.util.ArrayList<>();

        for (JsonNode segmentNode : segmentsNode) {
            segments.add(parseSegment(segmentNode));
        }

        PassengerSessionManager.Session passengerSession =
                passengerResolver.apply(exchange);
        EmployeeSessionManager.Session employeeSession = employeeResolver.apply(exchange);

        if(employeeSession == null && passengerSession == null){
            throw new IllegalAccessException("You do not have access");
        }

        try{
            if(passengerSession != null){
                Reservation reservation =
                        reservationService.createReservation(
                                accountId,
                                segments
                        );
                ObjectNode response = objectMapper.createObjectNode();

                response.put("message", "Reservation created successfully.");
                response.put(
                        "reservation_id",
                        reservation.getReservationId()
                );
                response.put(
                        "booking_reference",
                        reservation.getBookingReference()
                );

                sendJson(exchange, 201, response);

            }else{
                if (employeeSession == null) {
                    sendError(exchange, 401, "Employee authentication required.");
                    return;
                }
                Employee employee = new Employee();
                employee.setUserName(employeeSession.username());
                employee.setPosition(employeeSession.position());
                employee.setEmployeeId(employeeSession.employeeId());

                Reservation reservation =
                        reservationService.createReservation(employee, segments);

                ObjectNode response = objectMapper.createObjectNode();

                response.put("message", "Reservation created successfully.");
                response.put(
                        "reservation_id",
                        reservation.getReservationId()
                );
                response.put(
                        "booking_reference",
                        reservation.getBookingReference()
                );

                sendJson(exchange, 201, response);
            }

        } catch (SQLException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }


    }

    // ---------------------------------------------------------
    // POST /api/reservations/{id}/segments
    // ---------------------------------------------------------

    private void addSegment(
            HttpExchange exchange,
            long accountId,
            long reservationId) throws IOException, IllegalAccessException {

        JsonNode body = objectMapper.readTree(exchange.getRequestBody());

        BookingSegment segment = parseSegment(body);

        PassengerSessionManager.Session passengerSession =
                passengerResolver.apply(exchange);
        EmployeeSessionManager.Session employeeSession = employeeResolver.apply(exchange);

        if(employeeSession == null && passengerSession == null){
            throw new IllegalAccessException("You do not have access");
        }
        try{
            if(passengerSession != null){
                reservationService.addSegment(
                        passengerSession.accountId(),
                        reservationId,
                        segment
                );

                ObjectNode response = objectMapper.createObjectNode();

                response.put("message", "Booking segment added successfully.");
                response.put("reservation_id", reservationId);

                sendJson(exchange, 201, response);
            }else {
                if (employeeSession == null) {
                    sendError(exchange, 401, "Employee authentication required.");
                    return;
                }

                Employee employee = new Employee();
                employee.setUserName(employeeSession.username());
                employee.setPosition(employeeSession.position());
                employee.setEmployeeId(employeeSession.employeeId()) ;
                reservationService.addSegment(
                        employee,
                        reservationId,
                        segment
                );

                ObjectNode response = objectMapper.createObjectNode();

                response.put("message", "Booking segment added successfully.");
                response.put("reservation_id", reservationId);

                sendJson(exchange, 201, response);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }


    }

    // ---------------------------------------------------------
    // DELETE /api/reservations/{id}/segments/{segmentId}
    // ---------------------------------------------------------

    private void removeSegment(
            HttpExchange exchange,
            long accountId,
            long reservationId,
            long segmentId) throws SQLException, IOException, IllegalAccessException {


        PassengerSessionManager.Session passengerSession =
                passengerResolver.apply(exchange);
        EmployeeSessionManager.Session employeeSession = employeeResolver.apply(exchange);

        if(employeeSession == null && passengerSession == null){
            throw new IllegalAccessException("You do not have access");
        }

        try {
            if(passengerSession != null){
                reservationService.removeSegment(
                        passengerSession.accountId(),
                        reservationId,
                        segmentId
                );
                ObjectNode response = objectMapper.createObjectNode();

                response.put("message", "Booking segment removed successfully.");
                response.put("reservation_id", reservationId);
                response.put("segment_id", segmentId);

                sendJson(exchange, 200, response);
            }else{

                if (employeeSession == null) {
                    sendError(exchange, 401, "Employee authentication required.");
                    return;
                }
                Employee employee = new Employee();
                employee.setUserName(employeeSession.username());
                employee.setPosition(employeeSession.position());
                employee.setEmployeeId(employeeSession.employeeId());
                reservationService.removeSegment(
                        employee,
                        reservationId,
                        segmentId
                );
                ObjectNode response = objectMapper.createObjectNode();

                response.put("message", "Booking segment removed successfully.");
                response.put("reservation_id", reservationId);
                response.put("segment_id", segmentId);

                sendJson(exchange, 200, response);
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    // ---------------------------------------------------------
    // PATCH /api/reservations/{id}/cancel
    // ---------------------------------------------------------

    private void cancelReservation(
            HttpExchange exchange,
            long accountId,
            long reservationId) throws SQLException, IOException {

        reservationService.cancelReservation(
                accountId,
                reservationId
        );

        ObjectNode response = objectMapper.createObjectNode();

        response.put("message", "Reservation cancelled successfully.");
        response.put("reservation_id", reservationId);
        response.put("status", "CANCELLED");

        sendJson(exchange, 200, response);
    }

    private void updateReservationStatus(HttpExchange exchange)
            throws IOException {

        try {
            // Authenticate the user.
            EmployeeSessionManager.Session session = employeeResolver.apply(exchange);


            if (session == null) {
                throw new IllegalAccessException("You do not have access");
            }

            if (!"ADMINISTRATOR".equals(session.position()) &&
                    !"RESERVATION_AGENT".equals(session.position())) {

                sendError(exchange, 403,
                        "You are not authorized to update reservations.");
                return;
            }

            // Extract reservation ID from URL.
            String path = exchange.getRequestURI().getPath();

            String[] parts = path.split("/");
            long reservationId = Long.parseLong(parts[3]);

            // Read request body.
            JsonNode body = objectMapper.readTree(
                    exchange.getRequestBody()
            );

            String newStatus = body.path("status").asText("");

            if (newStatus.isBlank()) {
                sendError(exchange, 400, "Status is required.");
                return;
            }


            Employee employee = new Employee();
            employee.setEmployeeId(session.employeeId());
            employee.setPosition(session.position());
            employee.setUserName(session.username());
            // Delegate to service.
            reservationService.updateReservationStatus(
                    employee,
                    reservationId,
                    newStatus
            );
            ObjectNode response = objectMapper.createObjectNode();

            response.put("message", "Reservation status updated successfully.");
            response.put("reservationId", reservationId);
            response.put("status", newStatus.toUpperCase());

            sendJson(exchange, 200, response);

        } catch (ReservationService.ReservationNotFoundException e) {
            sendError(exchange, 404, e.getMessage());

        } catch (IllegalArgumentException e) {
            sendError(exchange, 400, e.getMessage());

        } catch (IllegalStateException e) {
            sendError(exchange, 409, e.getMessage());

        } catch (Exception e) {
            e.printStackTrace();
            sendError(exchange, 500, "Could not update reservation status.");
        }
    }

    // ---------------------------------------------------------
    // Convert Reservation and its segments into JSON
    // ---------------------------------------------------------

    private ObjectNode reservationToJson(Reservation reservation) {

        ObjectNode node = objectMapper.createObjectNode();

        node.put(
                "reservationId",
                reservation.getReservationId()
        );

        node.put(
                "bookingReference",
                reservation.getBookingReference()
        );

        if (reservation.getReservationDate() != null) {
            node.put(
                    "reservationDate",
                    reservation.getReservationDate().toString()
            );
        } else {
            node.putNull("reservationDate");
        }

        node.put(
                "status",
                reservation.getStatus()
        );

        BigDecimal totalAmount = reservation.getTotalAmount();

        if (totalAmount != null) {
            node.put("totalAmount", totalAmount);
        } else {
            node.putNull("totalAmount");
        }

        ArrayNode segmentsArray = objectMapper.createArrayNode();

        List<BookingSegment> segments = reservation.getSegments();

        if (segments != null) {
            for (BookingSegment segment : segments) {

                ObjectNode segmentNode =
                        objectMapper.createObjectNode();

                segmentNode.put(
                        "segmentId",
                        segment.getSegmentId()
                );

                segmentNode.put(
                        "reservationId",
                        segment.getReservationId()
                );

                segmentNode.put(
                        "passengerId",
                        segment.getPassengerId()
                );

                segmentNode.put(
                        "flightId",
                        segment.getFlightId()
                );

                segmentNode.put(
                        "seatId",
                        segment.getSeatId()
                );

                segmentNode.put(
                        "fareId",
                        segment.getFareId()
                );

                segmentsArray.add(segmentNode);
            }
        }

        node.set("segments", segmentsArray);

        return node;
    }

    // ---------------------------------------------------------
    // Parse one booking segment from JSON
    // ---------------------------------------------------------

    private BookingSegment parseSegment(JsonNode node) {

        if (node == null || !node.isObject()) {
            throw new IllegalArgumentException(
                    "Each segment must be a JSON object."
            );
        }

        long passengerId =
                requirePositiveLong(node, "passengerId");

        long flightId =
                requirePositiveLong(node, "flightId");

        long seatId =
                requirePositiveLong(node, "seatId");

        BookingSegment segment = new BookingSegment();

        segment.setPassengerId(passengerId);
        segment.setFlightId(flightId);
        segment.setSeatId(seatId);

        return segment;
    }


    // ---------------------------------------------------------
    // Validation helpers
    // ---------------------------------------------------------

    private long requirePositiveLong(
            JsonNode node,
            String fieldName) {

        JsonNode value = node.get(fieldName);

        if (value == null ||
                !value.isIntegralNumber() ||
                !value.canConvertToLong()) {

            throw new IllegalArgumentException(
                    "'" + fieldName + "' must be a valid integer."
            );
        }

        long result = value.asLong();

        if (result <= 0) {
            throw new IllegalArgumentException(
                    "'" + fieldName + "' must be greater than zero."
            );
        }

        return result;
    }

    private long parsePositiveId(String value) {

        try {
            long id = Long.parseLong(value);

            if (id <= 0) {
                throw new IllegalArgumentException(
                        "ID must be greater than zero."
                );
            }

            return id;

        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid ID.");
        }
    }

    // ---------------------------------------------------------
    // HTTP response helpers
    // ---------------------------------------------------------

    private void sendMethodNotAllowed(
            HttpExchange exchange,
            String allowedMethods) throws IOException {

        exchange.getResponseHeaders().set("Allow", allowedMethods);

        sendError(exchange, 405, "Method not allowed.");
    }

    private void sendError(
            HttpExchange exchange,
            int statusCode,
            String message) throws IOException {

        ObjectNode response = objectMapper.createObjectNode();

        response.put("error", message);

        sendJson(exchange, statusCode, response);
    }

    private void sendJson(
            HttpExchange exchange,
            int statusCode,
            JsonNode response) throws IOException {

        byte[] responseBytes =
                objectMapper.writeValueAsBytes(response);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json; charset=UTF-8"
        );

        exchange.getResponseHeaders().set(
                "Cache-Control",
                "no-store"
        );

        exchange.sendResponseHeaders(
                statusCode,
                responseBytes.length
        );

        try (var outputStream = exchange.getResponseBody()) {
            outputStream.write(responseBytes);
        }
    }
}
