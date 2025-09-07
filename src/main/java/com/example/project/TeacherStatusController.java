package com.example.project;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpSession;
import java.sql.*;
import java.util.*;

@Controller
public class TeacherStatusController {

    // ✅ Get status of all transfer requests for logged-in teacher
    @GetMapping("/teacher-status")
    @ResponseBody
    public List<Map<String, Object>> getTeacherStatus(HttpSession session) {
        List<Map<String, Object>> list = new ArrayList<>();
        String username = (String) session.getAttribute("username");

        if (username == null) return list;

        try (Connection con = DriverManager.getConnection("jdbc:mysql://localhost:3306/central_edu", "root", "")) {

            // Find teacher id
            PreparedStatement ps1 = con.prepareStatement(
                "SELECT t.id FROM teachers t JOIN users u ON t.id=u.id WHERE u.username=?");
            ps1.setString(1, username);
            ResultSet rs1 = ps1.executeQuery();

            int teacherId = -1;
            if (rs1.next()) {
                teacherId = rs1.getInt("id");
            }
            rs1.close();
            ps1.close();

            if (teacherId == -1) return list;

            // Get all transfer requests of this teacher
            PreparedStatement ps2 = con.prepareStatement(
                "SELECT request_id, from_school, to_school, subject, status, current_level " +
                "FROM transfer_requests WHERE teacher_id=?");
            ps2.setInt(1, teacherId);
            ResultSet rs2 = ps2.executeQuery();

            while (rs2.next()) {
                Map<String, Object> row = new HashMap<>();
                int requestId = rs2.getInt("request_id");
                row.put("request_id", requestId);
                row.put("from_school", rs2.getString("from_school"));
                row.put("to_school", rs2.getString("to_school"));
                row.put("subject", rs2.getString("subject"));
                row.put("status", rs2.getString("status"));
                row.put("current_level", rs2.getString("current_level"));

                // Fetch approvals (principal, zonal, provincial, secretary)
                PreparedStatement ps3 = con.prepareStatement(
                    "SELECT role, status, comment, approval_date " +
                    "FROM transfer_approvals WHERE request_id=? ORDER BY approval_date ASC");
                ps3.setInt(1, requestId);
                ResultSet rs3 = ps3.executeQuery();

                List<Map<String, String>> approvals = new ArrayList<>();
                while (rs3.next()) {
                    Map<String, String> approval = new HashMap<>();
                    approval.put("role", rs3.getString("role"));
                    approval.put("status", rs3.getString("status"));
                    approval.put("comment", rs3.getString("comment"));
                    approval.put("date", rs3.getString("approval_date"));
                    approvals.add(approval);
                }
                row.put("approvals", approvals);

                rs3.close();
                ps3.close();

                list.add(row);
            }

            rs2.close();
            ps2.close();

        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }
}
