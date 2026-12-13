<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="adminTitle" value="Products"/>
<%@ include file="fragments/start.jspf" %>
<div class="admin-page-heading"><div><h1>Products</h1></div><a class="button" href="${pageContext.request.contextPath}/admin/product/new">Add product</a></div>
<form class="admin-search" method="get">
  <label for="q">Search<input type="search" id="q" name="q" maxlength="120" value="<c:out value='${query}'/>" placeholder="Product name or description"></label>
  <label for="visibility">Visibility<select id="visibility" name="visibility"><option value="all" ${visibility == 'all' ? 'selected' : ''}>All products</option><option value="active" ${visibility == 'active' ? 'selected' : ''}>Active</option><option value="archived" ${visibility == 'archived' ? 'selected' : ''}>Archived</option></select></label><button>Filter</button><a class="nav-link reset-filters" href="${pageContext.request.contextPath}/admin/products">Reset</a></form>
<p class="admin-result-count">${totalRows} products</p>

<div class="admin-table-wrap"><table class="admin-table">
  <thead><tr><th scope="col">Product</th><th scope="col">Category</th><th scope="col">Price</th><th scope="col">Stock</th><th scope="col">Visibility</th><th scope="col">Actions</th></tr></thead>
  <tbody>
    <c:forEach var="product" items="${rows}"><tr>
      <td data-label="Product"><%@ include file="fragments/thumbnail.jspf" %><strong><c:out value="${product.name}"/></strong><small>#${product.id}</small></td>
      <td data-label="Category"><c:out value="${product.categoryName}"/></td>
      <td data-label="Price">$<fmt:formatNumber value="${product.price}" minFractionDigits="2" maxFractionDigits="2"/></td>
      <td data-label="Stock"><span class="${product.stock <= 5 ? 'sold-out' : 'stock'}">${product.stock}</span></td>
      <td data-label="Visibility"><span class="${product.active ? 'stock' : 'sold-out'}">${product.active ? 'Active' : 'Archived'}</span></td>
      <td data-label="Actions"><div class="admin-row-actions"><a class="nav-link" href="${pageContext.request.contextPath}/admin/product/edit?id=${product.id}">Edit</a><c:if test="${product.active}"><form method="post" action="${pageContext.request.contextPath}/admin/product/archive">
  <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
  <input type="hidden" name="id" value="${product.id}">
  <input type="hidden" name="version" value="${product.version}"><button class="text-button danger-text">Archive</button></form></c:if></div></td>
    </tr></c:forEach>
    <c:if test="${empty rows}"><tr><td colspan="6" class="admin-empty">No products match this view.</td></tr></c:if>
  </tbody>
</table></div><%@ include file="fragments/pagination.jspf" %>
<%@ include file="fragments/end.jspf" %>
