import com.formdev.flatlaf.FlatDarkLaf;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumn;
import java.awt.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SwingApp {
    private static JFrame frame;
    private static CardLayout cardLayout;
    private static JPanel contentPanel;
    private static String currentUser = "";
    private static String currentUserRole = "";

    // Panels
    private static JPanel dashboardPanel;
    private static JPanel studentsPanel;
    private static JPanel attendancePanel;
    private static JPanel courseworkPanel;
    private static JPanel examsPanel;

    // Stat labels in Dashboard
    private static JLabel totalStudentsLabel;
    private static JLabel avgAttendanceLabel;
    private static JLabel totalAssignmentsLabel;
    private static JLabel totalAssessmentsLabel;
    private static GradeChartPanel gradeChart;

    public static void launch() {
        // Apply FlatLaf Dark Look and Feel
        try {
            FlatDarkLaf.setup();
        } catch (Exception e) {
            System.err.println("Failed to initialize FlatLaf: " + e.getMessage());
        }

        // Show Login Screen
        if (showLoginDialog()) {
            createAndShowGUI();
        } else {
            System.out.println("Login cancelled or failed. Exiting Swing application.");
            // We do not terminate JVM so the HTTP Server continues running
        }
    }

    private static boolean showLoginDialog() {
        JDialog dialog = new JDialog((Frame) null, "Login - Student Management Platform", true);
        dialog.setSize(400, 250);
        dialog.setLayout(new BorderLayout());
        dialog.setLocationRelativeTo(null);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(new EmptyBorder(20, 20, 20, 20));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel titleLabel = new JLabel("Secure Dashboard Login");
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        titleLabel.setHorizontalAlignment(SwingConstants.CENTER);
        dialog.add(titleLabel, BorderLayout.NORTH);

        JLabel userLabel = new JLabel("Username:");
        gbc.gridx = 0;
        gbc.gridy = 0;
        panel.add(userLabel, gbc);

        JTextField userField = new JTextField(15);
        gbc.gridx = 1;
        panel.add(userField, gbc);

        JLabel passLabel = new JLabel("Password:");
        gbc.gridx = 0;
        gbc.gridy = 1;
        panel.add(passLabel, gbc);

        JPasswordField passField = new JPasswordField(15);
        gbc.gridx = 1;
        panel.add(passField, gbc);

        JButton loginButton = new JButton("Login");
        loginButton.setFont(new Font("Segoe UI", Font.BOLD, 12));
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        panel.add(loginButton, gbc);

        dialog.add(panel, BorderLayout.CENTER);

        final boolean[] success = {false};

        loginButton.addActionListener(e -> {
            String username = userField.getText().trim();
            String password = new String(passField.getPassword());

            if (username.isEmpty() || password.isEmpty()) {
                JOptionPane.showMessageDialog(dialog, "Please fill in all fields", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            String passwordHash = Main.hashPassword(password);
            try (Connection conn = Main.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement("SELECT role FROM users WHERE username = ? AND password_hash = ?;")) {
                pstmt.setString(1, username);
                pstmt.setString(2, passwordHash);
                try (ResultSet rs = pstmt.executeQuery()) {
                    if (rs.next()) {
                        currentUser = username;
                        currentUserRole = rs.getString("role");
                        success[0] = true;
                        dialog.dispose();
                    } else {
                        JOptionPane.showMessageDialog(dialog, "Invalid username or password", "Authentication Failed", JOptionPane.ERROR_MESSAGE);
                    }
                }
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(dialog, "Database connection error: " + ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
                ex.printStackTrace();
            }
        });

        dialog.setVisible(true);
        return success[0];
    }

    private static void createAndShowGUI() {
        frame = new JFrame("Student Management System Dashboard [User: " + currentUser + " | Role: " + currentUserRole + "]");
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setSize(1100, 700);
        frame.setLocationRelativeTo(null);

        // Sidebar Panel
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBorder(new EmptyBorder(20, 15, 20, 15));
        sidebar.setBackground(new Color(30, 30, 30));
        sidebar.setPreferredSize(new Dimension(220, 700));

        JLabel appTitle = new JLabel("STUDENT PORTAL");
        appTitle.setFont(new Font("Segoe UI", Font.BOLD, 18));
        appTitle.setForeground(new Color(59, 130, 246));
        appTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        sidebar.add(appTitle);
        sidebar.add(Box.createRigidArea(new Dimension(0, 30)));

        cardLayout = new CardLayout();
        contentPanel = new JPanel(cardLayout);

        // Build Panels
        createDashboardPanel();
        createStudentsPanel();
        createAttendancePanel();
        createCourseworkPanel();
        createExamsPanel();

        contentPanel.add(dashboardPanel, "DASHBOARD");
        contentPanel.add(studentsPanel, "STUDENTS");
        contentPanel.add(attendancePanel, "ATTENDANCE");
        contentPanel.add(courseworkPanel, "COURSEWORK");
        contentPanel.add(examsPanel, "EXAMS");

        // Sidebar Buttons
        String[] menuItems = {"Dashboard", "Students", "Attendance", "Coursework", "Exams"};
        String[] cards = {"DASHBOARD", "STUDENTS", "ATTENDANCE", "COURSEWORK", "EXAMS"};

        for (int i = 0; i < menuItems.length; i++) {
            final String cardName = cards[i];
            JButton btn = new JButton(menuItems[i]);
            btn.setMaximumSize(new Dimension(190, 40));
            btn.setAlignmentX(Component.CENTER_ALIGNMENT);
            btn.setFocusPainted(false);
            btn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
            btn.addActionListener(e -> {
                cardLayout.show(contentPanel, cardName);
                if (cardName.equals("DASHBOARD")) {
                    refreshDashboardData();
                }
            });
            sidebar.add(btn);
            sidebar.add(Box.createRigidArea(new Dimension(0, 15)));
        }

        sidebar.add(Box.createVerticalGlue());

        JButton logoutBtn = new JButton("Logout");
        logoutBtn.setMaximumSize(new Dimension(190, 40));
        logoutBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        logoutBtn.setBackground(new Color(153, 27, 27));
        logoutBtn.setForeground(Color.WHITE);
        logoutBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
        logoutBtn.addActionListener(e -> {
            frame.dispose();
            launch(); // Restart authentication
        });
        sidebar.add(logoutBtn);

        frame.add(sidebar, BorderLayout.WEST);
        frame.add(contentPanel, BorderLayout.CENTER);

        // Load Initial Dashboard Stats
        refreshDashboardData();

        frame.setVisible(true);
    }

    // ----------------------------------------------------
    // 1. DASHBOARD PANEL
    // ----------------------------------------------------
    private static void createDashboardPanel() {
        dashboardPanel = new JPanel(new BorderLayout(15, 15));
        dashboardPanel.setBorder(new EmptyBorder(20, 20, 20, 20));

        JPanel statsGrid = new JPanel(new GridLayout(1, 4, 15, 15));

        totalStudentsLabel = createStatCard(statsGrid, "Total Students", "0");
        avgAttendanceLabel = createStatCard(statsGrid, "Average Attendance", "100%");
        totalAssignmentsLabel = createStatCard(statsGrid, "Total Coursework", "0");
        totalAssessmentsLabel = createStatCard(statsGrid, "Total Exams & Quizzes", "0");

        dashboardPanel.add(statsGrid, BorderLayout.NORTH);

        // Bottom section: Chart and Info
        JPanel bottomSection = new JPanel(new BorderLayout(15, 15));
        bottomSection.setBorder(new TitledBorder("Overall Grade Distribution Analytics (Canvas)"));

        gradeChart = new GradeChartPanel();
        bottomSection.add(gradeChart, BorderLayout.CENTER);

        dashboardPanel.add(bottomSection, BorderLayout.CENTER);
    }

    private static JLabel createStatCard(JPanel container, String title, String value) {
        JPanel card = new JPanel(new BorderLayout(5, 5));
        card.setBackground(new Color(37, 37, 38));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(55, 55, 55), 1),
                new EmptyBorder(15, 15, 15, 15)
        ));

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        titleLbl.setForeground(new Color(180, 180, 180));

        JLabel valLbl = new JLabel(value);
        valLbl.setFont(new Font("Segoe UI", Font.BOLD, 28));
        valLbl.setForeground(Color.WHITE);

        card.add(titleLbl, BorderLayout.NORTH);
        card.add(valLbl, BorderLayout.CENTER);
        container.add(card);

        return valLbl;
    }

    private static void refreshDashboardData() {
        try (Connection conn = Main.getConnection(); Statement stmt = conn.createStatement()) {
            // Student Count
            ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM students;");
            if (rs.next()) {
                totalStudentsLabel.setText(String.valueOf(rs.getInt(1)));
            }

            // Avg Attendance
            rs = stmt.executeQuery("SELECT " +
                    "COUNT(CASE WHEN status = 'Present' THEN 1 END) as present_cnt, " +
                    "COUNT(CASE WHEN status = 'Late' THEN 1 END) as late_cnt, " +
                    "COUNT(*) as total FROM attendance;");
            if (rs.next() && rs.getInt("total") > 0) {
                int total = rs.getInt("total");
                double avg = (rs.getInt("present_cnt") + rs.getInt("late_cnt") * 0.5) * 100.0 / total;
                avgAttendanceLabel.setText(String.format("%.1f%%", avg));
            } else {
                avgAttendanceLabel.setText("100.0%");
            }

            // Total Coursework
            rs = stmt.executeQuery("SELECT COUNT(*) FROM assignments;");
            if (rs.next()) {
                totalAssignmentsLabel.setText(String.valueOf(rs.getInt(1)));
            }

            // Total Exams
            rs = stmt.executeQuery("SELECT COUNT(*) FROM assessments;");
            if (rs.next()) {
                totalAssessmentsLabel.setText(String.valueOf(rs.getInt(1)));
            }

            // Grade Distribution for Chart
            String distSql = "SELECT s.id, " +
                    "COALESCE((SELECT AVG(score * 100.0 / max_points) FROM submissions sub JOIN assignments a ON sub.assignment_id = a.id WHERE sub.student_id = s.id), 100.0) as sub_avg, " +
                    "COALESCE((SELECT AVG(score * 100.0 / max_points) FROM grades g JOIN assessments ast ON g.assessment_id = ast.id WHERE g.student_id = s.id), 100.0) as grade_avg " +
                    "FROM students s;";
            int a = 0, b = 0, c = 0, d = 0, f = 0;
            rs = stmt.executeQuery(distSql);
            while (rs.next()) {
                double score = (rs.getDouble("sub_avg") + rs.getDouble("grade_avg")) / 2.0;
                if (score >= 90) a++;
                else if (score >= 80) b++;
                else if (score >= 70) c++;
                else if (score >= 60) d++;
                else f++;
            }

            Map<String, Integer> dataMap = new HashMap<>();
            dataMap.put("A", a);
            dataMap.put("B", b);
            dataMap.put("C", c);
            dataMap.put("D", d);
            dataMap.put("F", f);
            gradeChart.setData(dataMap);

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // Custom Canvas Panel for drawing Bar Chart
    static class GradeChartPanel extends JPanel {
        private final Map<String, Integer> data = new HashMap<>();

        public void setData(Map<String, Integer> data) {
            this.data.clear();
            this.data.putAll(data);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int width = getWidth();
            int height = getHeight();
            int padding = 50;
            int chartWidth = width - 2 * padding;
            int chartHeight = height - 2 * padding;

            g2.setColor(new Color(30, 30, 30));
            g2.fillRect(0, 0, width, height);

            // Draw Y and X axes
            g2.setColor(new Color(80, 80, 80));
            g2.drawLine(padding, height - padding, width - padding, height - padding);
            g2.drawLine(padding, padding, padding, height - padding);

            String[] grades = {"A", "B", "C", "D", "F"};
            int maxCount = 1;
            for (String val : grades) {
                int count = data.getOrDefault(val, 0);
                if (count > maxCount) maxCount = count;
            }

            // Draw grid lines
            for (int val = 0; val <= maxCount; val += Math.max(1, maxCount / 5)) {
                int y = height - padding - (int) (((double) val / maxCount) * chartHeight);
                g2.setColor(new Color(50, 50, 50));
                g2.drawLine(padding, y, width - padding, y);
                g2.setColor(new Color(150, 150, 150));
                g2.drawString(String.valueOf(val), padding - 25, y + 5);
            }

            int barWidth = chartWidth / grades.length - 30;
            for (int i = 0; i < grades.length; i++) {
                String grade = grades[i];
                int count = data.getOrDefault(grade, 0);
                int barHeight = (int) (((double) count / maxCount) * chartHeight);

                int x = padding + i * (chartWidth / grades.length) + 15;
                int y = height - padding - barHeight;

                // Gradient Paint
                GradientPaint gp = new GradientPaint(x, y, new Color(59, 130, 246), x + barWidth, y + barHeight, new Color(37, 99, 235));
                g2.setPaint(gp);
                g2.fillRect(x, y, barWidth, barHeight);

                // Bar outline
                g2.setColor(Color.WHITE);
                g2.drawRect(x, y, barWidth, barHeight);

                // Values and Labels
                g2.setColor(new Color(220, 220, 220));
                g2.drawString("Grade " + grade, x + barWidth / 2 - 20, height - padding + 20);
                g2.drawString(String.valueOf(count), x + barWidth / 2 - 5, y - 8);
            }
        }
    }

    // ----------------------------------------------------
    // 2. STUDENTS PANEL
    // ----------------------------------------------------
    private static void createStudentsPanel() {
        studentsPanel = new JPanel(new BorderLayout(15, 15));
        studentsPanel.setBorder(new EmptyBorder(15, 15, 15, 15));

        // Center Table
        DefaultTableModel model = new DefaultTableModel(new Object[]{"ID", "Name", "Email", "Enrollment Date"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        JTable table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scrollPane = new JScrollPane(table);
        studentsPanel.add(scrollPane, BorderLayout.CENTER);

        // Form fields
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new TitledBorder("Student Details Profile Form"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel nameLbl = new JLabel("Name:");
        gbc.gridx = 0; gbc.gridy = 0; form.add(nameLbl, gbc);
        JTextField nameFld = new JTextField(20);
        gbc.gridx = 1; form.add(nameFld, gbc);

        JLabel emailLbl = new JLabel("Email:");
        gbc.gridx = 0; gbc.gridy = 1; form.add(emailLbl, gbc);
        JTextField emailFld = new JTextField(20);
        gbc.gridx = 1; form.add(emailFld, gbc);

        JLabel dateLbl = new JLabel("Enrollment Date (YYYY-MM-DD):");
        gbc.gridx = 0; gbc.gridy = 2; form.add(dateLbl, gbc);
        JTextField dateFld = new JTextField(10);
        dateFld.setText(LocalDate.now().toString());
        gbc.gridx = 1; form.add(dateFld, gbc);

        // Buttons
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        JButton addBtn = new JButton("Add Student");
        JButton updateBtn = new JButton("Update Selected");
        JButton deleteBtn = new JButton("Delete Selected");
        JButton refreshBtn = new JButton("Refresh List");

        actions.add(addBtn);
        actions.add(updateBtn);
        actions.add(deleteBtn);
        actions.add(refreshBtn);

        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        form.add(actions, gbc);

        studentsPanel.add(form, BorderLayout.SOUTH);

        // Helper: load table records
        Runnable loadStudents = () -> {
            model.setRowCount(0);
            try (Connection conn = Main.getConnection();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT * FROM students ORDER BY id DESC;")) {
                while (rs.next()) {
                    model.addRow(new Object[]{
                            rs.getInt("id"),
                            rs.getString("name"),
                            rs.getString("email"),
                            rs.getString("enrollment_date")
                    });
                }
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
        };

        loadStudents.run();

        // Table selection auto-fill
        table.getSelectionModel().addListSelectionListener(e -> {
            int selectedRow = table.getSelectedRow();
            if (selectedRow != -1) {
                nameFld.setText((String) model.getValueAt(selectedRow, 1));
                emailFld.setText((String) model.getValueAt(selectedRow, 2));
                dateFld.setText((String) model.getValueAt(selectedRow, 3));
            }
        });

        // Add
        addBtn.addActionListener(e -> {
            String name = nameFld.getText().trim();
            String email = emailFld.getText().trim();
            String date = dateFld.getText().trim();

            if (name.isEmpty() || email.isEmpty() || date.isEmpty()) {
                JOptionPane.showMessageDialog(frame, "All fields are required.", "ValidationError", JOptionPane.WARNING_MESSAGE);
                return;
            }

            try (Connection conn = Main.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement("INSERT INTO students (name, email, enrollment_date) VALUES (?, ?, ?);")) {
                pstmt.setString(1, name);
                pstmt.setString(2, email);
                pstmt.setString(3, date);
                pstmt.executeUpdate();
                JOptionPane.showMessageDialog(frame, "Student added successfully!");
                loadStudents.run();
                // Clear fields
                nameFld.setText(""); emailFld.setText(""); dateFld.setText(LocalDate.now().toString());
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(frame, "Database error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        // Update
        updateBtn.addActionListener(e -> {
            int selectedRow = table.getSelectedRow();
            if (selectedRow == -1) {
                JOptionPane.showMessageDialog(frame, "Please select a student from the table first.", "Selection Required", JOptionPane.WARNING_MESSAGE);
                return;
            }

            int studentId = (int) model.getValueAt(selectedRow, 0);
            String name = nameFld.getText().trim();
            String email = emailFld.getText().trim();
            String date = dateFld.getText().trim();

            if (name.isEmpty() || email.isEmpty() || date.isEmpty()) {
                JOptionPane.showMessageDialog(frame, "All fields are required for updates.", "ValidationError", JOptionPane.WARNING_MESSAGE);
                return;
            }

            try (Connection conn = Main.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement("UPDATE students SET name = ?, email = ?, enrollment_date = ? WHERE id = ?;")) {
                pstmt.setString(1, name);
                pstmt.setString(2, email);
                pstmt.setString(3, date);
                pstmt.setInt(4, studentId);
                int updated = pstmt.executeUpdate();
                if (updated > 0) {
                    JOptionPane.showMessageDialog(frame, "Student details updated successfully!");
                    loadStudents.run();
                } else {
                    JOptionPane.showMessageDialog(frame, "Student record not found.", "Error", JOptionPane.ERROR_MESSAGE);
                }
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(frame, "Database error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        // Delete
        deleteBtn.addActionListener(e -> {
            int selectedRow = table.getSelectedRow();
            if (selectedRow == -1) {
                JOptionPane.showMessageDialog(frame, "Please select a student from the table first.", "Selection Required", JOptionPane.WARNING_MESSAGE);
                return;
            }

            int studentId = (int) model.getValueAt(selectedRow, 0);
            String name = (String) model.getValueAt(selectedRow, 1);

            int confirm = JOptionPane.showConfirmDialog(frame, "Are you sure you want to delete " + name + "? This will delete their grades and attendance.", "Confirm Deletion", JOptionPane.YES_NO_OPTION);
            if (confirm == JOptionPane.YES_OPTION) {
                try (Connection conn = Main.getConnection();
                     PreparedStatement pstmt = conn.prepareStatement("DELETE FROM students WHERE id = ?;")) {
                    pstmt.setInt(1, studentId);
                    pstmt.executeUpdate();
                    JOptionPane.showMessageDialog(frame, "Student record deleted successfully.");
                    loadStudents.run();
                    nameFld.setText(""); emailFld.setText(""); dateFld.setText(LocalDate.now().toString());
                } catch (SQLException ex) {
                    JOptionPane.showMessageDialog(frame, "Database error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        refreshBtn.addActionListener(e -> loadStudents.run());
    }

    // ----------------------------------------------------
    // 3. ATTENDANCE PANEL
    // ----------------------------------------------------
    private static void createAttendancePanel() {
        attendancePanel = new JPanel(new BorderLayout(15, 15));
        attendancePanel.setBorder(new EmptyBorder(15, 15, 15, 15));

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        topBar.add(new JLabel("Roll Call Date (YYYY-MM-DD):"));
        JTextField dateFld = new JTextField(10);
        dateFld.setText(LocalDate.now().toString());
        topBar.add(dateFld);

        JButton loadBtn = new JButton("Load Roll Call");
        JButton saveBtn = new JButton("Save Changes");
        topBar.add(loadBtn);
        topBar.add(saveBtn);

        attendancePanel.add(topBar, BorderLayout.NORTH);

        DefaultTableModel model = new DefaultTableModel(new Object[]{"Student ID", "Student Name", "Status"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return column == 2; // only Status is editable
            }
        };

        JTable table = new JTable(model);
        JScrollPane scrollPane = new JScrollPane(table);
        attendancePanel.add(scrollPane, BorderLayout.CENTER);

        // Add combobox editor for status
        TableColumn statusColumn = table.getColumnModel().getColumn(2);
        JComboBox<String> statusCombo = new JComboBox<>(new String[]{"Present", "Absent", "Late", "Unmarked"});
        statusColumn.setCellEditor(new DefaultCellEditor(statusCombo));

        loadBtn.addActionListener(e -> {
            String date = dateFld.getText().trim();
            if (date.isEmpty()) {
                JOptionPane.showMessageDialog(frame, "Please enter a valid date", "Error", JOptionPane.WARNING_MESSAGE);
                return;
            }

            model.setRowCount(0);
            String sql = "SELECT s.id, s.name, a.status FROM students s LEFT JOIN attendance a ON s.id = a.student_id AND a.date = ? ORDER BY s.name ASC;";
            try (Connection conn = Main.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, date);
                try (ResultSet rs = pstmt.executeQuery()) {
                    while (rs.next()) {
                        String status = rs.getString("status") == null ? "Unmarked" : rs.getString("status");
                        model.addRow(new Object[]{
                                rs.getInt("id"),
                                rs.getString("name"),
                                status
                        });
                    }
                }
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(frame, "Database error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        saveBtn.addActionListener(e -> {
            String date = dateFld.getText().trim();
            if (date.isEmpty()) return;

            try (Connection conn = Main.getConnection()) {
                conn.setAutoCommit(false); // batch transaction
                String sql = "INSERT INTO attendance (student_id, date, status) VALUES (?, ?, ?) " +
                        "ON CONFLICT(student_id, date) DO UPDATE SET status=excluded.status;";
                try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                    for (int i = 0; i < model.getRowCount(); i++) {
                        int studentId = (int) model.getValueAt(i, 0);
                        String status = (String) model.getValueAt(i, 2);

                        if (!status.equals("Unmarked")) {
                            pstmt.setInt(1, studentId);
                            pstmt.setString(2, date);
                            pstmt.setString(3, status);
                            pstmt.addBatch();
                        }
                    }
                    pstmt.executeBatch();
                    conn.commit();
                    JOptionPane.showMessageDialog(frame, "Attendance successfully saved!");
                } catch (SQLException ex) {
                    conn.rollback();
                    JOptionPane.showMessageDialog(frame, "Transaction failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
        });

        // Load automatically for today's date
        loadBtn.doClick();
    }

    // ----------------------------------------------------
    // 4. COURSEWORK PANEL
    // ----------------------------------------------------
    private static void createCourseworkPanel() {
        courseworkPanel = new JPanel(new GridLayout(2, 1, 15, 15));
        courseworkPanel.setBorder(new EmptyBorder(15, 15, 15, 15));

        // 1. Assignments Panel (Top)
        JPanel assignPanel = new JPanel(new BorderLayout(10, 10));
        assignPanel.setBorder(new TitledBorder("Coursework Assignments"));

        DefaultTableModel assignModel = new DefaultTableModel(new Object[]{"ID", "Title", "Due Date", "Max Points"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable assignTable = new JTable(assignModel);
        JScrollPane assignScroll = new JScrollPane(assignTable);
        assignPanel.add(assignScroll, BorderLayout.CENTER);

        JPanel assignForm = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel titleLbl = new JLabel("Title:");
        gbc.gridx = 0; gbc.gridy = 0; assignForm.add(titleLbl, gbc);
        JTextField titleFld = new JTextField(15);
        gbc.gridx = 1; assignForm.add(titleFld, gbc);

        JLabel dueLbl = new JLabel("Due Date (YYYY-MM-DD):");
        gbc.gridx = 0; gbc.gridy = 1; assignForm.add(dueLbl, gbc);
        JTextField dueFld = new JTextField(10);
        dueFld.setText(LocalDate.now().plusWeeks(1).toString());
        gbc.gridx = 1; assignForm.add(dueFld, gbc);

        JLabel maxLbl = new JLabel("Max Points:");
        gbc.gridx = 0; gbc.gridy = 2; assignForm.add(maxLbl, gbc);
        JTextField maxFld = new JTextField(5);
        maxFld.setText("100");
        gbc.gridx = 1; assignForm.add(maxFld, gbc);

        JButton addAssignBtn = new JButton("Create Assignment");
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        assignForm.add(addAssignBtn, gbc);

        assignPanel.add(assignForm, BorderLayout.EAST);
        courseworkPanel.add(assignPanel);

        // 2. Submissions Panel (Bottom)
        JPanel subPanel = new JPanel(new BorderLayout(10, 10));
        subPanel.setBorder(new TitledBorder("Student Submissions Grades"));

        DefaultTableModel subModel = new DefaultTableModel(new Object[]{"Student ID", "Student Name", "Score", "Submission Date"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return column == 2 || column == 3; // score and date are editable
            }
        };
        JTable subTable = new JTable(subModel);
        JScrollPane subScroll = new JScrollPane(subTable);
        subPanel.add(subScroll, BorderLayout.CENTER);

        JPanel subActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        JButton saveSubBtn = new JButton("Save Coursework Grades");
        subActions.add(saveSubBtn);
        subPanel.add(subActions, BorderLayout.SOUTH);

        courseworkPanel.add(subPanel);

        // Load assignments helper
        Runnable loadAssignments = () -> {
            assignModel.setRowCount(0);
            try (Connection conn = Main.getConnection();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT * FROM assignments ORDER BY due_date ASC;")) {
                while (rs.next()) {
                    assignModel.addRow(new Object[]{
                            rs.getInt("id"),
                            rs.getString("title"),
                            rs.getString("due_date"),
                            rs.getInt("max_points")
                    });
                }
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
        };

        loadAssignments.run();

        // Submission loader when selection changes
        assignTable.getSelectionModel().addListSelectionListener(e -> {
            int selectedRow = assignTable.getSelectedRow();
            if (selectedRow == -1) {
                subModel.setRowCount(0);
                return;
            }

            int assignmentId = (int) assignModel.getValueAt(selectedRow, 0);
            subModel.setRowCount(0);

            String sql = "SELECT s.id as student_id, s.name, sub.score, sub.submission_date " +
                    "FROM students s LEFT JOIN submissions sub ON s.id = sub.student_id AND sub.assignment_id = ? " +
                    "ORDER BY s.name ASC;";
            try (Connection conn = Main.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setInt(1, assignmentId);
                try (ResultSet rs = pstmt.executeQuery()) {
                    while (rs.next()) {
                        int score = rs.getObject("score") == null ? -1 : rs.getInt("score");
                        String date = rs.getString("submission_date") == null ? LocalDate.now().toString() : rs.getString("submission_date");
                        subModel.addRow(new Object[]{
                                rs.getInt("student_id"),
                                rs.getString("name"),
                                score == -1 ? "" : score,
                                date
                        });
                    }
                }
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
        });

        // Add assignment
        addAssignBtn.addActionListener(e -> {
            String title = titleFld.getText().trim();
            String due = dueFld.getText().trim();
            String maxStr = maxFld.getText().trim();

            if (title.isEmpty() || due.isEmpty() || maxStr.isEmpty()) {
                JOptionPane.showMessageDialog(frame, "Please fill in all assignment fields.", "Validation error", JOptionPane.WARNING_MESSAGE);
                return;
            }

            try (Connection conn = Main.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement("INSERT INTO assignments (title, due_date, max_points) VALUES (?, ?, ?);")) {
                pstmt.setString(1, title);
                pstmt.setString(2, due);
                pstmt.setInt(3, Integer.parseInt(maxStr));
                pstmt.executeUpdate();
                JOptionPane.showMessageDialog(frame, "Assignment created successfully!");
                loadAssignments.run();
                titleFld.setText("");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, "Error creating assignment: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        // Save submissions
        saveSubBtn.addActionListener(e -> {
            int selectedRow = assignTable.getSelectedRow();
            if (selectedRow == -1) {
                JOptionPane.showMessageDialog(frame, "Please select an assignment first.", "Selection Required", JOptionPane.WARNING_MESSAGE);
                return;
            }

            int assignmentId = (int) assignModel.getValueAt(selectedRow, 0);

            try (Connection conn = Main.getConnection()) {
                conn.setAutoCommit(false);
                String sql = "INSERT INTO submissions (student_id, assignment_id, score, submission_date) VALUES (?, ?, ?, ?) " +
                        "ON CONFLICT(student_id, assignment_id) DO UPDATE SET score=excluded.score, submission_date=excluded.submission_date;";
                try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                    for (int i = 0; i < subModel.getRowCount(); i++) {
                        int studentId = (int) subModel.getValueAt(i, 0);
                        String scoreStr = subModel.getValueAt(i, 2).toString().trim();
                        String date = subModel.getValueAt(i, 3).toString().trim();

                        if (!scoreStr.isEmpty()) {
                            int score = Integer.parseInt(scoreStr);
                            pstmt.setInt(1, studentId);
                            pstmt.setInt(2, assignmentId);
                            pstmt.setInt(3, score);
                            pstmt.setString(4, date);
                            pstmt.addBatch();
                        }
                    }
                    pstmt.executeBatch();
                    conn.commit();
                    JOptionPane.showMessageDialog(frame, "Grades successfully saved!");
                } catch (Exception ex) {
                    conn.rollback();
                    JOptionPane.showMessageDialog(frame, "Save failed: " + ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
                }
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
        });
    }

    // ----------------------------------------------------
    // 5. EXAMS PANEL
    // ----------------------------------------------------
    private static void createExamsPanel() {
        examsPanel = new JPanel(new GridLayout(2, 1, 15, 15));
        examsPanel.setBorder(new EmptyBorder(15, 15, 15, 15));

        // 1. Assessments Panel (Top)
        JPanel assessPanel = new JPanel(new BorderLayout(10, 10));
        assessPanel.setBorder(new TitledBorder("Exams & Structured Assessments"));

        DefaultTableModel assessModel = new DefaultTableModel(new Object[]{"ID", "Title", "Date", "Max Points"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable assessTable = new JTable(assessModel);
        JScrollPane assessScroll = new JScrollPane(assessTable);
        assessPanel.add(assessScroll, BorderLayout.CENTER);

        JPanel assessForm = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel titleLbl = new JLabel("Title:");
        gbc.gridx = 0; gbc.gridy = 0; assessForm.add(titleLbl, gbc);
        JTextField titleFld = new JTextField(15);
        gbc.gridx = 1; assessForm.add(titleFld, gbc);

        JLabel dateLbl = new JLabel("Exam Date (YYYY-MM-DD):");
        gbc.gridx = 0; gbc.gridy = 1; assessForm.add(dateLbl, gbc);
        JTextField dateFld = new JTextField(10);
        dateFld.setText(LocalDate.now().toString());
        gbc.gridx = 1; assessForm.add(dateFld, gbc);

        JLabel maxLbl = new JLabel("Max Points:");
        gbc.gridx = 0; gbc.gridy = 2; assessForm.add(maxLbl, gbc);
        JTextField maxFld = new JTextField(5);
        maxFld.setText("100");
        gbc.gridx = 1; assessForm.add(maxFld, gbc);

        JButton addAssessBtn = new JButton("Create Assessment");
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        assessForm.add(addAssessBtn, gbc);

        assessPanel.add(assessForm, BorderLayout.EAST);
        examsPanel.add(assessPanel);

        // 2. Grades Panel (Bottom)
        JPanel gradesPanel = new JPanel(new BorderLayout(10, 10));
        gradesPanel.setBorder(new TitledBorder("Student Exam Grades"));

        DefaultTableModel gradesModel = new DefaultTableModel(new Object[]{"Student ID", "Student Name", "Score"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return column == 2; // only score is editable
            }
        };
        JTable gradesTable = new JTable(gradesModel);
        JScrollPane gradesScroll = new JScrollPane(gradesTable);
        gradesPanel.add(gradesScroll, BorderLayout.CENTER);

        JPanel gradesActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        JButton saveGradesBtn = new JButton("Save Exam Grades");
        gradesActions.add(saveGradesBtn);
        gradesPanel.add(gradesActions, BorderLayout.SOUTH);

        examsPanel.add(gradesPanel);

        // Load assessments helper
        Runnable loadAssessments = () -> {
            assessModel.setRowCount(0);
            try (Connection conn = Main.getConnection();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT * FROM assessments ORDER BY date ASC;")) {
                while (rs.next()) {
                    assessModel.addRow(new Object[]{
                            rs.getInt("id"),
                            rs.getString("title"),
                            rs.getString("date"),
                            rs.getInt("max_points")
                    });
                }
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
        };

        loadAssessments.run();

        // Grades loader when selection changes
        assessTable.getSelectionModel().addListSelectionListener(e -> {
            int selectedRow = assessTable.getSelectedRow();
            if (selectedRow == -1) {
                gradesModel.setRowCount(0);
                return;
            }

            int assessmentId = (int) assessModel.getValueAt(selectedRow, 0);
            gradesModel.setRowCount(0);

            String sql = "SELECT s.id as student_id, s.name, g.score " +
                    "FROM students s LEFT JOIN grades g ON s.id = g.student_id AND g.assessment_id = ? " +
                    "ORDER BY s.name ASC;";
            try (Connection conn = Main.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setInt(1, assessmentId);
                try (ResultSet rs = pstmt.executeQuery()) {
                    while (rs.next()) {
                        int score = rs.getObject("score") == null ? -1 : rs.getInt("score");
                        gradesModel.addRow(new Object[]{
                                rs.getInt("student_id"),
                                rs.getString("name"),
                                score == -1 ? "" : score
                        });
                    }
                }
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
        });

        // Add assessment
        addAssessBtn.addActionListener(e -> {
            String title = titleFld.getText().trim();
            String date = dateFld.getText().trim();
            String maxStr = maxFld.getText().trim();

            if (title.isEmpty() || date.isEmpty() || maxStr.isEmpty()) {
                JOptionPane.showMessageDialog(frame, "Please fill in all assessment fields.", "Validation error", JOptionPane.WARNING_MESSAGE);
                return;
            }

            try (Connection conn = Main.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement("INSERT INTO assessments (title, date, max_points) VALUES (?, ?, ?);")) {
                pstmt.setString(1, title);
                pstmt.setString(2, date);
                pstmt.setInt(3, Integer.parseInt(maxStr));
                pstmt.executeUpdate();
                JOptionPane.showMessageDialog(frame, "Assessment created successfully!");
                loadAssessments.run();
                titleFld.setText("");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, "Error creating assessment: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        // Save grades
        saveGradesBtn.addActionListener(e -> {
            int selectedRow = assessTable.getSelectedRow();
            if (selectedRow == -1) {
                JOptionPane.showMessageDialog(frame, "Please select an assessment first.", "Selection Required", JOptionPane.WARNING_MESSAGE);
                return;
            }

            int assessmentId = (int) assessModel.getValueAt(selectedRow, 0);

            try (Connection conn = Main.getConnection()) {
                conn.setAutoCommit(false);
                String sql = "INSERT INTO grades (student_id, assessment_id, score) VALUES (?, ?, ?) " +
                        "ON CONFLICT(student_id, assessment_id) DO UPDATE SET score=excluded.score;";
                try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                    for (int i = 0; i < gradesModel.getRowCount(); i++) {
                        int studentId = (int) gradesModel.getValueAt(i, 0);
                        String scoreStr = gradesModel.getValueAt(i, 2).toString().trim();

                        if (!scoreStr.isEmpty()) {
                            int score = Integer.parseInt(scoreStr);
                            pstmt.setInt(1, studentId);
                            pstmt.setInt(2, assessmentId);
                            pstmt.setInt(3, score);
                            pstmt.addBatch();
                        }
                    }
                    pstmt.executeBatch();
                    conn.commit();
                    JOptionPane.showMessageDialog(frame, "Grades successfully saved!");
                } catch (Exception ex) {
                    conn.rollback();
                    JOptionPane.showMessageDialog(frame, "Save failed: " + ex.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
                }
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
        });
    }
}
