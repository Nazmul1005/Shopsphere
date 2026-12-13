package com.shopsphere.filter;

import com.shopsphere.security.LoginAttemptLimiter;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;

/** Adds a bounded per-account/per-client throttle before BCrypt verification. */
public class LoginRateLimitFilter implements Filter {
    public static final String ATTRIBUTE = LoginRateLimitFilter.class.getName() + ".decision";
    @Override public void doFilter(ServletRequest rawRequest, ServletResponse rawResponse, FilterChain chain) throws IOException, ServletException {
        var request=(HttpServletRequest)rawRequest;
        var response=(HttpServletResponse)rawResponse;
        if(request.getMethod().equals("POST") && request.getServletPath().equals("/login")) {
            var decision=LoginAttemptLimiter.shared().acquire(request.getRemoteAddr(),request.getParameter("email"));
            if(!decision.allowed()) {
                response.setHeader("Retry-After",Integer.toString(decision.retryAfterSeconds()));
                response.setHeader("Cache-Control","no-store");
                response.setStatus(429);
                request.setAttribute("email",request.getParameter("email"));
                request.setAttribute("formError","Too many sign-in attempts. Please wait before trying again.");
                request.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(request,response);
                return;
            }
            request.setAttribute(ATTRIBUTE,Boolean.TRUE);
        }
        chain.doFilter(request,response);
    }
}
