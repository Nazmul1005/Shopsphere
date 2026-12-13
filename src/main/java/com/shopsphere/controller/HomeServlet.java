package com.shopsphere.controller;

import com.shopsphere.service.ProductService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

@WebServlet(name = "HomeServlet", urlPatterns = {""})
public class HomeServlet extends HttpServlet {
    private final ProductService products = new ProductService();

    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            var content = products.landingContent();
            request.setAttribute("featuredProducts", content.featuredProducts());
            request.setAttribute("categories", content.categories());
        } catch (SQLException e) {
            // Keep the brand landing page available during a database outage.
            getServletContext().log("Unable to load storefront highlights", e);
            request.setAttribute("featuredProducts", List.of());
            request.setAttribute("categories", List.of());
        }
        request.getRequestDispatcher("/WEB-INF/views/home.jsp").forward(request, response);
    }
}
