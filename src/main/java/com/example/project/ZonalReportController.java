package com.example.project;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpSession;
import java.sql.*;
import java.util.*;

@Controller
public class ZonalReportController {

    // ✅ Zonal Director Report - All transfers related to his zone
    @GetMapping("/zonal/report")
    @ResponseBody
    public List<Map<String, Object>> getZonalReport(HttpSession session) {
        List<Map<String, Object>> list = new ArrayList<>();
        String username = (String) session.getAttribute("username");
        if (username == null) return list;

        try (Connection con = DriverManager.getConnection("jdbc:mysql://localhost:3306/central_edu", "root", "")) {
            // Find zonal director’s zone
            PreparedStatement ps1 = con.prepareStatement(
                "SELECT z.id, z.zone_name FROM zonal_directors z JOIN users u ON z.id=u.id WHERE u.username=?");
            ps1.setString(1, username);
            ResultSet rs1 = ps1.executeQuery();

            int zonalId = -1;
            String zoneName = null;
            if (rs1.next()) {
                zonalId = rs1.getInt("id");
                zoneName = rs1.getString("zone_name");
            }
            rs1.close();
            ps1.close();

            if (zonalId == -1) return list;

            // Get all transfers where Zonal was involved
            PreparedStatement ps2 = con.prepareStatement(
                "SELECT tr.request_id, tr.teacher_id, tr.from_school, tr.to_school, tr.from_district, tr.to_district, tr.subject, tr.status, tr.current_level, " +
                "u.username AS teacherName, ta.status AS decision, ta.comment, ta.approval_date " +
                "FROM transfer_requests tr " +
                "JOIN users u ON tr.teacher_id=u.id " +
                "LEFT JOIN transfer_approvals ta ON tr.request_id=ta.request_id AND ta.role='Zonal' " +
                "WHERE tr.current_level IN ('Zonal','Provincial','Secretary') OR ta.role='Zonal' " +
                "ORDER BY tr.request_id DESC");
            ResultSet rs2 = ps2.executeQuery();

            while (rs2.next()) {
                Map<String, Object> row = new HashMap<>();
                row.put("request_id", rs2.getInt("request_id"));
                row.put("teacherName", rs2.getString("teacherName"));
                row.put("from_school", rs2.getString("from_school"));
                row.put("to_school", rs2.getString("to_school"));
                row.put("from_district", rs2.getString("from_district"));
                row.put("to_district", rs2.getString("to_district"));
                row.put("subject", rs2.getString("subject"));
                row.put("status", rs2.getString("status"));
                row.put("current_level", rs2.getString("current_level"));
                row.put("decision", rs2.getString("decision"));
                row.put("comment", rs2.getString("comment"));
                row.put("approval_date", rs2.getString("approval_date"));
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
