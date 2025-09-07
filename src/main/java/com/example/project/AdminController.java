package com.example.project;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.sql.*;
import java.util.*;

@Controller
public class AdminController {

    // ---------- Helpers ----------
    private boolean isAdmin(HttpSession session) {
        Object role = session.getAttribute("role");
        return role != null && "admin".equals(role.toString());
    }

    private Connection getCon() throws Exception {
        return DriverManager.getConnection("jdbc:mysql://localhost:3306/central_edu", "root", "");
    }

    // ---------- Guard ----------
    @GetMapping("/admin/guard")
    @ResponseBody
    public String guard(HttpSession session) {
        return isAdmin(session) ? "OK" : "NO";
    }

    // ---------- API: List users ----------
    @GetMapping("/admin/list-users")
    @ResponseBody
    public List<Map<String, Object>> listUsers(HttpSession session) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (!isAdmin(session)) return list;

        try (Connection con = getCon()) {
            PreparedStatement ps = con.prepareStatement(
                    "SELECT id, username, role FROM users ORDER BY id DESC");
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Map<String, Object> row = new HashMap<>();
                row.put("id", rs.getInt("id"));
                row.put("username", rs.getString("username"));
                row.put("role", rs.getString("role"));
                list.add(row);
            }
            rs.close();
            ps.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    // ---------- API: Add user ----------
    @PostMapping("/admin/add-user")
    @ResponseBody
    public String addUser(@RequestParam String username,
                          @RequestParam String password,
                          @RequestParam String role,
                          HttpSession session) {
        if (!isAdmin(session)) {
            return "<script>alert('Not authorized');location.href='/pages/loging.html';</script>";
        }
        try (Connection con = getCon()) {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO users (username, password, role) VALUES (?, ?, ?)");
            ps.setString(1, username.trim());
            ps.setString(2, password.trim());
            ps.setString(3, role.trim());
            ps.executeUpdate();
            ps.close();
            return "<script>alert('User added successfully');location.href='/pages/admin/admin-add-user.html';</script>";
        } catch (SQLIntegrityConstraintViolationException dup) {
            return "<script>alert('Username already exists');history.back();</script>";
        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Error adding user');history.back();</script>";
        }
    }

    // ---------- API: Update user (role and/or password) ----------
    @PostMapping("/admin/update-user")
    @ResponseBody
    public String updateUser(@RequestParam int id,
                             @RequestParam String role,
                             @RequestParam(required = false) String newPassword,
                             HttpSession session) {
        if (!isAdmin(session)) {
            return "<script>alert('Not authorized');location.href='/pages/loging.html';</script>";
        }
        try (Connection con = getCon()) {
            if (newPassword != null && !newPassword.isBlank()) {
                PreparedStatement ps = con.prepareStatement(
                        "UPDATE users SET role=?, password=? WHERE id=?");
                ps.setString(1, role.trim());
                ps.setString(2, newPassword.trim());
                ps.setInt(3, id);
                ps.executeUpdate();
                ps.close();
            } else {
                PreparedStatement ps = con.prepareStatement(
                        "UPDATE users SET role=? WHERE id=?");
                ps.setString(1, role.trim());
                ps.setInt(2, id);
                ps.executeUpdate();
                ps.close();
            }
            return "<script>alert('User updated');location.href='/pages/admin/admin-manage-users.html';</script>";
        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Update failed');history.back();</script>";
        }
    }

    // ---------- API: Delete user ----------
    @PostMapping("/admin/delete-user")
    @ResponseBody
    public String deleteUser(@RequestParam int id, HttpSession session) {
        if (!isAdmin(session)) {
            return "<script>alert('Not authorized');location.href='/pages/loging.html';</script>";
        }
        try (Connection con = getCon()) {
            PreparedStatement ps = con.prepareStatement("DELETE FROM users WHERE id=?");
            ps.setInt(1, id);
            ps.executeUpdate();
            ps.close();
            return "<script>alert('User deleted');location.href='/pages/admin/admin-manage-users.html';</script>";
        } catch (Exception e) {
            e.printStackTrace();
            return "<script>alert('Delete failed');history.back();</script>";
        }
    }

    // ---------- API: Logout current admin ----------
    @PostMapping("/admin/logout")
    @ResponseBody
    public String logout(HttpSession session) {
        session.invalidate();
        return "<script>alert('Logged out');location.href='/pages/loging.html';</script>";
    }
}
