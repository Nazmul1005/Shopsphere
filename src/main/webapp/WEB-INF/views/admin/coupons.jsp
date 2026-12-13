<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="adminTitle" value="Coupons"/>
<%@ include file="fragments/start.jspf" %>
<h1>Coupons</h1>
<p class="intro">Customers can use one code per order. Codes stay active until you disable them.</p>
<form class="admin-search" method="post" action="${pageContext.request.contextPath}/admin/coupons/create">
  <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
  <label>Coupon code<input name="code" placeholder="SAVE10" maxlength="32" pattern="[A-Za-z0-9_\-]+" title="Use letters, numbers, underscores or hyphens" required></label>
  <label>Discount (%)<input type="number" name="percent" min="1" max="100" placeholder="10" required></label>
  <button>Create coupon</button>
</form>
<div class="admin-table-wrap"><table class="admin-table">
  <thead><tr><th scope="col">Code</th><th scope="col">Discount</th><th scope="col">Status</th><th scope="col">Action</th></tr></thead>
  <tbody>
    <c:forEach var="coupon" items="${coupons}">
      <tr>
        <td data-label="Code"><strong><c:out value="${coupon.code}"/></strong></td>
        <td data-label="Discount">${coupon.percentOff}%</td>
        <td data-label="Status">${coupon.active ? 'Active' : 'Disabled'}</td>
        <td data-label="Action">
          <form method="post" action="${pageContext.request.contextPath}/admin/coupons/active">
            <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
            <input type="hidden" name="code" value="${coupon.code}">
            <button class="text-button" name="active" value="${coupon.active ? '0' : '1'}">${coupon.active ? 'Disable' : 'Enable'}</button>
          </form>
        </td>
      </tr>
    </c:forEach>
    <c:if test="${empty coupons}"><tr><td colspan="4" class="admin-empty">No coupons yet.</td></tr></c:if>
  </tbody>
</table></div>
<%@ include file="fragments/end.jspf" %>
