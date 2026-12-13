package com.shopsphere.security;

import com.shopsphere.model.User;
import jakarta.servlet.http.HttpServletRequest;

public final class SessionAuth {
    public static final String USER_ID = "authenticatedUserId";
    private SessionAuth() {}

    public static void login(HttpServletRequest request, User user) {
        var session = request.getSession();
        request.changeSessionId();
        session.setAttribute(USER_ID, user.id());
        Csrf.rotate(session);
    }
}
