package com.shopsphere.filter;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;

public class SecurityHeadersFilter implements Filter {
    @Override public void doFilter(ServletRequest request,ServletResponse rawResponse,FilterChain chain) throws IOException,ServletException {
        var response=(HttpServletResponse)rawResponse;
        response.setHeader("X-Content-Type-Options","nosniff");
        response.setHeader("X-Frame-Options","DENY");
        response.setHeader("Referrer-Policy","strict-origin-when-cross-origin");
        response.setHeader("Permissions-Policy","camera=(), microphone=(), geolocation=(), payment=()");
        response.setHeader("Cross-Origin-Opener-Policy","same-origin");
        response.setHeader("Cross-Origin-Resource-Policy","same-origin");
        response.setHeader("Content-Security-Policy","default-src 'self'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'; object-src 'none'");
        var http=(HttpServletRequest)request;
        if(!http.getServletPath().startsWith("/assets/"))response.setHeader("Cache-Control","no-store, max-age=0");
        if(http.isSecure())response.setHeader("Strict-Transport-Security","max-age=31536000");
        chain.doFilter(request,response);
    }
}
