package com.example.project;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpSession;
import java.io.File;
import java.sql.*;

@Controller
public class TransferController {

    // 🔹 Search vacancies by district
    @GetMapping("/search-vacancies")
    @ResponseBody
    public String searchVacancies(@RequestParam String district, HttpSession session) {
        StringBuilder html = new StringBuilder("<table border='1'><tr>"
                + "<th>School</th><th>Principal</th><th>District</th><th>Subject</th><th>Action</th></tr>");

        try (Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "")) {

            String sql = "SELECT v.school_name, v.district, v.subject, p.first_name, p.last_name "
                       + "FROM vacancies v JOIN principals p ON v.principal_id = p.id "
                       + "WHERE v.district=?";
            PreparedStatement ps = con.prepareStatement(sql);
            ps.setString(1, district);
            ResultSet rs = ps.executeQuery();

            // ✅ Example values from session/DB
            String teacherName = (String) session.getAttribute("username");
            if (teacherName == null) teacherName = "Teacher From Session";

            String fromSchool = "Current School";
            String fromDistrict = "Current District";
            String appointmentDate = "2020-01-01";
            String comment = "Reason for transfer";

            while (rs.next()) {
                String school = rs.getString("school_name");
                String subject = rs.getString("subject");
                String principal = rs.getString("first_name") + " " + rs.getString("last_name");

                html.append("<tr>");
                html.append("<td>").append(school).append("</td>");
                html.append("<td>").append(principal).append("</td>");
                html.append("<td>").append(district).append("</td>");
                html.append("<td>").append(subject).append("</td>");
                html.append("<td><button type='button' onclick=\"selectVacancy('")
                        .append(school).append("','")
                        .append(principal).append("','")
                        .append(district).append("','")
                        .append(subject).append("','")
                        .append(teacherName).append("','")
                        .append(fromSchool).append("','")
                        .append(fromDistrict).append("','")
                        .append(appointmentDate).append("','")
                        .append(comment).append("')\">Request</button></td>");
                html.append("</tr>");
            }

            rs.close();
            ps.close();

        } catch (Exception e) {
            e.printStackTrace();
            return "Error fetching vacancies";
        }
        html.append("</table>");
        return html.toString();
    }

    // 🔹 Submit transfer request
    @PostMapping("/request-transfer")
    @ResponseBody
    public String requestTransfer(@RequestParam String teacherName,
                                  @RequestParam String fromSchool,
                                  @RequestParam String fromDistrict,
                                  @RequestParam String toSchool,
                                  @RequestParam String principalName,
                                  @RequestParam String district,
                                  @RequestParam String subject,
                                  @RequestParam String appointmentDate,
                                  @RequestParam String comment,
                                  @RequestParam("transferDoc") MultipartFile transferDoc,
                                  @RequestParam("supportingDoc") MultipartFile supportingDoc,
                                  HttpSession session) {
        try {
            // ✅ Save files
            String uploadDir = System.getProperty("user.dir") + "/uploads/";
            File uploadFolder = new File(uploadDir);
            if (!uploadFolder.exists()) uploadFolder.mkdirs();

            File transferFile = new File(uploadDir + transferDoc.getOriginalFilename());
            transferDoc.transferTo(transferFile);

            File supportFile = new File(uploadDir + supportingDoc.getOriginalFilename());
            supportingDoc.transferTo(supportFile);

            // ✅ Insert into DB
            try (Connection con = DriverManager.getConnection(
                    "jdbc:mysql://localhost:3306/central_edu", "root", "")) {

                String sql = "INSERT INTO transfer_requests "
                           + "(teacher_id, from_school, from_district, to_school, "
                           + "to_district, subject, appointment_date, reason, submitted_form, supporting_docs) "
                           + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

                PreparedStatement ps = con.prepareStatement(sql);
                ps.setInt(1, 1); // TODO: replace with real teacher_id from session
                ps.setString(2, fromSchool);
                ps.setString(3, fromDistrict);
                ps.setString(4, toSchool);
                ps.setString(5, district);
                ps.setString(6, subject);
                ps.setDate(7, Date.valueOf(appointmentDate)); // appointmentDate must be yyyy-MM-dd
                ps.setString(8, comment);
                ps.setString(9, transferFile.getAbsolutePath());
                ps.setString(10, supportFile.getAbsolutePath());

                ps.executeUpdate();
                ps.close();
            }

            return "<script>alert('Transfer request submitted successfully!'); "
                 + "window.location.href='/pages/teacher/teacher-request-transfer.html';</script>";

        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Error submitting transfer request'); "
                 + "window.location.href='/pages/teacher/teacher-request-transfer.html';</script>";
        }
    }
}
