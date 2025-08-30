package com.example.security.resourceserver.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
public class ApiController {

    @GetMapping("/api/public")
    public Map<String, Object> publicEndpoint() {
        Map<String, Object> res = new HashMap<>();
        res.put("message", "Hola mundo público");
        return res;
    }

    @GetMapping("/api/user")
    public Map<String, Object> userEndpoint(@AuthenticationPrincipal Jwt jwt) {
        Map<String, Object> res = new HashMap<>();
        res.put("message", "Hola usuario");
        res.put("subject", jwt.getSubject());
        res.put("authorities", jwt.getClaimAsStringList("scope"));
        return res;
    }

    @GetMapping("/api/admin")
    public Map<String, Object> adminEndpoint(@AuthenticationPrincipal Jwt jwt) {
        Map<String, Object> res = new HashMap<>();
        res.put("message", "Hola admin");
        res.put("subject", jwt.getSubject());
        res.put("authorities", jwt.getClaimAsStringList("scope"));
        return res;
    }
}
