package com.milou.cli.util;
import java.sql.*;
public class Db {
    private static final String URL = "jdbc:h2:./finalemaildb;AUTO_SERVER=FALSE";
    private static Connection conn;
    public static Connection getConnection() throws SQLException {
        if (conn == null || conn.isClosed()) {
            conn = DriverManager.getConnection(URL);
        }
        return conn;
    }
    public static void close() {
        try { if (conn != null && !conn.isClosed()) conn.close(); } catch (SQLException ignored) {}
    }
}
