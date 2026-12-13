package com.shopsphere.dao;

import com.shopsphere.config.DBConnection;
import com.shopsphere.model.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OrderDAO {
    private static final String FIELDS="id,user_id,status,currency,total,created_at,payment_method,coupon_code,discount";
    public boolean lockActiveUser(Connection c,long userId) throws SQLException {
        try(var s=c.prepareStatement("SELECT active FROM users WHERE id=? FOR UPDATE")) {
            s.setLong(1,userId);try(var r=s.executeQuery()) { return r.next() && r.getBoolean(1); }
        }
    }
    public Optional<Long> findByCheckoutToken(Connection c,long userId,String token) throws SQLException {
        try(var s=c.prepareStatement("SELECT id FROM orders WHERE user_id=? AND checkout_token=?")) {
            s.setLong(1,userId);s.setString(2,token);
            try(var r=s.executeQuery()) { return r.next() ? Optional.of(r.getLong(1)) : Optional.empty(); }
        }
    }
    public long insert(Connection c,long userId,CheckoutReview review,ShippingDetails shipping,PaymentMethod payment) throws SQLException {
        try(var s=c.prepareStatement("INSERT INTO orders(user_id,checkout_token,status,currency,total,shipping_recipient,shipping_phone,shipping_line1,shipping_line2,shipping_city,shipping_region,shipping_postal_code,shipping_country_code,payment_method,coupon_code,discount) VALUES (?,?,'PENDING','BDT',?,?,?,?,?,?,?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)) {
            s.setLong(1,userId);s.setString(2,review.token());s.setBigDecimal(3,review.getTotal());
            s.setString(4,shipping.recipient());s.setString(5,shipping.phone());s.setString(6,shipping.line1());
            s.setString(7,shipping.line2());s.setString(8,shipping.city());s.setString(9,shipping.region());
            s.setString(10,shipping.postalCode());s.setString(11,shipping.countryCode());
            s.setString(12,payment.name());
            s.setString(13,review.coupon()==null ? null : review.coupon().code());
            s.setBigDecimal(14,review.getDiscount());s.executeUpdate();
            try(var keys=s.getGeneratedKeys()) { if(!keys.next()) throw new SQLException("Order ID was not returned");return keys.getLong(1); }
        }
    }
    public void insertItems(Connection c,long orderId,List<CheckoutLine> items) throws SQLException {
        try(var s=c.prepareStatement("INSERT INTO order_items(order_id,product_id,product_name,unit_price,quantity) VALUES (?,?,?,?,?)")) {
            for(var item:items) {
                s.setLong(1,orderId);s.setLong(2,item.productId());s.setString(3,item.productName());
                s.setBigDecimal(4,item.unitPrice());s.setInt(5,item.quantity());s.addBatch();
            }
            s.executeBatch();
        }
    }
    /** User ID always comes from the authenticated account, not request input. */
    public List<Order> findByUserId(long userId) throws SQLException { return findByUserId(userId,10,0); }
    public List<Order> findByUserId(long userId,int limit,int offset) throws SQLException {
        try(var c=DBConnection.getConnection();var s=c.prepareStatement("SELECT "+FIELDS+" FROM orders WHERE user_id=? ORDER BY created_at DESC,id DESC LIMIT ? OFFSET ?")) {
            s.setLong(1,userId);s.setInt(2,limit);s.setInt(3,offset);
            try(var r=s.executeQuery()) { var orders=new ArrayList<Order>();while(r.next()) orders.add(map(r));return List.copyOf(orders); }
        }
    }
    public long countByUserId(long userId) throws SQLException {
        try(var c=DBConnection.getConnection();var s=c.prepareStatement("SELECT COUNT(*) FROM orders WHERE user_id=?")) {
            s.setLong(1,userId);try(var r=s.executeQuery()) { r.next();return r.getLong(1); }
        }
    }
    public Optional<OrderDetails> findDetailsByIdAndUserId(long orderId,long userId) throws SQLException {
        try(var c=DBConnection.getConnection();var s=c.prepareStatement("SELECT * FROM orders WHERE id=? AND user_id=?")) {
            s.setLong(1,orderId);s.setLong(2,userId);
            try(var r=s.executeQuery()) {
                if(!r.next()) return Optional.empty();
                Order order=map(r);
                var shipping=new ShippingDetails(r.getString("shipping_recipient"),r.getString("shipping_phone"),r.getString("shipping_line1"),r.getString("shipping_line2"),r.getString("shipping_city"),r.getString("shipping_region"),r.getString("shipping_postal_code"),r.getString("shipping_country_code"));
                var items=new ArrayList<OrderItem>();
                try(var itemQuery=c.prepareStatement("SELECT oi.*,p.active FROM order_items oi JOIN products p ON p.id=oi.product_id JOIN orders o ON o.id=oi.order_id WHERE oi.order_id=? AND o.user_id=? ORDER BY oi.id")) {
                    itemQuery.setLong(1,orderId);itemQuery.setLong(2,userId);
                    try(var rows=itemQuery.executeQuery()) { while(rows.next()) items.add(new OrderItem(rows.getLong("id"),orderId,rows.getLong("product_id"),rows.getString("product_name"),rows.getBigDecimal("unit_price"),rows.getInt("quantity"),rows.getBoolean("active"))); }
                }
                return Optional.of(new OrderDetails(order,shipping,items));
            }
        }
    }
    static Order map(ResultSet r) throws SQLException {
        String code=r.getString("payment_method");
        return new Order(r.getLong("id"),r.getLong("user_id"),r.getString("status"),r.getString("currency"),r.getBigDecimal("total"),r.getTimestamp("created_at").toLocalDateTime(),
            code==null ? null : PaymentMethod.valueOf(code),r.getString("coupon_code"),r.getBigDecimal("discount"));
    }
}
