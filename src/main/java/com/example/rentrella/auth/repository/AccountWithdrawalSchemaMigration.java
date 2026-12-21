package com.example.rentrella.auth.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.Locale;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class AccountWithdrawalSchemaMigration implements ApplicationRunner {

    private final DataSource dataSource;

    @Override
    public void run(ApplicationArguments args) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            String database = connection.getMetaData().getDatabaseProductName();
            if (!"MySQL".equals(database) && !"MariaDB".equals(database) && !"H2".equals(database)) return;

            // Hibernate's schema update does not reliably relax existing NOT NULL constraints.
            makeNullable(connection, "inquiries", "user_user_id");
            makeNullable(connection, "umbrella_loss_reports", "reporter_user_id");
            makeNullable(connection, "umbrella_loss_reports", "rental_id");
        }
    }

    private void makeNullable(Connection connection, String table, String column) throws SQLException {
        DatabaseMetaData metadata = connection.getMetaData();
        String tableName = metadata.storesUpperCaseIdentifiers() ? table.toUpperCase(Locale.ROOT) : table;
        String columnName = metadata.storesUpperCaseIdentifiers() ? column.toUpperCase(Locale.ROOT) : column;
        boolean required;
        try (var columns = metadata.getColumns(connection.getCatalog(), connection.getSchema(), tableName, columnName)) {
            if (!columns.next()) {
                throw new SQLException("Missing withdrawal schema column: " + table + "." + column);
            }
            int nullable = columns.getInt("NULLABLE");
            if (nullable == DatabaseMetaData.columnNullableUnknown) {
                throw new SQLException("Unknown nullability: " + table + "." + column);
            }
            required = nullable == DatabaseMetaData.columnNoNulls;
        }
        if (required) {
            try (var statement = connection.createStatement()) {
                statement.executeUpdate("ALTER TABLE " + table + " MODIFY COLUMN " + column + " BIGINT NULL");
            }
        }
    }
}
