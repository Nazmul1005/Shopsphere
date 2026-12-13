package com.shopsphere.model.admin;

public record AdminDashboard(long totalOrders, long pendingOrders, long processing, long shipped,
                             long delivered, long cancelled, long customers, long activeProducts,
                             long lowStock, long soldOut, java.math.BigDecimal deliveredValue) {
    public long getTotalOrders() { return totalOrders; }
    public long getPendingOrders() { return pendingOrders; }
    public long getProcessing() { return processing; }
    public long getShipped() { return shipped; }
    public long getDelivered() { return delivered; }
    public long getCancelled() { return cancelled; }
    public long getSoldOut() { return soldOut; }
    public long getCustomers() { return customers; }
    public long getActiveProducts() { return activeProducts; }
    public long getLowStock() { return lowStock; }
    public java.math.BigDecimal getDeliveredValue() { return deliveredValue; }
}
