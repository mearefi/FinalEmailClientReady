package com.milou.cli.dao;
import java.sql.*;
import com.milou.cli.util.Db;
import com.milou.cli.util.Utils;
import com.milou.cli.model.User;
public class UserDao {
    public static void ensureSchema() throws SQLException {
        String[] stmts = new String[] {
            "SET MODE MYSQL",
            "CREATE TABLE IF NOT EXISTS users (id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(100) NOT NULL, email VARCHAR(255) NOT NULL UNIQUE, password_hash VARCHAR(255) NOT NULL, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)",
            "CREATE TABLE IF NOT EXISTS emails (id BIGINT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(32) NOT NULL UNIQUE, sender_id BIGINT NOT NULL, subject CLOB, body CLOB, sent_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE ON UPDATE CASCADE)",
            "CREATE TABLE IF NOT EXISTS recipients (email_id BIGINT NOT NULL, user_id BIGINT NOT NULL, is_read BOOLEAN DEFAULT FALSE, PRIMARY KEY (email_id, user_id), FOREIGN KEY (email_id) REFERENCES emails(id) ON DELETE CASCADE ON UPDATE CASCADE, FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE ON UPDATE CASCADE)"
        };
        try (Statement s = Db.getConnection().createStatement()) {
            for (String st : stmts) s.execute(st);
        }
    }
    public static Long findIdByEmail(String email) throws SQLException {
        String sql = "SELECT id FROM users WHERE email = ?";
        try (PreparedStatement ps = Db.getConnection().prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getLong("id");
            }
        }
        return null;
    }
    public static User findByEmailAndHash(String email, String hash) throws SQLException {
        String sql = "SELECT id, name, email, password_hash FROM users WHERE email = ? AND password_hash = ?";
        try (PreparedStatement ps = Db.getConnection().prepareStatement(sql)) {
            ps.setString(1, email);
            ps.setString(2, hash);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new User(rs.getLong("id"), rs.getString("name"), rs.getString("email"), rs.getString("password_hash"));
                }
            }
        }
        return null;
    }
    public static long createUser(String name, String email, String hash) throws SQLException {
        String sql = "INSERT INTO users (name, email, password_hash) VALUES (?, ?, ?)";
        try (PreparedStatement ps = Db.getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name); ps.setString(2, email); ps.setString(3, hash);
            ps.executeUpdate();
            try (ResultSet g = ps.getGeneratedKeys()) {
                if (g.next()) return g.getLong(1);
            }
        }
        throw new SQLException("Failed to create user");
    }
    public static long createPlaceholderIfMissing(String email) throws SQLException {
        Long id = findIdByEmail(email);
        if (id != null) return id;
        String name = email.contains("@") ? email.split("@")[0] : email;
        String sql = "INSERT INTO users (name, email, password_hash) VALUES (?, ?, ?)";
        try (PreparedStatement ps = Db.getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name); ps.setString(2, email); ps.setString(3, Utils.sha256(java.util.UUID.randomUUID().toString()));
            ps.executeUpdate();
            try (ResultSet g = ps.getGeneratedKeys()) {
                if (g.next()) return g.getLong(1);
            }
        } catch (SQLException ex) {
            Long again = findIdByEmail(email);
            if (again != null) return again;
            throw ex;
        }
        throw new SQLException("Failed to create placeholder");
    }
}
