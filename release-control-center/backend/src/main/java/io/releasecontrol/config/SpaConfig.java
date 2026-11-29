package io.releasecontrol.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class SpaConfig implements WebMvcConfigurer {
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        for (String r : new String[]{"/login", "/delivery", "/dora", "/settings", "/audit"}) {
            registry.addViewController(r).setViewName("forward:/index.html");
        }
    }
}
