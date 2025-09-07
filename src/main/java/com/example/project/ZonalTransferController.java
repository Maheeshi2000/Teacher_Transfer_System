package com.example.project;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpSession;
import java.sql.*;
import java.util.*;

@Controller
public class ZonalTransferController {

    // ✅ Manage transfer requests (filter + search)
    @GetMapping("/zonal/manage-requests")
    @ResponseBody
    public List<Map<String, Object>> getRequests(@RequestParam String status,
                                                 @RequestParam String search,
                                                 HttpSession session) {
        List<Map<String, Object>> list = new ArrayList<>();
        try (Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "")) {

            String sql = "SELECT tr.request_id, t.first_name, t.last_name, " +
                         "tr.from_school, tr.from_district, tr.to_school, tr.to_district, " +
                         "tr.subject, tr.status " +
                         "FROM transfer_requests tr " +
                         "JOIN teachers t ON tr.teacher_id = t.id " +
                         "WHERE (tr.from_school LIKE ? OR tr.to_school LIKE ? " +
                         "OR t.first_name LIKE ? OR t.last_name LIKE ? OR tr.subject LIKE ?)";

            if (!status.equals("ALL")) {
                sql += " AND tr.status=?";
            }

            PreparedStatement ps = con.prepareStatement(sql);
            ps.setString(1, "%" + search + "%");
            ps.setString(2, "%" + search + "%");
            ps.setString(3, "%" + search + "%");
            ps.setString(4, "%" + search + "%");
            ps.setString(5, "%" + search + "%");

            if (!status.equals("ALL")) {
                ps.setString(6, status);
            }

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Map<String, Object> row = new HashMap<>();
                row.put("request_id", rs.getInt("request_id"));
                row.put("teacherName", rs.getString("first_name") + " " + rs.getString("last_name"));
                row.put("from_school", rs.getString("from_school"));
                row.put("from_district", rs.getString("from_district"));
                row.put("to_school", rs.getString("to_school"));
                row.put("to_district", rs.getString("to_district"));
                row.put("subject", rs.getString("subject"));
                row.put("status", rs.getString("status"));
                list.add(row);
            }

            rs.close();
            ps.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    // ✅ Update transfer request (Approve, Reject, Return)
    @PostMapping("/zonal/update-request")
    @ResponseBody
    public String updateRequest(@RequestParam int requestId,
                                @RequestParam String action,
                                @RequestParam(required = false) String comment) {
        try (Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "")) {

            String status;
            if ("APPROVE".equalsIgnoreCase(action)) status = "APPROVED";
            else if ("REJECT".equalsIgnoreCase(action)) status = "REJECTED";
            else status = "RETURNED";

            String sql = "UPDATE transfer_requests SET status=?, zonal_comment=? WHERE request_id=?";
            PreparedStatement ps = con.prepareStatement(sql);
            ps.setString(1, status);
            ps.setString(2, comment);
            ps.setInt(3, requestId);
            ps.executeUpdate();
            ps.close();

            return "<script>alert('Request " + status + " successfully!'); window.location.href='/pages/zonal/zonal-transfer.html';</script>";
        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Error updating request'); window.location.href='/pages/zonal/zonal-transfer.html';</script>";
        }
    }
}
