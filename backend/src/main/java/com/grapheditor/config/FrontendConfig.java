package com.grapheditor.config;

import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class FrontendConfig implements WebMvcConfigurer {

    private final String frontendDir;

    public FrontendConfig(@Value("${app.frontend-dir}") String frontendDir) {
        this.frontendDir = frontendDir;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path configured = Path.of(frontendDir);
        Path root = configured.isAbsolute()
                ? configured.normalize()
                : Path.of("").toAbsolutePath().resolve(configured).normalize();
        if (!Files.isRegularFile(root.resolve("index.html"))) {
            throw new IllegalStateException("index.html not found in " + root);
        }
        String location = root.toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler("/index.html").addResourceLocations(location);
        registry.addResourceHandler("/js/**").addResourceLocations(location + "js/");
        registry.addResourceHandler("/img/**").addResourceLocations(location + "img/");
        registry.addResourceHandler("/libs/**").addResourceLocations(location + "libs/");
    }
}
