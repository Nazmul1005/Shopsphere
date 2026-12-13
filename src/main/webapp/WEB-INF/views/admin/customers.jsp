<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="adminTitle" value="Customers"/>
<%@ include file="fragments/start.jspf" %>
<h1>Customers</h1>
<form class="admin-search" method="get">
  <label for="q">Search name or email<input id="q" name="q" type="search" maxlength="120" value="<c:out value='${query}'/>"></label><button>Search</button><a class="nav-link reset-filters" href="${pageContext.request.contextPath}/admin/customers">Reset</a></form>
<p class="admin-result-count">${totalRows} customers</p>
<div class="admin-table-wrap"><table class="admin-table">
  <thead><tr><th scope="col">Customer</th><th scope="col">Email</th><th scope="col">Orders</th><th scope="col">Access</th><th scope="col">Action</th></tr></thead>
  <tbody>
    <c:forEach var="customer" items="${rows}"><tr>
      <td data-label="Customer"><c:out value="${customer.name}"/><small>#${customer.id}</small></td>
      <td data-label="Email"><c:out value="${customer.email}"/></td>
      <td data-label="Orders"><a class="nav-link customer-orders" href="${pageContext.request.contextPath}/admin/orders?customer=${customer.id}">${customer.orderCount} ${customer.orderCount == 1 ? 'order' : 'orders'} &rarr;</a></td>
      <td data-label="Access"><span class="${customer.active ? 'stock' : 'sold-out'}">${customer.active ? 'Active' : 'Inactive'}</span></td>
      <td data-label="Action"><form method="post" action="${pageContext.request.contextPath}/admin/customer/active">
  <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
  <input type="hidden" name="id" value="${customer.id}">
  <input type="hidden" name="expectedActive" value="${customer.active ? '1' : '0'}">
  <input type="hidden" name="active" value="${customer.active ? '0' : '1'}"><button class="text-button ${customer.active ? 'danger-text' : ''}">${customer.active ? 'Deactivate' : 'Activate'}</button></form></td>
    </tr></c:forEach>
    <c:if test="${empty rows}"><tr><td colspan="5" class="admin-empty">No customers match this search.</td></tr></c:if>
  </tbody>
</table></div><%@ include file="fragments/pagination.jspf" %>
<%@ include file="fragments/end.jspf" %>
