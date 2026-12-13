package com.shopsphere.controller;

import com.shopsphere.security.SessionAuth;
import com.shopsphere.security.LoginAttemptLimiter;
import com.shopsphere.filter.LoginRateLimitFilter;
import com.shopsphere.service.UserService;
import com.shopsphere.model.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {
    private final UserService users = new UserService();
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (request.getAttribute("currentUser") instanceof User user) {
            AuthView.redirect(request, response, panel(user));
            return;
        }
        AuthView.render(request, response, "login", 200, null);
    }
    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setAttribute("email", request.getParameter("email"));
        try {
            var user = users.authenticate(request.getParameter("email"), request.getParameter("password"));
            if (user.isEmpty()) {
                AuthView.render(request, response, "login", 401, "Email or password is incorrect.");
                return;
            }
            boolean adminLogin = "admin".equals(request.getParameter("panel"));
            if (adminLogin && !user.get().isAdmin()) {
                AuthView.render(request, response, "login", 403, "Use an administrator account or switch to customer sign-in.");
                return;
            }
            SessionAuth.login(request, user.get());
            LoginAttemptLimiter.shared().succeeded(request.getRemoteAddr(), request.getParameter("email"));
            Object next=request.getSession().getAttribute("postLoginPath");
            request.getSession().removeAttribute("postLoginPath");
            String destination = !adminLogin && ("/checkout".equals(next) || "/orders".equals(next)) ? next.toString() : panel(user.get());
            String productId = request.getParameter("reviewProduct");
            if (!adminLogin && productId != null && productId.matches("[1-9][0-9]{0,18}")) {
                destination = "/product?id=" + productId + "#reviews";
            }
            AuthView.redirect(request, response, destination);
        } catch (SQLException e) {
            AuthView.unavailable(request, response, "login", e);
        }
    }

    private String panel(User user) {
        return user.isAdmin() ? "/admin" : "/account";
    }
}
