package com.airline.dao;

import com.airline.model.Reservation;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReservationDAO {
    public long createReservation(Connection connection,
                                  Reservation reservation) throws SQLException {
        String sql = """
                INSERT INTO RESERVATION (
                    BOOKING_REFERENCE,
                    RESERVATION_DATE,
                    STATUS,
                    TOTAL_AMOUNT,
                    CREATED_BY
                )
                VALUES (?, ?, ?, ?, ?)
                """;
            try(PreparedStatement statement = connection.prepareStatement(sql,
                    new String[] {"RESERVATION_ID"}
                    )
            ){
                statement.setString(1, reservation.getBookingReference());
                statement.setTimestamp(2,
                        Timestamp.valueOf(reservation.getReservationDate()));
                statement.setString(3, reservation.getStatus().toUpperCase());
                statement.setBigDecimal(4, reservation.getTotalAmount());
                statement.setLong(5, reservation.getCreatedBy());
                long result = statement.executeUpdate();
                if (result == 0) {
                    throw new SQLException("Adding reservation did not affect any rows");
                }
                try(ResultSet resultSet = statement.getGeneratedKeys()){
                    if(resultSet.next()){
                        return resultSet.getLong(1);
                    }
                }
                throw new SQLException("Reservation added, but no Id returned");
            }
    }
    public boolean updateReservationStatusByReservationId(
            Connection connection, long reservation_id, String status)
    throws SQLException{
        String sql = """
                UPDATE RESERVATION
                SET STATUS = ?
                WHERE RESERVATION_ID = ?
                """;
        try(PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setString(1, status);
            statement.setLong(2, reservation_id);

            return statement.executeUpdate() > 0;
        }
    }
    public boolean updateReservationStatusByBookingReference(
            Connection connection, String booking_reference, String status)
            throws SQLException{
        String sql = """
                UPDATE RESERVATION
                SET STATUS = ?
                WHERE BOOKING_REFERENCE = ?
                """;
        try(PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setString(1, status);
            statement.setString(2, booking_reference);

            return statement.executeUpdate() > 0;
        }
    }

    public Reservation getReservationById(Connection connection, long id)
    throws SQLException {
        String sql = """
                SELECT
                    RESERVATION_ID,
                    BOOKING_REFERENCE,
                    RESERVATION_DATE,
                    STATUS,
                    TOTAL_AMOUNT,
                    CREATED_BY
                FROM RESERVATION
                WHERE RESERVATION_ID = ?
                """;
        try(PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setLong(1, id);
            try(ResultSet resultSet = statement.executeQuery()){
                if(resultSet.next()){
                    return mapResultSetToReservation(resultSet);
                }
                return null;
            }
        }
    }


    public Reservation getReservationByBookingReference(Connection connection,
                                                        String bookingReference)
            throws SQLException {
        String sql = """
                SELECT
                    RESERVATION_ID,
                    BOOKING_REFERENCE,
                    RESERVATION_DATE,
                    STATUS,
                    TOTAL_AMOUNT,
                    CREATED_BY
                FROM RESERVATION
                WHERE BOOKING_REFERENCE = ?
                """;
        try(PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setString(1, bookingReference);
            try(ResultSet resultSet = statement.executeQuery()){
                if(resultSet.next()){
                    return mapResultSetToReservation(resultSet);
                }
                return null;
            }
        }
    }

    public Map<Long, Reservation> getAllReservationsHash(Connection connection)
            throws SQLException{
        String sql = """
                SELECT
                    RESERVATION_ID,
                    BOOKING_REFERENCE,
                    RESERVATION_DATE,
                    STATUS,
                    TOTAL_AMOUNT,
                    CREATED_BY
                FROM RESERVATION
                """;
        Map<Long, Reservation> reservaitons = new HashMap<>();
        try(PreparedStatement statement = connection.prepareStatement(sql)){
            try(ResultSet resultSet = statement.executeQuery()){
                while(resultSet.next()) {
                    reservaitons.put(resultSet.getLong(
                            "RESERVATION_ID"), mapResultSetToReservation(resultSet)
                    );
                }
                return reservaitons;
            }
        }
    }



    public List<Reservation> getAllReservationsList(Connection connection)
            throws SQLException{
        String sql = """
                SELECT
                    RESERVATION_ID,
                    BOOKING_REFERENCE,
                    RESERVATION_DATE,
                    STATUS,
                    TOTAL_AMOUNT,
                    CREATED_BY
                FROM RESERVATION
                """;
        List<Reservation> reservaitons = new ArrayList<>();
        try(PreparedStatement statement = connection.prepareStatement(sql)){
            try(ResultSet resultSet = statement.executeQuery()){
                while(resultSet.next()) {
                    reservaitons.add(mapResultSetToReservation(resultSet)
                    );
                }
                return reservaitons;
            }
        }
    }

    public List<Reservation> getReservationsByCreatedBy(
            Connection connection,
            long accountId
    ) throws SQLException{
        String sql = """
                SELECT
                    RESERVATION_ID,
                    BOOKING_REFERENCE,
                    RESERVATION_DATE,
                    STATUS,
                    TOTAL_AMOUNT,
                    CREATED_BY
                FROM RESERVATION
                WHERE CREATED_BY = ?
                """;
        List<Reservation> reservaitons = new ArrayList<>();
        try(PreparedStatement statement = connection.prepareStatement(sql)){
                statement.setLong(1, accountId);
            try(ResultSet resultSet = statement.executeQuery()){
                while(resultSet.next()) {
                    reservaitons.add(mapResultSetToReservation(resultSet)
                    );
                }
                return reservaitons;
            }
        }
    }

    public Reservation getReservationByIdAndCreatedBy(
            Connection connection,
            long reservationId,
            long accountId
    ) throws SQLException{
        String sql = """
                SELECT
                    RESERVATION_ID,
                    BOOKING_REFERENCE,
                    RESERVATION_DATE,
                    STATUS,
                    TOTAL_AMOUNT,
                    CREATED_BY
                FROM RESERVATION
                WHERE CREATED_BY = ? AND RESERVATION_ID = ?
                """;
        try(PreparedStatement statement = connection.prepareStatement(sql)){
            statement.setLong(1, accountId);
            statement.setLong(2, reservationId);
            try(ResultSet resultSet = statement.executeQuery()){
                if(resultSet.next()) {
                    return (mapResultSetToReservation(resultSet)
                    );
                }
                return null;
            }
        }
    }

    public Reservation getReservationByIdForUpdate(
            Connection connection,
            long reservationId
    ) throws SQLException {

        String sql = """
        SELECT reservation_id, booking_reference, reservation_date,
               status, total_amount, created_by
        FROM reservation
        WHERE reservation_id = ?
        FOR UPDATE
        """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, reservationId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapResultSetToReservation(resultSet);
                }
                return null;
            }
        }
    }

    public Reservation getReservationByIdAndCreatedByForUpdate(
            Connection connection,
            long reservationId,
            long accountId
    ) throws SQLException {

        String sql = """
        SELECT reservation_id, booking_reference, reservation_date,
               status, total_amount, created_by
        FROM reservation
        WHERE reservation_id = ?
          AND created_by = ?
        FOR UPDATE
        """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, reservationId);
            statement.setLong(2, accountId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapResultSetToReservation(resultSet);
                }
                return null;
            }
        }
    }

    public boolean updateStatus(
            Connection connection,
            long reservationId,
            String newStatus
    ) throws SQLException {

        String sql = """
            UPDATE RESERVATION
            SET STATUS = ?
            WHERE RESERVATION_ID = ?
            """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, newStatus);
            statement.setLong(2, reservationId);

            return statement.executeUpdate() > 0;
        }
    }

    public void updateTotalAmount(
            Connection connection,
            long reservationId,
            long accountId,
            BigDecimal additionalFare
    ) throws SQLException {

        String sql = """
            UPDATE RESERVATION
            SET TOTAL_AMOUNT = TOTAL_AMOUNT + ?
            WHERE RESERVATION_ID = ?
              AND CREATED_BY = ?
            """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setBigDecimal(1, additionalFare);
            statement.setLong(2, reservationId);
            statement.setLong(3, accountId);

            int rowsUpdated = statement.executeUpdate();

            if (rowsUpdated != 1) {
                throw new SQLException(
                        "Could not update the reservation total."
                );
            }
        }
    }

    public void updateTotalAmount(
            Connection connection,
            long reservationId,
            BigDecimal additionalFare
    ) throws SQLException {

        String sql = """
            UPDATE RESERVATION
            SET TOTAL_AMOUNT = TOTAL_AMOUNT + ?
            WHERE RESERVATION_ID = ?
            """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setBigDecimal(1, additionalFare);
            statement.setLong(2, reservationId);

            int rowsUpdated = statement.executeUpdate();

            if (rowsUpdated != 1) {
                throw new SQLException(
                        "Could not update the reservation total."
                );
            }
        }
    }
    public void subtractTotalAmount(
            Connection connection,
            long reservationId,
            long accountId,
            BigDecimal amount
    ) throws SQLException {

        String sql = """
            UPDATE RESERVATION
            SET TOTAL_AMOUNT = TOTAL_AMOUNT - ?
            WHERE RESERVATION_ID = ?
              AND CREATED_BY = ?
              AND TOTAL_AMOUNT >= ?
            """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setBigDecimal(1, amount);
            statement.setLong(2, reservationId);
            statement.setLong(3, accountId);
            statement.setBigDecimal(4, amount);

            if (statement.executeUpdate() != 1) {
                throw new SQLException(
                        "Could not update the reservation total."
                );
            }
        }
    }

    public void subtractTotalAmount(
            Connection connection,
            long reservationId,
            BigDecimal amount
    ) throws SQLException {

        String sql = """
            UPDATE RESERVATION
            SET TOTAL_AMOUNT = TOTAL_AMOUNT - ?
            WHERE RESERVATION_ID = ?
              AND TOTAL_AMOUNT >= ?
            """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setBigDecimal(1, amount);
            statement.setLong(2, reservationId);
            statement.setBigDecimal(3, amount);

            if (statement.executeUpdate() != 1) {
                throw new SQLException(
                        "Could not update the reservation total."
                );
            }
        }
    }



    private Reservation mapResultSetToReservation(ResultSet resultSet) throws SQLException {
        return new Reservation(
                resultSet.getLong("RESERVATION_ID"),
                resultSet.getString("BOOKING_REFERENCE"),
                (resultSet.getTimestamp("RESERVATION_DATE")).toLocalDateTime(),
                resultSet.getString("STATUS"),
                resultSet.getBigDecimal("TOTAL_AMOUNT"),
                resultSet.getLong("CREATED_BY")
        );
    }
}
