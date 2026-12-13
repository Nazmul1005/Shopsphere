package com.shopsphere.controller;

import com.shopsphere.service.ProductService;
import com.shopsphere.model.Product;
import com.shopsphere.model.User;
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
                showProduct(request, response, product.get());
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

    private void showProduct(HttpServletRequest request, HttpServletResponse response, Product product)
            throws SQLException, IOException, ServletException {
        var viewer = (User) request.getAttribute("currentUser");
        String page = request.getParameter("reviewPage");
        var reviews = service.reviewsFor(product, viewer == null ? null : viewer.id(),
            page == null ? 1 : Integer.parseInt(page));
        request.setAttribute("product", product);
        request.setAttribute("reviews", reviews.entries());
        request.setAttribute("reviewPage", reviews.page());
        request.setAttribute("reviewPages", reviews.pages());
        request.setAttribute("canReview", reviews.editor().eligible());
        request.setAttribute("ownReview", reviews.editor().existing().orElse(null));
        request.getRequestDispatcher("/WEB-INF/views/product-details.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (!request.getServletPath().equals("/product")) {
            response.setHeader("Allow", "GET, HEAD, OPTIONS");
            response.sendError(405);
            return;
        }
        if (!(request.getAttribute("currentUser") instanceof User user)) {
            AuthView.redirect(request, response, "/login");
            return;
        }
        try {
            long id = Long.parseLong(request.getParameter("id"));
            var product = service.findById(id);
            if (product.isEmpty()) {
                showError(request, response, 404, "Product not found", "This product is no longer available.");
                return;
            }
            try {
                if (!service.saveReview(id, user.id(), request.getParameter("rating"), request.getParameter("body"))) {
                    showError(request, response, 403, "Delivery required", "You can review this product after delivery.");
                    return;
                }
            } catch (IllegalArgumentException e) {
                response.setStatus(400);
                request.setAttribute("reviewError", e.getMessage());
                showProduct(request, response, product.get());
                return;
            }
            AuthView.redirect(request, response, "/product?id=" + id + "#reviews");
        } catch (IllegalArgumentException e) {
            showError(request, response, 400, "Check your request", "Choose a valid product and review page.");
        } catch (SQLException e) {
            getServletContext().log("Review database operation failed", e);
            showError(request, response, 503, "Reviews temporarily unavailable", "Please try again shortly.");
        }
    }

    private void showError(HttpServletRequest request, HttpServletResponse response, int status, String title, String message) throws ServletException, IOException {
        response.setStatus(status);
        request.setAttribute("errorTitle", title);
        request.setAttribute("errorMessage", message);
        request.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(request, response);
    }
}
