package com.shopsphere.filter;

import com.shopsphere.security.Csrf;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Set;

public class CsrfFilter implements Filter {
    private static final Set<String> SAFE = Set.of("GET", "HEAD", "OPTIONS", "TRACE");
    @Override
    public void doFilter(ServletRequest rawRequest, ServletResponse rawResponse, FilterChain chain) throws IOException, ServletException {
        var request = (HttpServletRequest) rawRequest;
        var response = (HttpServletResponse) rawResponse;
        if (!SAFE.contains(request.getMethod()) && !Csrf.isValid(request.getSession(false), request.getParameter("csrfToken"))) {
            response.setStatus(403);
            request.setAttribute("errorTitle", "Please refresh the page");
            request.setAttribute("errorMessage", "Your form session expired or could not be verified. Reload the page and try again.");
            request.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(request, response);
            return;
        }
        if (!request.getServletPath().startsWith("/assets/"))
            request.setAttribute("csrfToken", Csrf.token(request.getSession()));
        chain.doFilter(request, response);
    }
}
