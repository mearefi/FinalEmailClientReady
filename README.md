FinalEmailClient — Milou-inspired CLI email simulator

Run:
  mvn package
  java -jar target/FinalEmailClient-1.0.0.jar

Features:
- Sign up / Login (accepts emails without @milou.com)
- Send (creates placeholder recipients automatically)
- View: Inbox, All, Unread, Sent, Read by Code
- Reply, Forward
- Search (subject/body) and Delete (only sender can delete)
- Logout
- H2 database (file) and rotating log milou.log

To run tests:
  mvn test
