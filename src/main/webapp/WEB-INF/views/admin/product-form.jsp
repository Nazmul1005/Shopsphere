<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="adminTitle" value="${editing ? 'Edit product' : 'Add product'}"/>
<%@ include file="fragments/start.jspf" %>
<a class="nav-link" href="${pageContext.request.contextPath}/admin/products">&larr; Products</a><h1>${editing ? 'Edit product' : 'Add product'}</h1><c:if test="${not empty formError}"><p class="notice error" role="alert"><c:out value="${formError}"/></p></c:if>
<form class="admin-editor" method="post" action="${pageContext.request.contextPath}/admin/product/${editing ? 'update' : 'create'}">
  <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
  <input type="hidden" name="id" value="<c:out value='${form.id}'/>">
  <input type="hidden" name="version" value="<c:out value='${form.version}'/>">
  <label for="name">Product name<input id="name" name="name" maxlength="180" required value="<c:out value='${form.name}'/>"></label>
  <label for="categoryId">Category<select id="categoryId" name="categoryId" required><option value="">Choose a category</option><c:forEach var="category" items="${categories}"><option value="${category.id}" ${form.categoryId == category.id ? 'selected' : ''}><c:out value="${category.name}"/></option></c:forEach></select></label>
  <label for="description">Description<textarea id="description" name="description" rows="6" maxlength="10000" required><c:out value="${form.description}"/></textarea></label>
  <label for="price">Price (BDT)<input id="price" name="price" type="number" min="0" max="9999999999.99" step="0.01" required value="<c:out value='${form.price}'/>"></label><c:if test="${not editing}">
  <label for="initialStock">Initial stock<input id="initialStock" name="initialStock" type="number" min="0" max="2147483647" step="1" required value="<c:out value='${form.initialStock}'/>"></label></c:if><c:if test="${editing}"><p class="field-help">Use Inventory to change stock quantities.</p></c:if>
  <label class="checkbox-label" for="active"><input type="checkbox" id="active" name="active" value="1" ${form.active == '1' ? 'checked' : ''}> Active in the storefront</label><div class="admin-editor-actions"><c:choose><c:when test="${staleEdit}"><a class="button" href="${pageContext.request.contextPath}/admin/product/edit?id=${recordId}">Reload current product</a></c:when><c:otherwise><button type="submit">${editing ? 'Save changes' : 'Create product'}</button></c:otherwise></c:choose><a class="nav-link" href="${pageContext.request.contextPath}/admin/products">Cancel</a></div></form>
<%@ include file="fragments/end.jspf" %>
