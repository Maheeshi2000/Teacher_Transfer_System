package com.example.project;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpSession;
import java.sql.*;
import java.util.HashMap;
import java.util.Map;

@Controller
public class VacancyController {

    // 🔹 Get logged-in principal info (for auto-fill form)
    @GetMapping("/principal-info")
    @ResponseBody
    public Map<String, String> getPrincipalInfo(HttpSession session) {
        Map<String, String> response = new HashMap<>();
        String username = (String) session.getAttribute("username");

        if (username == null) {
            response.put("error", "Session expired. Please log in again.");
            return response;
        }

        try {
            Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "");

            PreparedStatement ps = con.prepareStatement(
                "SELECT p.id, p.school_name, p.school_address, p.district " +
                "FROM principals p JOIN users u ON p.id = u.id WHERE u.username=?");
            ps.setString(1, username);

            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                session.setAttribute("principalId", rs.getInt("id")); // ✅ save for later
                response.put("school_name", rs.getString("school_name"));
                response.put("school_address", rs.getString("school_address"));
                response.put("district", rs.getString("district"));
            }
            rs.close();
            ps.close();
            con.close();

        } catch (Exception e) {
            e.printStackTrace();
            response.put("error", "Database error.");
        }

        return response;
    }

    // 🔹 Add vacancy (principal id + auto-filled details + subject)
    @PostMapping("/add-vacancy")
    @ResponseBody
    public String addVacancy(@RequestParam String subject, HttpSession session) {

        Integer principalId = (Integer) session.getAttribute("principalId");
        String username = (String) session.getAttribute("username");

        if (principalId == null || username == null) {
            return "<script>alert('Session expired. Please log in again.'); window.location.href='/loging.html';</script>";
        }

        try {
            Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "");

            // Get school details again for consistency
            PreparedStatement ps1 = con.prepareStatement(
                "SELECT school_name, school_address, district FROM principals WHERE id=?");
            ps1.setInt(1, principalId);
            ResultSet rs = ps1.executeQuery();

            String schoolName = "";
            String schoolAddress = "";
            String district = "";

            if (rs.next()) {
                schoolName = rs.getString("school_name");
                schoolAddress = rs.getString("school_address");
                district = rs.getString("district");
            }
            rs.close();
            ps1.close();

            // Insert vacancy
            PreparedStatement ps2 = con.prepareStatement(
                "INSERT INTO vacancies (principal_id, school_name, school_address, district, subject) VALUES (?, ?, ?, ?, ?)");
            ps2.setInt(1, principalId);
            ps2.setString(2, schoolName);
            ps2.setString(3, schoolAddress);
            ps2.setString(4, district);
            ps2.setString(5, subject);

            int rows = ps2.executeUpdate();

            ps2.close();
            con.close();

            if (rows > 0) {
                return "<script>alert('Vacancy added successfully!'); window.location.href='/pages/principal/principal-add-vacancy.html';</script>";
            } else {
                return "<script>alert('Failed to add vacancy!'); window.location.href='/pages/principal/principal-add-vacancy.html';</script>";
            }

        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Database error!'); window.location.href='/pages/principal/principal-add-vacancy.html';</script>";
        }
    }
}
