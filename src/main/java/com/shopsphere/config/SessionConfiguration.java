package com.shopsphere.config;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

@WebListener
public class SessionConfiguration implements ServletContextListener {
    @Override public void contextInitialized(ServletContextEvent event) {
        var cookie=event.getServletContext().getSessionCookieConfig();
        cookie.setHttpOnly(true);cookie.setAttribute("SameSite","Lax");
        cookie.setSecure(Boolean.parseBoolean(System.getenv("SHOPSPHERE_SECURE_COOKIES")));
    }
}
