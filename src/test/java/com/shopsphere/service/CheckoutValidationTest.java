package com.shopsphere.service;

import com.shopsphere.model.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CheckoutValidationTest {
    @Test void couponsNormalizeAndRoundOnceOnTheSubtotal() {
        var coupon=new Coupon(" save-10 ",10,true);
        assertEquals("SAVE-10",coupon.code());
        assertEquals(new BigDecimal("1.01"),coupon.discount(new BigDecimal("10.05")));
        assertThrows(IllegalArgumentException.class,()->new Coupon("BAD CODE",10,true));
        assertThrows(IllegalArgumentException.class,()->new Coupon("SAVE",101,true));
        assertThrows(IllegalArgumentException.class,()->new Coupon("SAVE",0,true));
    }
    private ShippingDetails shipping(String name,String phone,String country) {
        return new ShippingDetails(name,phone," 123 Main Street "," Apt 2 "," Dhaka "," Dhaka "," 1205 ",country);
    }
    @Test void normalizesShippingWithoutDiscardingAddressInformation() {
        var result=shipping(" Customer "," +880 1712 345678 "," bd ").validated();
        assertEquals("Customer",result.recipient());assertEquals("BD",result.countryCode());
        assertEquals("123 Main Street",result.line1());assertEquals("Apt 2",result.line2());
        assertEquals("+880 1712 345678",result.phone());
    }
    @Test void validatesLengthsRequiredFieldsAndControlCharacters() {
        assertThrows(IllegalArgumentException.class,()->shipping(" ","1234567890","US").validated());
        assertThrows(IllegalArgumentException.class,()->shipping("x".repeat(101),"1234567890","US").validated());
        assertThrows(IllegalArgumentException.class,()->shipping("Line"+(char)10+"Break","1234567890","US").validated());
        assertThrows(IllegalArgumentException.class,()->new ShippingDetails("Customer","1234567890","","","City","","1000","US").validated());
        assertThrows(IllegalArgumentException.class,()->new ShippingDetails("Customer","1234567890","Street","","City","","x".repeat(21),"US").validated());
    }
    @Test void rejectsInvalidCountryAndPhoneNumbers() {
        for(String country:List.of("ZZ","USA","")) assertThrows(IllegalArgumentException.class,()->shipping("Customer","1234567890",country).validated());
        for(String phone:List.of("abc1234567","123","1234567890123456")) assertThrows(IllegalArgumentException.class,()->shipping("Customer",phone,"US").validated());
    }
    @Test void reviewHasIndependentTokensExactTotalsAndAnExpiryBoundary() {
        var lines=List.of(new CheckoutLine(1,"Product",new BigDecimal("0.10"),3));
        var first=CheckoutReview.create(1,1,lines); var second=CheckoutReview.create(1,1,lines);
        assertEquals(43,first.token().length());assertNotEquals(first.token(),second.token());
        assertEquals(new BigDecimal("0.30"),first.getSubtotal());assertEquals(3,first.getTotalQuantity());
        assertFalse(first.expired(first.createdAt().plusSeconds(1799)));assertTrue(first.expired(first.createdAt().plusSeconds(1800)));
        assertThrows(UnsupportedOperationException.class,()->first.items().clear());
    }
    @Test void cartRevisionChangesForEditsButNotForUnchangedRefreshes() {
        var cart=new Cart();assertEquals(0,cart.getRevision());cart.put(1,1);long revision=cart.getRevision();
        cart.replace(cart.snapshot());cart.put(1,1);cart.remove(99);assertEquals(revision,cart.getRevision());
        cart.put(1,2);cart.put(1,1);assertTrue(cart.getRevision()>revision);
        cart.clear();long cleared=cart.getRevision();cart.clear();assertEquals(cleared,cart.getRevision());
    }
    @Test void invalidExpiredAndForeignReviewsFailBeforeAnyDatabaseWrite() {
        var service=new OrderService();var cart=new Cart();cart.put(1,1);
        var review=CheckoutReview.create(1,cart.getRevision(),List.of(new CheckoutLine(1,"Product",new BigDecimal("1.00"),1)));
        var expired=new CheckoutReview(review.token(),1,review.cartRevision(),Instant.now().minusSeconds(1801),review.items(),null);
        assertThrows(OrderService.CheckoutConflict.class,()->service.place(2,cart,review,shipping("Customer","1234567890","US"),false,PaymentMethod.COD));
        assertThrows(OrderService.CheckoutConflict.class,()->service.place(1,cart,expired,shipping("Customer","1234567890","US"),false,PaymentMethod.COD));
        assertThrows(OrderService.CheckoutConflict.class,()->service.place(1,cart,null,shipping("Customer","1234567890","US"),false,PaymentMethod.COD));
        assertEquals(1,cart.getTotalQuantity());
    }
}
