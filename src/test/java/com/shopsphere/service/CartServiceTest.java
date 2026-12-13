package com.shopsphere.service;

import com.shopsphere.dao.ProductDAO;
import com.shopsphere.model.Cart;
import com.shopsphere.model.Product;
import java.io.*;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CartServiceTest {
    private static Product product(long id, String price, int stock) {
        return new Product(id,1,"Category","Product "+id,"Description",null,new BigDecimal(price),stock);
    }
    private static class Catalog extends ProductDAO {
        final Map<Long,Product> data = new LinkedHashMap<>();
        long failOn = -1;
        @Override public Optional<Product> findById(long id) throws SQLException {
            if (id == failOn) throw new SQLException("Simulated database outage");
            return Optional.ofNullable(data.get(id));
        }
    }

    @Test void mergesAddsAndCalculatesDecimalTotalsExactly() throws Exception {
        var products=new Catalog();products.data.put(1L,product(1,"0.10",20));products.data.put(2L,product(2,"0.20",20));
        var service=new CartService(products);var cart=new Cart();
        service.add(cart,1,1);service.add(cart,1,1);service.add(cart,2,3);
        var view=service.view(cart);
        assertEquals(2,view.items().size());assertEquals(5,view.totalQuantity());
        assertEquals(new BigDecimal("0.80"),view.subtotal());
        assertEquals(new BigDecimal("0.20"),view.items().getFirst().getLineTotal());
    }
    @Test void updateReplacesQuantityRatherThanAdding() throws Exception {
        var products=new Catalog();products.data.put(1L,product(1,"12.50",10));
        var service=new CartService(products);var cart=new Cart();
        service.add(cart,1,2);service.update(cart,1,3);
        assertEquals(3,cart.getTotalQuantity());assertEquals(new BigDecimal("37.50"),service.view(cart).subtotal());
    }
    @Test void invalidIdsQuantitiesAndCombinedLimitsLeaveCartUnchanged() throws Exception {
        var products=new Catalog();products.data.put(1L,product(1,"1.00",200));
        var service=new CartService(products);var cart=new Cart();service.add(cart,1,99);
        for (int quantity : new int[]{0,-1,100,Integer.MAX_VALUE}) {
            assertThrows(IllegalArgumentException.class,()->service.add(cart,1,quantity));
            assertThrows(IllegalArgumentException.class,()->service.update(cart,1,quantity));
        }
        assertThrows(IllegalArgumentException.class,()->service.add(cart,1,1));
        assertThrows(IllegalArgumentException.class,()->service.add(cart,0,1));
        assertThrows(IllegalArgumentException.class,()->service.remove(cart,-1));
        assertEquals(Map.of(1L,99),cart.snapshot());
    }
    @Test void missingAndOutOfStockProductsCannotBeAdded() {
        var products=new Catalog();products.data.put(1L,product(1,"1.00",0));
        var service=new CartService(products);var cart=new Cart();
        assertThrows(IllegalArgumentException.class,()->service.add(cart,1,1));
        assertThrows(IllegalArgumentException.class,()->service.add(cart,2,1));
        assertTrue(cart.snapshot().isEmpty());
    }
    @Test void stockLimitIsCheckedForMergedAddsAndUpdates() throws Exception {
        var products=new Catalog();products.data.put(1L,product(1,"1.00",3));
        var service=new CartService(products);var cart=new Cart();service.add(cart,1,2);
        assertThrows(IllegalArgumentException.class,()->service.add(cart,1,2));
        assertThrows(IllegalArgumentException.class,()->service.update(cart,1,4));
        assertEquals(Map.of(1L,2),cart.snapshot());assertEquals(3,products.data.get(1L).stock());
    }
    @Test void updatingAnAbsentItemDoesNotIntroduceIt() {
        var products=new Catalog();products.data.put(1L,product(1,"1.00",3));
        var cart=new Cart();var service=new CartService(products);
        assertThrows(IllegalArgumentException.class,()->service.update(cart,1,1));assertTrue(cart.snapshot().isEmpty());
    }
    @Test void removeAndClearWorkWithoutDatabaseAccess() throws Exception {
        var products=new Catalog();products.failOn=1;var service=new CartService(products);var cart=new Cart();
        cart.put(1,2);cart.put(2,3);service.remove(cart,1);
        assertEquals(Map.of(2L,3),cart.snapshot());service.clear(cart);
        assertTrue(service.view(cart).items().isEmpty());assertEquals(new BigDecimal("0.00"),service.view(cart).subtotal());
    }
    @Test void capsDistinctProductsWhileAllowingExistingItemUpdates() throws Exception {
        var products=new ProductDAO() { @Override public Optional<Product> findById(long id) { return Optional.of(product(id,"1.00",99)); } };
        var service=new CartService(products);var cart=new Cart();
        for (long id=1;id<=Cart.MAX_DISTINCT_ITEMS;id++) service.add(cart,id,1);
        service.add(cart,1,1);
        assertThrows(IllegalArgumentException.class,()->service.add(cart,26,1));
        assertEquals(25,cart.snapshot().size());assertEquals(26,cart.getTotalQuantity());
        service.remove(cart,2);service.add(cart,26,1);assertEquals(25,cart.snapshot().size());
    }
    @Test void refreshRepricesReconcilesStockAndRemovesInactiveProducts() throws Exception {
        var products=new Catalog();products.data.put(1L,product(1,"10.00",5));products.data.put(2L,product(2,"2.00",5));
        var service=new CartService(products);var cart=new Cart();service.add(cart,1,4);service.add(cart,2,2);
        products.data.put(1L,product(1,"12.50",2));products.data.remove(2L);
        var view=service.view(cart);
        assertEquals(new BigDecimal("25.00"),view.subtotal());assertEquals(Map.of(1L,2),cart.snapshot());
        assertEquals(2,view.notices().size());assertEquals(2,view.items().getFirst().getMaximumQuantity());
    }
    @Test void outOfStockItemsAreRemovedWithANotice() throws Exception {
        var products=new Catalog();products.data.put(1L,product(1,"10.00",0));var cart=new Cart();cart.put(1,2);
        var view=new CartService(products).view(cart);
        assertTrue(view.items().isEmpty());assertTrue(cart.snapshot().isEmpty());
        assertTrue(view.notices().getFirst().contains("out of stock"));
    }
    @Test void failedRefreshDoesNotPartiallyReconcileTheSessionCart() {
        var products=new Catalog();products.failOn=2;var cart=new Cart();cart.put(1,2);cart.put(2,3);
        assertThrows(SQLException.class,()->new CartService(products).view(cart));
        assertEquals(Map.of(1L,2,2L,3),cart.snapshot());
    }
    @Test void failedMutationDoesNotChangeExistingQuantities() {
        var products=new Catalog();products.failOn=1;var cart=new Cart();cart.put(1,2);var service=new CartService(products);
        assertThrows(SQLException.class,()->service.add(cart,1,1));
        assertThrows(SQLException.class,()->service.update(cart,1,3));assertEquals(Map.of(1L,2),cart.snapshot());
    }
    @Test void concurrentRequestsDoNotLoseAdds() throws Exception {
        var products=new Catalog();products.data.put(1L,product(1,"1.00",99));
        var service=new CartService(products);var cart=new Cart();var start=new CountDownLatch(1);
        try(var executor=Executors.newFixedThreadPool(4)) {
            var futures=new ArrayList<Future<?>>();
            for (int i=0;i<20;i++) futures.add(executor.submit(()-> { start.await();service.add(cart,1,1);return null; }));
            start.countDown();for(var future:futures) future.get(10,TimeUnit.SECONDS);
        }
        assertEquals(20,cart.getTotalQuantity());
    }
    @Test void sessionDataSerializesAndSnapshotsCannotMutateIt() throws Exception {
        var cart=new Cart();cart.put(7,2);cart.put(3,1);
        assertThrows(UnsupportedOperationException.class,()->cart.snapshot().put(1L,1));
        assertEquals(List.of(7L,3L),new ArrayList<>(cart.snapshot().keySet()));
        var buffer=new ByteArrayOutputStream();
        try(var output=new ObjectOutputStream(buffer)) { output.writeObject(cart); }
        try(var input=new ObjectInputStream(new ByteArrayInputStream(buffer.toByteArray()))) {
            var restored=(Cart)input.readObject();assertEquals(cart.snapshot(),restored.snapshot());
        }
    }
}
