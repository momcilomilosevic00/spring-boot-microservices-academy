package com.academy.order.idempotency;
import org.postgresql.util.PSQLException;
public final class DatabaseErrors {
    private DatabaseErrors() {}
    public static boolean unique(Throwable ex, String constraint) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof PSQLException pg
                    && "23505".equals(pg.getSQLState())
                    && pg.getServerErrorMessage() != null
                    && constraint.equals(pg.getServerErrorMessage().getConstraint()))
                return true;
        }
        return false;
    }
}
