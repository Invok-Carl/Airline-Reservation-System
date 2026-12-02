package com.airline;

import com.airline.dao.EmployeeDAO;
import com.airline.model.Employee;
import com.airline.util.connection.DatabaseConnection;
import com.airline.util.security.PasswordHasher;

import java.sql.Connection;
import java.sql.SQLException;

public class Main {
    public static void main(String[] args) throws SQLException {
        EmployeeDAO employeeDAO = new EmployeeDAO();
        String hashedPass = PasswordHasher.hashPassword("Google#221");
        Employee employee = new Employee(
                1234567,
                "Ghalib",
                "Ahmad",
                "ADMINISTRATOR",
                "07007574133",
                "ghalibahmad@123.com",
                "ACTIVE",
                "ghalibahmad001",
                hashedPass
        );
        try(Connection connection = DatabaseConnection.getConnection()){
            employeeDAO.insertEmployee(connection, employee);
        }

    }

}
