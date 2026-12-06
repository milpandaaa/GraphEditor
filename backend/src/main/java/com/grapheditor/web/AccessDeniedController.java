package com.grapheditor.web;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AccessDeniedController {

    @GetMapping("/access-denied")
    public String denied(Authentication authentication, Model model) {
        boolean migr = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_MIGR".equals(authority.getAuthority()));
        if (migr) {
            model.addAttribute("returnUrl", "/admin/migration");
            model.addAttribute("returnLabel", "Вернуться к миграции");
        } else {
            model.addAttribute("returnUrl", "/operations");
            model.addAttribute("returnLabel", "Вернуться к обстановке");
        }
        return "access-denied";
    }
}
