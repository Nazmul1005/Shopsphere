<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %><%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %><fmt:setLocale value="en_US"/>
<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="theme-color" content="#efebff"><meta name="description" content="Thoughtful everyday finds for your home, desk, and next adventure."><title>ShopSphere | Thoughtful everyday finds</title><link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/style.css"><script defer src="${pageContext.request.contextPath}/assets/store.js"></script></head><body>
<%@ include file="fragments/header.jspf" %>
<main id="main-content" class="home-main">
  <section class="home-hero" aria-labelledby="hero-title">
    <div class="hero-copy">
      <p class="hero-kicker"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="m10 3 2.3 7.1 6.7 2.4-6.7 2.3L10 22l-2.3-7.2L1 12.5l6.7-2.4L10 3Zm9-1v6m-3-3h6"/></svg> The everyday edit</p>
      <h1 id="hero-title">Everyday finds,<br><em>elevated.</em></h1>
      <p class="hero-description">Discover thoughtful picks for your home, your desk and everywhere in between.</p>
      <a class="button hero-button" href="${pageContext.request.contextPath}/products">Explore the collection <svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M4 12h16m-7-7 7 7-7 7"/></svg></a>
    </div>
    <c:if test="${not empty featuredProducts}">
      <div class="showcase" aria-label="Featured products" aria-roledescription="carousel" role="group">
        <span class="orb"></span><span class="orb"></span><span class="orb"></span>
        <div aria-live="polite" aria-atomic="true">
          <c:forEach var="product" items="${featuredProducts}" varStatus="slide">
            <a class="spotlight" href="${pageContext.request.contextPath}/product?id=${product.id}" ${slide.first ? '' : 'hidden'}>
              <img src="${pageContext.request.contextPath}/assets/images/<c:choose><c:when test='${not empty product.photoKey}'>products/<c:out value='${product.photoKey}'/>.webp</c:when><c:otherwise>bag.svg</c:otherwise></c:choose>" alt="" loading="${slide.first ? 'eager' : 'lazy'}">
              <span class="spot-caption"><span><c:out value="${product.name}"/><strong><fmt:formatNumber value="${product.price}" type="currency"/></strong></span><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 19 19 5M6 5h13v13"/></svg></span>
            </a>
          </c:forEach>
        </div>
        <c:if test="${featuredProducts.size() > 1}">
          <div class="slide-controls" hidden>
            <c:forEach var="product" items="${featuredProducts}" varStatus="slide">
              <button type="button" aria-label="Show <c:out value='${product.name}'/>" aria-pressed="${slide.first}"></button>
            </c:forEach>
          </div>
        </c:if>
      </div>
    </c:if>
  </section>
  <div class="section-heading">
    <h2>Featured picks</h2>
    <a class="nav-link" href="${pageContext.request.contextPath}/products">View all <svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M4 12h16m-7-7 7 7-7 7"/></svg></a>
  </div>
  <c:choose>
    <c:when test="${not empty featuredProducts}">
      <div class="product-grid featured-grid">
        <c:forEach var="product" items="${featuredProducts}">
          <%@ include file="fragments/product-card.jspf" %>
        </c:forEach>
      </div>
    </c:when>
    <c:otherwise><p class="intro">No featured picks available right now.</p></c:otherwise>
  </c:choose>
  <c:if test="${not empty categories}">
    <h2 id="categories" class="category-title">Shop by category</h2>
    <nav class="categories" aria-label="Shop by category">
      <c:forEach var="category" items="${categories}">
        <a href="${pageContext.request.contextPath}/products?category=${category.id}"><c:out value="${category.name}"/> <svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 19 19 5M6 5h13v13"/></svg></a>
      </c:forEach>
    </nav>
  </c:if>
</main>
<footer>ShopSphere &copy; 2026</footer></body></html>
