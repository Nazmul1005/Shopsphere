<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="adminTitle" value="Categories"/>
<%@ include file="fragments/start.jspf" %>
<div class="admin-page-heading"><div><h1>Categories</h1></div><a class="button" href="${pageContext.request.contextPath}/admin/category/new">Add category</a></div><p class="intro">Rename categories, edit their slugs, or remove empty categories. Move products before deleting their category.</p><div class="admin-table-wrap"><table class="admin-table">
  <thead><tr><th scope="col">Category</th><th scope="col">Slug</th><th scope="col">Products</th><th scope="col">Actions</th></tr></thead>
  <tbody>
    <c:forEach var="category" items="${categories}"><tr>
      <td data-label="Category"><c:out value="${category.name}"/></td>
      <td data-label="Slug"><c:out value="${category.slug}"/></td>
      <td data-label="Products">${category.productCount}</td>
      <td data-label="Actions"><div class="admin-row-actions"><a class="nav-link" href="${pageContext.request.contextPath}/admin/category/edit?id=${category.id}">Edit</a><form method="post" action="${pageContext.request.contextPath}/admin/category/delete">
  <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
  <input type="hidden" name="id" value="${category.id}">
  <input type="hidden" name="version" value="${category.version}"><button class="text-button danger-text" ${category.productCount > 0 ? 'disabled' : ''}>Delete</button></form></div></td>
    </tr></c:forEach>
    <c:if test="${empty categories}"><tr><td colspan="4" class="admin-empty">No categories yet.</td></tr></c:if>
  </tbody>
</table></div>
<%@ include file="fragments/end.jspf" %>
