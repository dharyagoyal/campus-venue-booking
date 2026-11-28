package com.campusbooking.service;

import com.campusbooking.exception.BookingException;
import com.campusbooking.exception.DataAccessException;
import com.campusbooking.util.DBConnection;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Shared transaction runner enforcing READ_COMMITTED isolation, rollback on failure,
 * and clear reporting of MySQL lock timeouts and deadlocks.
 */
final class TransactionHelper {

    @FunctionalInterface
    interface TransactionWork<T> {
        T execute(Connection conn) throws BookingException, DataAccessException;
    }

    private TransactionHelper() {
        // Utility class
    }

    static <T> T runInTransaction(TransactionWork<T> work) throws BookingException, DataAccessException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            conn.setAutoCommit(false);
            try {
                T result = work.execute(conn);
                conn.commit();
                return result;
            } catch (BookingException | DataAccessException | RuntimeException | Error ex) {
                rollbackQuietly(conn, ex);
                if (ex instanceof DataAccessException dae) {
                    throw enhanceLockErrorIfNeeded(dae);
                }
                throw ex;
            }
        } catch (SQLException e) {
            throw enhanceLockErrorIfNeeded(new DataAccessException("Transaction failed: " + e.getMessage(), e));
        }
    }

    private static void rollbackQuietly(Connection conn, Throwable original) {
        try {
            conn.rollback();
        } catch (SQLException rollbackEx) {
            original.addSuppressed(rollbackEx);
        }
    }

    private static DataAccessException enhanceLockErrorIfNeeded(DataAccessException dae) {
        Throwable cause = dae.getCause();
        while (cause != null) {
            if (cause instanceof SQLException sqlEx) {
                int code = sqlEx.getErrorCode();
                String state = sqlEx.getSQLState();
                if (code == 1205) {
                    return new DataAccessException(
                            "Database lock timeout while processing transaction. Please retry.", sqlEx);
                }
                if (code == 1213 || "40001".equals(state)) {
                    return new DataAccessException(
                            "Database deadlock detected while processing transaction. Please retry.", sqlEx);
                }
            }
            cause = cause.getCause();
        }
        return dae;
    }
}
