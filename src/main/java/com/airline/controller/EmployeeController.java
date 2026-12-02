
package com.airline.controller;

import com.airline.model.Employee;
import com.airline.service.EmployeeManagementService;
import com.airline.util.security.EmployeeSessionManager;

import com.airline.util.security.PasswordHasher;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class EmployeeController implements HttpHandler {

    private final EmployeeManagementService employeeService;
    private final Function<HttpExchange, EmployeeSessionManager.Session>
            employeeResolver;

    private final ObjectMapper objectMapper;

    private static final Pattern EMPLOYEE_ID_PATTERN =
            Pattern.compile("^/api/employees/(\\d+)$");

    public EmployeeController(
            EmployeeManagementService employeeService,
            Function<HttpExchange, EmployeeSessionManager.Session> employeeResolver) {

        this.employeeService = employeeService;
        this.employeeResolver = employeeResolver;
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {

        try {
            EmployeeSessionManager.Session session =
                    employeeResolver.apply(exchange);

            if (session == null) {
                sendError(exchange, 401, "Employee authentication required.");
                return;
            }

            Employee admin = createEmployeeFromSession(session);

            String method = exchange.getRequestMethod().toUpperCase();
            String path = exchange.getRequestURI().getPath();

            // GET /api/employees
            if ("/api/employees".equals(path)) {

                if ("GET".equals(method)) {
                    getAllEmployees(exchange, admin);
                    return;
                }

                if ("POST".equals(method)) {
                    addEmployee(exchange, admin);
                    return;
                }

                sendMethodNotAllowed(exchange, "GET, POST");
                return;
            }

            Matcher matcher = EMPLOYEE_ID_PATTERN.matcher(path);

            if (matcher.matches()) {

                long employeeId = Long.parseLong(matcher.group(1));

                if (employeeId <= 0) {
                    sendError(exchange, 400, "Invalid employee ID.");
                    return;
                }

                if ("GET".equals(method)) {
                    getEmployeeById(exchange, admin, employeeId);
                    return;
                }

                if ("PUT".equals(method)) {
                    updateEmployee(exchange, admin, employeeId);
                    return;
                }

                sendMethodNotAllowed(exchange, "GET, PUT");
                return;
            }

            sendError(exchange, 404, "Endpoint not found.");

        } catch (IllegalAccessException e) {
            sendError(exchange, 403, e.getMessage());

        } catch (IllegalArgumentException e) {
            sendError(exchange, 400, e.getMessage());

        } catch (SQLException e) {
            e.printStackTrace();
            sendError(exchange, 500, "A database error occurred.");

        } catch (Exception e) {
            e.printStackTrace();
            sendError(exchange, 500, "An unexpected server error occurred.");
        }
    }

    // --------------------------------------------------
    // Build administrator from authenticated session
    // --------------------------------------------------

    private Employee createEmployeeFromSession(
            EmployeeSessionManager.Session session) {

        Employee admin = new Employee();

        admin.setEmployeeId(session.employeeId());
        admin.setUserName(session.username());
        admin.setPosition(session.position());

        return admin;
    }

    // --------------------------------------------------
    // GET /api/employees
    // --------------------------------------------------

    private void getAllEmployees(
            HttpExchange exchange,
            Employee admin) throws SQLException, IllegalAccessException, IOException {

        var employees = employeeService.getAllEmployees(admin);

        var response = employees.stream()
                .map(this::employeeToJson)
                .toList();

        sendJson(exchange, 200, response);
    }

    // --------------------------------------------------
    // GET /api/employees/{employeeId}
    // --------------------------------------------------

    private void getEmployeeById(
            HttpExchange exchange,
            Employee admin,
            long employeeId)
            throws SQLException, IllegalAccessException, IOException {

        Employee employee =
                employeeService.getEmployeeById(admin, employeeId);

        if (employee == null) {
            sendError(exchange, 404, "Employee not found.");
            return;
        }

        sendJson(exchange, 200, employeeToJson(employee));
    }

    // --------------------------------------------------
    // POST /api/employees
    // --------------------------------------------------

    private void addEmployee(
            HttpExchange exchange,
            Employee admin)
            throws SQLException, IllegalAccessException, IOException {

        Employee employee = readEmployee(exchange);

        String password = employee.getPasswordHash();

        if (password == null || password.isBlank()) {
            sendError(exchange, 400, "Password is required.");
            return;
        }

        if (password.length() < 8) {
            sendError(exchange, 400, "Password must contain at least 8 characters.");
            return;
        }

        employee.setPasswordHash(PasswordHasher.hashPassword(password));



        Employee createdEmployee =
                employeeService.addEmployee(admin, employee);

        if (createdEmployee == null) {
            sendError(exchange, 500, "Employee creation failed.");
            return;
        }

        sendJson(exchange, 201, employeeToJson(createdEmployee));
    }

    // --------------------------------------------------
    // PUT /api/employees/{employeeId}
    // --------------------------------------------------

    private void updateEmployee(
            HttpExchange exchange,
            Employee admin,
            long employeeId)
            throws SQLException, IllegalAccessException, IOException {

        Employee employee = readEmployee(exchange);

        // The URL is authoritative for the employee being updated.
        employee.setEmployeeId(employeeId);

        boolean updated =
                employeeService.updateEmployee(admin, employee);

        if (!updated) {
            sendError(exchange, 404, "Employee not found.");
            return;
        }

        sendJson(exchange, 200, Map.of(
                "message", "Employee updated successfully.",
                "employeeId", employeeId
        ));
    }

    // --------------------------------------------------
    // Read request body
    // --------------------------------------------------

    private Employee readEmployee(HttpExchange exchange)
            throws IOException {

        byte[] requestBody =
                exchange.getRequestBody().readAllBytes();

        if (requestBody.length == 0) {
            throw new IllegalArgumentException(
                    "Request body must not be empty."
            );
        }

        return objectMapper.readValue(requestBody, Employee.class);
    }

    // --------------------------------------------------
    // Employee JSON representation
    // --------------------------------------------------

    private Map<String, Object> employeeToJson(Employee employee) {

        Map<String, Object> json = new LinkedHashMap<>();

        json.put("employeeId", employee.getEmployeeId());
        json.put("firstName", employee.getFirstName());
        json.put("lastName", employee.getLastName());
        json.put("position", employee.getPosition());
        json.put("phone", employee.getPhone());
        json.put("email", employee.getEmail());
        json.put("employmentStatus", employee.getEmploymentStatus());
        json.put("userName", employee.getUserName());

        // Never include passwordHash in an API response.

        return json;
    }

    // --------------------------------------------------
    // HTTP response helpers
    // --------------------------------------------------

    private void sendJson(
            HttpExchange exchange,
            int statusCode,
            Object response) throws IOException {

        byte[] responseBody =
                objectMapper.writeValueAsBytes(response);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json; charset=UTF-8"
        );

        exchange.sendResponseHeaders(statusCode, responseBody.length);

        try (var output = exchange.getResponseBody()) {
            output.write(responseBody);
        }
    }

    private void sendError(
            HttpExchange exchange,
            int statusCode,
            String message) throws IOException {

        sendJson(exchange, statusCode, Map.of(
                "error", message == null ? "Request failed." : message
        ));
    }

    private void sendMethodNotAllowed(
            HttpExchange exchange,
            String allowedMethods) throws IOException {

        exchange.getResponseHeaders().set(
                "Allow",
                allowedMethods
        );

        sendError(exchange, 405, "Method not allowed.");
    }
}
