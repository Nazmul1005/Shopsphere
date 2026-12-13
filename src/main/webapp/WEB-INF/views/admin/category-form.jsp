<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="adminTitle" value="${editing ? 'Edit category' : 'Add category'}"/>
<%@ include file="fragments/start.jspf" %>
<a class="nav-link" href="${pageContext.request.contextPath}/admin/categories">&larr; Categories</a><h1>${editing ? 'Edit category' : 'Add a category'}</h1><c:if test="${not empty formError}"><p class="notice error" role="alert"><c:out value="${formError}"/></p></c:if><form class="admin-editor" method="post" action="${pageContext.request.contextPath}/admin/category/${editing ? 'update' : 'create'}">
  <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
  <input type="hidden" name="id" value="<c:out value='${form.id}'/>">
  <input type="hidden" name="version" value="<c:out value='${form.version}'/>">
  <label for="name">Name<input id="name" name="name" maxlength="100" required value="<c:out value='${form.name}'/>"></label>
  <label for="slug">Slug<input id="slug" name="slug" maxlength="120" pattern="[a-z0-9]+(-[a-z0-9]+)*" required placeholder="home-living" value="<c:out value='${form.slug}'/>"></label><p class="field-help">Use lowercase letters and digits with single hyphens between words.</p><div class="admin-editor-actions"><c:choose><c:when test="${staleEdit}"><a class="button" href="${pageContext.request.contextPath}/admin/category/edit?id=${recordId}">Reload current category</a></c:when><c:otherwise><button>${editing ? 'Save changes' : 'Create category'}</button></c:otherwise></c:choose><a class="nav-link" href="${pageContext.request.contextPath}/admin/categories">Cancel</a></div></form>
<%@ include file="fragments/end.jspf" %>
