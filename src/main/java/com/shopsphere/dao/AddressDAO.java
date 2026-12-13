package com.shopsphere.dao;

import com.shopsphere.config.DBConnection;
import com.shopsphere.model.ShippingDetails;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

public class AddressDAO {
    public Optional<ShippingDetails> findLatestByUserId(long userId) throws SQLException {
        try (var c=DBConnection.getConnection();var s=c.prepareStatement("SELECT recipient,phone,line1,line2,city,region,postal_code,country_code FROM addresses WHERE user_id=? ORDER BY id DESC LIMIT 1")) {
            s.setLong(1,userId);
            try(var r=s.executeQuery()) {
                return r.next() ? Optional.of(new ShippingDetails(r.getString("recipient"),r.getString("phone"),r.getString("line1"),r.getString("line2"),r.getString("city"),r.getString("region"),r.getString("postal_code"),r.getString("country_code"))) : Optional.empty();
            }
        }
    }
    public void save(Connection c, long userId, ShippingDetails address) throws SQLException {
        try(var s=c.prepareStatement("INSERT INTO addresses(user_id,recipient,phone,line1,line2,city,region,postal_code,country_code) VALUES (?,?,?,?,?,?,?,?,?)")) {
            s.setLong(1,userId);s.setString(2,address.recipient());s.setString(3,address.phone());
            s.setString(4,address.line1());s.setString(5,address.line2());s.setString(6,address.city());
            s.setString(7,address.region());s.setString(8,address.postalCode());s.setString(9,address.countryCode());s.executeUpdate();
        }
    }
}
