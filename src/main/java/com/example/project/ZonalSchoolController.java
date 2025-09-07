package com.example.project;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import jakarta.servlet.http.HttpSession;
import java.sql.*;
import java.util.*;

@Controller
public class ZonalSchoolController {

    @GetMapping("/zonal/schools")
    @ResponseBody
    public List<Map<String, String>> getSchools(HttpSession session) {
        List<Map<String, String>> list = new ArrayList<>();
        String username = (String) session.getAttribute("username"); // logged in Zonal Director

        if (username == null) {
            System.out.println("⚠️ No username in session");
            return list;
        }

        try (Connection con = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/central_edu", "root", "")) {

            // Step 1: Get Zonal Director's zone_name
            String sql1 = "SELECT zone_name FROM zonal_directors zd " +
                          "JOIN users u ON zd.id = u.id " +
                          "WHERE u.username=?";
            PreparedStatement ps1 = con.prepareStatement(sql1);
            ps1.setString(1, username);
            ResultSet rs1 = ps1.executeQuery();

            String zoneName = null;
            if (rs1.next()) {
                zoneName = rs1.getString("zone_name");
            }
            rs1.close();
            ps1.close();

            if (zoneName == null) {
                System.out.println("⚠️ Zone not found for user: " + username);
                return list;
            }

            // ✅ Normalize zoneName → district
            String district = zoneName.replace("Zonal Office", "")
                                      .replace("Zone", "")
                                      .trim();

            System.out.println("✅ Logged in Zonal Director: " + username +
                               ", Zone: " + zoneName +
                               ", Normalized District: " + district);

            // Step 2: Fetch all principals/schools in this district
            String sql2 = "SELECT school_name, school_address, school_tel_no, " +
                          "num_teachers, num_students, level, district, " +
                          "CONCAT(first_name, ' ', last_name) AS principal_name " +
                          "FROM principals WHERE district=?";
            PreparedStatement ps2 = con.prepareStatement(sql2);
            ps2.setString(1, district);
            ResultSet rs2 = ps2.executeQuery();

            while (rs2.next()) {
                Map<String, String> row = new HashMap<>();
                row.put("school_name", rs2.getString("school_name"));
                row.put("school_address", rs2.getString("school_address"));
                row.put("school_tel_no", rs2.getString("school_tel_no"));
                row.put("num_teachers", rs2.getString("num_teachers"));
                row.put("num_students", rs2.getString("num_students"));
                row.put("level", rs2.getString("level"));
                row.put("district", rs2.getString("district"));
                row.put("principal_name", rs2.getString("principal_name"));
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
