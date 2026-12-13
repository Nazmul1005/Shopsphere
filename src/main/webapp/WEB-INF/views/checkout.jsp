<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %><%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="en_US"/>
<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Checkout | ShopSphere</title><link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/style.css"></head><body>
<%@ include file="fragments/header.jspf" %>
<main id="main-content" class="checkout-page">
  <a class="nav-link" href="${pageContext.request.contextPath}/cart">&larr; Back to your cart</a>
  <p class="eyebrow">THE FINAL DETAILS</p><h1>Make it yours.</h1>
  <p class="intro">Review your items and tell us where your order should go.</p>
  <c:if test="${not empty checkoutError}"><p class="notice error" role="alert"><c:out value="${checkoutError}"/></p></c:if>
  <c:forEach var="notice" items="${checkoutNotices}"><p class="notice warning" role="status"><c:out value="${notice}"/></p></c:forEach>
  <c:choose><c:when test="${not empty review}">
  <form class="checkout-layout" method="post" action="${pageContext.request.contextPath}/checkout">
    <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
    <input type="hidden" name="checkoutToken" value="<c:out value='${review.token}'/>">
    <section class="shipping-card" aria-labelledby="shipping-title">
      <p class="eyebrow">01 / DELIVERY DETAILS</p><h2 id="shipping-title">Shipping address</h2>
      <div class="shipping-fields">
        <label class="full-width" for="recipient">Recipient name<input id="recipient" name="recipient" maxlength="100" autocomplete="shipping name" required value="<c:out value='${shipping.recipient}'/>"></label>
        <label class="full-width" for="phone">Phone number<input id="phone" name="phone" type="tel" maxlength="30" autocomplete="shipping tel" placeholder="+1 555 010 1234" required value="<c:out value='${shipping.phone}'/>"></label>
        <label class="full-width" for="line1">Street address<input id="line1" name="line1" maxlength="200" autocomplete="shipping address-line1" required value="<c:out value='${shipping.line1}'/>"></label>
        <label class="full-width" for="line2">Apartment, suite, etc. <span class="optional">optional</span><input id="line2" name="line2" maxlength="200" autocomplete="shipping address-line2" value="<c:out value='${shipping.line2}'/>"></label>
        <label for="city">City<input id="city" name="city" maxlength="100" autocomplete="shipping address-level2" required value="<c:out value='${shipping.city}'/>"></label>
        <label for="region">State or region <span class="optional">optional</span><input id="region" name="region" maxlength="100" autocomplete="shipping address-level1" value="<c:out value='${shipping.region}'/>"></label>
        <label for="postalCode">Postal code<input id="postalCode" name="postalCode" maxlength="20" autocomplete="shipping postal-code" required value="<c:out value='${shipping.postalCode}'/>"></label>
        <label for="countryCode">Country<select id="countryCode" name="countryCode" autocomplete="shipping country" required><option value="">Choose a country</option><c:forEach var="country" items="${countries}"><option value="<c:out value='${country.code}'/>" ${shipping.countryCode == country.code ? 'selected' : ''}><c:out value="${country.name}"/></option></c:forEach></select></label>
      </div>
      <label class="checkbox-label" for="saveAddress"><input id="saveAddress" name="saveAddress" type="checkbox" value="1" ${saveAddress ? 'checked' : ''}> Save this address for my next order</label>
    </section>
    <aside class="checkout-summary" aria-labelledby="review-title">
      <p class="eyebrow">02 / YOUR GOOD FINDS</p><h2 id="review-title">Order review</h2>
      <c:forEach var="item" items="${review.items}"><div class="review-item"><div><strong><c:out value="${item.productName}"/></strong><p>${item.quantity} &times; $<fmt:formatNumber value="${item.unitPrice}" minFractionDigits="2" maxFractionDigits="2"/></p></div><span>$<fmt:formatNumber value="${item.lineTotal}" minFractionDigits="2" maxFractionDigits="2"/></span></div></c:forEach>
      <div class="summary-line"><span>Items</span><span>${review.totalQuantity}</span></div>
      <div class="summary-line summary-total"><span>Order total</span><strong id="checkout-total">$<fmt:formatNumber value="${review.subtotal}" minFractionDigits="2" maxFractionDigits="2"/></strong></div>
      <p class="cart-checkout-note">Total includes items only. No shipping or tax charges are applied. This checkout records an order without collecting online payment.</p>
      <c:choose><c:when test="${canPlaceOrder}"><button class="place-order" type="submit">Place order &rarr;</button></c:when><c:otherwise><a class="button" href="${pageContext.request.contextPath}/checkout">Review latest cart &rarr;</a></c:otherwise></c:choose>
      <p class="checkout-footnote">All prices in USD. Availability is checked again when you place your order.</p>
    </aside>
  </form>
  </c:when><c:otherwise><section class="empty-state"><h2>Let&rsquo;s review your cart again.</h2><p>Your cart is still available in this session.</p><a class="button" href="${pageContext.request.contextPath}/checkout">Return to checkout</a></section></c:otherwise></c:choose>
</main><footer>ShopSphere &copy; 2026 &middot; Everyday, thoughtfully chosen.</footer></body></html>
