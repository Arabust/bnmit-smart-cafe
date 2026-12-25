package com.bnmit.cafe.security;

import com.bnmit.cafe.model.enums.Role;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class RoleBasedAuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        Object principal = authentication.getPrincipal();
        if (principal instanceof CafeUserPrincipal cafeUser) {
            Role role = cafeUser.getRole();
            String target = switch (role) {
                case ADMIN -> "/admin/dashboard";
                case STAFF -> "/staff/dashboard";
                case STUDENT -> "/student/dashboard";
            };
            response.sendRedirect(target);
            return;
        }
        response.sendRedirect("/");
    }
}
