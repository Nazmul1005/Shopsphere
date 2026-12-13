package com.shopsphere.model.admin;
import java.util.List;
public record AdminPage<T>(List<T> items,long total,int page,int pageCount) { public AdminPage { items=List.copyOf(items); } }
