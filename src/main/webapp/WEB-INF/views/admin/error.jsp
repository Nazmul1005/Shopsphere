<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="adminTitle" value="Review this action"/>
<%@ include file="fragments/start.jspf" %>
<h1>One more look.</h1><p class="notice error" role="alert"><c:out value="${adminError}"/></p><a class="button" href="${pageContext.request.contextPath}/admin<c:out value='${backPath}'/>">Return to management</a>
<%@ include file="fragments/end.jspf" %>
