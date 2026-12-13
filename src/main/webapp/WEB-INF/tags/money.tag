<%@ tag import="com.shopsphere.model.Taka" pageEncoding="UTF-8" body-content="empty" trimDirectiveWhitespaces="true" %>
<%@ attribute name="value" type="java.math.BigDecimal" required="true" %>
<%@ attribute name="currency" type="java.lang.String" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="en_US"/>
<c:choose>
  <c:when test="${empty currency or currency == 'BDT' or currency == 'USD'}">
    <fmt:formatNumber value="${currency == 'USD' ? Taka.fromUsd(value) : value}" type="currency" currencySymbol="৳"/>
  </c:when>
  <c:otherwise>
    <fmt:formatNumber value="${value}" type="currency" currencyCode="${currency}"/>
  </c:otherwise>
</c:choose>
