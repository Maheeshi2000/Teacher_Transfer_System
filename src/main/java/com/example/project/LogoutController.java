package com.example.project;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
public class LogoutController {

    // Use either POST (preferred from forms) or GET (from links)
    @PostMapping("/logout")
    @ResponseBody
    public String logoutPost(HttpServletRequest request, HttpServletResponse response) {
        return invalidateAndRedirect(request, response);
    }

    @GetMapping("/logout")
    @ResponseBody
    public String logoutGet(HttpServletRequest request, HttpServletResponse response) {
        return invalidateAndRedirect(request, response);
    }

    private String invalidateAndRedirect(HttpServletRequest request, HttpServletResponse response) {
        // End server session
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();

        // Proactively clear JSESSIONID cookie (helps some browsers)
        Cookie cookie = new Cookie("JSESSIONID", null);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);

        // Optional: instruct browser not to cache portal pages after logout
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        // Redirect back to your static login page
        return "<script>window.location.href='/pages/loging.html';</script>";
    }
}
