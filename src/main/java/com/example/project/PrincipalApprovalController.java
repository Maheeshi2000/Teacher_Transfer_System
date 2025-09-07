package com.example.project;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpSession;
import java.io.File;
import java.sql.*;
import java.util.*;

@Controller
public class PrincipalApprovalController {

    // ✅ Current principal sees requests that originate from their school
    @GetMapping("/principal/pending-requests")
    @ResponseBody
    public List<Map<String, Object>> getPendingRequests(HttpSession session) {
        List<Map<String, Object>> list = new ArrayList<>();
        String username = (String) session.getAttribute("username");
        if (username == null) return list;

        try (Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "")) {

            // 1) Identify principal & their school
            PreparedStatement ps1 = con.prepareStatement(
                    "SELECT p.id, p.school_name " +
                    "FROM principals p JOIN users u ON p.id = u.id " +
                    "WHERE u.username = ?");
            ps1.setString(1, username);
            ResultSet rs1 = ps1.executeQuery();

            int principalId = -1;
            String schoolName = null;
            if (rs1.next()) {
                principalId = rs1.getInt("id");
                schoolName  = rs1.getString("school_name");
            }
            rs1.close();
            ps1.close();

            if (principalId == -1 || schoolName == null) return list;

            session.setAttribute("principalId", principalId);

            // 2) Requests pending at Principal level originating FROM this school
            PreparedStatement ps2 = con.prepareStatement(
                    "SELECT tr.request_id, tr.teacher_id, tr.from_school, tr.to_school, " +
                    "       tr.subject, tr.submitted_form, u.username AS teacherName " +
                    "FROM transfer_requests tr " +
                    "JOIN users u ON tr.teacher_id = u.id " +
                    "WHERE tr.status='Pending' AND tr.current_level='Principal' AND tr.from_school=?");
            ps2.setString(1, schoolName);

            ResultSet rs2 = ps2.executeQuery();
            while (rs2.next()) {
                Map<String, Object> row = new HashMap<>();
                row.put("request_id",     rs2.getInt("request_id"));
                row.put("teacherName",    rs2.getString("teacherName"));
                row.put("from_school",    rs2.getString("from_school"));
                row.put("to_school",      rs2.getString("to_school"));
                row.put("subject",        rs2.getString("subject"));
                row.put("submitted_form", rs2.getString("submitted_form"));
                list.add(row);
            }
            rs2.close();
            ps2.close();

        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    // ✅ APPROVE → forward to ZONAL (status remains Pending, only current_level changes)
    @PostMapping("/principal/approve-request")
    @ResponseBody
    public String approveRequest(@RequestParam int requestId,
                                 @RequestParam("signedDoc") MultipartFile signedDoc,
                                 HttpSession session) {
        try (Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "")) {

            Integer principalId = (Integer) session.getAttribute("principalId");
            if (principalId == null) {
                return "<script>alert('Session expired. Please login again'); window.location.href='/pages/loging.html';</script>";
            }

            // Save signed doc to /uploads
            String uploadDir = System.getProperty("user.dir") + "/uploads/";
            new File(uploadDir).mkdirs();
            String safeName = System.currentTimeMillis() + "_" + signedDoc.getOriginalFilename();
            File dest = new File(uploadDir + safeName);
            signedDoc.transferTo(dest);
            String fileUrl = "/uploads/" + safeName; // make sure /uploads is exposed as static

            // Move along the chain to ZONAL
            PreparedStatement psUpd = con.prepareStatement(
                    "UPDATE transfer_requests SET current_level='Zonal' WHERE request_id=?");
            psUpd.setInt(1, requestId);
            psUpd.executeUpdate();
            psUpd.close();

            // Log approval by Principal
            PreparedStatement psLog = con.prepareStatement(
                    "INSERT INTO transfer_approvals (request_id, role, approved_by, status, signed_doc) " +
                    "VALUES (?, 'Principal', ?, 'Approved', ?)");
            psLog.setInt(1, requestId);
            psLog.setInt(2, principalId);
            psLog.setString(3, fileUrl);
            psLog.executeUpdate();
            psLog.close();

            return "<script>alert('Approved. Request has been forwarded to the Zonal Director.'); " +
                   "window.location.href='/pages/principal/principal-approvals.html';</script>";

        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Error approving request'); " +
                   "window.location.href='/pages/principal/principal-approvals.html';</script>";
        }
    }

    // ✅ REJECT stays at Principal with status Rejected
    @PostMapping("/principal/reject-request")
    @ResponseBody
    public String rejectRequest(@RequestParam int requestId,
                                @RequestParam String comment,
                                HttpSession session) {
        try (Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "")) {

            Integer principalId = (Integer) session.getAttribute("principalId");
            if (principalId == null) {
                return "<script>alert('Session expired. Please login again'); window.location.href='/pages/loging.html';</script>";
            }

            PreparedStatement psUpd = con.prepareStatement(
                    "UPDATE transfer_requests SET status='Rejected', current_level='Principal' WHERE request_id=?");
            psUpd.setInt(1, requestId);
            psUpd.executeUpdate();
            psUpd.close();

            PreparedStatement psLog = con.prepareStatement(
                    "INSERT INTO transfer_approvals (request_id, role, approved_by, status, comment) " +
                    "VALUES (?, 'Principal', ?, 'Rejected', ?)");
            psLog.setInt(1, requestId);
            psLog.setInt(2, principalId);
            psLog.setString(3, comment);
            psLog.executeUpdate();
            psLog.close();

            return "<script>alert('Request rejected.'); " +
                   "window.location.href='/pages/principal/principal-approvals.html';</script>";

        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Error rejecting request'); " +
                   "window.location.href='/pages/principal/principal-approvals.html';</script>";
        }
    }

    // ✅ HISTORY for this principal
    @GetMapping("/principal/processed-requests")
    @ResponseBody
    public List<Map<String, Object>> processedRequests(HttpSession session) {
        List<Map<String, Object>> list = new ArrayList<>();
        String username = (String) session.getAttribute("username");
        if (username == null) return list;

        try (Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "")) {

            PreparedStatement ps1 = con.prepareStatement(
                    "SELECT p.id FROM principals p JOIN users u ON p.id = u.id WHERE u.username=?");
            ps1.setString(1, username);
            ResultSet rs1 = ps1.executeQuery();

            int principalId = -1;
            if (rs1.next()) principalId = rs1.getInt("id");
            rs1.close();
            ps1.close();

            if (principalId == -1) return list;

            PreparedStatement ps = con.prepareStatement(
                    "SELECT ta.request_id, ta.status, ta.comment, ta.approval_date, ta.signed_doc, u.username AS officer " +
                    "FROM transfer_approvals ta " +
                    "JOIN users u ON ta.approved_by = u.id " +
                    "WHERE ta.role='Principal' AND ta.approved_by=? " +
                    "ORDER BY ta.approval_date DESC");
            ps.setInt(1, principalId);

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Map<String, Object> row = new HashMap<>();
                row.put("request_id",   rs.getInt("request_id"));
                row.put("status",       rs.getString("status"));
                row.put("comment",      rs.getString("comment"));
                row.put("approval_date",rs.getString("approval_date"));
                row.put("officer",      rs.getString("officer"));
                row.put("signed_doc",   rs.getString("signed_doc"));
                list.add(row);
            }
            rs.close();
            ps.close();

        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }
}
