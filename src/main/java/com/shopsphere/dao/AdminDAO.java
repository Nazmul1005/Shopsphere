package com.shopsphere.dao;

import com.shopsphere.model.*;
import com.shopsphere.model.admin.*;
import java.sql.*;
import java.util.*;

/** Privileged queries are called only after AdminService verifies the actor on the same connection. */
public class AdminDAO {
    private static final String PRODUCT_FIELDS="p.id,p.category_id,c.name AS category_name,p.name,p.description,p.photo_key,p.price,p.stock,p.active,p.version";
    public boolean isAdministrator(Connection c,long actorId,boolean lock) throws SQLException {
        try(var s=c.prepareStatement("SELECT role,active FROM users WHERE id=?"+(lock?" FOR UPDATE":""))) {
            s.setLong(1,actorId);try(var r=s.executeQuery()) { return r.next() && r.getBoolean("active") && "ADMIN".equals(r.getString("role")); }
        }
    }
    private String pattern(String query) { return "%"+query.replace("!","!!").replace("%","!%").replace("_","!_")+"%"; }
    public AdminPage<ManagedProduct> products(Connection c,String query,String visibility,boolean lowStock,int requestedPage) throws SQLException {
        String from=" FROM products p JOIN categories c ON c.id=p.category_id WHERE (p.name LIKE ? ESCAPE '!' OR p.description LIKE ? ESCAPE '!')";
        if(visibility.equals("active")) from+=" AND p.active=TRUE";
        if(visibility.equals("archived")) from+=" AND p.active=FALSE";
        if(lowStock) from+=" AND p.active=TRUE AND p.stock<=5";
        long count;
        try(var s=c.prepareStatement("SELECT COUNT(*)"+from)) { s.setString(1,pattern(query));s.setString(2,pattern(query));try(var r=s.executeQuery()) {r.next();count=r.getLong(1);} }
        int pages=pages(count),page=Math.min(requestedPage,pages);
        try(var s=c.prepareStatement("SELECT "+PRODUCT_FIELDS+from+" ORDER BY p.id DESC LIMIT 15 OFFSET ?")) {
            s.setString(1,pattern(query));s.setString(2,pattern(query));s.setInt(3,(page-1)*15);
            try(var r=s.executeQuery()) { var items=new ArrayList<ManagedProduct>();while(r.next())items.add(product(r));return new AdminPage<>(items,count,page,pages); }
        }
    }
    public Optional<ManagedProduct> product(Connection c,long id,boolean lock) throws SQLException {
        // Lock only the product row; category labels are fetched after the lock.
        if(lock) try(var s=c.prepareStatement("SELECT id FROM products WHERE id=? FOR UPDATE")) { s.setLong(1,id);try(var r=s.executeQuery()) {if(!r.next())return Optional.empty();} }
        try(var s=c.prepareStatement("SELECT "+PRODUCT_FIELDS+" FROM products p JOIN categories c ON c.id=p.category_id WHERE p.id=?")) {
            s.setLong(1,id);try(var r=s.executeQuery()) {return r.next()?Optional.of(product(r)):Optional.empty();}
        }
    }
    private ManagedProduct product(ResultSet r) throws SQLException {
        return new ManagedProduct(r.getLong("id"),r.getLong("category_id"),r.getString("category_name"),r.getString("name"),r.getString("description"),r.getString("photo_key"),r.getBigDecimal("price"),r.getInt("stock"),r.getBoolean("active"),r.getLong("version"));
    }
    public List<ManagedCategory> categories(Connection c) throws SQLException {
        try(var s=c.prepareStatement("SELECT c.id,c.name,c.slug,c.version,COUNT(p.id) AS product_count FROM categories c LEFT JOIN products p ON p.category_id=c.id GROUP BY c.id,c.name,c.slug,c.version ORDER BY c.name");var r=s.executeQuery()) {
            var items=new ArrayList<ManagedCategory>();while(r.next())items.add(category(r));return List.copyOf(items);
        }
    }
    public Optional<ManagedCategory> category(Connection c,long id,boolean lock) throws SQLException {
        try(var s=c.prepareStatement("SELECT id,name,slug,version FROM categories WHERE id=?"+(lock?" FOR UPDATE":""))) {
            s.setLong(1,id);try(var r=s.executeQuery()) {return r.next()?Optional.of(new ManagedCategory(r.getLong("id"),r.getString("name"),r.getString("slug"),0,r.getLong("version"))):Optional.empty();}
        }
    }
    private ManagedCategory category(ResultSet r) throws SQLException {return new ManagedCategory(r.getLong("id"),r.getString("name"),r.getString("slug"),r.getLong("product_count"),r.getLong("version"));}
    public AdminPage<ManagedCustomer> customers(Connection c,String query,int requestedPage) throws SQLException {
        String where=" FROM users u WHERE u.role='CUSTOMER' AND (u.name LIKE ? ESCAPE '!' OR u.email LIKE ? ESCAPE '!')";
        long count;
        try(var s=c.prepareStatement("SELECT COUNT(*)"+where)) {s.setString(1,pattern(query));s.setString(2,pattern(query));try(var r=s.executeQuery()){r.next();count=r.getLong(1);}}
        int pages=pages(count),page=Math.min(requestedPage,pages);
        try(var s=c.prepareStatement("SELECT u.id,u.name,u.email,u.active,(SELECT COUNT(*) FROM orders o WHERE o.user_id=u.id) AS order_count"+where+" ORDER BY u.id DESC LIMIT 15 OFFSET ?")) {
            s.setString(1,pattern(query));s.setString(2,pattern(query));s.setInt(3,(page-1)*15);
            try(var r=s.executeQuery()) {var items=new ArrayList<ManagedCustomer>();while(r.next())items.add(new ManagedCustomer(r.getLong("id"),r.getString("name"),r.getString("email"),r.getBoolean("active"),r.getLong("order_count")));return new AdminPage<>(items,count,page,pages);}
        }
    }
    public Optional<User> customer(Connection c,long id) throws SQLException {
        try(var s=c.prepareStatement("SELECT id,name,email,role,active FROM users WHERE id=? FOR UPDATE")) {
            s.setLong(1,id);try(var r=s.executeQuery()) {return r.next()?Optional.of(new User(r.getLong("id"),r.getString("name"),r.getString("email"),r.getString("role"),r.getBoolean("active"))):Optional.empty();}
        }
    }
    public AdminPage<ManagedOrder> orders(Connection c,String query,String status,Long customerId,int requestedPage,int limit) throws SQLException {
        String where=" FROM orders o JOIN users u ON u.id=o.user_id WHERE (CAST(o.id AS CHAR) LIKE ? ESCAPE '!' OR u.email LIKE ? ESCAPE '!' OR u.name LIKE ? ESCAPE '!')";
        if(customerId!=null)where+=" AND o.user_id=?";
        if(!status.equals("ALL"))where+=" AND o.status=?";
        long count;
        try(var s=c.prepareStatement("SELECT COUNT(*)"+where)) {bindOrders(s,query,status,customerId);try(var r=s.executeQuery()){r.next();count=r.getLong(1);}}
        int pages=(int)Math.max(1,(count+limit-1)/limit),page=Math.min(requestedPage,pages);
        try(var s=c.prepareStatement("SELECT o.id,o.user_id,o.status,o.currency,o.total,o.created_at,u.name,u.email"+where+" ORDER BY o.id DESC LIMIT ? OFFSET ?")) {
            int index=bindOrders(s,query,status,customerId);s.setInt(index++,limit);s.setInt(index,(page-1)*limit);
            try(var r=s.executeQuery()) {var items=new ArrayList<ManagedOrder>();while(r.next())items.add(new ManagedOrder(new Order(r.getLong("id"),r.getLong("user_id"),r.getString("status"),r.getString("currency"),r.getBigDecimal("total"),r.getTimestamp("created_at").toLocalDateTime()),r.getString("name"),r.getString("email")));return new AdminPage<>(items,count,page,pages);}
        }
    }
    private int bindOrders(PreparedStatement s,String query,String status,Long customerId) throws SQLException {
        for(int i=1;i<=3;i++)s.setString(i,pattern(query));
        int index=4;
        if(customerId!=null)s.setLong(index++,customerId);
        if(!status.equals("ALL"))s.setString(index++,status);
        return index;
    }
    public Optional<Order> lockOrder(Connection c,long id) throws SQLException {
        try(var s=c.prepareStatement("SELECT id,user_id,status,currency,total,created_at FROM orders WHERE id=? FOR UPDATE")) {
            s.setLong(1,id);try(var r=s.executeQuery()){return r.next()?Optional.of(new Order(r.getLong("id"),r.getLong("user_id"),r.getString("status"),r.getString("currency"),r.getBigDecimal("total"),r.getTimestamp("created_at").toLocalDateTime())):Optional.empty();}
        }
    }
    public OrderDetails orderDetails(Connection c,long id) throws SQLException {
        try(var s=c.prepareStatement("SELECT * FROM orders WHERE id=?")) {
            s.setLong(1,id);try(var r=s.executeQuery()) {
                if(!r.next())return null;
                var order=new Order(r.getLong("id"),r.getLong("user_id"),r.getString("status"),r.getString("currency"),r.getBigDecimal("total"),r.getTimestamp("created_at").toLocalDateTime());
                var shipping=new ShippingDetails(r.getString("shipping_recipient"),r.getString("shipping_phone"),r.getString("shipping_line1"),r.getString("shipping_line2"),r.getString("shipping_city"),r.getString("shipping_region"),r.getString("shipping_postal_code"),r.getString("shipping_country_code"));
                return new OrderDetails(order,shipping,orderItems(c,id));
            }
        }
    }
    public List<OrderItem> orderItems(Connection c,long id) throws SQLException {
        try(var s=c.prepareStatement("SELECT * FROM order_items WHERE order_id=? ORDER BY product_id")) {
            s.setLong(1,id);try(var r=s.executeQuery()){var items=new ArrayList<OrderItem>();while(r.next())items.add(new OrderItem(r.getLong("id"),id,r.getLong("product_id"),r.getString("product_name"),r.getBigDecimal("unit_price"),r.getInt("quantity")));return List.copyOf(items);}
        }
    }
    public AdminDashboard dashboard(Connection c) throws SQLException {
        String sql = """
            SELECT COUNT(*) AS total_orders,
                COUNT(CASE WHEN status='PENDING' THEN 1 END) AS pending,
                COUNT(CASE WHEN status='PROCESSING' THEN 1 END) AS processing,
                COUNT(CASE WHEN status='SHIPPED' THEN 1 END) AS shipped,
                COUNT(CASE WHEN status='DELIVERED' THEN 1 END) AS delivered,
                COUNT(CASE WHEN status='CANCELLED' THEN 1 END) AS cancelled,
                (SELECT COUNT(*) FROM users WHERE role='CUSTOMER') AS customers,
                (SELECT COUNT(*) FROM products WHERE active=TRUE) AS active_products,
                (SELECT COUNT(*) FROM products WHERE active=TRUE AND stock<=5) AS low_stock,
                (SELECT COUNT(*) FROM products WHERE active=TRUE AND stock=0) AS sold_out,
                COALESCE(SUM(CASE WHEN status='DELIVERED' AND currency='USD' THEN total END),0.00) AS delivered_value
            FROM orders
            """;
        try (var s=c.prepareStatement(sql); var r=s.executeQuery()) {
            r.next();
            return new AdminDashboard(r.getLong("total_orders"),r.getLong("pending"),r.getLong("processing"),
                r.getLong("shipped"),r.getLong("delivered"),r.getLong("cancelled"),r.getLong("customers"),
                r.getLong("active_products"),r.getLong("low_stock"),r.getLong("sold_out"),r.getBigDecimal("delivered_value"));
        }
    }
    public int update(Connection c,String sql,Object...values) throws SQLException {
        try(var s=c.prepareStatement(sql)) {for(int i=0;i<values.length;i++)s.setObject(i+1,values[i]);return s.executeUpdate();}
    }
    public long insert(Connection c,String sql,Object...values) throws SQLException {
        try(var s=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){for(int i=0;i<values.length;i++)s.setObject(i+1,values[i]);s.executeUpdate();try(var keys=s.getGeneratedKeys()){if(!keys.next())throw new SQLException("Generated ID missing");return keys.getLong(1);}}
    }
    private int pages(long count){return (int)Math.max(1,(count+14)/15);}
}
