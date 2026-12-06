package com.app.bankingapi;

import java.sql.Connection;
import java.sql.SQLException;

import org.h2.api.Trigger;

public class AuditImmutabilityH2Trigger implements Trigger {

    @Override
    public void init(Connection connection, String schemaName, String triggerName,
            String tableName, boolean before, int type) {
        // No per-trigger initialization is needed.
    }

    @Override
    public void fire(Connection connection, Object[] oldRow, Object[] newRow) throws SQLException {
        throw new SQLException("Transaction audit records are immutable");
    }

    @Override
    public void close() {
    }

    @Override
    public void remove() {
    }
}
