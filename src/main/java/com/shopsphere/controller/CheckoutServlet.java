package com.shopsphere.controller;

import com.shopsphere.dao.AddressDAO;
import com.shopsphere.model.*;
import com.shopsphere.security.CheckoutSession;
import com.shopsphere.security.SessionCart;
import com.shopsphere.service.OrderService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.*;

@WebServlet("/checkout")
public class CheckoutServlet extends HttpServlet {
    private final OrderService orders=new OrderService();
    private final AddressDAO addresses=new AddressDAO();
    private static final List<Map<String,String>> COUNTRIES=Arrays.stream(Locale.getISOCountries())
        .map(code->Map.of("code",code,"name",Locale.of("",code).getDisplayCountry(Locale.ENGLISH)))
        .sorted(Comparator.comparing(country->country.get("name"))).toList();

    @Override protected void doGet(HttpServletRequest request,HttpServletResponse response) throws ServletException,IOException {
        var user=(User)request.getAttribute("currentUser");
        var cart=SessionCart.get(request.getSession());
        try {
            synchronized(cart) {
                var previous=CheckoutSession.forCart(request.getSession(),user.id(),cart.getRevision());
                var completed=orders.completedOrder(user.id(),cart,previous);
                if(completed.isPresent()) { placed(request,response,completed.get());return; }
                var result=orders.review(user.id(),cart,previous);
                CheckoutSession.remember(request.getSession(),result.review());
                var shipping=addresses.findLatestByUserId(user.id()).orElse(new ShippingDetails(user.name(),"","","","","","",""));
                request.setAttribute("checkoutNotices",result.notices());
                request.setAttribute("paymentCode",PaymentMethod.COD.name());
                render(request,response,result.review(),shipping,true,200,null,true);
            }
        } catch(OrderService.CheckoutConflict e) { AuthView.redirect(request,response,"/cart"); }
        catch(SQLException e) { unavailable(request,response,null,new ShippingDetails(user.name(),"","","","","","",""),true,e); }
    }

    @Override protected void doPost(HttpServletRequest request,HttpServletResponse response) throws ServletException,IOException {
        var user=(User)request.getAttribute("currentUser");
        var review=CheckoutSession.find(request.getSession(),request.getParameter("checkoutToken")).orElse(null);
        var shipping=new ShippingDetails(request.getParameter("recipient"),request.getParameter("phone"),request.getParameter("line1"),request.getParameter("line2"),request.getParameter("city"),request.getParameter("region"),request.getParameter("postalCode"),request.getParameter("countryCode"));
        boolean save="1".equals(request.getParameter("saveAddress"));
        try {
            if(review==null || review.userId()!=user.id()) throw new OrderService.CheckoutConflict("Your checkout review expired. Review your cart and try again.");
            var payment=PaymentMethod.fromForm(request.getParameter("paymentMethod"));
            request.setAttribute("paymentCode",payment.name());
            String action=request.getParameter("couponAction");
            String input=request.getParameter("couponCode");
            String applied=review.coupon()==null ? "" : review.coupon().code();
            if(!applied.equals(Objects.toString(request.getParameter("appliedCoupon"),""))) {
                render(request,response,review,shipping,save,409,"Your coupon changed. Review the updated total before placing your order.",true);
                return;
            }
            // Typing a code and pressing Place order must preview the discount first.
            if(action!=null || (input!=null && !input.isBlank())) {
                boolean remove="remove".equals(action);
                if(action!=null && !remove && !"apply".equals(action)) throw new IllegalArgumentException("Choose a valid coupon action.");
                review=review.withCoupon(remove ? null : orders.applyCoupon(input));
                CheckoutSession.remember(request.getSession(),review);
                request.setAttribute("couponNotice",remove ? "Coupon removed." : "Coupon applied. Review your new total.");
                render(request,response,review,shipping,save,200,null,true);
                return;
            }
            var result=orders.place(user.id(),SessionCart.get(request.getSession()),review,shipping,save,payment);
            placed(request,response,result.orderId());
        } catch(OrderService.CheckoutConflict e) { render(request,response,review,shipping,save,409,e.getMessage(),false); }
        catch(IllegalArgumentException e) {
            boolean couponAttempt=request.getParameter("couponAction")!=null || !Objects.toString(request.getParameter("couponCode"),"").isBlank();
            if(couponAttempt) request.setAttribute("couponError",e.getMessage());
            render(request,response,review,shipping,save,400,couponAttempt ? null : e.getMessage(),true);
        }
        catch(SQLException e) { unavailable(request,response,review,shipping,save,e); }
    }
    private void placed(HttpServletRequest request,HttpServletResponse response,long orderId) {
        AuthView.redirect(request,response,"/order?id="+orderId+"&placed=1");
    }
    private void unavailable(HttpServletRequest request,HttpServletResponse response,CheckoutReview review,ShippingDetails shipping,boolean save,SQLException e) throws ServletException,IOException {
        getServletContext().log("Checkout database operation failed",e);
        response.setHeader("Retry-After","60");
        render(request,response,review,shipping,save,503,"We could not confirm your order. Please retry this form when the service is available.",review!=null);
    }
    private void render(HttpServletRequest request,HttpServletResponse response,CheckoutReview review,ShippingDetails shipping,boolean save,int status,String error,boolean canPlace) throws ServletException,IOException {
        response.setStatus(status);request.setAttribute("review",review);request.setAttribute("shipping",shipping);
        request.setAttribute("saveAddress",save);request.setAttribute("checkoutError",error);request.setAttribute("canPlaceOrder",canPlace);
        request.setAttribute("countries",COUNTRIES);
        request.setAttribute("paymentMethods",PaymentMethod.values());
        request.getRequestDispatcher("/WEB-INF/views/checkout.jsp").forward(request,response);
    }
}
