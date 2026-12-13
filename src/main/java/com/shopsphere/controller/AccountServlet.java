package com.shopsphere.controller;

import com.shopsphere.model.User;
import com.shopsphere.service.OrderService;
import java.sql.SQLException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet("/account")
public class AccountServlet extends HttpServlet {
    private final OrderService orders = new OrderService();

    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        var user = (User) request.getAttribute("currentUser");
        try {
            var history = orders.history(user.id(), 1);
            request.setAttribute("totalOrders", history.total());
            request.setAttribute("recentOrders", history.orders().stream().limit(3).toList());
        } catch (SQLException e) {
            getServletContext().log("Unable to load account orders", e);
            request.setAttribute("ordersUnavailable", true);
        }
        request.getRequestDispatcher("/WEB-INF/views/account.jsp").forward(request, response);
    }
}
