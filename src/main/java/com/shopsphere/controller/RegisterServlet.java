package com.shopsphere.controller;

import com.shopsphere.service.UserService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;

@WebServlet("/register")
public class RegisterServlet extends HttpServlet {
    private final UserService users = new UserService();
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (request.getAttribute("currentUser") != null) { AuthView.redirect(request, response, "/account"); return; }
        AuthView.render(request, response, "register", 200, null);
    }
    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (request.getAttribute("currentUser") != null) { AuthView.redirect(request, response, "/account"); return; }
        request.setAttribute("name", request.getParameter("name"));
        request.setAttribute("email", request.getParameter("email"));
        try {
            users.register(request.getParameter("name"), request.getParameter("email"), request.getParameter("password"), request.getParameter("confirmPassword"));
            AuthView.redirect(request, response, "/login?registered=1");
        } catch (UserService.DuplicateEmailException e) {
            AuthView.render(request, response, "register", 409, e.getMessage());
        } catch (IllegalArgumentException e) {
            AuthView.render(request, response, "register", 400, e.getMessage());
        } catch (SQLException e) {
            AuthView.unavailable(request, response, "register", e);
        }
    }
}
