import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import java.io.*;
import java.awt.GraphicsEnvironment;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Main {
    private static final int PORT = 8080;
    private static final String DB_URL = "jdbc:sqlite:students.db";

    public static void main(String[] args) {
        // Initialize Database
        try {
            initDatabase();
            System.out.println("Database initialized successfully.");
        } catch (SQLException e) {
            System.err.println("Failed to initialize database: " + e.getMessage());
            e.printStackTrace();
            return;
        }

        // Start HTTP Server
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
            
            // API Routes
            server.createContext("/api/auth/signup", new ServletAdapter(new SignupHandler()));
            server.createContext("/api/auth/login", new ServletAdapter(new LoginHandler()));
            server.createContext("/api/students", new ServletAdapter(new StudentsHandler()));
            server.createContext("/api/attendance", new ServletAdapter(new AttendanceHandler()));
            server.createContext("/api/assignments", new ServletAdapter(new AssignmentsHandler()));
            server.createContext("/api/submissions", new ServletAdapter(new SubmissionsHandler()));
            server.createContext("/api/assessments", new ServletAdapter(new AssessmentsHandler()));
            server.createContext("/api/grades", new ServletAdapter(new GradesHandler()));
            server.createContext("/api/performance", new ServletAdapter(new PerformanceHandler()));
            
            // Static files routing (serves frontend)
            server.createContext("/", new ServletAdapter(new StaticFileHandler()));

            server.setExecutor(null); // default executor
            server.start();
            System.out.println("Server started on http://localhost:" + PORT);

            // Start Swing GUI
            if (!GraphicsEnvironment.isHeadless()) {
                System.out.println("Starting Java Swing desktop application...");
                javax.swing.SwingUtilities.invokeLater(() -> SwingApp.launch());
            } else {
                System.out.println("Headless environment detected. Swing GUI skipped.");
            }
        } catch (IOException e) {
            System.err.println("Failed to start server: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // Connect to the SQLite Database
    static Connection getConnection() throws SQLException {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            System.err.println("SQLite JDBC Driver not found in classpath: " + e.getMessage());
        }
        return DriverManager.getConnection(DB_URL);
    }

    // Initialize Database tables and populate with mock data if empty
    private static void initDatabase() throws SQLException {
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            // Enable foreign keys
            stmt.execute("PRAGMA foreign_keys = ON;");

            // Users Table
            stmt.execute("CREATE TABLE IF NOT EXISTS users (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "username TEXT UNIQUE NOT NULL," +
                    "password_hash TEXT NOT NULL," +
                    "role TEXT NOT NULL" +
                    ");");

            // Students Table
            stmt.execute("CREATE TABLE IF NOT EXISTS students (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "name TEXT NOT NULL," +
                    "email TEXT UNIQUE NOT NULL," +
                    "enrollment_date TEXT NOT NULL" +
                    ");");

            // Attendance Table
            stmt.execute("CREATE TABLE IF NOT EXISTS attendance (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "student_id INTEGER NOT NULL," +
                    "date TEXT NOT NULL," +
                    "status TEXT NOT NULL CHECK(status IN ('Present', 'Absent', 'Late'))," +
                    "FOREIGN KEY(student_id) REFERENCES students(id) ON DELETE CASCADE," +
                    "UNIQUE(student_id, date)" +
                    ");");

            // Assignments Table
            stmt.execute("CREATE TABLE IF NOT EXISTS assignments (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "title TEXT NOT NULL," +
                    "due_date TEXT NOT NULL," +
                    "max_points INTEGER NOT NULL" +
                    ");");

            // Submissions Table
            stmt.execute("CREATE TABLE IF NOT EXISTS submissions (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "student_id INTEGER NOT NULL," +
                    "assignment_id INTEGER NOT NULL," +
                    "score INTEGER NOT NULL," +
                    "submission_date TEXT NOT NULL," +
                    "FOREIGN KEY(student_id) REFERENCES students(id) ON DELETE CASCADE," +
                    "FOREIGN KEY(assignment_id) REFERENCES assignments(id) ON DELETE CASCADE," +
                    "UNIQUE(student_id, assignment_id)" +
                    ");");

            // Assessments Table
            stmt.execute("CREATE TABLE IF NOT EXISTS assessments (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "title TEXT NOT NULL," +
                    "date TEXT NOT NULL," +
                    "max_points INTEGER NOT NULL" +
                    ");");

            // Grades Table
            stmt.execute("CREATE TABLE IF NOT EXISTS grades (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "student_id INTEGER NOT NULL," +
                    "assessment_id INTEGER NOT NULL," +
                    "score INTEGER NOT NULL," +
                    "FOREIGN KEY(student_id) REFERENCES students(id) ON DELETE CASCADE," +
                    "FOREIGN KEY(assessment_id) REFERENCES assessments(id) ON DELETE CASCADE," +
                    "UNIQUE(student_id, assessment_id)" +
                    ");");

            // Populate mock data if no users exist
            ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM users;");
            if (rs.next() && rs.getInt(1) == 0) {
                // Add default admin user (password: admin123)
                String adminHash = hashPassword("admin123");
                stmt.execute("INSERT INTO users (username, password_hash, role) VALUES ('admin', '" + adminHash + "', 'ADMIN');");
                
                // Add demo teacher user (password: teacher123)
                String teacherHash = hashPassword("teacher123");
                stmt.execute("INSERT INTO users (username, password_hash, role) VALUES ('teacher', '" + teacherHash + "', 'TEACHER');");

                System.out.println("Default users created: admin/admin123 and teacher/teacher123");

                // Insert 5 mock students
                stmt.execute("INSERT INTO students (name, email, enrollment_date) VALUES ('Alice Smith', 'alice@edu.com', '2026-01-15');");
                stmt.execute("INSERT INTO students (name, email, enrollment_date) VALUES ('Bob Johnson', 'bob@edu.com', '2026-01-15');");
                stmt.execute("INSERT INTO students (name, email, enrollment_date) VALUES ('Charlie Brown', 'charlie@edu.com', '2026-01-16');");
                stmt.execute("INSERT INTO students (name, email, enrollment_date) VALUES ('Diana Prince', 'diana@edu.com', '2026-01-18');");
                stmt.execute("INSERT INTO students (name, email, enrollment_date) VALUES ('Evan Wright', 'evan@edu.com', '2026-02-01');");

                // Insert mock attendance for past 5 days
                LocalDate today = LocalDate.now();
                String[] statuses = {"Present", "Present", "Present", "Absent", "Late"};
                Random random = new Random();
                for (int i = 1; i <= 5; i++) {
                    for (int d = 0; d < 5; d++) {
                        String dateStr = today.minusDays(d).toString();
                        String status = statuses[random.nextInt(statuses.length)];
                        stmt.execute("INSERT OR IGNORE INTO attendance (student_id, date, status) VALUES (" + i + ", '" + dateStr + "', '" + status + "');");
                    }
                }

                // Insert mock assignments
                stmt.execute("INSERT INTO assignments (title, due_date, max_points) VALUES ('Database Schema Design', '2026-05-10', 100);");
                stmt.execute("INSERT INTO assignments (title, due_date, max_points) VALUES ('Java HttpServer Development', '2026-05-20', 100);");
                stmt.execute("INSERT INTO assignments (title, due_date, max_points) VALUES ('Algorithms & Complexity Assignment', '2026-06-05', 50);");

                // Insert mock submissions
                // Student 1 (Alice)
                stmt.execute("INSERT INTO submissions (student_id, assignment_id, score, submission_date) VALUES (1, 1, 95, '2026-05-09');");
                stmt.execute("INSERT INTO submissions (student_id, assignment_id, score, submission_date) VALUES (1, 2, 98, '2026-05-19');");
                // Student 2 (Bob)
                stmt.execute("INSERT INTO submissions (student_id, assignment_id, score, submission_date) VALUES (2, 1, 80, '2026-05-10');");
                stmt.execute("INSERT INTO submissions (student_id, assignment_id, score, submission_date) VALUES (2, 2, 75, '2026-05-20');");
                // Student 3 (Charlie)
                stmt.execute("INSERT INTO submissions (student_id, assignment_id, score, submission_date) VALUES (3, 1, 88, '2026-05-10');");
                stmt.execute("INSERT INTO submissions (student_id, assignment_id, score, submission_date) VALUES (3, 2, 85, '2026-05-20');");
                // Student 4 (Diana)
                stmt.execute("INSERT INTO submissions (student_id, assignment_id, score, submission_date) VALUES (4, 1, 92, '2026-05-08');");
                stmt.execute("INSERT INTO submissions (student_id, assignment_id, score, submission_date) VALUES (4, 2, 90, '2026-05-18');");
                // Student 5 (Evan)
                stmt.execute("INSERT INTO submissions (student_id, assignment_id, score, submission_date) VALUES (5, 1, 60, '2026-05-11');");
                // Assignment 3 is not due yet, no submissions.

                // Insert mock assessments
                stmt.execute("INSERT INTO assessments (title, date, max_points) VALUES ('Midterm Exam', '2026-04-15', 100);");
                stmt.execute("INSERT INTO assessments (title, date, max_points) VALUES ('SQL and RDBMS Quiz', '2026-05-05', 20);");

                // Insert mock grades
                // Midterm
                stmt.execute("INSERT INTO grades (student_id, assessment_id, score) VALUES (1, 1, 92);");
                stmt.execute("INSERT INTO grades (student_id, assessment_id, score) VALUES (2, 1, 78);");
                stmt.execute("INSERT INTO grades (student_id, assessment_id, score) VALUES (3, 1, 85);");
                stmt.execute("INSERT INTO grades (student_id, assessment_id, score) VALUES (4, 1, 95);");
                stmt.execute("INSERT INTO grades (student_id, assessment_id, score) VALUES (5, 1, 55);");
                // Quiz
                stmt.execute("INSERT INTO grades (student_id, assessment_id, score) VALUES (1, 2, 19);");
                stmt.execute("INSERT INTO grades (student_id, assessment_id, score) VALUES (2, 2, 15);");
                stmt.execute("INSERT INTO grades (student_id, assessment_id, score) VALUES (3, 2, 16);");
                stmt.execute("INSERT INTO grades (student_id, assessment_id, score) VALUES (4, 2, 20);");
                stmt.execute("INSERT INTO grades (student_id, assessment_id, score) VALUES (5, 2, 11);");

                System.out.println("Mock data inserted successfully.");
            }
        }
    }

    // Password Hashing (SHA-256)
    static String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(password.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }

    // Helper to send HTTP responses
    private static void sendResponse(HttpServletResponse response, int statusCode, String responseText, String contentType) throws IOException {
        byte[] bytes = responseText.getBytes(StandardCharsets.UTF_8);
        response.setContentType(contentType);
        response.setStatus(statusCode);
        try (OutputStream os = response.getOutputStream()) {
            os.write(bytes);
        }
    }

    // Helper to parse JSON body into Map
    private static Map<String, String> parseJson(String json) {
        Map<String, String> map = new HashMap<>();
        if (json == null || json.trim().isEmpty()) return map;
        json = json.trim();
        if (json.startsWith("{")) json = json.substring(1);
        if (json.endsWith("}")) json = json.substring(0, json.length() - 1);

        // Matches: "key" : "value" OR "key" : value (numbers/booleans)
        Pattern pattern = Pattern.compile("\"([^\"]+)\"\\s*:\\s*(?:\"([^\"]*)\"|([^,{}]+))");
        Matcher matcher = pattern.matcher(json);
        while (matcher.find()) {
            String key = matcher.group(1);
            String value = matcher.group(2) != null ? matcher.group(2) : matcher.group(3).trim();
            // Clean up surrounding quotes from values if parsed as group 3 but has some quotes
            if (value.startsWith("\"") && value.endsWith("\"")) {
                value = value.substring(1, value.length() - 1);
            }
            map.put(key, value);
        }
        return map;
    }

    // Helper to parse query parameters (e.g. ?id=5)
    private static Map<String, String> parseQueryParams(String query) {
        Map<String, String> map = new HashMap<>();
        if (query == null || query.isEmpty()) return map;
        String[] pairs = query.split("&");
        for (String pair : pairs) {
            int idx = pair.indexOf("=");
            try {
                String key = URLDecoder.decode(idx > 0 ? pair.substring(0, idx) : pair, "UTF-8");
                String value = URLDecoder.decode(idx > 0 && pair.length() > idx + 1 ? pair.substring(idx + 1) : "", "UTF-8");
                map.put(key, value);
            } catch (UnsupportedEncodingException e) {
                // Ignore encoding errors
            }
        }
        return map;
    }

    // Read full request body as string
    private static String readBody(HttpServletRequest request) throws IOException {
        try (InputStream is = request.getInputStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        }
    }

    // ----------------------------------------------------
    // HTTP HANDLERS IMPLEMENTATION
    // ----------------------------------------------------

    // 1. Static File Handler (Serves web assets)
    static class StaticFileHandler extends HttpServlet {
        @Override
        protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
            String path = req.getRequestURI();
            if (path.equals("/")) {
                path = "/index.html";
            }
            
            // Clean up double slashes or parent directory traversals
            path = path.replace("..", "");
            File file = new File("web" + path);
            if (!file.exists() || file.isDirectory()) {
                sendResponse(resp, 404, "File not found", "text/plain");
                return;
            }

            String contentType = "text/plain";
            if (path.endsWith(".html")) contentType = "text/html";
            else if (path.endsWith(".css")) contentType = "text/css";
            else if (path.endsWith(".js")) contentType = "application/javascript";
            
            byte[] bytes = Files.readAllBytes(file.toPath());
            resp.setContentType(contentType);
            try (OutputStream os = resp.getOutputStream()) {
                os.write(bytes);
            }
        }
    }

    // 2. Signup Handler
    static class SignupHandler extends HttpServlet {
        @Override
        protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
            if (!"POST".equalsIgnoreCase(req.getMethod())) {
                sendResponse(resp, 405, "{\"error\":\"Method not allowed\"}", "application/json");
                return;
            }

            try {
                String body = readBody(req);
                Map<String, String> data = parseJson(body);
                String username = data.get("username");
                String password = data.get("password");
                String role = data.getOrDefault("role", "TEACHER");

                if (username == null || password == null || username.trim().isEmpty() || password.trim().isEmpty()) {
                    sendResponse(resp, 400, "{\"error\":\"Missing username or password\"}", "application/json");
                    return;
                }

                String passwordHash = hashPassword(password);
                try (Connection conn = getConnection();
                     PreparedStatement pstmt = conn.prepareStatement("INSERT INTO users (username, password_hash, role) VALUES (?, ?, ?);")) {
                    pstmt.setString(1, username.trim());
                    pstmt.setString(2, passwordHash);
                    pstmt.setString(3, role.trim());
                    pstmt.executeUpdate();
                    
                    sendResponse(resp, 200, "{\"success\":true,\"message\":\"User created successfully\"}", "application/json");
                } catch (SQLException e) {
                    if (e.getMessage().contains("UNIQUE")) {
                        sendResponse(resp, 400, "{\"error\":\"Username already exists\"}", "application/json");
                    } else {
                        sendResponse(resp, 500, "{\"error\":\"Database error: " + e.getMessage() + "\"}", "application/json");
                    }
                }
            } catch (Exception e) {
                sendResponse(resp, 500, "{\"error\":\"Server error: " + e.getMessage() + "\"}", "application/json");
            }
        }
    }

    // 3. Login Handler
    static class LoginHandler extends HttpServlet {
        @Override
        protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
            if (!"POST".equalsIgnoreCase(req.getMethod())) {
                sendResponse(resp, 405, "{\"error\":\"Method not allowed\"}", "application/json");
                return;
            }

            try {
                String body = readBody(req);
                Map<String, String> data = parseJson(body);
                String username = data.get("username");
                String password = data.get("password");

                if (username == null || password == null) {
                    sendResponse(resp, 400, "{\"error\":\"Missing username or password\"}", "application/json");
                    return;
                }

                String passwordHash = hashPassword(password);
                try (Connection conn = getConnection();
                     PreparedStatement pstmt = conn.prepareStatement("SELECT role FROM users WHERE username = ? AND password_hash = ?;")) {
                    pstmt.setString(1, username.trim());
                    pstmt.setString(2, passwordHash);
                    try (ResultSet rs = pstmt.executeQuery()) {
                        if (rs.next()) {
                            String role = rs.getString("role");
                            // Return a mock token containing the username and role
                            String token = Base64.getEncoder().encodeToString((username + ":" + role).getBytes());
                            sendResponse(resp, 200, "{\"success\":true,\"token\":\"" + token + "\",\"username\":\"" + username + "\",\"role\":\"" + role + "\"}", "application/json");
                        } else {
                            sendResponse(resp, 401, "{\"error\":\"Invalid username or password\"}", "application/json");
                        }
                    }
                }
            } catch (Exception e) {
                sendResponse(resp, 500, "{\"error\":\"Server error: " + e.getMessage() + "\"}", "application/json");
            }
        }
    }

    // 4. Students Handler (CRUD)
    static class StudentsHandler extends HttpServlet {
        @Override
        protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
            String method = req.getMethod();
            
            try (Connection conn = getConnection()) {
                if ("GET".equalsIgnoreCase(method)) {
                    List<String> list = new ArrayList<>();
                    try (Statement stmt = conn.createStatement();
                         ResultSet rs = stmt.executeQuery("SELECT * FROM students ORDER BY id DESC;")) {
                        while (rs.next()) {
                            list.add(String.format("{\"id\":%d,\"name\":\"%s\",\"email\":\"%s\",\"enrollment_date\":\"%s\"}",
                                    rs.getInt("id"),
                                    rs.getString("name"),
                                    rs.getString("email"),
                                    rs.getString("enrollment_date")));
                        }
                    }
                    sendResponse(resp, 200, "[" + String.join(",", list) + "]", "application/json");
                    
                } else if ("POST".equalsIgnoreCase(method)) {
                    String body = readBody(req);
                    Map<String, String> data = parseJson(body);
                    String name = data.get("name");
                    String email = data.get("email");
                    String enrollDate = data.getOrDefault("enrollment_date", LocalDate.now().toString());

                    if (name == null || email == null) {
                        sendResponse(resp, 400, "{\"error\":\"Name and email are required\"}", "application/json");
                        return;
                    }

                    try (PreparedStatement pstmt = conn.prepareStatement("INSERT INTO students (name, email, enrollment_date) VALUES (?, ?, ?);", Statement.RETURN_GENERATED_KEYS)) {
                        pstmt.setString(1, name);
                        pstmt.setString(2, email);
                        pstmt.setString(3, enrollDate);
                        pstmt.executeUpdate();
                        try (ResultSet rs = pstmt.getGeneratedKeys()) {
                            int newId = 0;
                            if (rs.next()) newId = rs.getInt(1);
                            sendResponse(resp, 200, String.format("{\"success\":true,\"id\":%d,\"message\":\"Student added successfully\"}", newId), "application/json");
                        }
                    } catch (SQLException e) {
                        if (e.getMessage().contains("UNIQUE")) {
                            sendResponse(resp, 400, "{\"error\":\"Email already registered\"}", "application/json");
                        } else {
                            throw e;
                        }
                    }
                    
                } else if ("PUT".equalsIgnoreCase(method)) {
                    Map<String, String> queryParams = parseQueryParams(req.getQueryString());
                    String idStr = queryParams.get("id");
                    if (idStr == null) {
                        sendResponse(resp, 400, "{\"error\":\"Student ID parameter required\"}", "application/json");
                        return;
                    }
                    int id = Integer.parseInt(idStr);
                    String body = readBody(req);
                    Map<String, String> data = parseJson(body);
                    String name = data.get("name");
                    String email = data.get("email");

                    if (name == null || email == null) {
                        sendResponse(resp, 400, "{\"error\":\"Name and email are required for update\"}", "application/json");
                        return;
                    }

                    try (PreparedStatement pstmt = conn.prepareStatement("UPDATE students SET name = ?, email = ? WHERE id = ?;")) {
                        pstmt.setString(1, name);
                        pstmt.setString(2, email);
                        pstmt.setInt(3, id);
                        int updated = pstmt.executeUpdate();
                        if (updated > 0) {
                            sendResponse(resp, 200, "{\"success\":true,\"message\":\"Student updated successfully\"}", "application/json");
                        } else {
                            sendResponse(resp, 404, "{\"error\":\"Student not found\"}", "application/json");
                        }
                    }
                    
                } else if ("DELETE".equalsIgnoreCase(method)) {
                    Map<String, String> queryParams = parseQueryParams(req.getQueryString());
                    String idStr = queryParams.get("id");
                    if (idStr == null) {
                        sendResponse(resp, 400, "{\"error\":\"Student ID parameter required\"}", "application/json");
                        return;
                    }
                    int id = Integer.parseInt(idStr);
                    try (PreparedStatement pstmt = conn.prepareStatement("DELETE FROM students WHERE id = ?;")) {
                        pstmt.setInt(1, id);
                        int deleted = pstmt.executeUpdate();
                        if (deleted > 0) {
                            sendResponse(resp, 200, "{\"success\":true,\"message\":\"Student deleted successfully\"}", "application/json");
                        } else {
                            sendResponse(resp, 404, "{\"error\":\"Student not found\"}", "application/json");
                        }
                    }
                } else {
                    sendResponse(resp, 405, "{\"error\":\"Method not allowed\"}", "application/json");
                }
            } catch (Exception e) {
                sendResponse(resp, 500, "{\"error\":\"Server error: " + e.getMessage() + "\"}", "application/json");
            }
        }
    }

    // 5. Attendance Handler
    static class AttendanceHandler extends HttpServlet {
        @Override
        protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
            String method = req.getMethod();

            try (Connection conn = getConnection()) {
                if ("GET".equalsIgnoreCase(method)) {
                    Map<String, String> queryParams = parseQueryParams(req.getQueryString());
                    String date = queryParams.get("date");
                    
                    List<String> list = new ArrayList<>();
                    if (date != null) {
                        // Get attendance for a specific date
                        String sql = "SELECT s.id as student_id, s.name, s.email, a.status, a.date " +
                                "FROM students s LEFT JOIN attendance a ON s.id = a.student_id AND a.date = ? " +
                                "ORDER BY s.name ASC;";
                        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                            pstmt.setString(1, date);
                            try (ResultSet rs = pstmt.executeQuery()) {
                                while (rs.next()) {
                                    String status = rs.getString("status") == null ? "Unmarked" : rs.getString("status");
                                    list.add(String.format("{\"student_id\":%d,\"name\":\"%s\",\"email\":\"%s\",\"status\":\"%s\",\"date\":\"%s\"}",
                                            rs.getInt("student_id"),
                                            rs.getString("name"),
                                            rs.getString("email"),
                                            status,
                                            date));
                                }
                            }
                        }
                    } else {
                        // Get all attendance logs
                        String sql = "SELECT a.id, a.student_id, s.name, a.date, a.status " +
                                "FROM attendance a JOIN students s ON a.student_id = s.id " +
                                "ORDER BY a.date DESC, s.name ASC;";
                        try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
                            while (rs.next()) {
                                list.add(String.format("{\"id\":%d,\"student_id\":%d,\"name\":\"%s\",\"date\":\"%s\",\"status\":\"%s\"}",
                                        rs.getInt("id"),
                                        rs.getInt("student_id"),
                                        rs.getString("name"),
                                        rs.getString("date"),
                                        rs.getString("status")));
                            }
                        }
                    }
                    sendResponse(resp, 200, "[" + String.join(",", list) + "]", "application/json");

                } else if ("POST".equalsIgnoreCase(method)) {
                    String body = readBody(req);
                    Map<String, String> data = parseJson(body);
                    String studentIdStr = data.get("student_id");
                    String date = data.get("date");
                    String status = data.get("status");

                    if (studentIdStr == null || date == null || status == null) {
                        sendResponse(resp, 400, "{\"error\":\"Missing student_id, date or status\"}", "application/json");
                        return;
                    }

                    int studentId = Integer.parseInt(studentIdStr);
                    // Use REPLACE (or INSERT OR REPLACE) to update if already exists
                    String sql = "INSERT INTO attendance (student_id, date, status) VALUES (?, ?, ?) " +
                            "ON CONFLICT(student_id, date) DO UPDATE SET status=excluded.status;";
                    try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                        pstmt.setInt(1, studentId);
                        pstmt.setString(2, date);
                        pstmt.setString(3, status);
                        pstmt.executeUpdate();
                        sendResponse(resp, 200, "{\"success\":true,\"message\":\"Attendance recorded successfully\"}", "application/json");
                    }
                } else {
                    sendResponse(resp, 405, "{\"error\":\"Method not allowed\"}", "application/json");
                }
            } catch (Exception e) {
                sendResponse(resp, 500, "{\"error\":\"Server error: " + e.getMessage() + "\"}", "application/json");
            }
        }
    }

    // 6. Assignments Handler
    static class AssignmentsHandler extends HttpServlet {
        @Override
        protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
            String method = req.getMethod();

            try (Connection conn = getConnection()) {
                if ("GET".equalsIgnoreCase(method)) {
                    List<String> list = new ArrayList<>();
                    try (Statement stmt = conn.createStatement();
                         ResultSet rs = stmt.executeQuery("SELECT * FROM assignments ORDER BY due_date ASC;")) {
                        while (rs.next()) {
                            list.add(String.format("{\"id\":%d,\"title\":\"%s\",\"due_date\":\"%s\",\"max_points\":%d}",
                                    rs.getInt("id"),
                                    rs.getString("title"),
                                    rs.getString("due_date"),
                                    rs.getInt("max_points")));
                        }
                    }
                    sendResponse(resp, 200, "[" + String.join(",", list) + "]", "application/json");

                } else if ("POST".equalsIgnoreCase(method)) {
                    String body = readBody(req);
                    Map<String, String> data = parseJson(body);
                    String title = data.get("title");
                    String dueDate = data.get("due_date");
                    String maxPointsStr = data.get("max_points");

                    if (title == null || dueDate == null || maxPointsStr == null) {
                        sendResponse(resp, 400, "{\"error\":\"Title, due date, and max points are required\"}", "application/json");
                        return;
                    }

                    int maxPoints = Integer.parseInt(maxPointsStr);
                    try (PreparedStatement pstmt = conn.prepareStatement("INSERT INTO assignments (title, due_date, max_points) VALUES (?, ?, ?);")) {
                        pstmt.setString(1, title);
                        pstmt.setString(2, dueDate);
                        pstmt.setInt(3, maxPoints);
                        pstmt.executeUpdate();
                        sendResponse(resp, 200, "{\"success\":true,\"message\":\"Assignment created successfully\"}", "application/json");
                    }
                } else {
                    sendResponse(resp, 405, "{\"error\":\"Method not allowed\"}", "application/json");
                }
            } catch (Exception e) {
                sendResponse(resp, 500, "{\"error\":\"Server error: " + e.getMessage() + "\"}", "application/json");
            }
        }
    }

    // 7. Submissions Handler
    static class SubmissionsHandler extends HttpServlet {
        @Override
        protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
            String method = req.getMethod();

            try (Connection conn = getConnection()) {
                if ("GET".equalsIgnoreCase(method)) {
                    Map<String, String> queryParams = parseQueryParams(req.getQueryString());
                    String assignmentIdStr = queryParams.get("assignment_id");
                    if (assignmentIdStr == null) {
                        sendResponse(resp, 400, "{\"error\":\"assignment_id parameter required\"}", "application/json");
                        return;
                    }
                    int assignmentId = Integer.parseInt(assignmentIdStr);
                    
                    List<String> list = new ArrayList<>();
                    String sql = "SELECT s.id as student_id, s.name, s.email, sub.score, sub.submission_date " +
                            "FROM students s LEFT JOIN submissions sub ON s.id = sub.student_id AND sub.assignment_id = ? " +
                            "ORDER BY s.name ASC;";
                    try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                        pstmt.setInt(1, assignmentId);
                        try (ResultSet rs = pstmt.executeQuery()) {
                            while (rs.next()) {
                                int score = rs.getObject("score") == null ? -1 : rs.getInt("score");
                                String date = rs.getString("submission_date") == null ? "-" : rs.getString("submission_date");
                                list.add(String.format("{\"student_id\":%d,\"name\":\"%s\",\"email\":\"%s\",\"score\":%d,\"submission_date\":\"%s\"}",
                                        rs.getInt("student_id"),
                                        rs.getString("name"),
                                        rs.getString("email"),
                                        score,
                                        date));
                            }
                        }
                    }
                    sendResponse(resp, 200, "[" + String.join(",", list) + "]", "application/json");

                } else if ("POST".equalsIgnoreCase(method)) {
                    String body = readBody(req);
                    Map<String, String> data = parseJson(body);
                    String studentIdStr = data.get("student_id");
                    String assignmentIdStr = data.get("assignment_id");
                    String scoreStr = data.get("score");
                    String date = data.getOrDefault("submission_date", LocalDate.now().toString());

                    if (studentIdStr == null || assignmentIdStr == null || scoreStr == null) {
                        sendResponse(resp, 400, "{\"error\":\"student_id, assignment_id, and score are required\"}", "application/json");
                        return;
                    }

                    int studentId = Integer.parseInt(studentIdStr);
                    int assignmentId = Integer.parseInt(assignmentIdStr);
                    int score = Integer.parseInt(scoreStr);

                    String sql = "INSERT INTO submissions (student_id, assignment_id, score, submission_date) VALUES (?, ?, ?, ?) " +
                            "ON CONFLICT(student_id, assignment_id) DO UPDATE SET score=excluded.score, submission_date=excluded.submission_date;";
                    try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                        pstmt.setInt(1, studentId);
                        pstmt.setInt(2, assignmentId);
                        pstmt.setInt(3, score);
                        pstmt.setString(4, date);
                        pstmt.executeUpdate();
                        sendResponse(resp, 200, "{\"success\":true,\"message\":\"Submission grade recorded successfully\"}", "application/json");
                    }
                } else {
                    sendResponse(resp, 405, "{\"error\":\"Method not allowed\"}", "application/json");
                }
            } catch (Exception e) {
                sendResponse(resp, 500, "{\"error\":\"Server error: " + e.getMessage() + "\"}", "application/json");
            }
        }
    }

    // 8. Assessments Handler
    static class AssessmentsHandler extends HttpServlet {
        @Override
        protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
            String method = req.getMethod();

            try (Connection conn = getConnection()) {
                if ("GET".equalsIgnoreCase(method)) {
                    List<String> list = new ArrayList<>();
                    try (Statement stmt = conn.createStatement();
                         ResultSet rs = stmt.executeQuery("SELECT * FROM assessments ORDER BY date ASC;")) {
                        while (rs.next()) {
                            list.add(String.format("{\"id\":%d,\"title\":\"%s\",\"date\":\"%s\",\"max_points\":%d}",
                                    rs.getInt("id"),
                                    rs.getString("title"),
                                    rs.getString("date"),
                                    rs.getInt("max_points")));
                        }
                    }
                    sendResponse(resp, 200, "[" + String.join(",", list) + "]", "application/json");

                } else if ("POST".equalsIgnoreCase(method)) {
                    String body = readBody(req);
                    Map<String, String> data = parseJson(body);
                    String title = data.get("title");
                    String date = data.get("date");
                    String maxPointsStr = data.get("max_points");

                    if (title == null || date == null || maxPointsStr == null) {
                        sendResponse(resp, 400, "{\"error\":\"Title, date, and max points are required\"}", "application/json");
                        return;
                    }

                    int maxPoints = Integer.parseInt(maxPointsStr);
                    try (PreparedStatement pstmt = conn.prepareStatement("INSERT INTO assessments (title, date, max_points) VALUES (?, ?, ?);")) {
                        pstmt.setString(1, title);
                        pstmt.setString(2, date);
                        pstmt.setInt(3, maxPoints);
                        pstmt.executeUpdate();
                        sendResponse(resp, 200, "{\"success\":true,\"message\":\"Assessment created successfully\"}", "application/json");
                    }
                } else {
                    sendResponse(resp, 405, "{\"error\":\"Method not allowed\"}", "application/json");
                }
            } catch (Exception e) {
                sendResponse(resp, 500, "{\"error\":\"Server error: " + e.getMessage() + "\"}", "application/json");
            }
        }
    }

    // 9. Grades Handler
    static class GradesHandler extends HttpServlet {
        @Override
        protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
            String method = req.getMethod();

            try (Connection conn = getConnection()) {
                if ("GET".equalsIgnoreCase(method)) {
                    Map<String, String> queryParams = parseQueryParams(req.getQueryString());
                    String assessmentIdStr = queryParams.get("assessment_id");
                    if (assessmentIdStr == null) {
                        sendResponse(resp, 400, "{\"error\":\"assessment_id parameter required\"}", "application/json");
                        return;
                    }
                    int assessmentId = Integer.parseInt(assessmentIdStr);

                    List<String> list = new ArrayList<>();
                    String sql = "SELECT s.id as student_id, s.name, s.email, g.score " +
                            "FROM students s LEFT JOIN grades g ON s.id = g.student_id AND g.assessment_id = ? " +
                            "ORDER BY s.name ASC;";
                    try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                        pstmt.setInt(1, assessmentId);
                        try (ResultSet rs = pstmt.executeQuery()) {
                            while (rs.next()) {
                                int score = rs.getObject("score") == null ? -1 : rs.getInt("score");
                                list.add(String.format("{\"student_id\":%d,\"name\":\"%s\",\"email\":\"%s\",\"score\":%d}",
                                        rs.getInt("student_id"),
                                        rs.getString("name"),
                                        rs.getString("email"),
                                        score));
                            }
                        }
                    }
                    sendResponse(resp, 200, "[" + String.join(",", list) + "]", "application/json");

                } else if ("POST".equalsIgnoreCase(method)) {
                    String body = readBody(req);
                    Map<String, String> data = parseJson(body);
                    String studentIdStr = data.get("student_id");
                    String assessmentIdStr = data.get("assessment_id");
                    String scoreStr = data.get("score");

                    if (studentIdStr == null || assessmentIdStr == null || scoreStr == null) {
                        sendResponse(resp, 400, "{\"error\":\"student_id, assessment_id, and score are required\"}", "application/json");
                        return;
                    }

                    int studentId = Integer.parseInt(studentIdStr);
                    int assessmentId = Integer.parseInt(assessmentIdStr);
                    int score = Integer.parseInt(scoreStr);

                    String sql = "INSERT INTO grades (student_id, assessment_id, score) VALUES (?, ?, ?) " +
                            "ON CONFLICT(student_id, assessment_id) DO UPDATE SET score=excluded.score;";
                    try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                        pstmt.setInt(1, studentId);
                        pstmt.setInt(2, assessmentId);
                        pstmt.setInt(3, score);
                        pstmt.executeUpdate();
                        sendResponse(resp, 200, "{\"success\":true,\"message\":\"Grade recorded successfully\"}", "application/json");
                    }
                } else {
                    sendResponse(resp, 405, "{\"error\":\"Method not allowed\"}", "application/json");
                }
            } catch (Exception e) {
                sendResponse(resp, 500, "{\"error\":\"Server error: " + e.getMessage() + "\"}", "application/json");
            }
        }
    }

    // 10. Performance Handler (Aggregate SQL Query)
    static class PerformanceHandler extends HttpServlet {
        @Override
        protected void service(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
            if (!"GET".equalsIgnoreCase(req.getMethod())) {
                sendResponse(resp, 405, "{\"error\":\"Method not allowed\"}", "application/json");
                return;
            }

            try (Connection conn = getConnection()) {
                // Query A: Attendance rates per student
                List<String> attendanceList = new ArrayList<>();
                String attendanceSql = "SELECT s.name, " +
                        "COUNT(CASE WHEN a.status = 'Present' THEN 1 END) as present_count, " +
                        "COUNT(CASE WHEN a.status = 'Late' THEN 1 END) as late_count, " +
                        "COUNT(a.id) as total_days " +
                        "FROM students s " +
                        "LEFT JOIN attendance a ON s.id = a.student_id " +
                        "GROUP BY s.id " +
                        "ORDER BY s.name ASC;";
                try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(attendanceSql)) {
                    while (rs.next()) {
                        int total = rs.getInt("total_days");
                        double rate = total == 0 ? 100.0 : ((rs.getInt("present_count") + rs.getInt("late_count") * 0.5) * 100.0 / total);
                        attendanceList.add(String.format("{\"name\":\"%s\",\"rate\":%.1f}", rs.getString("name"), rate));
                    }
                }

                // Query B: Assignment average performance
                List<String> assignmentList = new ArrayList<>();
                String assignmentSql = "SELECT a.title, a.max_points, AVG(sub.score) as avg_score, COUNT(sub.id) as submission_count " +
                        "FROM assignments a " +
                        "LEFT JOIN submissions sub ON a.id = sub.assignment_id " +
                        "GROUP BY a.id " +
                        "ORDER BY a.id ASC;";
                try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(assignmentSql)) {
                    while (rs.next()) {
                        double avg = rs.getObject("avg_score") == null ? 0.0 : rs.getDouble("avg_score");
                        assignmentList.add(String.format("{\"title\":\"%s\",\"max_points\":%d,\"average\":%.1f,\"submissions\":%d}",
                                rs.getString("title"),
                                rs.getInt("max_points"),
                                avg,
                                rs.getInt("submission_count")));
                    }
                }

                // Query C: Assessment average performance
                List<String> assessmentList = new ArrayList<>();
                String assessmentSql = "SELECT ast.title, ast.max_points, AVG(g.score) as avg_score, COUNT(g.id) as grade_count " +
                        "FROM assessments ast " +
                        "LEFT JOIN grades g ON ast.id = g.assessment_id " +
                        "GROUP BY ast.id " +
                        "ORDER BY ast.id ASC;";
                try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(assessmentSql)) {
                    while (rs.next()) {
                        double avg = rs.getObject("avg_score") == null ? 0.0 : rs.getDouble("avg_score");
                        assessmentList.add(String.format("{\"title\":\"%s\",\"max_points\":%d,\"average\":%.1f,\"grades_count\":%d}",
                                rs.getString("title"),
                                rs.getInt("max_points"),
                                avg,
                                rs.getInt("grade_count")));
                    }
                }

                // Query D: Class grade distribution based on combined average of submissions and grades
                // Simplified GPA calculation for demo
                List<String> distributionList = new ArrayList<>();
                String distributionSql = "SELECT s.name, " +
                        "COALESCE((SELECT AVG(score * 100.0 / max_points) FROM submissions sub JOIN assignments a ON sub.assignment_id = a.id WHERE sub.student_id = s.id), 100.0) as sub_avg, " +
                        "COALESCE((SELECT AVG(score * 100.0 / max_points) FROM grades g JOIN assessments ast ON g.assessment_id = ast.id WHERE g.student_id = s.id), 100.0) as grade_avg " +
                        "FROM students s;";
                
                int aCount = 0, bCount = 0, cCount = 0, dCount = 0, fCount = 0;
                try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(distributionSql)) {
                    while (rs.next()) {
                        double subAvg = rs.getDouble("sub_avg");
                        double gradeAvg = rs.getDouble("grade_avg");
                        double overall = (subAvg + gradeAvg) / 2.0;

                        if (overall >= 90) aCount++;
                        else if (overall >= 80) bCount++;
                        else if (overall >= 70) cCount++;
                        else if (overall >= 60) dCount++;
                        else fCount++;
                    }
                }
                distributionList.add(String.format("{\"grade\":\"A\",\"count\":%d}", aCount));
                distributionList.add(String.format("{\"grade\":\"B\",\"count\":%d}", bCount));
                distributionList.add(String.format("{\"grade\":\"C\",\"count\":%d}", cCount));
                distributionList.add(String.format("{\"grade\":\"D\",\"count\":%d}", dCount));
                distributionList.add(String.format("{\"grade\":\"F\",\"count\":%d}", fCount));

                // Combine into single JSON response
                String response = String.format("{\"attendance\":[%s],\"assignments\":[%s],\"assessments\":[%s],\"distribution\":[%s]}",
                        String.join(",", attendanceList),
                        String.join(",", assignmentList),
                        String.join(",", assessmentList),
                        String.join(",", distributionList));

                sendResponse(resp, 200, response, "application/json");
            } catch (Exception e) {
                sendResponse(resp, 500, "{\"error\":\"Server error: " + e.getMessage() + "\"}", "application/json");
            }
        }
    }
}
