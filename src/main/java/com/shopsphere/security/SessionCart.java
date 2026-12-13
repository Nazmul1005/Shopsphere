package com.shopsphere.security;

import com.shopsphere.model.Cart;
import jakarta.servlet.http.HttpSession;

public final class SessionCart {
    private SessionCart() {}
    public static Cart get(HttpSession session) {
        synchronized(session) {
            if(session.getAttribute("shoppingCart") instanceof Cart cart) return cart;
            var cart=new Cart();session.setAttribute("shoppingCart",cart);return cart;
        }
    }
}
