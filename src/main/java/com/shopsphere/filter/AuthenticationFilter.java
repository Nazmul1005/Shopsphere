package com.shopsphere.filter;

import com.shopsphere.model.User;
import com.shopsphere.security.SessionAuth;
import com.shopsphere.service.UserService;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;

public class AuthenticationFilter implements Filter {
    private final UserService users = new UserService();
    @Override
    public void doFilter(ServletRequest rawRequest, ServletResponse rawResponse, FilterChain chain) throws IOException, ServletException {
        var request = (HttpServletRequest) rawRequest;
        var response = (HttpServletResponse) rawResponse;
        String path = request.getServletPath();
        if (path.startsWith("/assets/")) { chain.doFilter(request, response); return; }
        var session = request.getSession(false);
        User user = null;
        if (session != null && session.getAttribute(SessionAuth.USER_ID) instanceof Long id) {
            try {
                user = users.findActiveById(id).orElse(null);
                if (user == null) {
                    session.invalidate();
                    request.setAttribute("csrfToken", com.shopsphere.security.Csrf.token(request.getSession()));
                }
            } catch (SQLException e) {
                request.getServletContext().log("Unable to validate account session", e);
                response.setStatus(503);
                response.setHeader("Retry-After", "60");
                request.setAttribute("errorTitle", "Account temporarily unavailable");
                request.setAttribute("errorMessage", "Please try again shortly.");
                request.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(request, response);
                return;
            }
        }
        request.setAttribute("currentUser", user);
        boolean protectedPath = path.equals("/checkout") || path.equals("/orders") || path.equals("/order") || path.equals("/account") || path.equals("/admin") || path.startsWith("/admin/");
        if (protectedPath && user == null) {
            if(request.getMethod().equals("GET") && (path.equals("/checkout") || path.equals("/orders")))
                request.getSession().setAttribute("postLoginPath",path);
            response.setStatus(303);
            boolean admin = path.equals("/admin") || path.startsWith("/admin/");
            response.setHeader("Location", request.getContextPath() + (admin ? "/login?panel=admin" : "/login"));
            return;
        }
        chain.doFilter(request, response);
    }
}
