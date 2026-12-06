package com.grapheditor.web;

import com.grapheditor.risk.CsvMigrationService;
import com.grapheditor.risk.MigrationException;
import com.grapheditor.risk.RiskReadService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

@Controller
@RequestMapping("/admin/migration")
public class MigrationController {

    private final CsvMigrationService migration;
    private final RiskReadService risks;

    public MigrationController(CsvMigrationService migration, RiskReadService risks) {
        this.migration = migration;
        this.risks = risks;
    }

    @GetMapping
    public String page(Authentication authentication, Model model) {
        model.addAttribute("integrity", migration.integrity());
        markAdmin(authentication, model);
        return "migration";
    }

    @PostMapping
    public String upload(@RequestParam("file") MultipartFile file,
                         Authentication authentication,
                         Model model) {
        markAdmin(authentication, model);
        try {
            model.addAttribute("protocol", migration.migrate(file));
        } catch (MigrationException exception) {
            model.addAttribute("errorMessage", exception.getMessage());
            model.addAttribute("integrity", migration.integrity());
        }
        return "migration";
    }

    private static void markAdmin(Authentication authentication, Model model) {
        model.addAttribute("admin", authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())));
    }

    @GetMapping("/sample")
    public ResponseEntity<ClassPathResource> sample() {
        ClassPathResource resource = new ClassPathResource("migration/test-incidents.csv");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"test-incidents.csv\"")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(resource);
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export() {
        byte[] body = risks.exportUpdates().getBytes(StandardCharsets.UTF_8);
        ContentDisposition disposition = ContentDisposition.attachment().filename("risk-updates.csv").build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(body);
    }
}
