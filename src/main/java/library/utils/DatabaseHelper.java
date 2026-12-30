package main.java.library.utils;

import java.sql.Connection;
import java.sql.SQLException;

public final class DatabaseHelper {
     /** Runs a write operation automically, committing changes or rolling them back. */
    public static boolean inTransaction(SqlOperation operation) {
        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);

            try {
                boolean changed = operation.execute(connection);
                if (changed) {
                    connection.commit();
                } else {
                    connection.rollback();
                }
                return changed;
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw new IllegalStateException("Database write transaction failed.", exception);
            } catch (RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not open or close the database transaction.", exception);
        }
    }

    private static void rollback(Connection connection, Throwable cause) {
        try {
            connection.rollback();
        } catch (SQLException rollbackException) {
            cause.addSuppressed(rollbackException);
        }
    }

    @FunctionalInterface
    public interface SqlOperation {
        boolean execute(Connection connection) throws SQLException;
    }
}
