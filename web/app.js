// Global Constants
const API_BASE = "http://localhost:8080/api";

// Active session state
let currentUser = null;
let currentRole = null;
let currentToken = null;

// Chart references to allow resetting
let charts = {};

// Selected items for grading
let selectedAssignmentId = null;
let selectedAssessmentId = null;

// ----------------------------------------------------
// BOOTSTRAP / INITIALIZATION
// ----------------------------------------------------
document.addEventListener("DOMContentLoaded", () => {
    initAuth();
    initNavigation();
    initForms();
    
    // Set default date for attendance
    document.getElementById("attendance-date").value = new Date().toISOString().split("T")[0];
});

// Check if user is already logged in
function initAuth() {
    currentToken = localStorage.getItem("token");
    currentUser = localStorage.getItem("username");
    currentRole = localStorage.getItem("role");

    if (currentToken && currentUser && currentRole) {
        showAppView();
    } else {
        showAuthView();
    }
}

// ----------------------------------------------------
// ROUTING & VIEW TOGGLES
// ----------------------------------------------------
function showAuthView() {
    document.getElementById("auth-view").classList.remove("hidden");
    document.getElementById("app-view").classList.add("hidden");
    // Reset inputs
    document.getElementById("login-form").reset();
    document.getElementById("signup-form").reset();
    document.getElementById("login-error").textContent = "";
    document.getElementById("signup-error").textContent = "";
}

function showAppView() {
    document.getElementById("auth-view").classList.add("hidden");
    document.getElementById("app-view").classList.remove("hidden");
    
    document.getElementById("nav-username").textContent = currentUser;
    document.getElementById("nav-role").textContent = currentRole;
    
    // Load default view (Dashboard)
    navigateTo("dashboard");
}

function initNavigation() {
    const menuItems = {
        "menu-dashboard": "dashboard",
        "menu-students": "students",
        "menu-attendance": "attendance",
        "menu-assignments": "assignments",
        "menu-assessments": "assessments"
    };

    Object.keys(menuItems).forEach(menuId => {
        document.getElementById(menuId).addEventListener("click", (e) => {
            e.preventDefault();
            navigateTo(menuItems[menuId]);
        });
    });

    document.getElementById("btn-logout").addEventListener("click", () => {
        logout();
    });
}

function navigateTo(panelName) {
    // Hide all panels
    const panels = ["dashboard", "students", "attendance", "assignments", "assessments"];
    panels.forEach(p => {
        document.getElementById(`panel-${p}`).classList.add("hidden");
        document.getElementById(`menu-${p}`).classList.remove("active");
    });

    // Show active panel
    document.getElementById(`panel-${panelName}`).classList.remove("hidden");
    document.getElementById(`menu-${panelName}`).classList.add("active");

    // Update Header
    const viewTitle = document.getElementById("view-title");
    const viewSubtitle = document.getElementById("view-subtitle");

    switch(panelName) {
        case "dashboard":
            viewTitle.textContent = "Dashboard Overview";
            viewSubtitle.textContent = "Summary stats and performance infographics";
            loadDashboard();
            break;
        case "students":
            viewTitle.textContent = "Student Records";
            viewSubtitle.textContent = "Manage student enrolment and details";
            loadStudents();
            break;
        case "attendance":
            viewTitle.textContent = "Attendance Sheet";
            viewSubtitle.textContent = "Take daily attendance and track history";
            loadAttendance();
            break;
        case "assignments":
            viewTitle.textContent = "Assignments & Submissions";
            viewSubtitle.textContent = "Issue coursework and evaluate student submissions";
            loadAssignments();
            break;
        case "assessments":
            viewTitle.textContent = "Assessments & Exams";
            viewSubtitle.textContent = "Track tests, quizzes, and overall course grades";
            loadAssessments();
            break;
    }
}

// ----------------------------------------------------
// API CLIENT UTILITY
// ----------------------------------------------------
async function apiRequest(endpoint, method = "GET", body = null) {
    const url = `${API_BASE}${endpoint}`;
    const options = {
        method,
        headers: {
            "Content-Type": "application/json"
        }
    };
    if (currentToken) {
        options.headers["Authorization"] = `Bearer ${currentToken}`;
    }
    if (body) {
        options.body = JSON.stringify(body);
    }

    try {
        const response = await fetch(url, options);
        const text = await response.text();
        let data = {};
        if (text) {
            try {
                data = JSON.parse(text);
            } catch (err) {
                // If not JSON, return text
                data = { message: text };
            }
        }
        
        if (!response.ok) {
            throw new Error(data.error || `HTTP error! Status: ${response.status}`);
        }
        return data;
    } catch (error) {
        console.error("API Request Error:", error);
        throw error;
    }
}

// ----------------------------------------------------
// AUTHENTICATION LOGIC
// ----------------------------------------------------
function initForms() {
    // Toggle Login <-> Signup
    const linkToggle = document.getElementById("link-toggle-auth");
    const loginForm = document.getElementById("login-form");
    const signupForm = document.getElementById("signup-form");
    const authTitle = document.getElementById("auth-title");
    const authSubtitle = document.getElementById("auth-subtitle");

    linkToggle.addEventListener("click", (e) => {
        e.preventDefault();
        if (loginForm.classList.contains("hidden")) {
            // Switch to Login
            loginForm.classList.remove("hidden");
            signupForm.classList.add("hidden");
            authTitle.textContent = "Student Management System";
            authSubtitle.textContent = "Sign in to access your dashboard";
            linkToggle.textContent = "Sign Up";
            document.getElementById("toggle-text").firstChild.textContent = "Don't have an account? ";
        } else {
            // Switch to Signup
            loginForm.classList.add("hidden");
            signupForm.classList.remove("hidden");
            authTitle.textContent = "Create Teacher Account";
            authSubtitle.textContent = "Sign up to manage students";
            linkToggle.textContent = "Sign In";
            document.getElementById("toggle-text").firstChild.textContent = "Already have an account? ";
        }
    });

    // Login Form Submit
    loginForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        const username = document.getElementById("login-username").value;
        const password = document.getElementById("login-password").value;
        const errDiv = document.getElementById("login-error");
        errDiv.textContent = "";

        try {
            const data = await apiRequest("/auth/login", "POST", { username, password });
            if (data.success) {
                localStorage.setItem("token", data.token);
                localStorage.setItem("username", data.username);
                localStorage.setItem("role", data.role);
                initAuth();
            }
        } catch (err) {
            errDiv.textContent = err.message || "Invalid credentials.";
        }
    });

    // Signup Form Submit
    signupForm.addEventListener("submit", async (e) => {
        e.preventDefault();
        const username = document.getElementById("signup-username").value;
        const password = document.getElementById("signup-password").value;
        const role = document.getElementById("signup-role").value;
        const errDiv = document.getElementById("signup-error");
        errDiv.textContent = "";

        try {
            const data = await apiRequest("/auth/signup", "POST", { username, password, role });
            if (data.success) {
                alert("Account created successfully! Please log in.");
                linkToggle.click(); // Toggle back to login
            }
        } catch (err) {
            errDiv.textContent = err.message || "Failed to create account.";
        }
    });
}

function logout() {
    localStorage.removeItem("token");
    localStorage.removeItem("username");
    localStorage.removeItem("role");
    currentToken = null;
    currentUser = null;
    currentRole = null;
    showAuthView();
}

// ----------------------------------------------------
// 1. DASHBOARD PANEL & INFOGRAPHICS
// ----------------------------------------------------
async function loadDashboard() {
    try {
        const perfData = await apiRequest("/performance");
        const students = await apiRequest("/students");
        const assignments = await apiRequest("/assignments");
        
        // Update KPIs
        document.getElementById("kpi-total-students").textContent = students.length;
        document.getElementById("kpi-assignments-count").textContent = assignments.length;

        // Calculate Average Attendance Rate
        let totalRate = 0;
        perfData.attendance.forEach(student => {
            totalRate += student.rate;
        });
        const avgAttendance = perfData.attendance.length > 0 ? (totalRate / perfData.attendance.length).toFixed(1) : "0";
        document.getElementById("kpi-attendance-rate").textContent = `${avgAttendance}%`;

        // Calculate Average Assessment Score
        let totalScore = 0;
        let testCount = 0;
        perfData.assessments.forEach(test => {
            if (test.grades_count > 0) {
                totalScore += (test.average / test.max_points) * 100;
                testCount++;
            }
        });
        const avgScore = testCount > 0 ? (totalScore / testCount).toFixed(1) : "0";
        document.getElementById("kpi-avg-score").textContent = `${avgScore}%`;

        // Build Charts
        renderGradeDistChart(perfData.distribution);
        renderAttendanceChart(perfData.attendance);
        renderAssignmentChart(perfData.assignments);
        renderAssessmentChart(perfData.assessments);
    } catch (err) {
        console.error("Failed to load dashboard metrics", err);
    }
}

// Chart 1: Grade Distribution
function renderGradeDistChart(distData) {
    const ctx = document.getElementById("chart-grade-dist").getContext("2d");
    if (charts["gradeDist"]) charts["gradeDist"].destroy();

    const labels = distData.map(d => d.grade);
    const counts = distData.map(d => d.count);

    charts["gradeDist"] = new Chart(ctx, {
        type: 'bar',
        data: {
            labels,
            datasets: [{
                label: 'Students',
                data: counts,
                backgroundColor: 'rgba(99, 102, 241, 0.65)', // Indigo
                borderColor: '#6366f1',
                borderWidth: 1.5,
                borderRadius: 4
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false }
            },
            scales: {
                y: {
                    beginAtZero: true,
                    ticks: { stepSize: 1, color: '#94a3b8' },
                    grid: { color: 'rgba(51, 65, 85, 0.5)' }
                },
                x: {
                    ticks: { color: '#94a3b8' },
                    grid: { display: false }
                }
            }
        }
    });
}

// Chart 2: Student Attendance
function renderAttendanceChart(attendanceData) {
    const ctx = document.getElementById("chart-attendance-rate").getContext("2d");
    if (charts["attendance"]) charts["attendance"].destroy();

    const labels = attendanceData.map(a => a.name);
    const rates = attendanceData.map(a => a.rate);

    charts["attendance"] = new Chart(ctx, {
        type: 'bar',
        data: {
            labels,
            datasets: [{
                label: 'Attendance %',
                data: rates,
                backgroundColor: 'rgba(20, 184, 166, 0.65)', // Teal
                borderColor: '#14b8a6',
                borderWidth: 1.5,
                borderRadius: 4
            }]
        },
        options: {
            indexAxis: 'y',
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false }
            },
            scales: {
                x: {
                    beginAtZero: true,
                    max: 100,
                    ticks: { color: '#94a3b8', callback: value => value + "%" },
                    grid: { color: 'rgba(51, 65, 85, 0.5)' }
                },
                y: {
                    ticks: { color: '#94a3b8' },
                    grid: { display: false }
                }
            }
        }
    });
}

// Chart 3: Assignment Class Averages
function renderAssignmentChart(assignmentData) {
    const ctx = document.getElementById("chart-assignment-avg").getContext("2d");
    if (charts["assignment"]) charts["assignment"].destroy();

    const labels = assignmentData.map(a => a.title);
    const percentages = assignmentData.map(a => (a.average / a.max_points) * 100);

    charts["assignment"] = new Chart(ctx, {
        type: 'line',
        data: {
            labels,
            datasets: [{
                label: 'Class Average %',
                data: percentages,
                borderColor: '#14b8a6',
                backgroundColor: 'rgba(20, 184, 166, 0.1)',
                fill: true,
                tension: 0.3,
                borderWidth: 2,
                pointBackgroundColor: '#14b8a6'
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false }
            },
            scales: {
                y: {
                    beginAtZero: true,
                    max: 100,
                    ticks: { color: '#94a3b8', callback: value => value + "%" },
                    grid: { color: 'rgba(51, 65, 85, 0.5)' }
                },
                x: {
                    ticks: { color: '#94a3b8' },
                    grid: { display: false }
                }
            }
        }
    });
}

// Chart 4: Assessment Averages
function renderAssessmentChart(assessmentData) {
    const ctx = document.getElementById("chart-assessment-avg").getContext("2d");
    if (charts["assessment"]) charts["assessment"].destroy();

    const labels = assessmentData.map(a => a.title);
    const percentages = assessmentData.map(a => (a.average / a.max_points) * 100);

    charts["assessment"] = new Chart(ctx, {
        type: 'bar',
        data: {
            labels,
            datasets: [{
                label: 'Exam Average %',
                data: percentages,
                backgroundColor: 'rgba(129, 140, 248, 0.65)', // Indigo Light
                borderColor: '#818cf8',
                borderWidth: 1.5,
                borderRadius: 4
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false }
            },
            scales: {
                y: {
                    beginAtZero: true,
                    max: 100,
                    ticks: { color: '#94a3b8', callback: value => value + "%" },
                    grid: { color: 'rgba(51, 65, 85, 0.5)' }
                },
                x: {
                    ticks: { color: '#94a3b8' },
                    grid: { display: false }
                }
            }
        }
    });
}

// ----------------------------------------------------
// 2. STUDENTS MANAGEMENT (CRUD)
// ----------------------------------------------------
async function loadStudents() {
    const tbody = document.getElementById("list-students-body");
    tbody.innerHTML = '<tr><td colspan="5" class="text-secondary" style="text-align:center;">Loading students...</td></tr>';
    
    // Hide form
    document.getElementById("student-form-card").classList.add("hidden");
    
    try {
        const students = await apiRequest("/students");
        tbody.innerHTML = "";
        
        if (students.length === 0) {
            tbody.innerHTML = '<tr><td colspan="5" class="text-secondary" style="text-align:center;">No students enrolled yet.</td></tr>';
            return;
        }

        students.forEach(student => {
            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td>${student.id}</td>
                <td><strong>${student.name}</strong></td>
                <td>${student.email}</td>
                <td>${student.enrollment_date}</td>
                <td>
                    <button class="btn-action btn-edit" onclick="showEditStudent(${student.id}, '${escapeHtml(student.name)}', '${escapeHtml(student.email)}')">Edit</button>
                    <button class="btn-action btn-delete" onclick="deleteStudent(${student.id})">Delete</button>
                </td>
            `;
            tbody.appendChild(tr);
        });
    } catch (err) {
        tbody.innerHTML = '<tr><td colspan="5" class="error-message" style="text-align:center;">Failed to load students.</td></tr>';
    }
}

// Add student form trigger
document.getElementById("btn-show-add-student").addEventListener("click", () => {
    document.getElementById("student-form-title").textContent = "Add Student Record";
    document.getElementById("student-id").value = "";
    document.getElementById("student-form").reset();
    document.getElementById("student-form-card").classList.remove("hidden");
});

document.getElementById("btn-cancel-student").addEventListener("click", () => {
    document.getElementById("student-form-card").classList.add("hidden");
});

// Add or edit submit
document.getElementById("student-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const id = document.getElementById("student-id").value;
    const name = document.getElementById("student-name").value;
    const email = document.getElementById("student-email").value;

    const payload = { name, email };
    
    try {
        if (id) {
            // Edit
            await apiRequest(`/students?id=${id}`, "PUT", payload);
        } else {
            // Create
            await apiRequest("/students", "POST", payload);
        }
        loadStudents();
    } catch (err) {
        alert(err.message || "Failed to save student.");
    }
});

function showEditStudent(id, name, email) {
    document.getElementById("student-form-title").textContent = "Edit Student Record";
    document.getElementById("student-id").value = id;
    document.getElementById("student-name").value = name;
    document.getElementById("student-email").value = email;
    document.getElementById("student-form-card").classList.remove("hidden");
    document.getElementById("student-form-card").scrollIntoView({ behavior: 'smooth' });
}

async function deleteStudent(id) {
    if (!confirm("Are you sure you want to delete this student? All attendance, grades, and submissions for this student will be deleted.")) {
        return;
    }
    try {
        await apiRequest(`/students?id=${id}`, "DELETE");
        loadStudents();
    } catch (err) {
        alert(err.message || "Failed to delete student.");
    }
}

// ----------------------------------------------------
// 3. ATTENDANCE SHEET MANAGEMENT
// ----------------------------------------------------
async function loadAttendance() {
    const dateInput = document.getElementById("attendance-date");
    const tbody = document.getElementById("list-attendance-body");
    tbody.innerHTML = '<tr><td colspan="4" class="text-secondary" style="text-align:center;">Loading roll...</td></tr>';

    try {
        const url = `/attendance?date=${dateInput.value}`;
        const records = await apiRequest(url);
        tbody.innerHTML = "";

        if (records.length === 0) {
            tbody.innerHTML = '<tr><td colspan="4" class="text-secondary" style="text-align:center;">No students enrolled. Add students to track attendance.</td></tr>';
            return;
        }

        records.forEach(rec => {
            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td>${rec.student_id}</td>
                <td><strong>${rec.name}</strong></td>
                <td>${rec.email}</td>
                <td>
                    <div class="attendance-options" data-student-id="${rec.student_id}">
                        <label class="radio-label">
                            <input type="radio" name="att-${rec.student_id}" value="Present" ${rec.status === 'Present' ? 'checked' : ''}> Present
                        </label>
                        <label class="radio-label">
                            <input type="radio" name="att-${rec.student_id}" value="Absent" ${rec.status === 'Absent' ? 'checked' : ''}> Absent
                        </label>
                        <label class="radio-label">
                            <input type="radio" name="att-${rec.student_id}" value="Late" ${rec.status === 'Late' ? 'checked' : ''}> Late
                        </label>
                    </div>
                </td>
            `;
            tbody.appendChild(tr);
        });
    } catch (err) {
        tbody.innerHTML = '<tr><td colspan="4" class="error-message" style="text-align:center;">Failed to load attendance list.</td></tr>';
    }
}

document.getElementById("btn-load-attendance").addEventListener("click", () => {
    loadAttendance();
});

document.getElementById("btn-save-attendance").addEventListener("click", async () => {
    const date = document.getElementById("attendance-date").value;
    const containers = document.querySelectorAll(".attendance-options");
    let successCount = 0;
    
    // Save sequentially to local server
    for (let c of containers) {
        const studentId = c.getAttribute("data-student-id");
        const checkedRadio = c.querySelector(`input[name="att-${studentId}"]:checked`);
        if (checkedRadio) {
            const status = checkedRadio.value;
            try {
                await apiRequest("/attendance", "POST", { student_id: studentId, date, status });
                successCount++;
            } catch (err) {
                console.error(`Failed to record attendance for student ${studentId}`, err);
            }
        }
    }
    
    alert(`Successfully recorded attendance for ${successCount} students.`);
    loadAttendance();
});

// ----------------------------------------------------
// 4. COURSEWORK / ASSIGNMENTS MANAGEMENT & GRADING
// ----------------------------------------------------
async function loadAssignments() {
    const tbody = document.getElementById("list-assignments-body");
    tbody.innerHTML = '<tr><td colspan="4" class="text-secondary" style="text-align:center;">Loading...</td></tr>';
    
    // Reset selection
    selectedAssignmentId = null;
    document.getElementById("submissions-container").classList.add("hidden");
    document.getElementById("submission-header-title").textContent = "Select an Assignment to Enter Grades";
    
    try {
        const assignments = await apiRequest("/assignments");
        tbody.innerHTML = "";

        if (assignments.length === 0) {
            tbody.innerHTML = '<tr><td colspan="4" class="text-secondary" style="text-align:center;">No coursework assignments.</td></tr>';
            return;
        }

        assignments.forEach(assign => {
            const tr = document.createElement("tr");
            tr.className = "clickable-row";
            tr.setAttribute("data-id", assign.id);
            tr.innerHTML = `
                <td><strong>${assign.title}</strong></td>
                <td>${assign.due_date}</td>
                <td>${assign.max_points}</td>
                <td><button class="btn-action btn-edit">Grade</button></td>
            `;
            
            // Add click row to select assignment for grading
            tr.addEventListener("click", () => {
                // Clear selection classes
                document.querySelectorAll("#table-assignments tbody tr").forEach(row => row.classList.remove("selected"));
                tr.classList.add("selected");
                selectAssignment(assign.id, assign.title, assign.max_points);
            });

            tbody.appendChild(tr);
        });
    } catch (err) {
        tbody.innerHTML = '<tr><td colspan="4" class="error-message" style="text-align:center;">Failed to load assignments.</td></tr>';
    }
}

// Create new coursework assignment
document.getElementById("assignment-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const title = document.getElementById("assignment-title").value;
    const due_date = document.getElementById("assignment-due-date").value;
    const max_points = document.getElementById("assignment-points").value;

    try {
        await apiRequest("/assignments", "POST", { title, due_date, max_points });
        document.getElementById("assignment-form").reset();
        loadAssignments();
    } catch (err) {
        alert(err.message || "Failed to create assignment.");
    }
});

// Load submissions grading panel for selected assignment
async function selectAssignment(id, title, maxPoints) {
    selectedAssignmentId = id;
    const container = document.getElementById("submissions-container");
    const headerTitle = document.getElementById("submission-header-title");
    const tbody = document.getElementById("list-submissions-body");
    
    headerTitle.textContent = `Grades: ${title}`;
    tbody.innerHTML = '<tr><td colspan="3" class="text-secondary" style="text-align:center;">Loading submissions...</td></tr>';
    container.classList.remove("hidden");

    try {
        const submissions = await apiRequest(`/submissions?assignment_id=${id}`);
        tbody.innerHTML = "";

        if (submissions.length === 0) {
            tbody.innerHTML = '<tr><td colspan="3" class="text-secondary" style="text-align:center;">No students enrolled.</td></tr>';
            return;
        }

        submissions.forEach(sub => {
            const currentScore = sub.score === -1 ? "" : sub.score;
            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td><strong>${sub.name}</strong></td>
                <td>
                    <input type="number" class="input-score" data-student-id="${sub.student_id}" max="${maxPoints}" min="0" value="${currentScore}" placeholder="-">
                </td>
                <td class="text-secondary">/ ${maxPoints}</td>
            `;
            tbody.appendChild(tr);
        });
    } catch (err) {
        tbody.innerHTML = '<tr><td colspan="3" class="error-message" style="text-align:center;">Failed to load submissions.</td></tr>';
    }
}

// Save coursework submission scores
document.getElementById("btn-save-submissions").addEventListener("click", async () => {
    if (!selectedAssignmentId) return;
    
    const inputs = document.querySelectorAll("#list-submissions-body .input-score");
    let successCount = 0;

    for (let input of inputs) {
        const studentId = input.getAttribute("data-student-id");
        const score = input.value;
        
        // If empty, skip
        if (score === "") continue;

        try {
            await apiRequest("/submissions", "POST", {
                student_id: studentId,
                assignment_id: selectedAssignmentId,
                score: parseInt(score),
                submission_date: new Date().toISOString().split("T")[0]
            });
            successCount++;
        } catch (err) {
            console.error(`Failed to save grade for student ${studentId}`, err);
        }
    }

    alert(`Successfully saved ${successCount} assignment scores.`);
    // Reload dashboard in background
    loadDashboard();
});

// ----------------------------------------------------
// 5. EXAMS & ASSESSMENTS MANAGEMENT & GRADING
// ----------------------------------------------------
async function loadAssessments() {
    const tbody = document.getElementById("list-assessments-body");
    tbody.innerHTML = '<tr><td colspan="4" class="text-secondary" style="text-align:center;">Loading...</td></tr>';

    // Reset selection
    selectedAssessmentId = null;
    document.getElementById("grades-container").classList.add("hidden");
    document.getElementById("grades-header-title").textContent = "Select an Assessment to Enter Grades";

    try {
        const assessments = await apiRequest("/assessments");
        tbody.innerHTML = "";

        if (assessments.length === 0) {
            tbody.innerHTML = '<tr><td colspan="4" class="text-secondary" style="text-align:center;">No assessments.</td></tr>';
            return;
        }

        assessments.forEach(ass => {
            const tr = document.createElement("tr");
            tr.className = "clickable-row";
            tr.setAttribute("data-id", ass.id);
            tr.innerHTML = `
                <td><strong>${ass.title}</strong></td>
                <td>${ass.date}</td>
                <td>${ass.max_points}</td>
                <td><button class="btn-action btn-edit">Grade</button></td>
            `;

            // Add click row to select assessment for grading
            tr.addEventListener("click", () => {
                // Clear selection classes
                document.querySelectorAll("#table-assessments tbody tr").forEach(row => row.classList.remove("selected"));
                tr.classList.add("selected");
                selectAssessment(ass.id, ass.title, ass.max_points);
            });

            tbody.appendChild(tr);
        });
    } catch (err) {
        tbody.innerHTML = '<tr><td colspan="4" class="error-message" style="text-align:center;">Failed to load assessments.</td></tr>';
    }
}

// Create new exam/assessment
document.getElementById("assessment-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const title = document.getElementById("assessment-title").value;
    const date = document.getElementById("assessment-date").value;
    const max_points = document.getElementById("assessment-points").value;

    try {
        await apiRequest("/assessments", "POST", { title, date, max_points });
        document.getElementById("assessment-form").reset();
        loadAssessments();
    } catch (err) {
        alert(err.message || "Failed to create assessment.");
    }
});

// Load student grades panel for selected assessment
async function selectAssessment(id, title, maxPoints) {
    selectedAssessmentId = id;
    const container = document.getElementById("grades-container");
    const headerTitle = document.getElementById("grades-header-title");
    const tbody = document.getElementById("list-grades-body");

    headerTitle.textContent = `Grades: ${title}`;
    tbody.innerHTML = '<tr><td colspan="3" class="text-secondary" style="text-align:center;">Loading grades...</td></tr>';
    container.classList.remove("hidden");

    try {
        const grades = await apiRequest(`/grades?assessment_id=${id}`);
        tbody.innerHTML = "";

        if (grades.length === 0) {
            tbody.innerHTML = '<tr><td colspan="3" class="text-secondary" style="text-align:center;">No students enrolled.</td></tr>';
            return;
        }

        grades.forEach(gr => {
            const currentScore = gr.score === -1 ? "" : gr.score;
            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td><strong>${gr.name}</strong></td>
                <td>
                    <input type="number" class="input-score" data-student-id="${gr.student_id}" max="${maxPoints}" min="0" value="${currentScore}" placeholder="-">
                </td>
                <td class="text-secondary">/ ${maxPoints}</td>
            `;
            tbody.appendChild(tr);
        });
    } catch (err) {
        tbody.innerHTML = '<tr><td colspan="3" class="error-message" style="text-align:center;">Failed to load grades.</td></tr>';
    }
}

// Save exam assessment grades
document.getElementById("btn-save-grades").addEventListener("click", async () => {
    if (!selectedAssessmentId) return;

    const inputs = document.querySelectorAll("#list-grades-body .input-score");
    let successCount = 0;

    for (let input of inputs) {
        const studentId = input.getAttribute("data-student-id");
        const score = input.value;

        // If empty, skip
        if (score === "") continue;

        try {
            await apiRequest("/grades", "POST", {
                student_id: studentId,
                assessment_id: selectedAssessmentId,
                score: parseInt(score)
            });
            successCount++;
        } catch (err) {
            console.error(`Failed to save grade for student ${studentId}`, err);
        }
    }

    alert(`Successfully saved ${successCount} assessment grades.`);
    // Reload dashboard in background
    loadDashboard();
});

// ----------------------------------------------------
// SANITIZING HELPER
// ----------------------------------------------------
function escapeHtml(str) {
    if (typeof str !== 'string') return '';
    return str.replace(/&/g, "&amp;")
              .replace(/</g, "&lt;")
              .replace(/>/g, "&gt;")
              .replace(/"/g, "&quot;")
              .replace(/'/g, "&#039;");
}
