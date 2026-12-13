package com.shopsphere.controller;

import com.shopsphere.service.ProductService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;

@WebServlet(urlPatterns = {"/products", "/product"})
public class ProductServlet extends HttpServlet {
    private final ProductService service = new ProductService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            if (request.getServletPath().equals("/product")) {
                var product = service.findById(Long.parseLong(request.getParameter("id")));
                if (product.isEmpty()) { showError(request, response, 404, "Product not found", "This product is no longer available."); return; }
                request.setAttribute("product", product.get());
                request.getRequestDispatcher("/WEB-INF/views/product-details.jsp").forward(request, response);
                return;
            }
            String category = request.getParameter("category");
            String page = request.getParameter("page");
            var catalog = service.browse(request.getParameter("q"), category == null || category.isBlank() ? null : Long.valueOf(category), page == null ? 1 : Integer.parseInt(page));
            request.setAttribute("products", catalog.products());
            request.setAttribute("categories", catalog.categories());
            request.setAttribute("total", catalog.total());
            request.setAttribute("currentPage", catalog.page());
            request.setAttribute("pageCount", catalog.pageCount());
            request.setAttribute("query", catalog.query());
            request.setAttribute("categoryId", catalog.categoryId());
            request.getRequestDispatcher("/WEB-INF/views/products.jsp").forward(request, response);
        } catch (IllegalArgumentException e) {
            showError(request, response, 400, "Check your request", "Use a valid product, category, page number, and a search of up to 120 characters.");
        } catch (SQLException e) {
            getServletContext().log("Catalog database operation failed", e);
            response.setHeader("Retry-After", "60");
            showError(request, response, 503, "Catalog temporarily unavailable", "Please try again shortly.");
        }
    }

    private void showError(HttpServletRequest request, HttpServletResponse response, int status, String title, String message) throws ServletException, IOException {
        response.setStatus(status);
        request.setAttribute("errorTitle", title);
        request.setAttribute("errorMessage", message);
        request.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(request, response);
    }
}
