package com.example.project;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class ProvincialReportController {

    /**
     * GET /provincial/exam-results
     * Returns JSON array:
     * [
     *   { "zone_name":"Kandy Zonal Office", "exam_type":"O/L", "year":2024, "passed":1234, "failed":567 },
     *   ...
     * ]
     *
     * Optional query params:
     *  - year (Integer)
     *  - examType (String) : e.g. "O/L" or "A/L"
     *  - zone (String)     : zone_name exact match
     */
    @GetMapping("/provincial/exam-results")
    @ResponseBody
    public List<Map<String, Object>> getExamResults(
            @RequestParam(name = "year", required = false) Integer year,
            @RequestParam(name = "examType", required = false) String examType,
            @RequestParam(name = "zone", required = false) String zoneName
    ) {
        List<Map<String, Object>> list = new ArrayList<>();

        String baseSql = "SELECT zone_name, exam_type, year, passed, failed FROM exam_results";
        StringBuilder where = new StringBuilder();
        List<Object> params = new ArrayList<>();

        if (year != null) {
            appendClause(where, "year = ?");
            params.add(year);
        }
        if (examType != null && !examType.isBlank()) {
            appendClause(where, "exam_type = ?");
            params.add(examType.trim());
        }
        if (zoneName != null && !zoneName.isBlank()) {
            appendClause(where, "zone_name = ?");
            params.add(zoneName.trim());
        }

        String sql = baseSql + (where.length() > 0 ? " WHERE " + where : "") + " ORDER BY year DESC, zone_name ASC";

        try (Connection con = DriverManager.getConnection("jdbc:mysql://localhost:3306/central_edu", "root", "");
             PreparedStatement ps = con.prepareStatement(sql)) {

            // bind parameters
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new HashMap<>();
                    row.put("zone_name", rs.getString("zone_name"));
                    row.put("exam_type", rs.getString("exam_type"));
                    row.put("year", rs.getInt("year"));
                    row.put("passed", rs.getInt("passed"));
                    row.put("failed", rs.getInt("failed"));
                    list.add(row);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            // You can also return an empty list, or include an error object if you prefer
        }

        return list;
    }

    // Helper to build WHERE clause safely
    private static void appendClause(StringBuilder where, String clause) {
        if (where.length() > 0) {
            where.append(" AND ");
        }
        where.append(clause);
    }
}




