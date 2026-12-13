package com.shopsphere.service;

import com.shopsphere.config.DBConnection;
import com.shopsphere.dao.*;
import com.shopsphere.model.*;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.*;

public class OrderService {
    private static final BigDecimal MAX_TOTAL = new BigDecimal("999999999999.99");
    private static final int PAGE_SIZE = 10;
    private final CouponDAO coupons=new CouponDAO();
    private final OrderDAO orders;
    private final ProductDAO products;
    private final AddressDAO addresses;
    private final Connections connections;
    private final CartService carts;
    @FunctionalInterface public interface Connections { Connection open() throws SQLException; }

    public OrderService() { this(new OrderDAO(),new ProductDAO(),new AddressDAO(),DBConnection::getConnection); }
    public OrderService(OrderDAO orders,ProductDAO products,AddressDAO addresses,Connections connections) {
        this.orders=orders;this.products=products;this.addresses=addresses;this.connections=connections;this.carts=new CartService(products);
    }

    public ReviewResult review(long userId,Cart cart,CheckoutReview previous) throws SQLException {
        synchronized(cart) {
            var summary=carts.view(cart);
            if(summary.items().isEmpty()) throw new CheckoutConflict("Your cart is empty. Add an item before checking out.");
            var lines=summary.items().stream().map(item->new CheckoutLine(item.product().id(),item.product().name(),item.product().price(),item.quantity())).toList();
            CheckoutReview review=previous!=null && previous.userId()==userId && previous.cartRevision()==cart.getRevision()
                && !previous.expired(Instant.now()) && previous.items().equals(lines)
                ? previous : CheckoutReview.create(userId,cart.getRevision(),lines);
            return new ReviewResult(review,summary.notices());
        }
    }

    /** Recover a completed submission after a lost response without creating another order. */
    public Optional<Long> completedOrder(long userId,Cart cart,CheckoutReview review) throws SQLException {
        if(review==null || review.userId()!=userId) return Optional.empty();
        synchronized(cart) {
            try(var c=connections.open()) {
                var found=orders.findByCheckoutToken(c,userId,review.token());
                if(found.isPresent()) clearMatchingCart(cart,review);
                return found;
            }
        }
    }

    public Coupon applyCoupon(String input) throws SQLException {
        String code=Coupon.normalize(input);
        try(var c=connections.open()) {
            return coupons.active(c,code,false).orElseThrow(()->new IllegalArgumentException("This coupon is invalid or inactive."));
        }
    }

    public Placement place(long userId,Cart cart,CheckoutReview review,ShippingDetails rawShipping,boolean saveAddress,PaymentMethod payment) throws SQLException {
        validateReview(userId,review);
        if(payment==null) throw new IllegalArgumentException("Choose a payment method.");
        ShippingDetails shipping=rawShipping.validated();
        synchronized(cart) {
            try(var c=connections.open()) {
                c.setAutoCommit(false);
                try {
                    // Serialize submissions for this account before checking the unique request token.
                    if(!orders.lockActiveUser(c,userId)) throw new CheckoutConflict("This account is no longer available. Sign in again to continue.");
                    var existing=orders.findByCheckoutToken(c,userId,review.token());
                    if(existing.isPresent()) {
                        c.commit();clearMatchingCart(cart,review);return new Placement(existing.get(),false);
                    }
                    if(cart.getRevision()!=review.cartRevision() || !cart.snapshot().equals(review.quantities()))
                        throw new CheckoutConflict("Your cart changed. Review the latest cart before placing your order.");
                    var requested=new TreeMap<Long,CheckoutLine>();
                    for(var line:review.items()) requested.put(line.productId(),line);
                    var purchased=new ArrayList<CheckoutLine>();
                    BigDecimal total=new BigDecimal("0.00");
                    // Every checkout locks product rows in ascending ID order.
                    for(var line:requested.values()) {
                        var product=products.lockForCheckout(c,line.productId()).orElseThrow(()->new CheckoutConflict("A product is no longer available. Review your cart."));
                        if(!product.active() || product.stock()<line.quantity())
                            throw new CheckoutConflict("Stock changed for " + product.name() + ". Review your cart before trying again.");
                        if(product.price().compareTo(line.unitPrice())!=0)
                            throw new CheckoutConflict("The price of " + product.name() + " changed. Review the new price before trying again.");
                        var purchase=new CheckoutLine(product.id(),product.name(),product.price(),line.quantity());
                        purchased.add(purchase);total=total.add(purchase.getLineTotal());
                    }
                    if(total.compareTo(review.getSubtotal())!=0 || total.compareTo(MAX_TOTAL)>0)
                        throw new CheckoutConflict("This cart total cannot be placed. Review your items and try again.");
                    var coupon=review.coupon();
                    if(coupon!=null && coupons.active(c,coupon.code(),true).filter(coupon::equals).isEmpty())
                        throw new IllegalArgumentException("This coupon is no longer available. Remove it before placing your order.");
                    for(var line:purchased) {
                        if(!products.decrementStock(c,line.productId(),line.quantity()))
                            throw new CheckoutConflict("Stock changed. Review your cart before trying again.");
                    }
                    long orderId=orders.insert(c,userId,review,shipping,payment);
                    orders.insertItems(c,orderId,purchased);
                    if(saveAddress) addresses.save(c,userId,shipping);
                    c.commit();
                    cart.clear();
                    return new Placement(orderId,true);
                } catch(SQLException | RuntimeException failure) {
                    try { c.rollback(); } catch(SQLException rollback) { failure.addSuppressed(rollback); }
                    throw failure;
                }
            }
        }
    }
    private void clearMatchingCart(Cart cart,CheckoutReview review) {
        if(cart.getRevision()==review.cartRevision() && cart.snapshot().equals(review.quantities())) cart.clear();
    }
    private void validateReview(long userId,CheckoutReview review) {
        if(userId<=0 || review==null || review.userId()!=userId || review.expired(Instant.now())
            || review.token()==null || !review.token().matches("[A-Za-z0-9_-]{43}")
            || review.items().isEmpty() || review.items().size()>Cart.MAX_DISTINCT_ITEMS
            || review.quantities().size()!=review.items().size()
            || review.items().stream().anyMatch(line->line.productId()<=0 || line.quantity()<1 || line.quantity()>Cart.MAX_QUANTITY || line.unitPrice()==null || line.unitPrice().signum()<0))
            throw new CheckoutConflict("Your checkout review expired or is invalid. Review your cart and try again.");
    }
    public History history(long userId,int page) throws SQLException {
        if(userId<=0 || page<1 || page>1000000) throw new IllegalArgumentException("Choose a valid order history page.");
        long count=orders.countByUserId(userId);
        int pages=(int)Math.max(1,(count+PAGE_SIZE-1)/PAGE_SIZE), current=Math.min(page,pages);
        return new History(orders.findByUserId(userId,PAGE_SIZE,(current-1)*PAGE_SIZE),count,current,pages);
    }
    public Optional<OrderDetails> details(long orderId,long userId) throws SQLException {
        if(orderId<=0 || userId<=0) throw new IllegalArgumentException("Choose a valid order.");
        return orders.findDetailsByIdAndUserId(orderId,userId);
    }
    public record Placement(long orderId,boolean created) {}
    public record ReviewResult(CheckoutReview review,List<String> notices) {}
    public record History(List<Order> orders,long total,int page,int pageCount) {}
    public static class CheckoutConflict extends IllegalStateException {
        public CheckoutConflict(String message) { super(message); }
    }
}
