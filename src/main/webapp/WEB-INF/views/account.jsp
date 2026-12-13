<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %><%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %><fmt:setLocale value="en_US"/>
<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>My account | ShopSphere</title><link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/style.css"></head><body>
<%@ include file="fragments/header.jspf" %>
<main id="main-content" class="customer-panel">
  <p class="eyebrow">My account</p>
  <h1>Hello, <c:out value="${currentUser.name}"/>.</h1>
  <div class="customer-grid">
    <section class="account-card" aria-labelledby="account-title">
      <h2 id="account-title"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M16 7a4 4 0 1 1-8 0 4 4 0 1 1 8 0ZM4 21v-2a6 6 0 0 1 6-6h4a6 6 0 0 1 6 6v2"/></svg> Account details</h2>
      <dl class="account-details"><div><dt>Name</dt><dd><c:out value="${currentUser.name}"/></dd></div><div><dt>Email address</dt><dd><c:out value="${currentUser.email}"/></dd></div><div><dt>Account type</dt><dd>${currentUser.admin ? 'Administrator' : 'Customer'}</dd></div></dl>
      <a class="button secondary" href="${pageContext.request.contextPath}/cart"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 7h14l1.5 14h-17L5 7Zm4 2V6a3 3 0 0 1 6 0v3"/></svg> View cart (${empty sessionScope.shoppingCart ? 0 : sessionScope.shoppingCart.totalQuantity})</a>
    </section>
    <section class="recent-orders">
      <div class="section-heading"><h2><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="m12 2 10 5v10l-10 5-10-5V7zm0 20V12m10-5-10 5L2 7m5-2.5 10 5"/></svg> Recent orders</h2>
        <a class="nav-link" href="${pageContext.request.contextPath}/orders">All orders <c:if test="${not ordersUnavailable}">(${totalOrders})</c:if> <svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M4 12h16m-7-7 7 7-7 7"/></svg></a>
      </div>
      <c:choose>
        <c:when test="${ordersUnavailable}"><p>Order history is temporarily unavailable.</p></c:when>
        <c:when test="${empty recentOrders}"><p class="intro">No orders yet. Once you place an order, you can track it here.</p>
          <a class="button" href="${pageContext.request.contextPath}/products">Explore the collection <svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M4 12h16m-7-7 7 7-7 7"/></svg></a>
        </c:when>
        <c:otherwise>
          <c:forEach var="order" items="${recentOrders}">
            <a class="recent-order" href="${pageContext.request.contextPath}/order?id=${order.id}">
              <span>Order #${order.id}<small><c:out value="${order.placedAt}"/></small></span>
              <span class="order-status"><c:out value="${order.statusLabel}"/></span>
              <strong><fmt:formatNumber value="${order.total}" type="currency" currencyCode="${order.currency}"/></strong>
            </a>
          </c:forEach>
        </c:otherwise>
      </c:choose>
    </section>
  </div>
</main><footer>ShopSphere &copy; 2026</footer></body></html>
