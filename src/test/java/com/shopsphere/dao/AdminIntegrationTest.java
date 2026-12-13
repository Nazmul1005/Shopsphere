package com.shopsphere.dao;

import com.shopsphere.config.DBConnection;
import com.shopsphere.model.*;
import com.shopsphere.service.*;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class AdminIntegrationTest {
    private static final String HASH=new PasswordService().hash("admin fixture password");
    private static final ShippingDetails SHIPPING=new ShippingDetails("Buyer","1234567890","Street","","City","","1000","US");
    @BeforeAll static void isolatedDatabaseOnly(){assumeTrue("1".equals(System.getenv("SHOPSPHERE_TEST_DB")));assertTrue(System.getenv("SHOPSPHERE_DB_URL").contains("/shopsphere_test?"));}
    private static class Fixture implements AutoCloseable {
        final long admin,customer,category;final String marker="admin-"+UUID.randomUUID();final List<Long> products=new ArrayList<>(),categories=new ArrayList<>();final AdminService service=new AdminService();
        Fixture() throws Exception{
            admin=new UserDAO().createCustomer("Administrator",marker+"-admin@example.test",HASH).id();customer=new UserDAO().createCustomer("Customer",marker+"-customer@example.test",HASH).id();
            sql("UPDATE users SET role='ADMIN' WHERE id="+admin);category=service.createCategory(admin,marker,marker);categories.add(category);
        }
        long product(String price,int stock) throws Exception{return product(marker+" product",price,stock);}
        long product(String name,String price,int stock) throws Exception{long id=service.createProduct(admin,new AdminService.ProductInput(Long.toString(category),name,"Description",price,Integer.toString(stock),true));products.add(id);return id;}
        long order(long id,int quantity) throws Exception{var cart=new Cart();cart.put(id,quantity);var service=new OrderService();return service.place(customer,cart,service.review(customer,cart,null).review(),SHIPPING,false,PaymentMethod.COD).orderId();}
        long version(long id) throws Exception{return service.productEditor(admin,id).product().version();}
        int stock(long id) throws Exception{return service.productEditor(admin,id).product().stock();}
        @Override public void close() throws Exception{
            try(var c=DBConnection.getConnection();var s=c.createStatement()){
                c.setAutoCommit(false);s.executeUpdate("DELETE FROM order_items WHERE order_id IN (SELECT id FROM orders WHERE user_id="+customer+")");s.executeUpdate("DELETE FROM orders WHERE user_id="+customer);s.executeUpdate("DELETE FROM addresses WHERE user_id IN ("+customer+","+admin+")");
                for(long id:products)s.executeUpdate("DELETE FROM products WHERE id="+id);for(long id:categories)s.executeUpdate("DELETE FROM categories WHERE id="+id);
                s.executeUpdate("DELETE FROM users WHERE id IN ("+customer+","+admin+")");c.commit();
            }
        }
    }
    private static void sql(String sql) throws Exception{try(var c=DBConnection.getConnection();var s=c.createStatement()){s.executeUpdate(sql);}}
    @Test void customerAndRevokedAdministratorCannotPerformPrivilegedOperations() throws Exception{
        try(var f=new Fixture()){
            assertThrows(AdminService.Forbidden.class,()->f.service.dashboard(f.customer));
            assertThrows(AdminService.Forbidden.class,()->f.service.createCategory(f.customer,"Unauthorized","unauthorized"));
            sql("UPDATE users SET active=FALSE WHERE id="+f.admin);assertThrows(AdminService.Forbidden.class,()->f.service.createCategory(f.admin,"Unauthorized","unauthorized"));
        }
    }
    @Test void categoryCrudRejectsDuplicatesAndStaleEdits() throws Exception{
        try(var f=new Fixture()){
            long id=f.service.createCategory(f.admin,f.marker+" extra",f.marker+"-EXTRA");f.categories.add(id);
            assertEquals(f.marker+"-extra",f.service.category(f.admin,id).slug());
            assertThrows(AdminService.Conflict.class,()->f.service.createCategory(f.admin,f.marker+" extra",f.marker+"-different"));
            f.service.updateCategory(f.admin,id,0,f.marker+" changed",f.marker+"-changed");
            assertThrows(AdminService.StaleEdit.class,()->f.service.updateCategory(f.admin,id,0,"Old form","old-form"));
            assertEquals(f.marker+" changed",f.service.category(f.admin,id).name());f.service.deleteCategory(f.admin,id,1);
            assertThrows(AdminService.NotFound.class,()->f.service.category(f.admin,id));
        }
    }
    @Test void productEditsArchiveAndReactivateWithoutOverwritingInventory() throws Exception{
        try(var f=new Fixture()){
            long id=f.product("5.25",7);f.service.updateProduct(f.admin,id,0,new AdminService.ProductInput(Long.toString(f.category),"Renamed","Description","6.50","999999",true));
            assertEquals(7,f.stock(id));assertEquals(new BigDecimal("6.50"),new ProductDAO().findById(id).orElseThrow().price());
            assertThrows(AdminService.StaleEdit.class,()->f.service.updateProduct(f.admin,id,0,new AdminService.ProductInput(Long.toString(f.category),"Stale","Description","1","0",true)));
            f.service.archiveProduct(f.admin,id,1);assertTrue(new ProductDAO().findById(id).isEmpty());
            f.service.updateProduct(f.admin,id,2,new AdminService.ProductInput(Long.toString(f.category),"Reactivated","Description","6.50","0",true));assertTrue(new ProductDAO().findById(id).isPresent());assertEquals(7,f.stock(id));
        }
    }
    @Test void categoriesWithArchivedProductsCannotBeDeleted() throws Exception{
        try(var f=new Fixture()){long id=f.product("5.00",2);f.service.archiveProduct(f.admin,id,0);assertThrows(AdminService.Conflict.class,()->f.service.deleteCategory(f.admin,f.category,0));assertEquals(1,f.service.categories(f.admin).stream().filter(c->c.id()==f.category).findFirst().orElseThrow().productCount());}
    }
    @Test void inventoryRejectsStaleNegativeAndOverflowAdjustments() throws Exception{
        try(var f=new Fixture()){
            long id=f.product("5.00",5);f.service.adjustInventory(f.admin,id,0,3);assertEquals(8,f.stock(id));
            assertThrows(AdminService.StaleEdit.class,()->f.service.adjustInventory(f.admin,id,0,3));
            assertThrows(AdminService.Conflict.class,()->f.service.adjustInventory(f.admin,id,1,-9));
            assertThrows(AdminService.Conflict.class,()->f.service.adjustInventory(f.admin,id,1,Integer.MAX_VALUE));assertEquals(8,f.stock(id));assertEquals(1,f.version(id));
            f.service.adjustInventory(f.admin,id,1,-3);assertEquals(5,f.stock(id));
        }
    }
    @Test void concurrentInventoryEditsAllowOnlyOneExpectedVersion() throws Exception{
        try(var f=new Fixture();var other=new Fixture()){
            long id=f.product("5.00",5);var start=new CountDownLatch(1);
            try(var pool=Executors.newFixedThreadPool(2)){
                var a=pool.submit(()->{start.await();try{f.service.adjustInventory(f.admin,id,0,3);return true;}catch(AdminService.StaleEdit e){return false;}});
                var b=pool.submit(()->{start.await();try{f.service.adjustInventory(other.admin,id,0,4);return true;}catch(AdminService.StaleEdit e){return false;}});
                start.countDown();assertNotEquals(a.get(15,TimeUnit.SECONDS),b.get(15,TimeUnit.SECONDS));
            }
            assertTrue(f.stock(id)==8||f.stock(id)==9);assertEquals(1,f.version(id));
        }
    }
    @Test void checkoutInvalidatesOldInventoryAndMetadataForms() throws Exception{
        try(var f=new Fixture()){
            long id=f.product("5.00",5);f.order(id,2);assertEquals(3,f.stock(id));
            assertThrows(AdminService.StaleEdit.class,()->f.service.adjustInventory(f.admin,id,0,10));
            assertThrows(AdminService.StaleEdit.class,()->f.service.updateProduct(f.admin,id,0,new AdminService.ProductInput(Long.toString(f.category),"Old","Description","5","999",true)));assertEquals(3,f.stock(id));
        }
    }
    @Test void customerActivationCannotModifyAdministratorAccounts() throws Exception{
        try(var f=new Fixture()){
            f.service.setCustomerActive(f.admin,f.customer,true,false);assertTrue(new UserService().findActiveById(f.customer).isEmpty());
            f.service.setCustomerActive(f.admin,f.customer,false,true);assertTrue(new UserService().findActiveById(f.customer).isPresent());
            f.service.setCustomerActive(f.admin,f.customer,false,true);
            assertThrows(AdminService.Forbidden.class,()->f.service.setCustomerActive(f.admin,f.admin,true,false));
            assertTrue(new UserDAO().findById(f.admin).orElseThrow().active());
        }
    }
    @Test void orderProgressionRejectsSkippedAndTerminalTransitions() throws Exception{
        try(var f=new Fixture()){
            long product=f.product("4.50",5),id=f.order(product,2);var baseline=f.service.dashboard(f.admin).metrics().deliveredValue();
            assertThrows(AdminService.Conflict.class,()->f.service.updateOrderStatus(f.admin,id,"PENDING","SHIPPED"));
            f.service.updateOrderStatus(f.admin,id,"PENDING","PROCESSING");
            assertThrows(AdminService.StaleEdit.class,()->f.service.updateOrderStatus(f.admin,id,"PENDING","CANCELLED"));
            f.service.updateOrderStatus(f.admin,id,"PROCESSING","SHIPPED");f.service.updateOrderStatus(f.admin,id,"SHIPPED","DELIVERED");
            assertThrows(AdminService.Conflict.class,()->f.service.updateOrderStatus(f.admin,id,"DELIVERED","CANCELLED"));assertEquals(3,f.stock(product));
            assertEquals(baseline.add(new BigDecimal("9.00")),f.service.dashboard(f.admin).metrics().deliveredValue());
        }
    }
    @Test void cancellationRestoresArchivedStockOnceAndKeepsReceiptSnapshots() throws Exception{
        try(var f=new Fixture()){
            long product=f.product("4.50",5),id=f.order(product,2);String purchasedName=f.service.productEditor(f.admin,product).product().name();
            f.service.archiveProduct(f.admin,product,1);f.service.updateOrderStatus(f.admin,id,"PENDING","CANCELLED");assertEquals(5,f.stock(product));
            long version=f.version(product);f.service.updateOrderStatus(f.admin,id,"PENDING","CANCELLED");assertEquals(5,f.stock(product));assertEquals(version,f.version(product));
            assertEquals("CANCELLED",new OrderService().details(id,f.customer).orElseThrow().order().status());assertEquals(purchasedName,f.service.order(f.admin,id).items().getFirst().productName());
            assertThrows(AdminService.Conflict.class,()->f.service.updateOrderStatus(f.admin,id,"CANCELLED","PROCESSING"));
        }
    }
    @Test void processingOrderCanBeCancelledAndRestocked() throws Exception{
        try(var f=new Fixture()){long product=f.product("4.50",5),id=f.order(product,2);f.service.updateOrderStatus(f.admin,id,"PENDING","PROCESSING");f.service.updateOrderStatus(f.admin,id,"PROCESSING","CANCELLED");assertEquals(5,f.stock(product));}
    }
    @Test void cancellationOverflowRollsBackEarlierRestocksAndOrderStatus() throws Exception{
        try(var f=new Fixture()){
            long first=f.product("1.00",5),second=f.product("1.00",Integer.MAX_VALUE);var cart=new Cart();cart.put(first,1);cart.put(second,1);var orders=new OrderService();long id=orders.place(f.customer,cart,orders.review(f.customer,cart,null).review(),SHIPPING,false,PaymentMethod.COD).orderId();
            sql("UPDATE products SET stock=2147483647,version=version+1 WHERE id="+second);
            assertThrows(AdminService.Conflict.class,()->f.service.updateOrderStatus(f.admin,id,"PENDING","CANCELLED"));assertEquals(4,f.stock(first));assertEquals(Integer.MAX_VALUE,f.stock(second));assertEquals("PENDING",f.service.order(f.admin,id).order().status());
        }
    }
    @Test void statusWriteFailureRollsBackStockRestoration() throws Exception{
        try(var f=new Fixture()){
            long product=f.product("1.00",5),id=f.order(product,2);
            var failing=new AdminDAO(){@Override public int update(Connection c,String sql,Object...values)throws SQLException{int changed=super.update(c,sql,values);if(sql.startsWith("UPDATE orders SET status"))throw new SQLException("Simulated status failure");return changed;}};
            var service=new AdminService(failing,new ProductDAO(),DBConnection::getConnection);
            assertThrows(SQLException.class,()->service.updateOrderStatus(f.admin,id,"PENDING","CANCELLED"));assertEquals(3,f.stock(product));assertEquals("PENDING",f.service.order(f.admin,id).order().status());
        }
    }
    @Test void concurrentCancellationsCannotRestoreInventoryTwice() throws Exception{
        try(var f=new Fixture();var other=new Fixture()){
            long product=f.product("1.00",5),id=f.order(product,2);var start=new CountDownLatch(1);
            try(var pool=Executors.newFixedThreadPool(2)){
                var a=pool.submit(()->{start.await();f.service.updateOrderStatus(f.admin,id,"PENDING","CANCELLED");return null;});
                var b=pool.submit(()->{start.await();f.service.updateOrderStatus(other.admin,id,"PENDING","CANCELLED");return null;});
                start.countDown();a.get(15,TimeUnit.SECONDS);b.get(15,TimeUnit.SECONDS);
            }
            assertEquals(5,f.stock(product));assertEquals(2,f.version(product));
        }
    }
    @Test void adminSearchAndPaginationUseLiteralBoundParameters() throws Exception{
        try(var f=new Fixture()){
            for(int i=0;i<16;i++)f.product(f.marker+" item "+i,"1.00",i);
            assertEquals(15,f.service.products(f.admin,f.marker,"all",false,1).items().size());assertEquals(1,f.service.products(f.admin,f.marker,"all",false,2).items().size());
            assertEquals(2,f.service.products(f.admin,f.marker,"all",false,99).page());
            assertEquals(0,f.service.products(f.admin,"' OR 1=1 --","all",false,1).total());assertEquals(0,f.service.products(f.admin,"%","all",false,1).total());
            assertEquals(6,f.service.products(f.admin,f.marker,"all",true,1).total());
        }
    }
}
