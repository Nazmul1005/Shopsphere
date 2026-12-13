<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %><%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="en_US"/>
<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Checkout | ShopSphere</title><link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/style.css"></head><body>
<%@ include file="fragments/header.jspf" %>
<main id="main-content" class="checkout-page">
  <a class="nav-link" href="${pageContext.request.contextPath}/cart">&larr; Back to your cart</a>
  <h1>Checkout</h1>
  <p class="intro">Review your items, enter your shipping address and choose how to pay.</p>
  <c:if test="${not empty checkoutError}"><p class="notice error" role="alert"><c:out value="${checkoutError}"/></p></c:if>
  <c:forEach var="notice" items="${checkoutNotices}"><p class="notice warning" role="status"><c:out value="${notice}"/></p></c:forEach>
  <c:choose><c:when test="${not empty review}">
  <form class="checkout-layout" method="post" action="${pageContext.request.contextPath}/checkout">
    <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
    <input type="hidden" name="checkoutToken" value="<c:out value='${review.token}'/>">
    <section class="shipping-card" aria-labelledby="shipping-title">
      <h2 id="shipping-title">Shipping address</h2>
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
      <h2 id="review-title">Order review</h2>
      <c:forEach var="item" items="${review.items}"><div class="review-item"><div><strong><c:out value="${item.productName}"/></strong><p>${item.quantity} &times; <shop:money value="${item.unitPrice}"/></p></div><span><shop:money value="${item.lineTotal}"/></span></div></c:forEach>
      <div class="summary-line"><span>Subtotal (${review.totalQuantity} ${review.totalQuantity == 1 ? 'item' : 'items'})</span><span><shop:money value="${review.subtotal}"/></span></div>
      <div id="coupon">
        <c:choose>
          <c:when test="${not empty review.coupon}">
            <input type="hidden" name="appliedCoupon" value="${review.coupon.code}">
            <div class="coupon-row"><strong>${review.coupon.code}</strong>
              <button type="submit" class="text-button" name="couponAction" value="remove" formnovalidate formaction="${pageContext.request.contextPath}/checkout#coupon">Remove</button>
            </div>
            <div class="coupon-row savings"><span>Discount (${review.coupon.percentOff}%)</span><strong>&minus;<shop:money value="${review.discount}"/></strong></div>
          </c:when>
          <c:when test="${canPlaceOrder}">
            <label for="couponCode">Discount code</label>
            <div class="coupon-row">
              <input id="couponCode" name="couponCode" maxlength="32" autocomplete="off" placeholder="Enter code" value="<c:out value='${param.couponCode}'/>">
              <button class="secondary" type="submit" name="couponAction" value="apply" formnovalidate formaction="${pageContext.request.contextPath}/checkout#coupon">Apply</button>
            </div>
          </c:when>
        </c:choose>
        <c:if test="${not empty couponNotice}"><p class="field-help" role="status">${couponNotice}</p></c:if>
        <c:if test="${not empty couponError}"><p class="notice error" role="alert"><c:out value="${couponError}"/></p></c:if>
      </div>
      <div class="summary-line summary-total"><span>Order total</span><strong id="checkout-total"><shop:money value="${review.total}"/></strong></div>
      <c:choose><c:when test="${review.total == 0}">
        <input type="hidden" name="paymentMethod" value="${paymentCode}">
        <p>No payment is due.</p>
      </c:when><c:otherwise>
      <fieldset class="payment-methods" aria-describedby="payment-help">
        <legend>Payment method</legend>
        <c:forEach var="method" items="${paymentMethods}">
          <label>
            <input type="radio" name="paymentMethod" value="${method.code}" ${paymentCode == method.code ? 'checked' : ''} required>
            <strong>${method.label}</strong>
          </label>
        </c:forEach>
      </fieldset>
      <p class="cart-checkout-note" id="payment-help">Pay in cash at delivery or arrange a bKash or Nagad transfer with the store after placing your order. No payment is taken here.</p>
      </c:otherwise></c:choose>
      <c:choose><c:when test="${canPlaceOrder}"><button class="place-order" type="submit">Place order &rarr;</button></c:when><c:otherwise><a class="button" href="${pageContext.request.contextPath}/checkout">Review latest cart &rarr;</a></c:otherwise></c:choose>
      <p class="checkout-footnote">Prices are in Bangladeshi taka (BDT). No shipping or tax charges apply.</p>
    </aside>
  </form>
  </c:when><c:otherwise><section class="empty-state"><h2>Let&rsquo;s review your cart again.</h2><p>Your cart is still available in this session.</p><a class="button" href="${pageContext.request.contextPath}/checkout">Return to checkout</a></section></c:otherwise></c:choose>
</main><footer>ShopSphere &copy; 2026 &middot; Everyday, thoughtfully chosen.</footer></body></html>
