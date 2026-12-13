package com.shopsphere.filter;

import com.shopsphere.model.User;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;

public class AdminFilter implements Filter {
    @Override
    public void doFilter(ServletRequest rawRequest, ServletResponse rawResponse, FilterChain chain) throws IOException, ServletException {
        var request = (HttpServletRequest) rawRequest;
        var response = (HttpServletResponse) rawResponse;
        if (!(request.getAttribute("currentUser") instanceof User user) || !user.isAdmin()) {
            response.setStatus(403);
            request.setAttribute("errorTitle", "Administrator access required");
            request.setAttribute("errorMessage", "This page is available to administrators only.");
            request.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(request, response);
            return;
        }
        chain.doFilter(request, response);
    }
}
