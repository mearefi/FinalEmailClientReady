package com.milou.cli.model;
import java.sql.Timestamp;
public class Email {
    public long id;
    public String code;
    public long senderId;
    public String subject;
    public String body;
    public Timestamp sentAt;
    public Email(long id, String code, long senderId, String subject, String body, Timestamp sentAt) {
        this.id = id; this.code = code; this.senderId = senderId; this.subject = subject; this.body = body; this.sentAt = sentAt;
    }
}
