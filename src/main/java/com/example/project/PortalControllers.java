package com.example.project;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpSession;
import java.sql.*;

@Controller
public class PortalControllers {

    // 🔹 Handle Login
    @PostMapping("/PortalControllers")
    @ResponseBody
    public String login(@RequestParam String username,
                        @RequestParam String password,
                        HttpSession session) {

        String role = null;
        String loggedUser = null;

        try {
            Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "");

            PreparedStatement ps = con.prepareStatement(
                "SELECT username, role FROM users WHERE username=? AND password=?");
            ps.setString(1, username);
            ps.setString(2, password);

            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                role = rs.getString("role");
                loggedUser = rs.getString("username");

                // ✅ Save role + username in session
                session.setAttribute("role", role);
                session.setAttribute("username", loggedUser);
            }

            rs.close();
            ps.close();
            con.close();
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (role != null) {
            switch (role) {
                case "teacher":
                    return "<script>window.location.href='/pages/teacher/teacher-portal.html'</script>";
                case "principal":
                    return "<script>window.location.href='/pages/principal/principal-portal.html'</script>";
                case "zonal":
                    return "<script>window.location.href='/pages/zonal/zonal-portal.html'</script>";
                case "provincial":
                    return "<script>window.location.href='/pages/provincial/provincial-portal.html'</script>";
                case "secretary":
                    return "<script>window.location.href='/pages/secretary/secretary-portal.html'</script>";
                case "admin":
                    return "<script>window.location.href='/pages/admin/admin-portal.html'</script>";
            }
        }

        // ❌ Invalid login → back to loging.html
        return "<script>alert('Invalid username or password'); window.location.href='/loging.html';</script>";
    }

    // 🔹 Teacher portal
    @GetMapping("/teacher-portal")
    @ResponseBody
    public String teacherPortal(HttpSession session) {
        if (!"teacher".equals(session.getAttribute("role"))) {
            return "redirect:/loging.html?error=true";
        }
        String username = (String) session.getAttribute("username");
        return "<h2>Welcome Teacher: " + username + "</h2>" +
               "<a href='/pages/teacher/teacher-portal.html'>Go to Portal</a>";
    }

    // 🔹 Principal portal
    @GetMapping("/principal-portal")
    @ResponseBody
    public String principalPortal(HttpSession session) {
        if (!"principal".equals(session.getAttribute("role"))) {
            return "redirect:/loging.html?error=true";
        }
        String username = (String) session.getAttribute("username");
        return "<h2>Welcome Principal: " + username + "</h2>" +
               "<a href='/pages/principal/principal-portal.html'>Go to Portal</a>";
    }

    // 🔹 Zonal portal
    @GetMapping("/zonal-portal")
    @ResponseBody
    public String zonalPortal(HttpSession session) {
        if (!"zonal".equals(session.getAttribute("role"))) {
            return "redirect:/loging.html?error=true";
        }
        String username = (String) session.getAttribute("username");
        return "<h2>Welcome Zonal Director: " + username + "</h2>" +
               "<a href='/pages/zonal/zonal-portal.html'>Go to Portal</a>";
    }

    // 🔹 Provincial portal
    @GetMapping("/provincial-portal")
    @ResponseBody
    public String provincialPortal(HttpSession session) {
        if (!"provincial".equals(session.getAttribute("role"))) {
            return "redirect:/loging.html?error=true";
        }
        String username = (String) session.getAttribute("username");
        return "<h2>Welcome Provincial Director: " + username + "</h2>" +
               "<a href='/pages/provincial/provincial-portal.html'>Go to Portal</a>";
    }

    // 🔹 Secretary portal
    @GetMapping("/secretary-portal")
    @ResponseBody
    public String secretaryPortal(HttpSession session) {
        if (!"secretary".equals(session.getAttribute("role"))) {
            return "redirect:/loging.html?error=true";
        }
        String username = (String) session.getAttribute("username");
        return "<h2>Welcome Secretary: " + username + "</h2>" +
               "<a href='/pages/secretary/secretary-portal.html'>Go to Portal</a>";
    }
}
