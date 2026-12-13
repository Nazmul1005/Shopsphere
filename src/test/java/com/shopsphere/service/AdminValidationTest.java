package com.shopsphere.service;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AdminValidationTest {
    private AdminService.ProductInput input(String price,String stock){return new AdminService.ProductInput("1"," Product "," Description ",price,stock,true);}
    @Test void normalizesMoneyAndIgnoresForgedStockDuringMetadataEdits(){
        var data=AdminService.validateProduct(input("12.5","7"),true);assertEquals(new BigDecimal("12.50"),data.price());assertEquals(7,data.initialStock());assertEquals("Product",data.name());
        assertEquals(0,AdminService.validateProduct(input("12.50","malicious stock"),false).initialStock());
    }
    @Test void rejectsInvalidMoneyStockAndMissingProductFields(){
        for(String price:new String[]{"-1","1.001","1e2","NaN","","10000000000.00"})assertThrows(IllegalArgumentException.class,()->AdminService.validateProduct(input(price,"0"),true));
        for(String stock:new String[]{"-1","1.5","2147483648",""})assertThrows(IllegalArgumentException.class,()->AdminService.validateProduct(input("1.00",stock),true));
        assertThrows(IllegalArgumentException.class,()->AdminService.validateProduct(new AdminService.ProductInput("1"," ","Description","1.00","0",true),true));
        assertThrows(IllegalArgumentException.class,()->AdminService.validateProduct(new AdminService.ProductInput("1","Product","Bad"+(char)0,"1.00","0",true),true));
    }
    @Test void acceptsMultilineDescriptionsButRejectsInvalidNames(){
        assertEquals("First\nSecond",AdminService.validateProduct(new AdminService.ProductInput("1","Product","First\nSecond","0","0",true),true).description());
        assertThrows(IllegalArgumentException.class,()->AdminService.validateProduct(new AdminService.ProductInput("1","First\nSecond","Description","1","0",true),true));
    }
    @Test void transitionRulesAreForwardOnlyAndTerminalStatesStayFinal(){
        assertEquals(java.util.List.of("PROCESSING","CANCELLED"),AdminService.nextStatuses("PENDING"));
        assertEquals(java.util.List.of("SHIPPED","CANCELLED"),AdminService.nextStatuses("PROCESSING"));
        assertEquals(java.util.List.of("DELIVERED"),AdminService.nextStatuses("SHIPPED"));
        assertTrue(AdminService.nextStatuses("DELIVERED").isEmpty());assertTrue(AdminService.nextStatuses("CANCELLED").isEmpty());
        assertThrows(UnsupportedOperationException.class,()->AdminService.nextStatuses("PENDING").add("DELIVERED"));
    }
    @Test void rejectsInvalidSearchPagesSlugsAndAdjustmentsBeforeDatabaseWrites(){
        var service=new AdminService();
        assertThrows(IllegalArgumentException.class,()->service.products(1,"x".repeat(121),"all",false,1));
        assertThrows(IllegalArgumentException.class,()->service.products(1,"","invalid",false,1));
        assertThrows(IllegalArgumentException.class,()->service.customers(1,"",0));
        assertThrows(IllegalArgumentException.class,()->service.createCategory(1,"Category","bad slug"));
        assertThrows(IllegalArgumentException.class,()->service.adjustInventory(1,1,0,0));
        assertThrows(IllegalArgumentException.class,()->service.updateOrderStatus(1,1,null,"SHIPPED"));
    }
}
