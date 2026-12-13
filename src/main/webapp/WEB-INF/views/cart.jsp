<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="en_US"/>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
  <title>Your cart | ShopSphere</title>
  <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/style.css">
</head>
<body>
<%@ include file="fragments/header.jspf" %>
<main id="main-content" class="cart-page">
  <p class="eyebrow">YOUR EVERYDAY PICKS</p>
  <h1>A few good finds.</h1>
  <p class="intro">Your collection of everyday essentials. Prices in USD; availability and prices refresh when you view your cart.</p>
  <c:if test="${not empty cartMessage}"><p class="notice success" role="status"><c:out value="${cartMessage}"/></p></c:if>
  <c:if test="${not empty cartError}"><p class="notice error" role="alert"><c:out value="${cartError}"/></p></c:if>
  <c:forEach var="notice" items="${cartNotices}"><p class="notice warning" role="status"><c:out value="${notice}"/></p></c:forEach>
  <c:choose>
    <c:when test="${empty cartItems}">
      <section class="empty-state cart-empty" aria-labelledby="empty-title">
        <span class="empty-cart-mark" aria-hidden="true">S.</span>
        <h2 id="empty-title">Your cart is waiting for a good find.</h2>
        <p>Discover something useful, thoughtful, and made for your every day.</p>
        <a class="button" href="${pageContext.request.contextPath}/products">Explore the collection &rarr;</a>
      </section>
    </c:when>
    <c:otherwise>
      <div class="cart-layout">
        <section class="cart-items" aria-labelledby="items-title">
          <div class="cart-section-heading"><h2 id="items-title">Your items <span>(${cartQuantity})</span></h2>
            <form method="post" action="${pageContext.request.contextPath}/cart/clear">
              <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
              <button class="text-button" type="submit">Empty cart</button>
            </form>
          </div>
          <c:forEach var="item" items="${cartItems}">
            <c:url var="detailUrl" value="/product"><c:param name="id" value="${item.product.id}"/></c:url>
            <article class="cart-row">
              <a class="product-art cart-art art-${item.product.categoryId % 3}" href="<c:out value='${detailUrl}'/>" aria-label="View <c:out value='${item.product.name}'/>"><img src="${pageContext.request.contextPath}/assets/images/<c:choose><c:when test='${not empty item.product.photoKey}'>products/<c:out value='${item.product.photoKey}'/>.webp</c:when><c:otherwise>bag.svg</c:otherwise></c:choose>" alt="" loading="lazy"></a>
              <div class="cart-item-copy">
                <p class="eyebrow"><c:out value="${item.product.categoryName}"/></p>
                <h3><a href="<c:out value='${detailUrl}'/>"><c:out value="${item.product.name}"/></a></h3>
                <p class="cart-unit-price">$<fmt:formatNumber value="${item.product.price}" minFractionDigits="2" maxFractionDigits="2"/> each</p>
                <div class="cart-item-actions">
                  <form class="quantity-form" method="post" action="${pageContext.request.contextPath}/cart/update">
                    <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="productId" value="${item.product.id}">
                    <label for="quantity-${item.product.id}">Quantity <span class="visually-hidden">for <c:out value="${item.product.name}"/></span></label>
                    <input id="quantity-${item.product.id}" type="number" name="quantity" value="${item.quantity}" min="1" max="${item.maximumQuantity}" required>
                    <button class="text-button" type="submit">Update</button>
                  </form>
                  <form method="post" action="${pageContext.request.contextPath}/cart/remove">
                    <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
                    <input type="hidden" name="productId" value="${item.product.id}">
                    <button class="text-button remove-button" type="submit" aria-label="Remove <c:out value='${item.product.name}'/>">Remove</button>
                  </form>
                </div>
              </div>
              <strong class="cart-line-total">$<fmt:formatNumber value="${item.lineTotal}" minFractionDigits="2" maxFractionDigits="2"/></strong>
            </article>
          </c:forEach>
        </section>
        <aside class="cart-summary" aria-labelledby="summary-title">
          <p class="eyebrow">THE GOOD FINDS SO FAR</p>
          <h2 id="summary-title">Cart summary</h2>
          <div class="summary-line"><span>Items</span><span>${cartQuantity}</span></div>
          <div class="summary-line summary-total"><span>Items subtotal</span><strong id="cart-total">$<fmt:formatNumber value="${cartSubtotal}" minFractionDigits="2" maxFractionDigits="2"/></strong></div>
          <p class="cart-checkout-note">Items in your cart do not reserve stock. Sign in to complete checkout.</p><a class="button checkout-link" href="${pageContext.request.contextPath}/checkout">Continue to checkout &rarr;</a>
          <a class="button secondary" href="${pageContext.request.contextPath}/products">Continue exploring</a>
        </aside>
      </div>
    </c:otherwise>
  </c:choose>
</main>
<footer>ShopSphere &copy; 2026 &middot; Everyday, thoughtfully chosen.</footer>
</body></html>
