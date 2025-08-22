package com.milou.cli.cli;
import java.sql.*;
import java.util.*;
import java.util.logging.*;
import java.io.IOException;
import com.milou.cli.dao.UserDao;
import com.milou.cli.dao.EmailDao;
import com.milou.cli.util.Db;
import com.milou.cli.util.Utils;

import static com.milou.cli.dao.EmailDao.listSent;

public class Main {
    private static final Scanner scanner = new Scanner(System.in);
    private static final Logger LOGGER = Logger.getLogger("milou");
    static {
        try {
            LOGGER.setUseParentHandlers(false);
            FileHandler fh = new FileHandler("milou.log", 1024*1024, 5, true);
            fh.setFormatter(new SimpleFormatter());
            LOGGER.addHandler(fh);
            LOGGER.setLevel(Level.INFO);
        } catch (IOException e) {
            System.err.println("Failed to initialize logger: " + e.getMessage());
        }
    }
    public static void main(String[] args) {
        try {
            UserDao.ensureSchema();
            loopEntry();
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            Db.close();
        }
    }
    private static void loopEntry() throws Exception {
        while (true) {
            System.out.print("\n[L]ogin, [S]ign up: ");
            String c = scanner.nextLine().trim();
            if (c.equalsIgnoreCase("L") || c.equalsIgnoreCase("Login")) {
                Long userId = doLogin();
                if (userId != null) userSession(userId);
            } else if (c.equalsIgnoreCase("S") || c.equalsIgnoreCase("Sign up")) {
                doSignup();
            } else {
                System.out.println("Unknown command. Please enter L or S.");
            }
        }
    }

    private static Long doLogin() throws SQLException {
        return null;
    }

    private static void showUnreadSummary(long id) {
    }

    private static void doSignup() throws SQLException {
        while (true) {
            System.out.print("Name: ");
            String name = scanner.nextLine().trim();
            System.out.print("Email: ");
            String emailInput = scanner.nextLine().trim();
            String email = normalizeEmail(emailInput);
            System.out.print("Password: ");
            String password = scanner.nextLine();
            if (password.length() < 8) {
                System.out.println("Password must be at least 8 characters.");
                continue;
            }
            Long existing = UserDao.findIdByEmail(email);
            if (existing != null) {
                System.out.println("Email already taken. Please try another.");
                continue;
            }
            UserDao.createUser(name, email, Utils.sha256(password));
            System.out.println("\nYour new account is created.");
            System.out.println("Go ahead and login!");
            return;
        }
    }
    private static void userSession(long userId) throws Exception {
        while (true) {
            System.out.print("\n[S]end, [V]iew, [R]eply, [F]orward, [H]Search, [D]Delete, [O]Logout: ");
            String cmd = scanner.nextLine().trim();
            if (cmd.equalsIgnoreCase("S") || cmd.equalsIgnoreCase("Send")) {
                handleSend(userId);
            } else if (cmd.equalsIgnoreCase("V") || cmd.equalsIgnoreCase("View")) {
                handleView(userId);
            } else if (cmd.equalsIgnoreCase("R") || cmd.equalsIgnoreCase("Reply")) {
                handleReply(userId);
            } else if (cmd.equalsIgnoreCase("F") || cmd.equalsIgnoreCase("Forward")) {
                handleForward(userId);
            } else if (cmd.equalsIgnoreCase("H") || cmd.equalsIgnoreCase("Search")) {
                handleSearch(userId);
            } else if (cmd.equalsIgnoreCase("D") || cmd.equalsIgnoreCase("Delete")) {
                handleDelete(userId);
            } else if (cmd.equalsIgnoreCase("O") || cmd.equalsIgnoreCase("Logout")) {
                System.out.println("Logged out.");
                break;
            } else {
                System.out.println("Unknown command.");
            }
        }
    }
    private static void handleSend(long userId) throws SQLException {
        System.out.print("Recipient(s): ");
        String recLine = scanner.nextLine().trim();
        List<String> recipients = splitRecipients(recLine);
        System.out.print("Subject: ");
        String subject = scanner.nextLine();
        System.out.print("Body: ");
        String body = scanner.nextLine();
        List<Long> recipientIds = new ArrayList<>();
        List<String> createdPlaceholders = new ArrayList<>();
        for (String r : recipients) {
            String em = normalizeEmail(r);
            Long rid = UserDao.findIdByEmail(em);
            if (rid == null) {
                rid = UserDao.createPlaceholderIfMissing(em);
                createdPlaceholders.add(em);
                LOGGER.info("Created placeholder user for: " + em);
            }
            recipientIds.add(rid);
        }
        if (subject != null && subject.length() > 1000) {
            subject = subject.substring(0, 1000);
            System.out.println("(Note: subject was too long and was truncated to 1000 characters.)");
            LOGGER.warning("Subject truncated for user " + userId);
        }
        String code = uniqueCode();
        EmailDao.insertEmail(userId, code, subject, body, recipientIds);
        System.out.println("Successfully sent your email.");
        System.out.println("Code: " + code);
        if (!createdPlaceholders.isEmpty()) {
            System.out.println("Note: the following recipient accounts did not exist and were created as placeholders:");
            for (String e : createdPlaceholders) System.out.println("- " + e);
        }
    }
    private static void handleView(long userId) throws SQLException {
        System.out.print("[I]nbox, [A]ll emails, [U]nread emails, [S]ent emails, Read by [C]ode: ");
        String opt = scanner.nextLine().trim();
        if (opt.equalsIgnoreCase("I") || opt.equalsIgnoreCase("Inbox")) {
            listInbox(userId);
        } else if (opt.equalsIgnoreCase("A") || opt.equalsIgnoreCase("All")) {
            listAll(userId);
        } else if (opt.equalsIgnoreCase("U") || opt.equalsIgnoreCase("Unread")) {
            listUnread(userId);
        } else if (opt.equalsIgnoreCase("S") || opt.equalsIgnoreCase("Sent")) {
            listSent(userId);
        } else if (opt.equalsIgnoreCase("C") || opt.equalsIgnoreCase("Code")) {
            System.out.print("Code: ");
            String code = scanner.nextLine().trim();
            readByCode(userId, code);
        } else {
            System.out.println("Unknown option.");
        }
    }
    private static void handleReply(long userId) throws SQLException {
        System.out.print("Code: ");
        String code = scanner.nextLine().trim();
        Map<String,Object> orig = EmailDao.loadByCode(code);
        if (orig == null) { System.out.println("No such email."); return; }
        long senderId = (Long) orig.get("sender_id");
        @SuppressWarnings("unchecked")
        List<Long> recs = (List<Long>) orig.get("recipients");
        if (userId != senderId && !recs.contains(userId)) {
            System.out.println("You cannot reply to this email.");
            return;
    }
    System.out.print("Body: ");
    String body = scanner.nextLine();
    LinkedHashSet<Long> newRecs = new LinkedHashSet<>(recs);
    newRecs.add(senderId);
    newRecs.remove(userId);
    if (newRecs.isEmpty()) { System.out.println("No recipients for reply."); return; }
    String subj = "[Re] " + (String)orig.get("subject");
    String newCode = uniqueCode();
    EmailDao.insertEmail(userId, newCode, subj, body, new ArrayList<>(newRecs));
    System.out.println("Successfully sent your reply to email " + code + ".");
    System.out.println("Code: " + newCode);
    }
    private static void handleForward(long userId) throws SQLException {
        System.out.print("Code: ");
        String code = scanner.nextLine().trim();
        Map<String,Object> orig = EmailDao.loadByCode(code);
        if (orig == null) { System.out.println("No such email."); return; }
        long senderId = (Long) orig.get("sender_id");
        @SuppressWarnings("unchecked")
        List<Long> recs = (List<Long>) orig.get("recipients");
        if (userId != senderId && !recs.contains(userId)) {
            System.out.println("You cannot forward this email.");
            return;
        }
        System.out.print("Recipient(s): ");
        String rline = scanner.nextLine().trim();
        List<String> rlist = splitRecipients(rline);
        List<Long> recipientIds = new ArrayList<>();
        for (String r : rlist) {
            String em = normalizeEmail(r);
            Long rid = UserDao.findIdByEmail(em);
            if (rid == null) rid = UserDao.createPlaceholderIfMissing(em);
            recipientIds.add(rid);
        }
        String subj = "[Fw] " + (String)orig.get("subject");
        String body = (String)orig.get("body");
        String newCode = uniqueCode();
        EmailDao.insertEmail(userId, newCode, subj, body, recipientIds);
        System.out.println("Successfully forwarded your email.");
        System.out.println("Code: " + newCode);
    }
    private static void handleSearch(long userId) throws SQLException {
        System.out.print("Keyword to search (subject/body): ");
        String kw = scanner.nextLine().trim();
        if (kw.isEmpty()) { System.out.println("Empty keyword."); return; }
        List<Map<String,String>> results = EmailDao.searchEmails(userId, kw);
        System.out.println("\nSearch results:");
        for (Map<String,String> m : results) {
            String date = m.get("sent_at");
            String code = m.get("code");
            String from = m.get("sender");
            String subj = m.get("subject");
            if (subj == null) subj = "";
            if (subj.length() > 60) subj = subj.substring(0,57) + "...";
            System.out.println("+ " + date + " - " + from + " - " + subj + " (" + code + ")");
        }
    }
    private static void handleDelete(long userId) throws SQLException {
        System.out.print("Code: ");
        String code = scanner.nextLine().trim();
        boolean ok = EmailDao.deleteByCode(code, userId);
        if (ok) System.out.println("Email deleted.");
        else System.out.println("Cannot delete email (not found or not sender).");
    }
    private static void listInbox(long userId) throws SQLException {
        List<Map<String,String>> list = EmailDao.listInbox(userId);
        System.out.println("\nInbox:");
        System.out.println(String.format("%-12s %-6s %-8s %-20s %-50s", "Date", "Read", "Code", "From", "Subject"));
        for (Map<String,String> m : list) {
            String date = m.get("sent_at");
            String read = Boolean.parseBoolean(m.get("is_read")) ? "Yes" : "No";
            String code = m.get("code");
            String from = m.get("sender");
            String subject = m.get("subject");
            if (subject == null) subject = "";
            if (subject.length() > 50) subject = subject.substring(0, 47) + "...";
            System.out.println(String.format("%-12s %-6s %-8s %-20s %-50s", date.split("")[0], read, code, from, subject));
        }
    }
    private static void listAll(long userId) throws SQLException {
        List<Map<String,String>> list = EmailDao.listAllFor(userId);
        System.out.println("\nAll Emails (including sent and received):");
        System.out.println(String.format("%-12s %-6s %-8s %-25s %-50s", "Date", "Type", "Code", "Counterparty", "Subject"));
        for (Map<String,String> m : list) {
            boolean isSent = false;
            String idStr = m.get("id");
            String date = "";
            try {
                long eid = Long.parseLong(idStr);
                String sql = "SELECT sender_id, sent_at FROM emails WHERE id = ?";
                try (PreparedStatement ps = Db.getConnection().prepareStatement(sql)) {
                    ps.setLong(1, eid);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            long sid = rs.getLong("sender_id");
                            java.sql.Timestamp ts = rs.getTimestamp("sent_at");
                            date = String.valueOf(ts.toLocalDateTime().toLocalDate());
                            isSent = (sid == userId);
                        }
                    }
                }
            } catch (Exception ex) {
                LOGGER.warning("Failed to determine email meta: " + ex.getMessage());
            }
            String type = isSent ? "Sent" : "Inbox";
            String code = m.get("code");
            String cp = m.get("sender");
            String subject = m.get("subject");
            if (subject == null) subject = "";
            if (subject.length() > 50) subject = subject.substring(0, 47) + "...";
            System.out.println(String.format("%-12s %-6s %-8s %-25s %-50s", date, type, code, cp, subject));
        }
    }
    private static void listUnread(long userId) throws SQLException {
        List<Map<String,String>> list = EmailDao.listUnread(userId);
        System.out.println("\nUnread Emails:");
        for (Map<String,String> m : list) {
            System.out.println("+ " + m.get("sender") + " - " + m.get("subject") + " (" + m.get("code") + ")");
        }
    }
    private static void readByCode(long userId, String code) throws SQLException {
        Map<String,Object> m = EmailDao.loadByCode(code);
        if (m == null) { System.out.println("No such email."); return; }
        long senderId = (Long)m.get("sender_id");
        @SuppressWarnings("unchecked")
        List<Long> recs = (List<Long>) m.get("recipients");
        if (userId != senderId && !recs.contains(userId)) {
            System.out.println("You cannot read this email.");
            return;
        }
        System.out.println("\nCode: " + code);
        System.out.println("Recipient(s): " + m.get("recipients_emails"));
        System.out.println("Subject: " + m.get("subject"));
        java.sql.Timestamp t = (java.sql.Timestamp)m.get("sent_at");
        System.out.println("Date: " + t.toLocalDateTime().toLocalDate());
        System.out.println();
        System.out.println((String)m.get("body"));
        if (recs.contains(userId)) {
            String upd = "UPDATE recipients SET is_read = TRUE WHERE email_id = ? AND user_id = ?";
            try (PreparedStatement ps = Db.getConnection().prepareStatement(upd)) {
                ps.setLong(1, (Long) m.get("id"));
                ps.setLong(2, userId);
                ps.executeUpdate();
            }
        }
    }
    private static String normalizeEmail(String e) {
        if (!e.contains("@")) return e + "@milou.com";
        return e;
    }
    private static List<String> splitRecipients(String line) {
        String[] parts = line.split(",");
        List<String> out = new ArrayList<>();
        for (String p : parts) if (!p.trim().isEmpty()) out.add(p.trim());
        return out;
    }
    private static String uniqueCode() throws SQLException {
        String c;
        do {
            c = Utils.generateCode(6);
            Map<String,Object> m = EmailDao.loadByCode(c);
            if (m == null) return c;
        } while (true);
    }
}
