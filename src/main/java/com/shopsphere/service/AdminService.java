package com.shopsphere.service;

import com.shopsphere.config.DBConnection;
import com.shopsphere.dao.*;
import com.shopsphere.model.*;
import com.shopsphere.model.admin.*;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

public class AdminService {
    private final AdminDAO dao;
    private final ProductDAO products;
    private final OrderService.Connections connections;
    private static final Set<String> STATUSES=Set.of("PENDING","PROCESSING","SHIPPED","DELIVERED","CANCELLED");
    public AdminService(){this(new AdminDAO(),new ProductDAO(),DBConnection::getConnection);}
    public AdminService(AdminDAO dao,ProductDAO products,OrderService.Connections connections){this.dao=dao;this.products=products;this.connections=connections;}
    @FunctionalInterface private interface Work<T>{T run(Connection c) throws SQLException;}
    private <T>T read(long actor,Work<T> work) throws SQLException {
        try(var c=connections.open()){requireAdmin(c,actor,false);return work.run(c);}
    }
    private <T>T write(long actor,Work<T> work) throws SQLException {
        try(var c=connections.open()){
            c.setAutoCommit(false);
            try{requireAdmin(c,actor,true);T result=work.run(c);c.commit();return result;}
            catch(SQLException|RuntimeException failure){
                try{c.rollback();}catch(SQLException rollback){failure.addSuppressed(rollback);}
                if(failure instanceof SQLException sql){
                    if(sql.getErrorCode()==1062)throw new Conflict("A category with that name or slug already exists.");
                    if(sql.getErrorCode()==1451)throw new Conflict("This category still contains products. Move its products to another category first.");
                    if(sql.getErrorCode()==1452)throw new Conflict("The selected category is no longer available. Refresh and try again.");
                }
                throw failure;
            }
        }
    }
    private void requireAdmin(Connection c,long actor,boolean lock) throws SQLException {
        if(actor<=0 || !dao.isAdministrator(c,actor,lock))throw new Forbidden("Administrator access is no longer available.");
    }
    public List<Coupon> coupons(long actor) throws SQLException {
        return read(actor,new CouponDAO()::list);
    }
    public void createCoupon(long actor,String code,long percent) throws SQLException {
        String normalized=Coupon.normalize(code);
        if(percent<1 || percent>100) throw new IllegalArgumentException("Enter a discount between 1 and 100 percent.");
        write(actor,c->{
            try {
                return dao.update(c,"INSERT INTO coupons(code,percent_off) VALUES (?,?)",normalized,percent);
            } catch(SQLException e) {
                if(e.getErrorCode()==1062) throw new Conflict("This coupon code already exists.");
                throw e;
            }
        });
    }
    public void setCouponActive(long actor,String code,boolean active) throws SQLException {
        String normalized=Coupon.normalize(code);
        write(actor,c->{
            if(dao.update(c,"UPDATE coupons SET active=? WHERE code=? AND active<>?",active,normalized,active)!=1)
                throw new StaleEdit();
            return null;
        });
    }
    public DashboardView dashboard(long actor) throws SQLException {
        return read(actor,c->new DashboardView(dao.dashboard(c),dao.orders(c,"","ALL",null,1,5).items(),dao.products(c,"","active",true,1).items()));
    }
    public AdminPage<ManagedProduct> products(long actor,String q,String visibility,boolean low,int page) throws SQLException {
        String query=query(q);validatePage(page);
        if(visibility==null || !Set.of("all","active","archived").contains(visibility))throw new IllegalArgumentException("Choose a valid product visibility.");
        return read(actor,c->dao.products(c,query,visibility,low,page));
    }
    public ProductEditor productEditor(long actor,Long id) throws SQLException {
        if(id!=null)positive(id);
        return read(actor,c->new ProductEditor(id==null?null:dao.product(c,id,false).orElseThrow(()->new NotFound("Product not found.")),dao.categories(c)));
    }
    public List<ManagedCategory> categories(long actor) throws SQLException{return read(actor,dao::categories);}
    public ManagedCategory category(long actor,long id) throws SQLException {positive(id);return read(actor,c->dao.category(c,id,false).orElseThrow(()->new NotFound("Category not found.")));}
    public long createProduct(long actor,ProductInput input) throws SQLException {
        ProductData data=validateProduct(input,true);
        return write(actor,c->{
            dao.category(c,data.categoryId(),false).orElseThrow(()->new Conflict("Choose an existing category."));
            return dao.insert(c,"INSERT INTO products(category_id,name,description,price,stock,active) VALUES (?,?,?,?,?,?)",data.categoryId(),data.name(),data.description(),data.price(),data.initialStock(),data.active());
        });
    }
    public void updateProduct(long actor,long id,long version,ProductInput input) throws SQLException {
        positive(id);revision(version);ProductData data=validateProduct(input,false);
        write(actor,c->{
            var current=dao.product(c,id,true).orElseThrow(()->new NotFound("Product not found."));stale(current.version(),version);
            dao.category(c,data.categoryId(),false).orElseThrow(()->new Conflict("Choose an existing category."));
            // Metadata edits deliberately never overwrite stock.
            if(dao.update(c,"UPDATE products SET category_id=?,name=?,description=?,price=?,active=?,version=version+1 WHERE id=? AND version=?",data.categoryId(),data.name(),data.description(),data.price(),data.active(),id,version)!=1)throw new StaleEdit();
            return null;
        });
    }
    public void archiveProduct(long actor,long id,long version) throws SQLException {
        positive(id);revision(version);
        write(actor,c->{var product=dao.product(c,id,true).orElseThrow(()->new NotFound("Product not found."));if(!product.active())return null;stale(product.version(),version);
            if(dao.update(c,"UPDATE products SET active=FALSE,version=version+1 WHERE id=? AND version=?",id,version)!=1)throw new StaleEdit();return null;});
    }
    public void adjustInventory(long actor,long id,long version,long delta) throws SQLException {
        positive(id);revision(version);
        if(delta==0 || delta<Integer.MIN_VALUE+1L || delta>Integer.MAX_VALUE)throw new IllegalArgumentException("Enter a nonzero whole-number stock adjustment within the supported range.");
        write(actor,c->{
            var product=dao.product(c,id,true).orElseThrow(()->new NotFound("Product not found."));stale(product.version(),version);
            long adjusted=product.stock()+delta;
            if(adjusted<0 || adjusted>Integer.MAX_VALUE)throw new Conflict("This adjustment would put stock outside the allowed range.");
            if(dao.update(c,"UPDATE products SET stock=?,version=version+1 WHERE id=? AND version=?",adjusted,id,version)!=1)throw new StaleEdit();return null;
        });
    }
    public long createCategory(long actor,String name,String slug) throws SQLException {
        String cleanName=text(name,"Category name",100,false),cleanSlug=slug(slug);
        return write(actor,c->dao.insert(c,"INSERT INTO categories(name,slug) VALUES (?,?)",cleanName,cleanSlug));
    }
    public void updateCategory(long actor,long id,long version,String name,String slug) throws SQLException {
        positive(id);revision(version);String cleanName=text(name,"Category name",100,false),cleanSlug=slug(slug);
        write(actor,c->{var current=dao.category(c,id,true).orElseThrow(()->new NotFound("Category not found."));stale(current.version(),version);
            if(dao.update(c,"UPDATE categories SET name=?,slug=?,version=version+1 WHERE id=? AND version=?",cleanName,cleanSlug,id,version)!=1)throw new StaleEdit();return null;});
    }
    public void deleteCategory(long actor,long id,long version) throws SQLException {
        positive(id);revision(version);
        write(actor,c->{var current=dao.category(c,id,true).orElseThrow(()->new NotFound("Category not found."));stale(current.version(),version);
            if(dao.update(c,"DELETE FROM categories WHERE id=? AND version=?",id,version)!=1)throw new StaleEdit();return null;});
    }
    public AdminPage<ManagedCustomer> customers(long actor,String q,int page) throws SQLException {
        String query=query(q);validatePage(page);return read(actor,c->dao.customers(c,query,page));
    }
    public void setCustomerActive(long actor,long customerId,boolean expected,boolean active) throws SQLException {
        positive(customerId);
        write(actor,c->{
            var customer=dao.customer(c,customerId).orElseThrow(()->new NotFound("Customer not found."));
            if(customerId==actor || !"CUSTOMER".equals(customer.role()))throw new Forbidden("Only customer accounts can be activated or deactivated here.");
            if(customer.active()==active)return null;
            if(customer.active()!=expected)throw new StaleEdit();
            dao.update(c,"UPDATE users SET active=? WHERE id=? AND role='CUSTOMER'",active,customerId);return null;
        });
    }
    public AdminPage<ManagedOrder> orders(long actor,String q,String status,Long customerId,int page) throws SQLException {
        if(customerId!=null)positive(customerId);
        String query=query(q);validatePage(page);
        if(status==null || (!status.equals("ALL")&&!STATUSES.contains(status)))throw new IllegalArgumentException("Choose a valid order status.");
        return read(actor,c->dao.orders(c,query,status,customerId,page,15));
    }
    public OrderDetails order(long actor,long id) throws SQLException {
        positive(id);return read(actor,c->{var details=dao.orderDetails(c,id);if(details==null)throw new NotFound("Order not found.");return details;});
    }
    public void updateOrderStatus(long actor,long id,String expected,String target) throws SQLException {
        positive(id);
        if(expected==null || target==null || !STATUSES.contains(expected) || !STATUSES.contains(target))throw new IllegalArgumentException("Choose a valid order status.");
        write(actor,c->{
            var order=dao.lockOrder(c,id).orElseThrow(()->new NotFound("Order not found."));
            if(order.status().equals(target))return null;
            if(!order.status().equals(expected))throw new StaleEdit();
            if(!nextStatuses(order.status()).contains(target))throw new Conflict("That status change is not allowed for this order.");
            if(target.equals("CANCELLED")){
                // Immutable order items are ordered by product ID, matching checkout lock order.
                for(var item:dao.orderItems(c,id)){
                    var product=products.lockForCheckout(c,item.productId()).orElseThrow(()->new Conflict("An order product is unavailable for restocking."));
                    if((long)product.stock()+item.quantity()>Integer.MAX_VALUE)throw new Conflict("Stock cannot be restored within the supported range.");
                    if(dao.update(c,"UPDATE products SET stock=stock+?,version=version+1 WHERE id=? AND stock<=?",item.quantity(),item.productId(),Integer.MAX_VALUE-item.quantity())!=1)throw new Conflict("Stock changed while cancelling this order. Refresh and try again.");
                }
            }
            if(dao.update(c,"UPDATE orders SET status=? WHERE id=? AND status=?",target,id,expected)!=1)throw new StaleEdit();return null;
        });
    }
    public static List<String> nextStatuses(String current){
        return switch(current){case "PENDING"->List.of("PROCESSING","CANCELLED");case "PROCESSING"->List.of("SHIPPED","CANCELLED");case "SHIPPED"->List.of("DELIVERED");default->List.of();};
    }
    public static ProductData validateProduct(ProductInput input,boolean creating){
        long category=number(input.categoryId(),"Category");if(category<=0)throw new IllegalArgumentException("Choose a category.");
        String name=text(input.name(),"Product name",180,false),description=text(input.description(),"Description",10000,true);
        String price=value(input.price()).strip();
        if(!price.matches("[0-9]{1,10}(\\.[0-9]{1,2})?"))throw new IllegalArgumentException("Enter a nonnegative price with at most two decimal places.");
        BigDecimal amount=new BigDecimal(price).setScale(2);
        if(amount.compareTo(new BigDecimal("9999999999.99"))>0)throw new IllegalArgumentException("Price is outside the supported range.");
        long stock=creating?number(input.initialStock(),"Initial stock"):0;
        if(stock<0 || stock>Integer.MAX_VALUE)throw new IllegalArgumentException("Initial stock must be a nonnegative whole number.");
        return new ProductData(category,name,description,amount,(int)stock,input.active());
    }
    private static String slug(String raw){String value=value(raw).strip().toLowerCase(Locale.ROOT);if(value.length()>120 || !value.matches("[a-z0-9]+(?:-[a-z0-9]+)*"))throw new IllegalArgumentException("Use a category slug with lowercase letters, digits, and single hyphens.");return value;}
    private static String text(String raw,String label,int maximum,boolean multiline){String value=value(raw).strip();if(value.isEmpty() || value.length()>maximum || value.codePoints().anyMatch(c->Character.isISOControl(c)&&(!multiline||(c!=10&&c!=13&&c!=9))))throw new IllegalArgumentException(label+" must contain 1 to "+maximum+" valid characters.");return value;}
    private static String query(String raw){String value=value(raw).strip();if(value.length()>120)throw new IllegalArgumentException("Search must be at most 120 characters.");return value;}
    private static String value(String raw){return raw==null?"":raw;}
    private static long number(String raw,String label){try{return Long.parseLong(value(raw));}catch(NumberFormatException e){throw new IllegalArgumentException(label+" must be a whole number.");}}
    private static void positive(long id){if(id<=0)throw new IllegalArgumentException("Choose a valid record.");}
    private static void revision(long version){if(version<0)throw new IllegalArgumentException("Choose a valid edit version.");}
    private static void validatePage(int page){if(page<1||page>1000000)throw new IllegalArgumentException("Choose a valid page.");}
    private static void stale(long current,long expected){if(current!=expected)throw new StaleEdit();}
    public record ProductInput(String categoryId,String name,String description,String price,String initialStock,boolean active){}
    public record ProductData(long categoryId,String name,String description,BigDecimal price,int initialStock,boolean active){}
    public record ProductEditor(ManagedProduct product,List<ManagedCategory> categories){}
    public record DashboardView(AdminDashboard metrics,List<ManagedOrder> recentOrders,List<ManagedProduct> lowStock){}
    public static class Conflict extends IllegalStateException{public Conflict(String message){super(message);}}
    public static class StaleEdit extends Conflict{public StaleEdit(){super("This record changed since you opened it. Reload the current record before trying again.");}}
    public static class NotFound extends IllegalStateException{public NotFound(String message){super(message);}}
    public static class Forbidden extends SecurityException{public Forbidden(String message){super(message);}}
}
