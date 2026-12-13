package com.shopsphere.controller;

import com.shopsphere.model.User;
import com.shopsphere.model.admin.*;
import com.shopsphere.service.AdminService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.*;

@WebServlet(urlPatterns={"/admin","/admin/*"})
public class AdminServlet extends HttpServlet {
    private final AdminService service=new AdminService();
    private static final Set<String> ACTIONS=Set.of("/coupons/create","/coupons/active","/product/create","/product/update","/product/archive","/inventory/adjust","/category/create","/category/update","/category/delete","/customer/active","/order/status");
    private String route(HttpServletRequest request){String path=request.getPathInfo();return path==null||path.equals("/")?"/":path;}
    private long actor(HttpServletRequest request){return ((User)request.getAttribute("currentUser")).id();}
    @Override protected void doGet(HttpServletRequest request,HttpServletResponse response) throws ServletException,IOException {
        String route=route(request);prepare(request,route);
        try {
            var session=request.getSession();synchronized(session){request.setAttribute("adminMessage",session.getAttribute("adminFlash"));session.removeAttribute("adminFlash");}
            long actor=actor(request);
            switch(route){
                case "/"->{var dashboard=service.dashboard(actor);request.setAttribute("metrics",dashboard.metrics());request.setAttribute("recentOrders",dashboard.recentOrders());request.setAttribute("lowStockProducts",dashboard.lowStock());render(request,response,"index",200);}
                case "/products","/inventory"->{String q=value(request,"q"),visibility=defaultValue(request,"visibility","all");boolean low="1".equals(request.getParameter("low"));var page=service.products(actor,q,visibility,low,page(request));pagination(request,page);request.setAttribute("query",q);request.setAttribute("visibility",visibility);request.setAttribute("lowOnly",low);render(request,response,route.equals("/products")?"products":"inventory",200);}
                case "/product/new","/product/edit"->{boolean editing=route.endsWith("edit");var editor=service.productEditor(actor,editing?id(request):null);request.setAttribute("categories",editor.categories());request.setAttribute("editing",editing);request.setAttribute("recordId",editing?editor.product().id():0L);request.setAttribute("form",productForm(editor.product()));render(request,response,"product-form",200);}
                case "/coupons"->{request.setAttribute("coupons",service.coupons(actor));render(request,response,"coupons",200);}
                case "/categories"->{request.setAttribute("categories",service.categories(actor));render(request,response,"categories",200);}
                case "/category/new","/category/edit"->{boolean editing=route.endsWith("edit");var category=editing?service.category(actor,id(request)):null;request.setAttribute("editing",editing);request.setAttribute("recordId",editing?category.id():0L);request.setAttribute("form",category==null?Map.of("name","","slug","","version","0"):Map.of("name",category.name(),"slug",category.slug(),"id",Long.toString(category.id()),"version",Long.toString(category.version())));render(request,response,"category-form",200);}
                case "/customers"->{String q=value(request,"q");pagination(request,service.customers(actor,q,page(request)));request.setAttribute("query",q);render(request,response,"customers",200);}
                case "/orders" -> {
                    String q=value(request,"q"), status=defaultValue(request,"status","ALL");
                    Long customerId=value(request,"customer").isEmpty() ? null : number(request,"customer");
                    pagination(request,service.orders(actor,q,status,customerId,page(request)));
                    request.setAttribute("query",q);
                    request.setAttribute("customerId",customerId);
                    request.setAttribute("statusFilter",status);
                    render(request,response,"orders",200);
                }
                case "/order"->{var details=service.order(actor,id(request));request.setAttribute("details",details);request.setAttribute("nextStatuses",AdminService.nextStatuses(details.order().status()));render(request,response,"order",200);}
                default->{if(ACTIONS.contains(route)){response.setHeader("Allow","POST");error(request,response,405,"Use the management form to make this change.",back(route,request));}else error(request,response,404,"Administrator page not found.","/");}
            }
        }catch(AdminService.NotFound e){error(request,response,404,e.getMessage(),back(route,request));}
        catch(AdminService.Forbidden e){error(request,response,403,e.getMessage(),"/");}
        catch(IllegalArgumentException e){error(request,response,400,e.getMessage(),back(route,request));}
        catch(SQLException e){unavailable(request,response,e);}
    }
    @Override protected void doPost(HttpServletRequest request,HttpServletResponse response) throws ServletException,IOException {
        String route=route(request);prepare(request,route);
        if(!ACTIONS.contains(route)){response.setHeader("Allow","GET");error(request,response,405,"Choose an administrator action from its management form.",back(route,request));return;}
        try {
            long actor=actor(request);String message,destination;
            switch(route){
                case "/coupons/create"->{service.createCoupon(actor,value(request,"code"),number(request,"percent"));message="Coupon created.";destination="/coupons";}
                case "/coupons/active"->{service.setCouponActive(actor,value(request,"code"),booleanValue(request,"active"));message="Coupon updated.";destination="/coupons";}
                case "/product/create"->{service.createProduct(actor,productInput(request));message="Product created.";destination="/products";}
                case "/product/update"->{service.updateProduct(actor,id(request),version(request),productInput(request));message="Product updated.";destination="/products";}
                case "/product/archive"->{service.archiveProduct(actor,id(request),version(request));message="Product archived.";destination="/products";}
                case "/inventory/adjust"->{service.adjustInventory(actor,id(request),version(request),number(request,"delta"));message="Stock updated.";destination="/inventory";}
                case "/category/create"->{service.createCategory(actor,value(request,"name"),value(request,"slug"));message="Category created.";destination="/categories";}
                case "/category/update"->{service.updateCategory(actor,id(request),version(request),value(request,"name"),value(request,"slug"));message="Category updated.";destination="/categories";}
                case "/category/delete"->{service.deleteCategory(actor,id(request),version(request));message="Category deleted.";destination="/categories";}
                case "/customer/active"->{service.setCustomerActive(actor,id(request),booleanValue(request,"expectedActive"),booleanValue(request,"active"));message="Customer access updated.";destination="/customers";}
                case "/order/status"->{long id=id(request);service.updateOrderStatus(actor,id,value(request,"expectedStatus"),value(request,"status"));message="Order status updated.";destination="/order?id="+id;}
                default->throw new IllegalArgumentException("Choose a valid action.");
            }
            request.getSession().setAttribute("adminFlash",message);AuthView.redirect(request,response,"/admin"+destination);
        }catch(AdminService.StaleEdit e){formError(request,response,route,409,e.getMessage(),true);}
        catch(AdminService.Conflict e){formError(request,response,route,409,e.getMessage(),false);}
        catch(AdminService.NotFound e){error(request,response,404,e.getMessage(),back(route,request));}
        catch(AdminService.Forbidden e){error(request,response,403,e.getMessage(),"/");}
        catch(IllegalArgumentException e){formError(request,response,route,400,e.getMessage(),false);}
        catch(SQLException e){unavailable(request,response,e);}
    }
    private void formError(HttpServletRequest request,HttpServletResponse response,String route,int status,String message,boolean stale) throws ServletException,IOException {
        if(route.equals("/product/create")||route.equals("/product/update")||route.equals("/category/create")||route.equals("/category/update")){
            boolean product=route.startsWith("/product"),editing=route.endsWith("update");
            var form=new HashMap<String,String>();for(String field:List.of("id","version","name","slug","categoryId","description","price","initialStock","active"))form.put(field,value(request,field));
            request.setAttribute("form",form);request.setAttribute("editing",editing);request.setAttribute("recordId",safeId(request));request.setAttribute("formError",message);request.setAttribute("staleEdit",stale);
            if(product)try{request.setAttribute("categories",service.categories(actor(request)));}catch(SQLException e){unavailable(request,response,e);return;}catch(AdminService.Forbidden e){error(request,response,403,e.getMessage(),"/");return;}
            render(request,response,product?"product-form":"category-form",status);
        }else error(request,response,status,message,back(route,request));
    }
    private void prepare(HttpServletRequest request,String route){String section=route.equals("/")?"dashboard":route.substring(1).split("/")[0];if(section.equals("product"))section="products";if(section.equals("category"))section="categories";if(section.equals("customer"))section="customers";if(section.equals("order"))section="orders";request.setAttribute("adminSection",section);}
    private Map<String,String> productForm(ManagedProduct product){
        if(product==null)return Map.of("categoryId","","name","","description","","price","","initialStock","0","active","1","version","0");
        return Map.of("id",Long.toString(product.id()),"categoryId",Long.toString(product.categoryId()),"name",product.name(),"description",product.description(),"price",product.price().toPlainString(),"initialStock",Integer.toString(product.stock()),"active",product.active()?"1":"0","version",Long.toString(product.version()));
    }
    private AdminService.ProductInput productInput(HttpServletRequest request){return new AdminService.ProductInput(value(request,"categoryId"),value(request,"name"),value(request,"description"),value(request,"price"),value(request,"initialStock"),"1".equals(request.getParameter("active")));}
    private void pagination(HttpServletRequest request,AdminPage<?> page){request.setAttribute("rows",page.items());request.setAttribute("totalRows",page.total());request.setAttribute("currentPage",page.page());request.setAttribute("pageCount",page.pageCount());}
    private long id(HttpServletRequest request){long id=number(request,"id");if(id<=0)throw new IllegalArgumentException("Choose a valid record.");return id;}
    private long safeId(HttpServletRequest request){try{return id(request);}catch(IllegalArgumentException e){return 0;}}
    private long version(HttpServletRequest request){long version=number(request,"version");if(version<0)throw new IllegalArgumentException("Reload a valid edit form.");return version;}
    private long number(HttpServletRequest request,String name){try{return Long.parseLong(value(request,name));}catch(NumberFormatException e){throw new IllegalArgumentException("Enter a valid whole number for "+name+".");}}
    private int page(HttpServletRequest request){String value=defaultValue(request,"page","1");try{return Integer.parseInt(value);}catch(NumberFormatException e){throw new IllegalArgumentException("Choose a valid page.");}}
    private boolean booleanValue(HttpServletRequest request,String name){String value=value(request,name);if(!value.equals("0")&&!value.equals("1"))throw new IllegalArgumentException("Choose a valid state.");return value.equals("1");}
    private String value(HttpServletRequest request,String name){String value=request.getParameter(name);return value==null?"":value;}
    private String defaultValue(HttpServletRequest request,String name,String fallback){String value=request.getParameter(name);return value==null?fallback:value;}
    private String back(String route,HttpServletRequest request){if(route.startsWith("/coupons"))return "/coupons";if(route.startsWith("/order")&&safeId(request)>0)return "/order?id="+safeId(request);if(route.startsWith("/product"))return "/products";if(route.startsWith("/categor"))return "/categories";if(route.startsWith("/customer"))return "/customers";if(route.startsWith("/inventory"))return "/inventory";if(route.startsWith("/order"))return "/orders";return "/";}
    private void render(HttpServletRequest request,HttpServletResponse response,String view,int status) throws ServletException,IOException {response.setStatus(status);request.getRequestDispatcher("/WEB-INF/views/admin/"+view+".jsp").forward(request,response);}
    private void error(HttpServletRequest request,HttpServletResponse response,int status,String message,String back) throws ServletException,IOException {request.setAttribute("adminError",message);request.setAttribute("backPath",back);render(request,response,"error",status);}
    private void unavailable(HttpServletRequest request,HttpServletResponse response,SQLException e) throws ServletException,IOException {getServletContext().log("Administrator database operation failed",e);response.setHeader("Retry-After","60");error(request,response,503,"Management services are temporarily unavailable. Please try again shortly.","/");}
}
