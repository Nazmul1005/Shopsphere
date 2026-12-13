<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="adminTitle" value="Orders"/>
<%@ include file="fragments/start.jspf" %>
<h1>Orders</h1>
<c:if test="${not empty customerId}"><p class="admin-context">Customer #${customerId} &middot; <a class="nav-link" href="${pageContext.request.contextPath}/admin/customers">Back to customers</a></p></c:if>
<form class="admin-search" method="get">
  <c:if test="${not empty customerId}">
  <input type="hidden" name="customer" value="${customerId}"></c:if>
  <label for="q">Order number, customer name or email<input id="q" name="q" type="search" maxlength="120" value="<c:out value='${query}'/>"></label>
  <label for="status">Status<select id="status" name="status"><option value="ALL" ${statusFilter == 'ALL' ? 'selected' : ''}>All statuses</option><c:forEach var="state" items="${['PENDING','PROCESSING','SHIPPED','DELIVERED','CANCELLED']}"><option value="${state}" ${statusFilter == state ? 'selected' : ''}><c:out value="${state}"/></option></c:forEach></select></label><button>Filter</button><a class="nav-link reset-filters" href="${pageContext.request.contextPath}/admin/orders">Reset</a></form>
<p class="admin-result-count">${totalRows} orders</p><%@ include file="fragments/orders.jspf" %><%@ include file="fragments/pagination.jspf" %>
<%@ include file="fragments/end.jspf" %>
