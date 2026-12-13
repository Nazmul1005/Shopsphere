package com.shopsphere.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import java.io.IOException;

final class AuthView {
    private AuthView() {}
    static void render(HttpServletRequest request, HttpServletResponse response, String view, int status, String error) throws ServletException, IOException {
        response.setStatus(status);
        request.setAttribute("formError", error);
        request.getRequestDispatcher("/WEB-INF/views/" + view + ".jsp").forward(request, response);
    }
    static void redirect(HttpServletRequest request, HttpServletResponse response, String path) {
        response.setStatus(303);
        response.setHeader("Location", request.getContextPath() + path);
    }
    static void unavailable(HttpServletRequest request, HttpServletResponse response, String view, Exception exception) throws ServletException, IOException {
        request.getServletContext().log("Authentication database operation failed", exception);
        response.setHeader("Retry-After", "60");
        render(request, response, view, 503, "Account services are temporarily unavailable. Please try again shortly.");
    }
}
