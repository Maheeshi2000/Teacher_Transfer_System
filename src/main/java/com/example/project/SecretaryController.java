package com.example.project;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class SecretaryController {

    // ─────────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────────

    /** Resolve a user id by username + role (users.role uses lowercase, e.g. 'secretary'). */
    private Integer getUserIdByUsername(Connection con, String username, String roleLowercase) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT id FROM users WHERE username=? AND role=?")) {
            ps.setString(1, username);
            ps.setString(2, roleLowercase);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("id");
            }
        }
        return null;
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Final Approvals Queue (items that reached Secretary and have NO Secretary decision yet)
    // ─────────────────────────────────────────────────────────────────────────────
    @GetMapping("/secretary/final-queue")
    @ResponseBody
    public List<Map<String, Object>> getFinalQueue(HttpSession session) {
        List<Map<String, Object>> rows = new ArrayList<>();

        try (Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "")) {

            // Log: how many at Secretary regardless of decision
            try (PreparedStatement psCnt = con.prepareStatement(
                    "SELECT COUNT(*) AS c FROM transfer_requests WHERE current_level='Secretary'");
                 ResultSet rsCnt = psCnt.executeQuery()) {
                if (rsCnt.next()) {
                    System.out.println("🔎 Requests currently at Secretary (any status): " + rsCnt.getInt("c"));
                }
            }

            // Show only requests at Secretary that do NOT yet have a Secretary decision
            String sql =
                "SELECT tr.request_id, u.username AS teacherName, " +
                "       tr.from_school, tr.to_school, tr.subject, " +
                "       tr.submitted_form, tr.supporting_docs " +
                "FROM transfer_requests tr " +
                "JOIN users u ON tr.teacher_id = u.id " +
                "WHERE tr.current_level='Secretary' " +
                "AND NOT EXISTS ( " +
                "   SELECT 1 FROM transfer_approvals ta " +
                "   WHERE ta.request_id = tr.request_id AND ta.role='Secretary' " +
                ") " +
                "ORDER BY tr.request_id DESC";

            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new HashMap<>();
                    row.put("request_id", rs.getInt("request_id"));
                    row.put("teacherName", rs.getString("teacherName"));
                    row.put("from_school", rs.getString("from_school"));
                    row.put("to_school", rs.getString("to_school"));
                    row.put("subject", rs.getString("subject"));

                    // Choose a doc to show (you can later change to a list/zip)
                    String submitted = rs.getString("submitted_form");
                    String supporting = rs.getString("supporting_docs");
                    String bundle = (submitted != null && !submitted.isBlank())
                                  ? submitted
                                  : (supporting != null && !supporting.isBlank())
                                      ? supporting
                                      : "#";
                    row.put("bundle", bundle);

                    rows.add(row);
                }
            }

            System.out.println("✅ Secretary queue items returned: " + rows.size());

        } catch (Exception e) {
            e.printStackTrace();
        }
        return rows;
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Secretary Approve (final)
    // ─────────────────────────────────────────────────────────────────────────────
    @PostMapping("/secretary/approve")
    @ResponseBody
    public String approveFinal(@RequestParam int requestId,
                               @RequestParam(required = false) String comment,
                               HttpSession session) {
        String username = (String) session.getAttribute("username");
        if (username == null) {
            return "<script>alert('Session expired. Please login again.'); " +
                   "window.location.href='/pages/loging.html';</script>";
        }

        try (Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "")) {

            Integer secId = getUserIdByUsername(con, username, "secretary");
            if (secId == null) {
                return "<script>alert('Unauthorized. Please login again.'); " +
                       "window.location.href='/pages/loging.html';</script>";
            }

            // Ensure request is finalized as Approved at Secretary
            try (PreparedStatement psUp = con.prepareStatement(
                    "UPDATE transfer_requests SET status='Approved', current_level='Secretary' WHERE request_id=?")) {
                psUp.setInt(1, requestId);
                psUp.executeUpdate();
            }

            // Record secretary decision
            try (PreparedStatement psIns = con.prepareStatement(
                    "INSERT INTO transfer_approvals (request_id, role, approved_by, status, comment) " +
                    "VALUES (?, 'Secretary', ?, 'Approved', ?)")) {
                psIns.setInt(1, requestId);
                psIns.setInt(2, secId);
                psIns.setString(3, comment);
                psIns.executeUpdate();
            }

            return "<script>alert('Approved successfully.'); " +
                   "window.location.href='/pages/secretary/secretary-final-approvals.html';</script>";

        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Error approving request'); " +
                   "window.location.href='/pages/secretary/secretary-final-approvals.html';</script>";
        }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Secretary Reject (final)
    // ─────────────────────────────────────────────────────────────────────────────
    @PostMapping("/secretary/reject")
    @ResponseBody
    public String rejectFinal(@RequestParam int requestId,
                              @RequestParam String comment,
                              HttpSession session) {
        String username = (String) session.getAttribute("username");
        if (username == null) {
            return "<script>alert('Session expired. Please login again.'); " +
                   "window.location.href='/pages/loging.html';</script>";
        }

        try (Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "")) {

            Integer secId = getUserIdByUsername(con, username, "secretary");
            if (secId == null) {
                return "<script>alert('Unauthorized. Please login again.'); " +
                       "window.location.href='/pages/loging.html';</script>";
            }

            // Mark as rejected at Secretary (final)
            try (PreparedStatement psUp = con.prepareStatement(
                    "UPDATE transfer_requests SET status='Rejected', current_level='Secretary' WHERE request_id=?")) {
                psUp.setInt(1, requestId);
                psUp.executeUpdate();
            }

            // Record secretary decision
            try (PreparedStatement psIns = con.prepareStatement(
                    "INSERT INTO transfer_approvals (request_id, role, approved_by, status, comment) " +
                    "VALUES (?, 'Secretary', ?, 'Rejected', ?)")) {
                psIns.setInt(1, requestId);
                psIns.setInt(2, secId);
                psIns.setString(3, comment);
                psIns.executeUpdate();
            }

            return "<script>alert('Rejected successfully.'); " +
                   "window.location.href='/pages/secretary/secretary-final-approvals.html';</script>";

        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Error rejecting request'); " +
                   "window.location.href='/pages/secretary/secretary-final-approvals.html';</script>";
        }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Reports summary tiles
    // ─────────────────────────────────────────────────────────────────────────────
    @GetMapping("/secretary/reports/summary")
    @ResponseBody
    public Map<String, Object> getSummary() {
        Map<String, Object> m = new HashMap<>();
        m.put("total", 0);
        m.put("pending", 0);
        m.put("approved", 0);
        m.put("rejected", 0);

        try (Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "")) {

            // Total requests
            try (PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) AS c FROM transfer_requests");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) m.put("total", rs.getInt("c"));
            }

            // Final approvals by Secretary (approved/rejected)
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT " +
                    "SUM(CASE WHEN status='Approved' THEN 1 ELSE 0 END) AS approved, " +
                    "SUM(CASE WHEN status='Rejected' THEN 1 ELSE 0 END) AS rejected " +
                    "FROM transfer_approvals WHERE role='Secretary'");
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    m.put("approved", rs.getInt("approved"));
                    m.put("rejected", rs.getInt("rejected"));
                }
            }

            // Pending at Secretary (reached Secretary but no Secretary decision yet)
            String pendingSql =
                "SELECT COUNT(*) AS pending " +
                "FROM transfer_requests tr " +
                "WHERE tr.current_level='Secretary' " +
                "AND NOT EXISTS ( " +
                "   SELECT 1 FROM transfer_approvals ta " +
                "   WHERE ta.request_id = tr.request_id AND ta.role='Secretary' " +
                ")";
            try (PreparedStatement ps = con.prepareStatement(pendingSql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) m.put("pending", rs.getInt("pending"));
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
        return m;
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // Full view (read-only)
    // ─────────────────────────────────────────────────────────────────────────────
    @GetMapping("/secretary/full-view")
    @ResponseBody
    public List<Map<String, Object>> fullView() {
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "")) {

            String sql =
                "SELECT tr.request_id, tr.from_school, tr.to_school, tr.subject, " +
                "       tr.current_level, tr.status, u.username AS teacherName " +
                "FROM transfer_requests tr " +
                "JOIN users u ON tr.teacher_id = u.id " +
                "ORDER BY tr.request_id DESC";

            try (PreparedStatement ps = con.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new HashMap<>();
                    row.put("request_id", rs.getInt("request_id"));
                    row.put("from_school", rs.getString("from_school"));
                    row.put("to_school", rs.getString("to_school"));
                    row.put("subject", rs.getString("subject"));
                    row.put("current_level", rs.getString("current_level"));
                    row.put("status", rs.getString("status"));
                    row.put("teacherName", rs.getString("teacherName"));
                    out.add(row);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return out;
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // OPTIONAL: Quick dev-test to push a request to Secretary queue (remove in prod)
    // ─────────────────────────────────────────────────────────────────────────────
    // @GetMapping("/dev/push-to-secretary")
    // @ResponseBody
    // public String pushToSecretary(@RequestParam int requestId) {
    //     try (Connection con = DriverManager.getConnection(
    //             "jdbc:mysql://localhost:3306/central_edu", "root", "")) {
    //         try (PreparedStatement ps = con.prepareStatement(
    //                 "UPDATE transfer_requests SET current_level='Secretary', status='Approved' WHERE request_id=?")) {
    //             ps.setInt(1, requestId);
    //             int n = ps.executeUpdate();
    //             return "Moved rows: " + n;
    //         }
    //     } catch (Exception e) {
    //         e.printStackTrace();
    //         return "Error";
    //     }
    // }
}
