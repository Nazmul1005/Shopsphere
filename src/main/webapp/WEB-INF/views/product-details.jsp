<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %><%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title><c:out value="${product.name}"/> | ShopSphere</title><link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/style.css"><link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/reviews.css"></head><body>
<%@ include file="fragments/header.jspf" %>
<main id="main-content"><a class="nav-link" href="${pageContext.request.contextPath}/products">&larr; Back to products</a><div class="detail-grid"><div class="product-art detail-art"><img src="${pageContext.request.contextPath}/assets/images/<c:choose><c:when test='${not empty product.photoKey}'>products/<c:out value='${product.photoKey}'/>.webp</c:when><c:otherwise>bag.svg</c:otherwise></c:choose>" alt="<c:out value='${product.name}'/>"></div><div><p class="eyebrow"><c:out value="${product.categoryName}"/></p><h1 class="detail-title"><c:out value="${product.name}"/></h1>
<a class="rating-link" href="#reviews">
  <c:choose><c:when test="${product.reviewCount > 0}">
    <span aria-hidden="true">★</span> <strong>${product.averageRating}<span class="visually-hidden"> out of 5</span></strong>
    <span>${product.reviewCount} ${product.reviewCount == 1 ? 'review' : 'reviews'}</span>
  </c:when><c:otherwise><span aria-hidden="true">☆</span> No reviews yet</c:otherwise></c:choose>
</a>
<p class="detail-price"><shop:money value="${product.price}"/> <small>BDT</small></p><p class="intro"><c:out value="${product.description}"/></p><p class="${product.stock > 0 ? 'stock' : 'sold-out'}">${product.stock > 0 ? 'In stock' : 'Out of stock'}</p><c:if test="${product.stock > 0}"><form class="detail-add-form" method="post" action="${pageContext.request.contextPath}/cart/add"><input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>"><input type="hidden" name="productId" value="${product.id}"><label for="quantity">Quantity<input id="quantity" name="quantity" type="number" value="1" min="1" max="${product.stock < 99 ? product.stock : 99}" required></label><button type="submit">Add to cart</button></form></c:if><p class="availability-note">Your cart is saved for this session. Sign in when you are ready to check out.</p><a class="button secondary" href="${pageContext.request.contextPath}/products">Continue exploring</a></div></div>
<%@ include file="fragments/reviews.jspf" %>
</main><footer>ShopSphere &copy; 2026 &middot; Everyday, thoughtfully chosen.</footer></body></html>
