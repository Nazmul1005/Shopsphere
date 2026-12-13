<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="adminTitle" value="Dashboard"/>
<%@ include file="fragments/start.jspf" %>
<div class="admin-page-heading">
  <h1>Store overview</h1>
  <a class="button" href="${pageContext.request.contextPath}/admin/product/new">+ Add product</a>
</div>
<div class="admin-metrics">
  <a href="${pageContext.request.contextPath}/admin/orders?status=DELIVERED">
    <span><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="m12 2 10 5v10l-10 5-10-5V7zm0 20V12m10-5-10 5L2 7m5-2.5 10 5"/></svg> Delivered order value (USD)</span>
    <strong><fmt:formatNumber value="${metrics.deliveredValue}" type="currency"/></strong><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 19 19 5M6 5h13v13"/></svg>
  </a>
  <a href="${pageContext.request.contextPath}/admin/orders">
    <span><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M6 4h12v17H6zM9 9h6m-6 4h6m-6 4h4"/></svg> Total orders</span>
    <strong>${metrics.totalOrders}</strong><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 19 19 5M6 5h13v13"/></svg>
  </a>
  <a href="${pageContext.request.contextPath}/admin/products?visibility=active">
    <span><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 7h14l1.5 14h-17L5 7Zm4 2V6a3 3 0 0 1 6 0v3"/></svg> Active products</span>
    <strong>${metrics.activeProducts}</strong><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 19 19 5M6 5h13v13"/></svg>
  </a>
  <a href="${pageContext.request.contextPath}/admin/customers">
    <span><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M16 7a4 4 0 1 1-8 0 4 4 0 1 1 8 0ZM4 21v-2a6 6 0 0 1 6-6h4a6 6 0 0 1 6 6v2"/></svg> Customers</span>
    <strong>${metrics.customers}</strong><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 19 19 5M6 5h13v13"/></svg>
  </a>
</div>
<div class="dashboard-panels">
  <section class="admin-panel">
    <div class="admin-section-heading"><h2>Order status</h2><a class="nav-link" href="${pageContext.request.contextPath}/admin/orders">All orders &rarr;</a></div>
    <div class="order-breakdown">
      <a data-status="PENDING" href="${pageContext.request.contextPath}/admin/orders?status=PENDING">
        Pending<progress aria-label="Pending orders" max="${metrics.totalOrders > 0 ? metrics.totalOrders : 1}" value="${metrics.pendingOrders}"></progress>
        <strong>${metrics.pendingOrders}</strong>
      </a>
      <a data-status="PROCESSING" href="${pageContext.request.contextPath}/admin/orders?status=PROCESSING">
        Processing<progress aria-label="Processing orders" max="${metrics.totalOrders > 0 ? metrics.totalOrders : 1}" value="${metrics.processing}"></progress>
        <strong>${metrics.processing}</strong>
      </a>
      <a data-status="SHIPPED" href="${pageContext.request.contextPath}/admin/orders?status=SHIPPED">
        Shipped<progress aria-label="Shipped orders" max="${metrics.totalOrders > 0 ? metrics.totalOrders : 1}" value="${metrics.shipped}"></progress>
        <strong>${metrics.shipped}</strong>
      </a>
      <a data-status="DELIVERED" href="${pageContext.request.contextPath}/admin/orders?status=DELIVERED">
        Delivered<progress aria-label="Delivered orders" max="${metrics.totalOrders > 0 ? metrics.totalOrders : 1}" value="${metrics.delivered}"></progress>
        <strong>${metrics.delivered}</strong>
      </a>
      <a data-status="CANCELLED" href="${pageContext.request.contextPath}/admin/orders?status=CANCELLED">
        Cancelled<progress aria-label="Cancelled orders" max="${metrics.totalOrders > 0 ? metrics.totalOrders : 1}" value="${metrics.cancelled}"></progress>
        <strong>${metrics.cancelled}</strong>
      </a>
    </div>
  </section>
  <section class="admin-panel">
    <div class="admin-section-heading"><h2>Inventory</h2><a class="nav-link" href="${pageContext.request.contextPath}/admin/inventory">Manage stock &rarr;</a></div>
    <div class="stock-counts">
      <span><strong>${metrics.activeProducts - metrics.lowStock}</strong> 6+ units</span>
      <span><strong>${metrics.lowStock - metrics.soldOut}</strong> 1&ndash;5 units</span>
      <span><strong>${metrics.soldOut}</strong> Sold out</span>
    </div>
    <a class="stock-alert" href="${pageContext.request.contextPath}/admin/inventory?low=1">Low stock (${metrics.lowStock}) <svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M4 12h16m-7-7 7 7-7 7"/></svg></a>
    <c:forEach var="product" items="${lowStockProducts}" end="2">
      <div class="restock"><%@ include file="fragments/thumbnail.jspf" %>
        <a href="${pageContext.request.contextPath}/admin/product/edit?id=${product.id}"><c:out value="${product.name}"/></a>
        <strong>${product.stock} left</strong>
      </div>
    </c:forEach>
    <c:if test="${empty lowStockProducts}"><p class="intro">No active products need restocking.</p></c:if>
  </section>
</div>
<div class="admin-section-heading"><h2>Recent orders</h2><a class="nav-link" href="${pageContext.request.contextPath}/admin/orders?status=PENDING">Review pending &rarr;</a></div>
<c:set var="rows" value="${recentOrders}"/>
<%@ include file="fragments/orders.jspf" %>
<%@ include file="fragments/end.jspf" %>
