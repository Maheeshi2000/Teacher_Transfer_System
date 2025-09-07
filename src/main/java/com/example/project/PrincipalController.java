package com.example.project;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpSession;
import java.sql.*;
import java.util.*;

@Controller
public class PrincipalController {

	@GetMapping("/principal-school-data")
	@ResponseBody
	public List<Map<String, String>> getSchoolData(HttpSession session) {
	    List<Map<String, String>> list = new ArrayList<>();
	    String username = (String) session.getAttribute("username"); // Principal username from session

	    if (username == null) return list;

	    try (Connection con = DriverManager.getConnection("jdbc:mysql://localhost:3306/central_edu", "root", "")) {

	        String sql = "SELECT p.school_name, p.school_address, p.school_tel_no, " +
	                     "p.num_teachers, p.num_students, p.level, p.district " +
	                     "FROM principals p " +
	                     "JOIN users u ON p.id = u.id " +
	                     "WHERE u.username = ?";
	        PreparedStatement ps = con.prepareStatement(sql);
	        ps.setString(1, username);
	        ResultSet rs = ps.executeQuery();

	        if (rs.next()) {
	            Map<String, String> schoolData = new HashMap<>();
	            schoolData.put("school_name", rs.getString("school_name"));
	            schoolData.put("school_address", rs.getString("school_address"));
	            schoolData.put("school_tel_no", rs.getString("school_tel_no"));
	            schoolData.put("num_teachers", rs.getString("num_teachers"));
	            schoolData.put("num_students", rs.getString("num_students"));
	            schoolData.put("level", rs.getString("level"));
	            schoolData.put("district", rs.getString("district"));
	            list.add(schoolData);
	        }

	        rs.close();
	        ps.close();
	    } catch (Exception e) {
	        e.printStackTrace();
	    }

	    return list;
	}
}
