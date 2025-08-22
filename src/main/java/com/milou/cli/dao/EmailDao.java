package com.milou.cli.dao;
import java.sql.*;
import java.util.*;
import com.milou.cli.util.Db;
public class EmailDao {
    public static String insertEmail(long senderId, String code, String subject, String body, List<Long> recipientIds) throws SQLException {
        String sql = "INSERT INTO emails (code, sender_id, subject, body) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = Db.getConnection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, code);
            ps.setLong(2, senderId);
            ps.setString(3, subject);
            ps.setString(4, body);
            ps.executeUpdate();
            try (ResultSet g = ps.getGeneratedKeys()) {
                if (g.next()) {
                    long emailId = g.getLong(1);
                    String rsql = "INSERT INTO recipients (email_id, user_id, is_read) VALUES (?, ?, FALSE)";
                    try (PreparedStatement rps = Db.getConnection().prepareStatement(rsql)) {
                        for (Long rid : recipientIds) {
                            rps.setLong(1, emailId);
                            rps.setLong(2, rid);
                            rps.addBatch();
                        }
                        rps.executeBatch();
                    }
                    return code;
                }
            }
        }
        throw new SQLException("Failed to insert email");
    }
    public static Map<String,Object> loadByCode(String code) throws SQLException {
        String sql = "SELECT id, code, sender_id, subject, body, sent_at FROM emails WHERE code = ?";
        try (PreparedStatement ps = Db.getConnection().prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Map<String,Object> m = new HashMap<>();
                long id = rs.getLong("id");
                m.put("id", id);
                m.put("code", rs.getString("code"));
                m.put("sender_id", rs.getLong("sender_id"));
                m.put("subject", rs.getString("subject"));
                m.put("body", rs.getString("body"));
                m.put("sent_at", rs.getTimestamp("sent_at"));
                String rsql = "SELECT u.id, u.email FROM recipients r JOIN users u ON r.user_id = u.id WHERE r.email_id = ?";
                try (PreparedStatement rps = Db.getConnection().prepareStatement(rsql)) {
                    rps.setLong(1, id);
                    try (ResultSet rrs = rps.executeQuery()) {
                        List<Long> recIds = new ArrayList<>();
                        List<String> recEmails = new ArrayList<>();
                        while (rrs.next()) {
                            recIds.add(rrs.getLong("id"));
                            recEmails.add(rrs.getString("email"));
                        }
                        m.put("recipients", recIds);
                        m.put("recipients_emails", String.join(", ", recEmails));
                    }
                }
                return m;
            }
        }
    }
    public static List<Map<String,String>> listInbox(long userId) throws SQLException {
        String sql = "SELECT e.id, e.code, u.email AS sender, e.subject, r.is_read, e.sent_at FROM emails e JOIN users u ON e.sender_id = u.id JOIN recipients r ON r.email_id = e.id WHERE r.user_id = ? ORDER BY e.sent_at DESC";
        try (PreparedStatement ps = Db.getConnection().prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Map<String,String>> out = new ArrayList<>();
                while (rs.next()) {
                    Map<String,String> m = new HashMap<>();
                    m.put("id", String.valueOf(rs.getLong("id")));
                    m.put("code", rs.getString("code"));
                    m.put("sender", rs.getString("sender"));
                    m.put("subject", rs.getString("subject"));
                    m.put("is_read", String.valueOf(rs.getBoolean("is_read")));
                    m.put("sent_at", String.valueOf(rs.getTimestamp("sent_at")));
                    out.add(m);
                }
                return out;
            }
        }
    }
    public static List<Map<String,String>> listUnread(long userId) throws SQLException {
        String sql = "SELECT e.id, e.code, u.email AS sender, e.subject, r.is_read, e.sent_at FROM emails e JOIN users u ON e.sender_id = u.id JOIN recipients r ON r.email_id = e.id WHERE r.user_id = ? AND r.is_read = FALSE ORDER BY e.sent_at DESC";
        try (PreparedStatement ps = Db.getConnection().prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Map<String,String>> out = new ArrayList<>();
                while (rs.next()) {
                    Map<String,String> m = new HashMap<>();
                    m.put("id", String.valueOf(rs.getLong("id")));
                    m.put("code", rs.getString("code"));
                    m.put("sender", rs.getString("sender"));
                    m.put("subject", rs.getString("subject"));
                    m.put("is_read", String.valueOf(rs.getBoolean("is_read")));
                    m.put("sent_at", String.valueOf(rs.getTimestamp("sent_at")));
                    out.add(m);
                }
                return out;
            }
        }
    }
    public static List<Map<String,String>> listAllFor(long userId) throws SQLException {
        String sql = "SELECT DISTINCT e.id, e.code, u.email AS sender, e.subject, e.sent_at FROM emails e JOIN users u ON e.sender_id = u.id LEFT JOIN recipients r ON r.email_id = e.id WHERE r.user_id = ? OR e.sender_id = ? ORDER BY e.sent_at DESC";
        try (PreparedStatement ps = Db.getConnection().prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Map<String,String>> out = new ArrayList<>();
                while (rs.next()) {
                    Map<String,String> m = new HashMap<>();
                    m.put("id", String.valueOf(rs.getLong("id")));
                    m.put("code", rs.getString("code"));
                    m.put("sender", rs.getString("sender"));
                    m.put("subject", rs.getString("subject"));
                    m.put("sent_at", String.valueOf(rs.getTimestamp("sent_at")));
                    out.add(m);
                }
                return out;
            }
        }
    }
    public static List<Map<String,String>> listSent(long userId) throws SQLException {
        String sql = "SELECT e.id, e.code, e.subject, e.sent_at FROM emails e WHERE e.sender_id = ? ORDER BY e.sent_at DESC";
        try (PreparedStatement ps = Db.getConnection().prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Map<String,String>> out = new ArrayList<>();
                while (rs.next()) {
                    long eid = rs.getLong("id");
                    String code = rs.getString("code");
                    String subj = rs.getString("subject");
                    String rsql = "SELECT u.email FROM recipients r JOIN users u ON r.user_id = u.id WHERE r.email_id = ?";
                    try (PreparedStatement rps = Db.getConnection().prepareStatement(rsql)) {
                        rps.setLong(1, eid);
                        try (ResultSet rrs = rps.executeQuery()) {
                            List<String> recs = new ArrayList<>();
                            while (rrs.next()) recs.add(rrs.getString("email"));
                            Map<String,String> m = new HashMap<>();
                            m.put("recipients", String.join(", ", recs));
                            m.put("subject", subj);
                            m.put("code", code);
                            out.add(m);
                        }
                    }
                }
                return out;
            }
        }
    }
    public static boolean deleteByCode(String code, long userId) throws SQLException {
        String check = "SELECT id, sender_id FROM emails WHERE code = ?";
        try (PreparedStatement ps = Db.getConnection().prepareStatement(check)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return false;
                long id = rs.getLong("id");
                long sid = rs.getLong("sender_id");
                if (sid != userId) return false;
                String del = "DELETE FROM emails WHERE id = ?";
                try (PreparedStatement dps = Db.getConnection().prepareStatement(del)) {
                    dps.setLong(1, id);
                    dps.executeUpdate();
                    return true;
                }
            }
        }
    }
    public static List<Map<String,String>> searchEmails(long userId, String keyword) throws SQLException {
        String sql = "SELECT DISTINCT e.id, e.code, u.email AS sender, e.subject, e.sent_at FROM emails e JOIN users u ON e.sender_id = u.id LEFT JOIN recipients r ON r.email_id = e.id WHERE (r.user_id = ? OR e.sender_id = ?) AND (LOWER(e.subject) LIKE ? OR LOWER(e.body) LIKE ?) ORDER BY e.sent_at DESC";
        try (PreparedStatement ps = Db.getConnection().prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, userId);
            String kw = "%" + keyword.toLowerCase() + "%";
            ps.setString(3, kw);
            ps.setString(4, kw);
            try (ResultSet rs = ps.executeQuery()) {
                List<Map<String,String>> out = new ArrayList<>();
                while (rs.next()) {
                    Map<String,String> m = new HashMap<>();
                    m.put("id", String.valueOf(rs.getLong("id")));
                    m.put("code", rs.getString("code"));
                    m.put("sender", rs.getString("sender"));
                    m.put("subject", rs.getString("subject"));
                    m.put("sent_at", String.valueOf(rs.getTimestamp("sent_at")));
                    out.add(m);
                }
                return out;
            }
        }
    }
}
