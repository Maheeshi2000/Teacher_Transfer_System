package com.example.project;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.sql.*;
import java.util.*;

@Controller
public class ProvincialApprovalController {

    // --- helpers ---
    private Integer getUserIdByUsername(Connection con, String username, String roleLowercase) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT id FROM users WHERE username=? AND role=?")) {
            ps.setString(1, username);
            ps.setString(2, roleLowercase); // 'provincial'
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("id");
            }
        }
        return null;
    }

    // ✅ Items waiting at Provincial (no Provincial decision yet)
    @GetMapping("/provincial/pending-requests")
    @ResponseBody
    public List<Map<String,Object>> pending(HttpSession session) {
        List<Map<String,Object>> out = new ArrayList<>();
        // (optionally check session role)
        try (Connection con = DriverManager.getConnection("jdbc:mysql://localhost:3306/central_edu","root","")) {
            String sql =
                    "SELECT tr.request_id, u.username AS teacherName, tr.from_school, tr.from_district, " +
                    "       tr.to_school, tr.to_district, tr.subject, tr.submitted_form, tr.supporting_docs " +
                    "FROM transfer_requests tr " +
                    "JOIN users u ON tr.teacher_id = u.id " +
                    "WHERE tr.current_level='Provincial' " +
                    "AND NOT EXISTS ( " +
                    "  SELECT 1 FROM transfer_approvals ta " +
                    "  WHERE ta.request_id=tr.request_id AND ta.role='Provincial' " +
                    ") " +
                    "ORDER BY tr.request_id DESC";
            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String,Object> row = new HashMap<>();
                    row.put("request_id", rs.getInt("request_id"));
                    row.put("teacherName", rs.getString("teacherName"));
                    row.put("from_school", rs.getString("from_school"));
                    row.put("from_district", rs.getString("from_district"));
                    row.put("to_school", rs.getString("to_school"));
                    row.put("to_district", rs.getString("to_district"));
                    row.put("subject", rs.getString("subject"));
                    // choose one doc to link
                    String bundle = rs.getString("submitted_form");
                    if (bundle == null || bundle.isBlank()) bundle = rs.getString("supporting_docs");
                    row.put("bundle", (bundle==null||bundle.isBlank()) ? "#" : bundle);
                    out.add(row);
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
        return out;
    }

    // ✅ APPROVE → push to Secretary
    @PostMapping("/provincial/approve-request")
    @ResponseBody
    public String approve(@RequestParam int requestId,
                          @RequestParam(required=false) String comment,
                          HttpSession session) {
        String username = (String) session.getAttribute("username");
        if (username == null) {
            return "<script>alert('Session expired. Please login.'); window.location.href='/pages/loging.html';</script>";
        }
        try (Connection con = DriverManager.getConnection("jdbc:mysql://localhost:3306/central_edu","root","")) {
            Integer provincialId = getUserIdByUsername(con, username, "provincial");
            if (provincialId == null) {
                return "<script>alert('Unauthorized.'); window.location.href='/pages/loging.html';</script>";
            }

            // Move to Secretary (IMPORTANT: exact ENUM case 'Secretary')
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE transfer_requests SET status='Pending', current_level='Secretary' WHERE request_id=?")) {
                ps.setInt(1, requestId);
                ps.executeUpdate();
            }

            // Record Provincial approval
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO transfer_approvals(request_id, role, approved_by, status, comment) " +
                    "VALUES (?, 'Provincial', ?, 'Approved', ?)")) {
                ps.setInt(1, requestId);
                ps.setInt(2, provincialId);
                ps.setString(3, comment);
                ps.executeUpdate();
            }

            return "<script>alert('Approved and sent to Secretary.'); window.location.href='/pages/provincial/provincial-approvals.html';</script>";
        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Error approving.'); window.location.href='/pages/provincial/provincial-approvals.html';</script>";
        }
    }

    // ❌ REJECT → stays finalized at Provincial
    @PostMapping("/provincial/reject-request")
    @ResponseBody
    public String reject(@RequestParam int requestId,
                         @RequestParam String comment,
                         HttpSession session) {
        String username = (String) session.getAttribute("username");
        if (username == null) {
            return "<script>alert('Session expired. Please login.'); window.location.href='/pages/loging.html';</script>";
        }
        try (Connection con = DriverManager.getConnection("jdbc:mysql://localhost:3306/central_edu","root","")) {
            Integer provincialId = getUserIdByUsername(con, username, "provincial");
            if (provincialId == null) {
                return "<script>alert('Unauthorized.'); window.location.href='/pages/loging.html';</script>";
            }

            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE transfer_requests SET status='Rejected', current_level='Provincial' WHERE request_id=?")) {
                ps.setInt(1, requestId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO transfer_approvals(request_id, role, approved_by, status, comment) " +
                    "VALUES (?, 'Provincial', ?, 'Rejected', ?)")) {
                ps.setInt(1, requestId);
                ps.setInt(2, provincialId);
                ps.setString(3, comment);
                ps.executeUpdate();
            }

            return "<script>alert('Rejected.'); window.location.href='/pages/provincial/provincial-approvals.html';</script>";
        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Error rejecting.'); window.location.href='/pages/provincial/provincial-approvals.html';</script>";
        }
    }

    // (Optional) history
    @GetMapping("/provincial/processed-requests")
    @ResponseBody
    public List<Map<String,Object>> processed(HttpSession session) {
        List<Map<String,Object>> out = new ArrayList<>();
        String username = (String) session.getAttribute("username");
        if (username == null) return out;

        try (Connection con = DriverManager.getConnection("jdbc:mysql://localhost:3306/central_edu","root","")) {
            Integer provincialId = getUserIdByUsername(con, username, "provincial");
            if (provincialId == null) return out;

            String sql =
                    "SELECT ta.request_id, ta.status, ta.comment, ta.approval_date, u.username AS officer " +
                    "FROM transfer_approvals ta " +
                    "JOIN users u ON ta.approved_by=u.id " +
                    "WHERE ta.role='Provincial' AND ta.approved_by=? " +
                    "ORDER BY ta.approval_date DESC";
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setInt(1, provincialId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String,Object> row = new HashMap<>();
                        row.put("request_id", rs.getInt("request_id"));
                        row.put("status", rs.getString("status"));
                        row.put("comment", rs.getString("comment"));
                        row.put("approval_date", rs.getString("approval_date"));
                        row.put("officer", rs.getString("officer"));
                        out.add(row);
                    }
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
        return out;
    }
}
