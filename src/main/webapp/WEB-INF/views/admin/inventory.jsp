<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="adminTitle" value="Inventory"/>
<%@ include file="fragments/start.jspf" %>
<h1>Inventory</h1><p class="intro">Enter a positive number to add units or a negative number to remove them. Low stock includes active products with five units or fewer.</p>
<form class="admin-search" method="get">
  <label for="q">Search<input id="q" type="search" name="q" maxlength="120" value="<c:out value='${query}'/>"></label>
  <label class="checkbox-label" for="low"><input id="low" type="checkbox" name="low" value="1" ${lowOnly ? 'checked' : ''}> Low stock only</label><button>Filter</button><a class="nav-link reset-filters" href="${pageContext.request.contextPath}/admin/inventory">Reset</a></form>
<p class="admin-result-count">${totalRows} products</p>
<div class="admin-table-wrap"><table class="admin-table">
  <thead><tr><th scope="col">Product</th><th scope="col">Visibility</th><th scope="col">On hand</th><th scope="col">Adjustment</th></tr></thead>
  <tbody>
    <c:forEach var="product" items="${rows}"><tr>
      <td data-label="Product"><%@ include file="fragments/thumbnail.jspf" %><c:out value="${product.name}"/><small><c:out value="${product.categoryName}"/></small></td>
      <td data-label="Visibility">${product.active ? 'Active' : 'Archived'}</td>
      <td data-label="On hand"><strong class="${product.stock <= 5 ? 'sold-out' : 'stock'}">${product.stock}</strong><small>${product.stock == 0 ? 'Sold out' : product.stock <= 5 ? 'Low stock' : 'In stock'}</small></td>
      <td data-label="Adjustment"><form class="inventory-form" method="post" action="${pageContext.request.contextPath}/admin/inventory/adjust">
  <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
  <input type="hidden" name="id" value="${product.id}">
  <input type="hidden" name="version" value="${product.version}">
  <label class="visually-hidden" for="delta-${product.id}">Stock adjustment for <c:out value="${product.name}"/></label><input id="delta-${product.id}" name="delta" type="number" step="1" min="-2147483647" max="2147483647" placeholder="+10 or -2" required><button type="submit">Apply</button></form></td>
    </tr></c:forEach>
    <c:if test="${empty rows}"><tr><td colspan="4" class="admin-empty">No products match this view.</td></tr></c:if>
  </tbody>
</table></div><%@ include file="fragments/pagination.jspf" %>
<%@ include file="fragments/end.jspf" %>
