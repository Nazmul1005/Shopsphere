package com.shopsphere.controller;

import com.shopsphere.model.Cart;
import com.shopsphere.service.CartService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;

@WebServlet(urlPatterns = {"/cart", "/cart/add", "/cart/update", "/cart/remove", "/cart/clear"})
public class CartServlet extends HttpServlet {
    private static final String FLASH_MESSAGE = "cartFlashMessage";
    private static final String FLASH_ERROR = "cartFlashError";
    private final CartService service = new CartService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (!request.getServletPath().equals("/cart")) { methodNotAllowed(request, response, "POST"); return; }
        try {
            var summary = service.view(cart(request));
            request.setAttribute("cartItems", summary.items());
            request.setAttribute("cartSubtotal", summary.subtotal());
            request.setAttribute("cartQuantity", summary.totalQuantity());
            request.setAttribute("cartNotices", summary.notices());
            var session = request.getSession();
            synchronized (session) {
                request.setAttribute("cartMessage", session.getAttribute(FLASH_MESSAGE));
                request.setAttribute("cartError", session.getAttribute(FLASH_ERROR));
                session.removeAttribute(FLASH_MESSAGE);
                session.removeAttribute(FLASH_ERROR);
            }
            request.getRequestDispatcher("/WEB-INF/views/cart.jsp").forward(request, response);
        } catch (SQLException e) { unavailable(request, response, e); }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (request.getServletPath().equals("/cart")) { methodNotAllowed(request, response, "GET"); return; }
        var session = request.getSession();
        try {
            Cart cart = cart(request);
            String message = switch (request.getServletPath()) {
                case "/cart/add" -> service.add(cart, productId(request), quantity(request));
                case "/cart/update" -> service.update(cart, productId(request), quantity(request));
                case "/cart/remove" -> service.remove(cart, productId(request));
                case "/cart/clear" -> service.clear(cart);
                default -> throw new IllegalArgumentException("Choose a valid cart action.");
            };
            synchronized (session) {
                session.setAttribute(FLASH_MESSAGE, message);
                session.removeAttribute(FLASH_ERROR);
            }
        } catch (IllegalArgumentException e) {
            synchronized (session) {
                session.setAttribute(FLASH_ERROR, e.getMessage());
                session.removeAttribute(FLASH_MESSAGE);
            }
        } catch (SQLException e) { unavailable(request, response, e); return; }
        response.setStatus(303);
        response.setHeader("Location", request.getContextPath() + "/cart");
    }

    private Cart cart(HttpServletRequest request) {
        return com.shopsphere.security.SessionCart.get(request.getSession());
    }
    private long productId(HttpServletRequest request) {
        try { return Long.parseLong(request.getParameter("productId")); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("Choose a valid product."); }
    }
    private int quantity(HttpServletRequest request) {
        try { return Integer.parseInt(request.getParameter("quantity")); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("Choose a whole-number quantity between 1 and " + Cart.MAX_QUANTITY + "."); }
    }
    private void unavailable(HttpServletRequest request, HttpServletResponse response, SQLException e) throws ServletException, IOException {
        getServletContext().log("Cart database operation failed", e);
        response.setStatus(503);
        response.setHeader("Retry-After", "60");
        request.setAttribute("errorTitle", "Cart temporarily unavailable");
        request.setAttribute("errorMessage", "Your cart has been saved in this session. Please try again shortly.");
        request.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(request, response);
    }
    private void methodNotAllowed(HttpServletRequest request, HttpServletResponse response, String allowed) throws ServletException, IOException {
        response.setStatus(405);
        response.setHeader("Allow", allowed);
        request.setAttribute("errorTitle", "Choose a cart action");
        request.setAttribute("errorMessage", "Use the shopping cart forms to change your items.");
        request.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(request, response);
    }
}
