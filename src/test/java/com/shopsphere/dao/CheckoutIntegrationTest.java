package com.shopsphere.dao;

import com.shopsphere.config.DBConnection;
import com.shopsphere.model.*;
import com.shopsphere.service.*;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class CheckoutIntegrationTest {
    private static final ShippingDetails SHIPPING=new ShippingDetails("Original Recipient","+1 555 010 1234","Original Street","Suite 2","City","Region","1000","US");
    private static final String HASH=new PasswordService().hash("integration fixture password");
    @BeforeAll static void isolatedDatabaseOnly() {
        assumeTrue("1".equals(System.getenv("SHOPSPHERE_TEST_DB")));
        assertTrue(System.getenv("SHOPSPHERE_DB_URL").contains("/shopsphere_test?"));
    }
    private static class Fixture implements AutoCloseable {
        final long userId;
        final List<Long> productIds=new ArrayList<>();
        Fixture() throws Exception {
            userId=new UserDAO().createCustomer("Checkout fixture","checkout-"+UUID.randomUUID()+"@example.test",HASH).id();
        }
        long product(String price,int stock) throws Exception {
            try(var c=DBConnection.getConnection();var s=c.prepareStatement("INSERT INTO products(category_id,name,description,price,stock) VALUES ((SELECT MIN(id) FROM categories),'Checkout Product','Fixture',?,?)",Statement.RETURN_GENERATED_KEYS)) {
                s.setBigDecimal(1,new BigDecimal(price));s.setInt(2,stock);s.executeUpdate();
                try(var keys=s.getGeneratedKeys()) { keys.next();long id=keys.getLong(1);productIds.add(id);return id; }
            }
        }
        int stock(long id) throws Exception { return (int)scalar("SELECT stock FROM products WHERE id="+id); }
        long countOrders() throws Exception { return scalar("SELECT COUNT(*) FROM orders WHERE user_id="+userId); }
        long countAddresses() throws Exception { return scalar("SELECT COUNT(*) FROM addresses WHERE user_id="+userId); }
        void update(String sql) throws Exception { try(var c=DBConnection.getConnection();var s=c.createStatement()) { s.executeUpdate(sql); } }
        @Override public void close() throws Exception {
            try(var c=DBConnection.getConnection()) {
                c.setAutoCommit(false);
                try(var s=c.createStatement()) {
                    s.executeUpdate("DELETE FROM order_items WHERE order_id IN (SELECT id FROM orders WHERE user_id="+userId+")");
                    s.executeUpdate("DELETE FROM orders WHERE user_id="+userId);s.executeUpdate("DELETE FROM addresses WHERE user_id="+userId);
                    s.executeUpdate("DELETE FROM users WHERE id="+userId);
                    for(long id:productIds) s.executeUpdate("DELETE FROM products WHERE id="+id);
                    c.commit();
                }
            }
        }
    }
    private static long scalar(String sql) throws Exception {
        try(var c=DBConnection.getConnection();var s=c.createStatement();var r=s.executeQuery(sql)) { r.next();return r.getLong(1); }
    }
    private static Cart cart(long id,int quantity) { var cart=new Cart();cart.put(id,quantity);return cart; }
    private static CheckoutReview review(OrderService service,long userId,Cart cart) throws Exception { return service.review(userId,cart,null).review(); }
    private static OrderService service(OrderDAO orders,AddressDAO addresses) {
        return new OrderService(orders,new ProductDAO(),addresses,DBConnection::getConnection);
    }
    @Test void placesOrderWithExactTotalsStockSnapshotsAndOptionalSavedAddress() throws Exception {
        try(var f=new Fixture()) {
            long first=f.product("3.25",10),second=f.product("9.50",5);var cart=cart(first,2);cart.put(second,1);var service=new OrderService();
            var quote=review(service,f.userId,cart);var placed=service.place(f.userId,cart,quote,SHIPPING,true,PaymentMethod.COD);
            assertTrue(placed.created());assertEquals(8,f.stock(first));assertEquals(4,f.stock(second));assertEquals(0,cart.getTotalQuantity());
            var saved=new OrderDAO().findDetailsByIdAndUserId(placed.orderId(),f.userId).orElseThrow();
            assertEquals(new BigDecimal("16.00"),saved.order().total());assertEquals("PENDING",saved.order().status());assertEquals("BDT",saved.order().currency());
            assertEquals(SHIPPING,saved.shipping());assertEquals(2,saved.items().size());assertEquals(1,f.countAddresses());
            assertEquals(SHIPPING,new AddressDAO().findLatestByUserId(f.userId).orElseThrow());
        }
    }
    @Test void duplicateSubmissionReturnsExistingOrderWithoutClearingNewCartItems() throws Exception {
        try(var f=new Fixture()) {
            long id=f.product("10.00",10);var cart=cart(id,2);var service=new OrderService();var quote=review(service,f.userId,cart);
            var placed=service.place(f.userId,cart,quote,SHIPPING,false,PaymentMethod.COD);cart.put(id,1);
            var replay=service.place(f.userId,cart,quote,SHIPPING,true,PaymentMethod.NAGAD);
            assertEquals(PaymentMethod.COD,service.details(replay.orderId(),f.userId).orElseThrow().order().paymentMethod());
            assertFalse(replay.created());assertEquals(placed.orderId(),replay.orderId());assertEquals(1,f.countOrders());assertEquals(8,f.stock(id));
            assertEquals(1,cart.getTotalQuantity());assertEquals(0,f.countAddresses());
        }
    }
    @Test void priceChangeRejectsCheckoutWithoutStockOrCartChanges() throws Exception {
        try(var f=new Fixture()) {
            long id=f.product("10.00",10);var cart=cart(id,2);var service=new OrderService();var quote=review(service,f.userId,cart);
            f.update("UPDATE products SET price=11.00 WHERE id="+id);
            assertThrows(OrderService.CheckoutConflict.class,()->service.place(f.userId,cart,quote,SHIPPING,true,PaymentMethod.COD));
            assertEquals(10,f.stock(id));assertEquals(2,cart.getTotalQuantity());assertEquals(0,f.countOrders());assertEquals(0,f.countAddresses());
        }
    }
    @Test void stockShortageAndInactiveProductsRejectTheEntireOrder() throws Exception {
        try(var f=new Fixture()) {
            long first=f.product("10.00",10),second=f.product("4.00",5);var cart=cart(first,2);cart.put(second,2);var service=new OrderService();var quote=review(service,f.userId,cart);
            f.update("UPDATE products SET stock=1 WHERE id="+second);
            assertThrows(OrderService.CheckoutConflict.class,()->service.place(f.userId,cart,quote,SHIPPING,false,PaymentMethod.COD));
            assertEquals(10,f.stock(first));assertEquals(1,f.stock(second));assertEquals(4,cart.getTotalQuantity());assertEquals(0,f.countOrders());
            f.update("UPDATE products SET stock=5,active=FALSE WHERE id="+second);
            assertThrows(OrderService.CheckoutConflict.class,()->service.place(f.userId,cart,quote,SHIPPING,false,PaymentMethod.COD));assertEquals(10,f.stock(first));
        }
    }
    @Test void itemInsertFailureRollsBackOrderAndEveryStockUpdate() throws Exception {
        try(var f=new Fixture()) {
            long first=f.product("10.00",10),second=f.product("4.00",5);var cart=cart(first,2);cart.put(second,1);
            var failing=new OrderDAO() { @Override public void insertItems(Connection c,long id,List<CheckoutLine> lines) throws SQLException { super.insertItems(c,id,lines);throw new SQLException("Simulated item failure"); } };
            var service=service(failing,new AddressDAO());var quote=review(service,f.userId,cart);
            assertThrows(SQLException.class,()->service.place(f.userId,cart,quote,SHIPPING,true,PaymentMethod.COD));
            assertEquals(10,f.stock(first));assertEquals(5,f.stock(second));assertEquals(3,cart.getTotalQuantity());assertEquals(0,f.countOrders());assertEquals(0,f.countAddresses());
            assertEquals(0,scalar("SELECT COUNT(*) FROM order_items WHERE product_id="+first));
        }
    }
    @Test void savedAddressFailureRollsBackEvenAfterItemsWereInserted() throws Exception {
        try(var f=new Fixture()) {
            long id=f.product("10.00",10);var cart=cart(id,2);
            var failing=new AddressDAO() { @Override public void save(Connection c,long userId,ShippingDetails shipping) throws SQLException { super.save(c,userId,shipping);throw new SQLException("Simulated address failure"); } };
            var service=service(new OrderDAO(),failing);var quote=review(service,f.userId,cart);
            assertThrows(SQLException.class,()->service.place(f.userId,cart,quote,SHIPPING,true,PaymentMethod.COD));
            assertEquals(10,f.stock(id));assertEquals(2,cart.getTotalQuantity());assertEquals(0,f.countOrders());assertEquals(0,f.countAddresses());
        }
    }
    @Test void competingCustomersCannotBothPurchaseTheLastUnit() throws Exception {
        try(var owner=new Fixture();var other=new Fixture()) {
            long id=owner.product("10.00",1);var first=cart(id,1);var second=cart(id,1);var service=new OrderService();
            var firstReview=review(service,owner.userId,first);var secondReview=review(service,other.userId,second);var start=new CountDownLatch(1);
            try(var pool=Executors.newFixedThreadPool(2)) {
                var a=pool.submit(()-> { start.await();try { service.place(owner.userId,first,firstReview,SHIPPING,false,PaymentMethod.COD);return true; }catch(OrderService.CheckoutConflict e) { return false; } });
                var b=pool.submit(()-> { start.await();try { service.place(other.userId,second,secondReview,SHIPPING,false,PaymentMethod.COD);return true; }catch(OrderService.CheckoutConflict e) { return false; } });
                start.countDown();assertNotEquals(a.get(15,TimeUnit.SECONDS),b.get(15,TimeUnit.SECONDS));
            }
            assertEquals(0,owner.stock(id));assertEquals(1,owner.countOrders()+other.countOrders());assertEquals(1,first.getTotalQuantity()+second.getTotalQuantity());
        }
    }
    @Test void concurrentReplayAcrossSeparateCartInstancesCreatesOnlyOneOrder() throws Exception {
        try(var f=new Fixture()) {
            long id=f.product("10.00",5);var first=cart(id,1);var second=cart(id,1);var service=new OrderService();var quote=review(service,f.userId,first);var start=new CountDownLatch(1);
            try(var pool=Executors.newFixedThreadPool(2)) {
                var a=pool.submit(()-> { start.await();return service.place(f.userId,first,quote,SHIPPING,false,PaymentMethod.COD); });
                var b=pool.submit(()-> { start.await();return service.place(f.userId,second,quote,SHIPPING,false,PaymentMethod.COD); });
                start.countDown();var resultA=a.get(15,TimeUnit.SECONDS);var resultB=b.get(15,TimeUnit.SECONDS);
                assertEquals(resultA.orderId(),resultB.orderId());assertNotEquals(resultA.created(),resultB.created());
            }
            assertEquals(1,f.countOrders());assertEquals(4,f.stock(id));assertEquals(0,first.getTotalQuantity()+second.getTotalQuantity());
        }
    }
    @Test void oppositeCartOrderingUsesConsistentRowLocks() throws Exception {
        try(var f=new Fixture();var other=new Fixture()) {
            long first=f.product("10.00",2),second=f.product("4.00",2);var a=cart(first,1);a.put(second,1);var b=cart(second,1);b.put(first,1);
            var service=new OrderService();var quoteA=review(service,f.userId,a);var quoteB=review(service,other.userId,b);var start=new CountDownLatch(1);
            try(var pool=Executors.newFixedThreadPool(2)) {
                var x=pool.submit(()-> { start.await();return service.place(f.userId,a,quoteA,SHIPPING,false,PaymentMethod.COD); });
                var y=pool.submit(()-> { start.await();return service.place(other.userId,b,quoteB,SHIPPING,false,PaymentMethod.COD); });
                start.countDown();assertTrue(x.get(15,TimeUnit.SECONDS).created());assertTrue(y.get(15,TimeUnit.SECONDS).created());
            }
            assertEquals(0,f.stock(first));assertEquals(0,f.stock(second));
        }
    }
    @Test void receiptsPreserveSnapshotsAndAreScopedToTheirOwner() throws Exception {
        try(var f=new Fixture();var other=new Fixture()) {
            long id=f.product("10.00",5);var cart=cart(id,2);var service=new OrderService();var placed=service.place(f.userId,cart,review(service,f.userId,cart),SHIPPING,true,PaymentMethod.COD);
            f.update("UPDATE products SET name='Changed name',price=99.00 WHERE id="+id);f.update("UPDATE addresses SET line1='Changed address' WHERE user_id="+f.userId);
            var detail=service.details(placed.orderId(),f.userId).orElseThrow();
            assertEquals("Checkout Product",detail.items().getFirst().productName());assertEquals(new BigDecimal("10.00"),detail.items().getFirst().unitPrice());
            assertEquals("Original Street",detail.shipping().line1());assertEquals(new BigDecimal("20.00"),detail.order().total());
            assertTrue(service.details(placed.orderId(),other.userId).isEmpty());assertEquals(0,service.history(other.userId,1).total());
        }
    }
    @Test void changedCartAndDeactivatedAccountCannotSubmitAStaleReview() throws Exception {
        try(var f=new Fixture()) {
            long id=f.product("10.00",10);var cart=cart(id,1);var service=new OrderService();var quote=review(service,f.userId,cart);
            cart.put(id,2);cart.put(id,1);
            assertThrows(OrderService.CheckoutConflict.class,()->service.place(f.userId,cart,quote,SHIPPING,false,PaymentMethod.COD));
            var fresh=review(service,f.userId,cart);f.update("UPDATE users SET active=FALSE WHERE id="+f.userId);
            assertThrows(OrderService.CheckoutConflict.class,()->service.place(f.userId,cart,fresh,SHIPPING,false,PaymentMethod.COD));assertEquals(10,f.stock(id));assertEquals(0,f.countOrders());
        }
    }
    @Test void totalsBeyondTheDatabaseMoneyRangeAreRejectedBeforeStockChanges() throws Exception {
        try(var f=new Fixture()) {
            long first=f.product("9999999999.99",200),second=f.product("9999999999.99",200);var cart=cart(first,99);cart.put(second,99);var service=new OrderService();var quote=review(service,f.userId,cart);
            assertThrows(OrderService.CheckoutConflict.class,()->service.place(f.userId,cart,quote,SHIPPING,false,PaymentMethod.COD));assertEquals(200,f.stock(first));assertEquals(200,f.stock(second));assertEquals(0,f.countOrders());
        }
    }
    @Test void aLostCommitResponseIsRecoveredWithoutChargingStockTwice() throws Exception {
        try(var f=new Fixture()) {
            long id=f.product("10.00",5);var cart=cart(id,2);
            OrderService.Connections lostResponse=()-> {
                var real=DBConnection.getConnection();
                return (Connection)Proxy.newProxyInstance(Connection.class.getClassLoader(),new Class<?>[]{Connection.class},(proxy,method,args)-> {
                    try {
                        Object result=method.invoke(real,args);
                        if(method.getName().equals("commit")) throw new SQLException("Simulated lost commit response");
                        return result;
                    }catch(InvocationTargetException e) { throw e.getCause(); }
                });
            };
            var unreliable=new OrderService(new OrderDAO(),new ProductDAO(),new AddressDAO(),lostResponse);var quote=review(unreliable,f.userId,cart);
            assertThrows(SQLException.class,()->unreliable.place(f.userId,cart,quote,SHIPPING,false,PaymentMethod.COD));
            assertEquals(1,f.countOrders());assertEquals(3,f.stock(id));assertEquals(2,cart.getTotalQuantity());
            var service=new OrderService();var recovered=service.completedOrder(f.userId,cart,quote).orElseThrow();assertEquals(0,cart.getTotalQuantity());
            var replay=service.place(f.userId,cart,quote,SHIPPING,false,PaymentMethod.COD);assertEquals(recovered,replay.orderId());assertFalse(replay.created());assertEquals(3,f.stock(id));assertEquals(1,f.countOrders());
        }
    }
}
