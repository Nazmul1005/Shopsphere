<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %><%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %><fmt:setLocale value="en_US"/>
<c:set var="order" value="${details.order}"/><c:set var="shipping" value="${details.shipping}"/>
<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Order #${order.id} | ShopSphere</title><link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/style.css"></head><body>
<%@ include file="fragments/header.jspf" %>
<main id="main-content" class="order-detail-page"><a class="nav-link" href="${pageContext.request.contextPath}/orders">&larr; All your orders</a><p class="eyebrow">ORDER #${order.id}</p><h1>${param.placed == '1' ? 'Your order is placed.' : 'Every detail, in one place.'}</h1><p class="intro">Placed <c:out value="${order.placedAt}"/> &middot; <span class="order-status"><c:out value="${order.statusLabel}"/></span></p>
<c:choose><c:when test="${order.status == 'CANCELLED'}"><p class="notice warning">This order has been cancelled.</p></c:when><c:otherwise><ol class="order-progress" aria-label="Order progress"><li class="complete">Order placed</li><li class="${order.statusStep >= 1 ? 'complete' : ''}">Processing</li><li class="${order.statusStep >= 2 ? 'complete' : ''}">Shipped</li><li class="${order.statusStep >= 3 ? 'complete' : ''}">Delivered</li></ol></c:otherwise></c:choose>
<div class="receipt-layout"><section class="receipt-items" aria-labelledby="purchased-title"><h2 id="purchased-title">Your items</h2><c:forEach var="item" items="${details.items}"><article class="receipt-item"><div><h3><c:out value="${item.productName}"/></h3><p>${item.quantity} &times; <shop:money value="${item.unitPrice}" currency="${order.currency}"/></p><c:if test="${order.status == 'DELIVERED' and item.productActive}"><a class="nav-link" href="${pageContext.request.contextPath}/product?id=${item.productId}#reviews">Review product &rarr;</a></c:if></div><strong><shop:money value="${item.lineTotal}" currency="${order.currency}"/></strong></article></c:forEach>
<%@ include file="/WEB-INF/views/fragments/order-discount.jspf" %>
<div class="summary-line summary-total"><span>Order total</span><strong id="order-total"><shop:money value="${order.total}" currency="${order.currency}"/></strong></div>
<div class="summary-line"><span>Payment method</span><strong>${order.paymentMethodLabel}</strong></div>
<c:if test="${order.status == 'PENDING' and order.total > 0 and not empty order.paymentMethod}">
  <p class="cart-checkout-note"><c:choose>
    <c:when test="${order.paymentMethod.code == 'COD'}">Pay in cash when your order arrives.</c:when>
    <c:otherwise>Arrange your ${order.paymentMethodLabel} transfer with the store. No payment was collected at checkout.</c:otherwise>
  </c:choose></p>
</c:if></section>
<aside class="receipt-shipping" aria-labelledby="address-title"><p class="eyebrow">DELIVERY DETAILS</p><h2 id="address-title">Shipping address</h2><address><strong><c:out value="${shipping.recipient}"/></strong><br><c:out value="${shipping.line1}"/><br><c:if test="${not empty shipping.line2}"><c:out value="${shipping.line2}"/><br></c:if><c:out value="${shipping.city}"/><c:if test="${not empty shipping.region}">, <c:out value="${shipping.region}"/></c:if> <c:out value="${shipping.postalCode}"/><br><c:out value="${shipping.countryCode}"/><br><span class="shipping-phone"><c:out value="${shipping.phone}"/></span></address><a class="button secondary" href="${pageContext.request.contextPath}/products">Continue exploring</a></aside></div>
</main><footer>ShopSphere &copy; 2026 &middot; Everyday, thoughtfully chosen.</footer></body></html>
