package com.JomeTech.jometech.util;

import com.JomeTech.jometech.enums.Role;
import com.walter.toolkit.security_starter.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class EmailRoleResolver {
    public Role resolveRoleFromEmail(String emailAddress){
        if(emailAddress==null || !emailAddress.contains("@")){
            throw new ApiException(HttpStatus.BAD_REQUEST,"INVALID_EMAILADDRESS","Invalid emailAddress format");
        }
        String domain = emailAddress.substring(emailAddress.indexOf("@")).toLowerCase().trim();
        return switch(domain){
            case "@jomadmin.com" -> Role.SUPER_ADMIN;
            case "@jomfinance.com" -> Role.ACCOUNTANT;
            case "@jomsales.com" -> Role.SALES_ADMIN;
            case "@jomworkshop.com" ->Role.WORKSHOP_FOREMAN;
            case "@jomstores.com" ->Role.PROCUREMENT_STORES;
            default ->Role.CLIENT;
        };
    }
    public boolean isStaffRole(Role role){
        return role !=Role.CLIENT;
    }
}