package com.airline.service;

import com.airline.controller.EmployeeController;
import com.airline.dao.EmployeeDAO;
import com.airline.model.Employee;
import com.airline.util.connection.ConnectionProvider;
import com.airline.util.connection.DatabaseConnection;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class EmployeeManagementService {

    private final EmployeeDAO employeeDAO;
    private final ConnectionProvider connectionProvider;
    private final AuthorizationService authorizationService;

    public EmployeeManagementService(EmployeeDAO employeeDAO, ConnectionProvider connectionProvider) {
        this.employeeDAO = employeeDAO;
        this.connectionProvider = connectionProvider;
        this.authorizationService = new AuthorizationService();
    }

    public List<Employee> getAllEmployees(Employee admin) throws SQLException, IllegalAccessException {
        if (!authorizationService.isAdministrator(admin)) {
            throw new IllegalAccessException(
                    "Only administrators can view all employees"
            );
        }
        try (Connection connection = connectionProvider.getConnection()) {
            return new ArrayList<>(employeeDAO.getAllEmployeesMap(connection).values());
        }
    }


    public Employee addEmployee(Employee admin, Employee employee) throws SQLException, IllegalAccessException {
        if(!authorizationService.isAdministrator(admin)){
            throw new IllegalAccessException("Only admins can add employees");
        }
        validateEmployee(employee);
        if(employee.getPasswordHash() == null || employee.getPasswordHash().isBlank()){
            throw new IllegalArgumentException("PasswordHash generation encountered an error");
        }
        try(Connection connection = DatabaseConnection.getConnection()){
            employeeDAO.insertEmployee(connection, employee);
            return employeeDAO.findById(connection, employee.getEmployeeId());
        }
    }

    public boolean updateEmployee(Employee admin, Employee employee) throws IllegalAccessException, SQLException {
        if(!authorizationService.isAdministrator(admin)){
            throw new IllegalAccessException("Only admins can add employees");
        }
        validateEmployee(employee);
        try(Connection connection = DatabaseConnection.getConnection()){
            return employeeDAO.updateEmployee(connection, employee);
        }
    }

    public Employee getEmployeeById(Employee admin, long employeeId) throws IllegalAccessException, SQLException {
        if(!authorizationService.isAdministrator(admin)){
            throw new IllegalAccessException("Only admins can see employees' information");
        }
        try(Connection connection = DatabaseConnection.getConnection()){
            return employeeDAO.findById(connection, employeeId);
        }
    }


    public void validateEmployee(Employee employee){
        if(employee.getEmployeeId() < 1){
            throw new IllegalArgumentException("ID must be positive");
        }
        if(employee.getFirstName() == null || employee.getFirstName().isBlank()){
            throw new IllegalArgumentException("Employee First name must not be empty");
        }
        if(employee.getLastName() == null || employee.getLastName().isBlank()){
            throw new IllegalArgumentException("Employee last name must not be empty");
        }
        if(employee.getPosition() == null || employee.getPosition().isBlank()){
            throw new IllegalArgumentException("Employee Position must not be empty");
        }
        if(employee.getPhone() == null || employee.getPhone().isBlank()){
            throw new IllegalArgumentException("Employee's phone number should be provided");
        }
        if(employee.getEmail() == null || employee.getEmail().isBlank()){
            throw new IllegalArgumentException("Employee email must not be empty");
        }
        if(employee.getEmploymentStatus() == null || employee.getEmploymentStatus().isBlank()){
            throw new IllegalArgumentException("Emplyee's employement status must not be empty");
        }
        if(employee.getUserName() == null || employee.getUserName().isBlank()){
            throw new IllegalArgumentException("Employee's userName must not be empty");
        }

        if(!employee.getEmploymentStatus().equals("ACTIVE") &&
                !employee.getEmploymentStatus().equals("INACTIVE")
        && !employee.getEmploymentStatus().equals("TERMINATED")){
            throw new IllegalArgumentException("Employement status should be in ACTIVE, INACTIVE, TERMINATED");
        }
        if (!employee.getPosition().equals("ADMINISTRATOR") &&
                !employee.getPosition().equals("RESERVATION_AGENT") &&
                !employee.getPosition().equals("AIRPORT_STAFF")
        ) {
            throw new IllegalArgumentException("Employee position should be either " +
                    "ADMINISTRATOR, RESERVATION_AGENT, or AIRPORT_STAFF");

        }
    }


}