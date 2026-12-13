package com.shopsphere.dao;

import com.shopsphere.config.DBConnection;
import java.math.BigDecimal;
import java.sql.SQLException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class DatabaseIntegrationTest {
    @BeforeAll static void isolatedDatabaseOnly() {
        assumeTrue("1".equals(System.getenv("SHOPSPHERE_TEST_DB")), "Run scripts/dev.py check for isolated MySQL integration tests");
        String url = System.getenv("SHOPSPHERE_DB_URL");
        assertNotNull(url);
        assertTrue(url.contains("/shopsphere_test?"), "Tests require the dedicated shopsphere_test database");
    }

    @Test void catalogLoadsAndPaginatesSeededProducts() throws Exception {
        var dao=new ProductDAO();
        assertEquals(18,dao.count("",null));
        assertEquals(6,dao.search("",null,6,0).size());
        assertEquals(6,dao.search("",null,6,6).size());
        assertEquals(6,dao.search("",null,6,12).size());
        assertEquals(12,dao.count("",3L));
        assertEquals("umbrella",dao.search("folding umbrella",3L,6,0).getFirst().photoKey());
        assertEquals(3,new CategoryDAO().findAll().size());
        var product=dao.search("Coffee",null,6,0).getFirst();
        assertEquals("Ceramic Coffee Mug",product.name());
        assertEquals(new BigDecimal("2196.00"),product.price());
        assertEquals(3,dao.count("",product.categoryId()));
        assertTrue(dao.findById(Long.MAX_VALUE).isEmpty());
    }

    @Test void searchTreatsWildcardsAndSqlAsLiteralText() throws Exception {
        var dao=new ProductDAO();
        assertEquals(0,dao.count("%",null));
        assertEquals(0,dao.count("_",null));
        assertEquals(0,dao.count("' OR 1=1 --",null));
        assertEquals(0,dao.count("!",null));
    }

    @Test void databaseRejectsInvalidStockPriceAndRelationships() throws Exception {
        try(var c=DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try(var statement=c.createStatement()) {
                assertThrows(SQLException.class,()->statement.executeUpdate("UPDATE products SET stock=-1 WHERE id=1"));
                assertThrows(SQLException.class,()->statement.executeUpdate("UPDATE products SET price=-0.01 WHERE id=1"));
                assertThrows(SQLException.class,()->statement.executeUpdate("UPDATE products SET category_id=99999999 WHERE id=1"));
                assertThrows(SQLException.class,()->statement.executeUpdate("DELETE FROM categories WHERE id=1"));
            } finally { c.rollback(); }
        }
    }

    @Test void purchaseSnapshotsSurviveChangesAndRollbackIsAtomic() throws Exception {
        try(var c=DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try(var s=c.createStatement()) {
                s.executeUpdate("INSERT INTO users(name,email,password_hash) VALUES ('Integration customer','snapshot@example.test',REPEAT('x',60))");
                long userId;
                try(var r=s.executeQuery("SELECT LAST_INSERT_ID()")) { r.next();userId=r.getLong(1); }
                s.executeUpdate("INSERT INTO orders(user_id,total,shipping_recipient,shipping_phone,shipping_line1,shipping_city,shipping_postal_code,shipping_country_code) VALUES ("+userId+",2196.00,'Original recipient','123','Original street','City','1000','US')");
                long orderId;
                try(var r=s.executeQuery("SELECT LAST_INSERT_ID()")) { r.next();orderId=r.getLong(1); }
                s.executeUpdate("INSERT INTO order_items(order_id,product_id,product_name,unit_price,quantity) SELECT "+orderId+",id,name,price,1 FROM products WHERE id=4");
                s.executeUpdate("UPDATE products SET name='Changed product',price=99.00,stock=stock-1 WHERE id=4");
                try(var r=s.executeQuery("SELECT product_name,unit_price FROM order_items WHERE order_id="+orderId)) {
                    assertTrue(r.next()); assertEquals("Ceramic Coffee Mug",r.getString(1));assertEquals(new BigDecimal("2196.00"),r.getBigDecimal(2));
                }
                assertThrows(SQLException.class,()->s.executeUpdate("UPDATE order_items SET quantity=0 WHERE order_id="+orderId));
                assertThrows(SQLException.class,()->s.executeUpdate("UPDATE orders SET status='INVALID' WHERE id="+orderId));
            } finally { c.rollback(); }
        }
        assertEquals(new BigDecimal("2196.00"),new ProductDAO().findById(4).orElseThrow().price());
        try(var c=DBConnection.getConnection(); var s=c.createStatement(); var r=s.executeQuery("SELECT COUNT(*) FROM users WHERE email='snapshot@example.test'")) {
            r.next();assertEquals(0,r.getInt(1));
        }
    }
}
