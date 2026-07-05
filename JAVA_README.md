# Java System Architecture & Documentation

This document explains the Java design, architectural patterns, and libraries utilized to power the Student Management Platform's backend API (Servlets) and desktop interface (Swing).

---

## 1. System Components & Flow

The system runs a **dual-interface model** where a single Java program launches both a lightweight local HTTP backend (serving web clients) and a desktop Swing GUI (serving administrative users) concurrently. Both interfaces share the same underlying SQLite database (`students.db`).

```
              ┌────────────────────────┐
              │    Main Entrypoint     │
              └───────────┬────────────┘
                          │
            ┌─────────────┴─────────────┐
            ▼                           ▼
┌───────────────────────┐   ┌───────────────────────┐
│  Sun HttpServer (8080)│   │  Swing Desktop App    │
└───────────┬───────────┘   └───────────┬───────────┘
            │                           │
            ▼                           │
┌───────────────────────┐               │
│    ServletAdapter     │               │
└───────────┬───────────┘               │
            │                           │
            ▼                           │
┌───────────────────────┐               │
│ HttpServlet Subclasses│               │
└───────────┬───────────┘               │
            │                           │
            └─────────────┬─────────────┘
                          │
                          ▼
            ┌───────────────────────┐
            │   SQLite JDBC Driver  │
            └───────────┬───────────┘
                        ▼
            ┌───────────────────────┐
            │      students.db      │
            └───────────────────────┘
```

---

## 2. Servlets Feature (Backend Rest API)

### What are Servlets?
Java Servlets are standard server-side components (`javax.servlet.http.HttpServlet`) designed to process and respond to incoming client requests over HTTP. They form the foundational web architecture of Java Enterprise systems.

### Why Servlets are Used Here
Using standard Servlets provides proper request-response abstractions (`HttpServletRequest` and `HttpServletResponse`) and makes the web layer decoupled and ready to port to any standard Java application server (such as Tomcat, Jetty, or Wildfly) if scaled.

### How they are Implemented: The `ServletAdapter` Bridge
To keep the platform **100% portable**, lightweight, and runnable without downloading heavy server runtimes, the project implements a custom **`ServletAdapter`** bridging pattern:
1. **Host Server**: We use the native JDK `com.sun.net.httpserver.HttpServer`.
2. **Adapter Pattern**: `ServletAdapter` implements `com.sun.net.httpserver.HttpHandler`.
3. **Dynamic Proxying**: It creates standard `HttpServletRequest` and `HttpServletResponse` instances at runtime using **JDK Dynamic Proxies** (`java.lang.reflect.Proxy`). 
4. **Execution**: Incoming requests are intercepted, translated into request/response proxies, and dispatched to the servlet's `service(req, resp)` method. Response payloads written to the servlet's output stream are buffered and sent back through the host server.

This architecture offers the best of both worlds: standard Servlet API compatibility with zero heavyweight overhead.

---

## 3. Java Swing Feature (Desktop GUI)

### What is Swing?
Swing is Java's lightweight GUI widget toolkit. It is platform-independent and supports a customizable pluggable look-and-feel.

### Why Swing is Used Here
Swing provides a native desktop interface allowing offline administrative workflows. It connects directly to the local SQLite database, offering high performance and instantaneous feedback.

### How it is Implemented: Premium UI/UX Design
To elevate the visual appeal of standard Swing, the app utilizes the following design choices:
* **FlatLaf Look & Feel**: We load `FlatDarkLaf` (IntelliJ-themed dark look-and-feel) to provide a modern, sleek, and high-contrast professional visual layout.
* **Authentication Dialog**: Access is guarded by a modal login dialog validating credentials against SHA-256 hashed password records stored in the `users` table.
* **Navigation Shell**: A structured Sidebar menu (West) controls a `CardLayout` in the main panel (Center), enabling fast, flicker-free panel swapping.
* **Interactive Dashboard**:
  - Displays high-level analytics cards showing total students, coursework count, and average attendance.
  - Features a custom canvas class (**`GradeChartPanel`**) overriding `paintComponent` to draw a gorgeous gradient-filled bar chart visualizing student grade distributions.
* **Granular Management Panels**:
  - **Students**: Complete CRUD management with an automated table selection autofill form.
  - **Attendance**: Date-specific roll-call logs with inline JTable dropdown editing.
  - **Coursework & Exams**: Master-detail layouts managing assignments/assessments (top) and submitting student grades (bottom).

---

## 4. Third-Party Libraries

All libraries are managed portably and saved inside the `/lib` directory:
1. `javax.servlet-api.jar` (v4.0.1): Contains the specifications, classes, and interfaces for building HTTP servlets.
2. `flatlaf.jar` (v3.4.1): FormDev FlatLaf library delivering premium dark flat styling.
3. `sqlite-jdbc.jar` (v3.45.3.0): The database connection driver.
4. `slf4j-api.jar` & `slf4j-simple.jar` (v1.7.36): Simple logger facade used by the JDBC driver.

---

## 5. Compiling and Launching

1. Execute dependency setup:
   ```powershell
   python setup_env.py
   ```
2. Compile and launch:
   ```powershell
   .\compile_and_run.ps1
   ```
   *This starts the HTTP servlet container in the background (serving http://localhost:8080) and immediately launches the Swing GUI window.*
