package com.shopsphere.controller;

import com.shopsphere.model.User;
import com.shopsphere.service.OrderService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;

@WebServlet(urlPatterns={"/orders","/order"})
public class OrderServlet extends HttpServlet {
    private final OrderService orders=new OrderService();
    @Override protected void doGet(HttpServletRequest request,HttpServletResponse response) throws ServletException,IOException {
        var user=(User)request.getAttribute("currentUser");
        try {
            if(request.getServletPath().equals("/order")) {
                long id=Long.parseLong(request.getParameter("id"));
                var details=orders.details(id,user.id());
                if(details.isEmpty()) { error(request,response,404,"Order not found","This order is not available in your account.");return; }
                request.setAttribute("details",details.get());
                request.getRequestDispatcher("/WEB-INF/views/order-details.jsp").forward(request,response);
            } else {
                String parameter=request.getParameter("page");
                var history=orders.history(user.id(),parameter==null ? 1 : Integer.parseInt(parameter));
                request.setAttribute("orders",history.orders());request.setAttribute("totalOrders",history.total());
                request.setAttribute("currentPage",history.page());request.setAttribute("pageCount",history.pageCount());
                request.getRequestDispatcher("/WEB-INF/views/orders.jsp").forward(request,response);
            }
        } catch(IllegalArgumentException e) { error(request,response,400,"Check your request","Choose a valid order or order history page."); }
        catch(SQLException e) {
            getServletContext().log("Order history database operation failed",e);response.setHeader("Retry-After","60");
            error(request,response,503,"Orders temporarily unavailable","Please try again shortly.");
        }
    }
    private void error(HttpServletRequest request,HttpServletResponse response,int status,String title,String message) throws ServletException,IOException {
        response.setStatus(status);request.setAttribute("errorTitle",title);request.setAttribute("errorMessage",message);
        request.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(request,response);
    }
}
