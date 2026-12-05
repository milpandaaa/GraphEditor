package com.grapheditor.web;

import java.util.LinkedHashMap;
import java.util.Map;

import com.grapheditor.user.Role;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MeController {

    @GetMapping("/api/me")
    public Map<String, String> me(Authentication authentication) {
        String role = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .findFirst()
                .orElse(Role.USER.name());
        Map<String, String> body = new LinkedHashMap<>();
        body.put("username", authentication.getName());
        body.put("role", role);
        return body;
    }
}
