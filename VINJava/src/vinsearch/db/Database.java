package vinsearch.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class Database {
    private Database() {}

    public static Connection connect() throws SQLException {
        String url = System.getenv().getOrDefault(
                "VIN_DB_URL",
                "jdbc:postgresql://localhost:5433/VINdb"
        );

        String user = System.getenv().getOrDefault(
                "VIN_DB_USER", "admin"
        );

        String password = System.getenv("VIN_DB_PASSWORD");

        if (password == null) {
            throw new SQLException(
                    "Укажите VIN_DB_PASSWORD в настройках запуска."
            );
        }

        return DriverManager.getConnection(url, user, password);
    }
}