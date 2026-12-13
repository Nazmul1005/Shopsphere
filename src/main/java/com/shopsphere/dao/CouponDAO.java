package com.shopsphere.dao;

import com.shopsphere.model.Coupon;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class CouponDAO {
    public List<Coupon> list(Connection c) throws SQLException {
        try (var s = c.prepareStatement("SELECT code,percent_off,active FROM coupons ORDER BY active DESC,code");
             var rows = s.executeQuery()) {
            var coupons = new ArrayList<Coupon>();
            while (rows.next()) coupons.add(new Coupon(rows.getString(1),rows.getInt(2),rows.getBoolean(3)));
            return coupons;
        }
    }

    public Optional<Coupon> active(Connection c, String code, boolean lock) throws SQLException {
        String sql = "SELECT percent_off FROM coupons WHERE code=? AND active=TRUE" + (lock ? " FOR SHARE" : "");
        try (var s = c.prepareStatement(sql)) {
            s.setString(1,code);
            try (var rows = s.executeQuery()) {
                return rows.next() ? Optional.of(new Coupon(code,rows.getInt(1),true)) : Optional.empty();
            }
        }
    }
}
