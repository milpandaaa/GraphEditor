package com.grapheditor.web;

import com.grapheditor.risk.RiskReadService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class OperationsController {

    private final RiskReadService risks;

    public OperationsController(RiskReadService risks) {
        this.risks = risks;
    }

    @GetMapping("/operations")
    public String page(@RequestParam(required = false) Integer enterpriseId,
                       @RequestParam(required = false) Double tempMin,
                       @RequestParam(required = false) Double tempMax,
                       @RequestParam(required = false) Double humidityMin,
                       @RequestParam(required = false) Double humidityMax,
                       @RequestParam(required = false) Double windMin,
                       @RequestParam(required = false) Double windMax,
                       @RequestParam(required = false) Double precipitationMin,
                       @RequestParam(required = false) Double precipitationMax,
                       Authentication authentication,
                       Model model) {
        boolean admin = hasRole(authentication, "ROLE_ADMIN");
        boolean migr = hasRole(authentication, "ROLE_MIGR");
        model.addAttribute("admin", admin);
        model.addAttribute("migr", migr);
        model.addAttribute("migration", admin || migr);
        model.addAttribute("enterprises", risks.enterprises());
        model.addAttribute("enterpriseId", enterpriseId);
        model.addAttribute("hierarchy", risks.hierarchy(enterpriseId));
        model.addAttribute("incidents", risks.incidents(enterpriseId));
        model.addAttribute("stats", risks.stats(
                enterpriseId,
                new RiskReadService.Range(tempMin, tempMax),
                new RiskReadService.Range(humidityMin, humidityMax),
                new RiskReadService.Range(windMin, windMax),
                new RiskReadService.Range(precipitationMin, precipitationMax)));
        model.addAttribute("tempMin", tempMin);
        model.addAttribute("tempMax", tempMax);
        model.addAttribute("humidityMin", humidityMin);
        model.addAttribute("humidityMax", humidityMax);
        model.addAttribute("windMin", windMin);
        model.addAttribute("windMax", windMax);
        model.addAttribute("precipitationMin", precipitationMin);
        model.addAttribute("precipitationMax", precipitationMax);
        return "operations";
    }

    private static boolean hasRole(Authentication authentication, String role) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> role.equals(authority.getAuthority()));
    }
}
