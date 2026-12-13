<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="adminTitle" value="Dashboard"/>
<%@ include file="fragments/start.jspf" %>
<div class="admin-page-heading">
  <h1>Store overview</h1>
  <a class="button" href="${pageContext.request.contextPath}/admin/product/new"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h14M12 5v14"/></svg>Add product</a>
</div>
<div class="admin-metrics">
  <a href="${pageContext.request.contextPath}/admin/orders?status=DELIVERED">
    <span><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M3 7h18M6 3c3 0 4 2 4 5v7a5 5 0 1 0 10 0c0-3-4-3-4 0"/></svg> Delivered order value (BDT)</span>
    <strong><shop:money value="${metrics.deliveredValue}"/></strong>
    <svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 19 19 5M6 5h13v13"/></svg>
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
    <c:set var="statuses" value="${[
      {'code':'PENDING', 'count':metrics.pendingOrders},
      {'code':'PROCESSING', 'count':metrics.processing},
      {'code':'SHIPPED', 'count':metrics.shipped},
      {'code':'DELIVERED', 'count':metrics.delivered},
      {'code':'CANCELLED', 'count':metrics.cancelled}
    ]}"/>
    <div class="order-breakdown">
      <div class="order-chart" aria-hidden="true">
        <svg viewBox="0 0 120 120">
          <circle cx="60" cy="60" r="50"/>
          <c:if test="${metrics.totalOrders > 0}">
            <c:set var="offset" value="0"/>
            <c:forEach var="state" items="${statuses}">
              <c:if test="${state.count > 0}">
                <circle data-status="${state.code}" cx="60" cy="60" r="50"
                        pathLength="${metrics.totalOrders}" stroke-dasharray="${state.count} ${metrics.totalOrders}" stroke-dashoffset="-${offset}"/>
                <c:set var="offset" value="${offset + state.count}"/>
              </c:if>
            </c:forEach>
          </c:if>
        </svg>
        <div><strong>${metrics.totalOrders}</strong>Orders</div>
      </div>
      <div class="order-legend">
        <c:forEach var="state" items="${statuses}">
          <a data-status="${state.code}" href="${pageContext.request.contextPath}/admin/orders?status=${state.code}">
            <span>${state.code.toLowerCase()}</span> <strong>${state.count}</strong>
            <span><fmt:formatNumber type="percent" value="${metrics.totalOrders > 0 ? state.count / metrics.totalOrders : 0}"/></span>
          </a>
        </c:forEach>
      </div>
    </div>
  </section>
  <section class="admin-panel">
    <div class="admin-section-heading"><h2>Inventory</h2><a class="nav-link" href="${pageContext.request.contextPath}/admin/inventory">Manage stock &rarr;</a></div>
    <svg class="stock-bar" viewBox="0 0 ${metrics.activeProducts > 0 ? metrics.activeProducts : 1} 1" preserveAspectRatio="none" aria-hidden="true">
      <rect width="${metrics.activeProducts - metrics.lowStock}" height="1"/>
      <rect x="${metrics.activeProducts - metrics.lowStock}" width="${metrics.lowStock - metrics.soldOut}" height="1"/>
      <rect x="${metrics.activeProducts - metrics.soldOut}" width="${metrics.soldOut}" height="1"/>
    </svg>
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
<section class="recent-panel">
<div class="admin-section-heading"><h2>Recent orders</h2><a class="nav-link" href="${pageContext.request.contextPath}/admin/orders?status=PENDING">Review pending &rarr;</a></div>
<c:set var="rows" value="${recentOrders}"/>
<%@ include file="fragments/orders.jspf" %>
</section>
<%@ include file="fragments/end.jspf" %>
