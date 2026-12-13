<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %><%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %><fmt:setLocale value="en_US"/>
<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="theme-color" content="#ffffff"><meta name="description" content="Thoughtful everyday finds for your home, desk, and next adventure."><title>ShopSphere | Thoughtful everyday finds</title><link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/style.css"></head><body>
<%@ include file="fragments/header.jspf" %>
<main id="main-content" class="home-main">
  <section class="home-hero" aria-label="Product highlights" aria-roledescription="carousel">
    <h1 class="visually-hidden">ShopSphere collection</h1>
    <div aria-live="polite" aria-atomic="true">
      <c:forEach var="product" items="${featuredProducts}" varStatus="slide">
        <c:set var="productUrl" value="${pageContext.request.contextPath}/product?id=${product.id}"/>
        <div class="spotlight" ${slide.first ? '' : 'hidden'}>
          <div class="hero-copy">
            <p class="eyebrow"><c:out value="${product.categoryName}"/></p>
            <h2><c:out value="${product.name}"/></h2>
            <p class="hero-price"><shop:money value="${product.price}"/></p>
            <div class="hero-actions">
              <a class="button" href="${productUrl}">View product</a>
              <a class="nav-link" href="${pageContext.request.contextPath}/products">Shop all <span aria-hidden="true">&rarr;</span></a>
            </div>
          </div>
          <a class="hero-art" href="${productUrl}" tabindex="-1" aria-label="View <c:out value='${product.name}'/>">
            <img src="${pageContext.request.contextPath}/assets/images/<c:choose><c:when test='${not empty product.photoKey}'>products/<c:out value='${product.photoKey}'/>.webp</c:when><c:otherwise>bag.svg</c:otherwise></c:choose>" alt="" fetchpriority="${slide.first ? 'high' : 'auto'}">
          </a>
        </div>
      </c:forEach>
      <c:if test="${empty featuredProducts}">
        <div class="empty-state"><h2>Everyday essentials</h2><a class="button" href="${pageContext.request.contextPath}/products">Shop all</a></div>
      </c:if>
    </div>
    <c:if test="${featuredProducts.size() > 1}">
      <div class="slide-controls" hidden>
        <button type="button" aria-label="Previous product"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="m15 5-7 7 7 7"/></svg></button>
        <c:forEach var="product" items="${featuredProducts}" varStatus="slide">
          <button type="button" aria-label="Show <c:out value='${product.name}'/>" aria-pressed="${slide.first}"></button>
        </c:forEach>
        <button type="button" aria-label="Next product"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="m9 5 7 7-7 7"/></svg></button>
      </div>
    </c:if>
  </section>
  <c:if test="${not empty categories}">
    <section id="categories">
      <div class="section-heading">
        <h2>Shop by category</h2>
        <a class="nav-link" href="${pageContext.request.contextPath}/products">View all <span aria-hidden="true">&rarr;</span></a>
      </div>
      <nav class="categories" aria-label="Shop by category">
        <c:forEach var="category" items="${categories}">
          <a href="${pageContext.request.contextPath}/products?category=${category.id}">
            <span><c:out value="${category.name}"/></span>
            <svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 19 19 5M6 5h13v13"/></svg>
            <c:choose>
              <c:when test="${category.slug == 'electronics'}"><c:set var="art" value="products/speaker.webp"/></c:when>
              <c:when test="${category.slug == 'home-living'}"><c:set var="art" value="products/lamp.webp"/></c:when>
              <c:when test="${category.slug == 'accessories'}"><c:set var="art" value="products/tote.webp"/></c:when>
              <c:otherwise><c:set var="art" value="bag.svg"/></c:otherwise>
            </c:choose>
            <img src="${pageContext.request.contextPath}/assets/images/${art}" alt="">
          </a>
        </c:forEach>
      </nav>
    </section>
  </c:if>
  <section id="featured">
    <div class="section-heading">
      <h2>Featured products</h2>
      <a class="nav-link" href="${pageContext.request.contextPath}/products">Explore the collection <span aria-hidden="true">&rarr;</span></a>
    </div>
    <div class="product-grid">
      <c:forEach var="product" items="${featuredProducts}">
        <%@ include file="fragments/product-card.jspf" %>
      </c:forEach>
    </div>
    <c:if test="${empty featuredProducts}"><p class="intro">No featured products available right now.</p></c:if>
  </section>
</main>
<footer>ShopSphere &copy; 2026</footer>
</body></html>
