package com.example.project;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpSession;

import java.sql.*;
import java.util.*;

@Controller
public class ZonalApprovalController {

    // ---------- helpers ----------
    private Integer getZonalUserId(Connection con, String username) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT id FROM users WHERE username=? AND role='zonal'")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("id");
            }
        }
        return null;
    }

    /** Map zone_name → district (expects zone_name to contain Kandy/Matale/Nuwara). */
    private String resolveZonalDistrict(Connection con, String username) throws SQLException {
        String zoneName = null;
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT z.zone_name FROM zonal_directors z JOIN users u ON z.id=u.id WHERE u.username=?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) zoneName = rs.getString("zone_name");
            }
        }
        if (zoneName == null) return null;
        String zn = zoneName.toLowerCase();
        if (zn.contains("kandy")) return "Kandy";
        if (zn.contains("matale")) return "Matale";
        if (zn.contains("nuwara")) return "Nuwara Eliya";
        return null;
    }

    // ---------- PENDING at ZONAL (no Zonal decision yet) ----------
    @GetMapping("/zonal/pending-requests")
    @ResponseBody
    public List<Map<String, Object>> getPendingRequests(HttpSession session) {
        List<Map<String, Object>> list = new ArrayList<>();
        String username = (String) session.getAttribute("username");
        if (username == null) return list;

        try (Connection con = DriverManager.getConnection("jdbc:mysql://localhost:3306/central_edu", "root", "")) {
            Integer zonalId = getZonalUserId(con, username);
            if (zonalId == null) return list;

            String district = resolveZonalDistrict(con, username);
            if (district == null) return list;

            // show items currently at Zonal level for this district, and no Zonal decision yet
            String sql =
                "SELECT tr.request_id, u.username AS teacherName, " +
                "       tr.from_school, tr.from_district, tr.to_school, tr.to_district, tr.subject, " +
                "       tr.submitted_form, tr.supporting_docs " +
                "FROM transfer_requests tr " +
                "JOIN users u ON tr.teacher_id=u.id " +
                "WHERE tr.current_level='Zonal' " +
                "  AND tr.to_district=? " +
                "  AND NOT EXISTS ( " +
                "       SELECT 1 FROM transfer_approvals ta " +
                "       WHERE ta.request_id=tr.request_id AND ta.role='Zonal' " +
                "  ) " +
                "ORDER BY tr.request_id DESC";

            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, district);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> row = new HashMap<>();
                        row.put("request_id", rs.getInt("request_id"));
                        row.put("teacherName", rs.getString("teacherName"));
                        row.put("from_school", rs.getString("from_school"));
                        row.put("from_district", rs.getString("from_district"));
                        row.put("to_school", rs.getString("to_school"));
                        row.put("to_district", rs.getString("to_district"));
                        row.put("subject", rs.getString("subject"));
                        String bundle = rs.getString("submitted_form");
                        if (bundle == null || bundle.isBlank())
                            bundle = rs.getString("supporting_docs");
                        row.put("bundle", (bundle == null || bundle.isBlank()) ? "#" : bundle);
                        list.add(row);
                    }
                }
            }

            // debug logs
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT COUNT(*) c FROM transfer_requests WHERE current_level='Zonal' AND to_district=?")) {
                ps.setString(1, district);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        System.out.println("🔎 at Zonal level for " + district + ": " + rs.getInt("c"));
                    }
                }
            }
            System.out.println("✅ Zonal pending returned: " + list.size());

        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    // ---------- APPROVE ----------
    // If intra-district, Zonal is final; else escalate to Provincial.
    @PostMapping("/zonal/approve-request")
    @ResponseBody
    public String approveRequest(@RequestParam int requestId,
                                 @RequestParam String from_district,
                                 @RequestParam String to_district,
                                 @RequestParam(required = false) String comment,
                                 HttpSession session) {
        String username = (String) session.getAttribute("username");
        if (username == null) {
            return "<script>alert('Session expired');location.href='/pages/loging.html';</script>";
        }
        try (Connection con = DriverManager.getConnection("jdbc:mysql://localhost:3306/central_edu", "root", "")) {
            Integer zonalId = getZonalUserId(con, username);
            if (zonalId == null) {
                return "<script>alert('Unauthorized');location.href='/pages/loging.html';</script>";
            }

            boolean intra = from_district != null && from_district.equalsIgnoreCase(to_district);
            String nextLevel = intra ? "Zonal" : "Provincial";

            // record Zonal decision
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO transfer_approvals (request_id, role, approved_by, status, comment) " +
                    "VALUES (?, 'Zonal', ?, 'Approved', ?)")) {
                ps.setInt(1, requestId);
                ps.setInt(2, zonalId);
                ps.setString(3, comment);
                ps.executeUpdate();
            }

            // move request
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE transfer_requests SET status='Approved', current_level=? WHERE request_id=?")) {
                ps.setString(1, nextLevel);
                ps.setInt(2, requestId);
                ps.executeUpdate();
            }

            String msg = intra ? "Approved (finalized at Zonal)" : "Approved and sent to Provincial Director";
            return "<script>alert('"+msg+"');location.href='/pages/zonal/zonal-approvals.html';</script>";

        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Error approving');location.href='/pages/zonal/zonal-approvals.html';</script>";
        }
    }

    // ---------- REJECT ----------
    @PostMapping("/zonal/reject-request")
    @ResponseBody
    public String rejectRequest(@RequestParam int requestId,
                                @RequestParam String comment,
                                HttpSession session) {
        String username = (String) session.getAttribute("username");
        if (username == null) {
            return "<script>alert('Session expired');location.href='/pages/loging.html';</script>";
        }
        try (Connection con = DriverManager.getConnection("jdbc:mysql://localhost:3306/central_edu", "root", "")) {
            Integer zonalId = getZonalUserId(con, username);
            if (zonalId == null) {
                return "<script>alert('Unauthorized');location.href='/pages/loging.html';</script>";
            }

            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE transfer_requests SET status='Rejected', current_level='Zonal' WHERE request_id=?")) {
                ps.setInt(1, requestId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO transfer_approvals (request_id, role, approved_by, status, comment) " +
                    "VALUES (?, 'Zonal', ?, 'Rejected', ?)")) {
                ps.setInt(1, requestId);
                ps.setInt(2, zonalId);
                ps.setString(3, comment);
                ps.executeUpdate();
            }

            return "<script>alert('Request rejected');location.href='/pages/zonal/zonal-approvals.html';</script>";

        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Error rejecting');location.href='/pages/zonal/zonal-approvals.html';</script>";
        }
    }

    // ---------- RETURN to PRINCIPAL ----------
    @PostMapping("/zonal/return-to-principal")
    @ResponseBody
    public String returnToPrincipal(@RequestParam int requestId,
                                    @RequestParam String comment,
                                    HttpSession session) {
        String username = (String) session.getAttribute("username");
        if (username == null) {
            return "<script>alert('Session expired');location.href='/pages/loging.html';</script>";
        }
        try (Connection con = DriverManager.getConnection("jdbc:mysql://localhost:3306/central_edu", "root", "")) {
            Integer zonalId = getZonalUserId(con, username);
            if (zonalId == null) {
                return "<script>alert('Unauthorized');location.href='/pages/loging.html';</script>";
            }

            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE transfer_requests SET status='Pending', current_level='Principal' WHERE request_id=?")) {
                ps.setInt(1, requestId);
                ps.executeUpdate();
            }
            // reuse approvals with a clear note
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO transfer_approvals (request_id, role, approved_by, status, comment) " +
                    "VALUES (?, 'Zonal', ?, 'Rejected', ?)")) {
                ps.setInt(1, requestId);
                ps.setInt(2, zonalId);
                ps.setString(3, "Returned to Principal: " + comment);
                ps.executeUpdate();
            }

            return "<script>alert('Returned to Principal');location.href='/pages/zonal/zonal-approvals.html';</script>";

        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Error returning to Principal');location.href='/pages/zonal/zonal-approvals.html';</script>";
        }
    }
}
