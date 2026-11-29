package io.cloudcart.config;

import io.cloudcart.fault.FaultInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final FaultInterceptor faultInterceptor;

    public WebConfig(FaultInterceptor faultInterceptor) {
        this.faultInterceptor = faultInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Faults affect business APIs only; the fault-control API and actuator stay reachable for reset.
        registry.addInterceptor(faultInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/v1/faults/**", "/api/v1/faults", "/api/v1/release");
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // Single-page app routes served by the bundled React build.
        for (String route : new String[]{"/products", "/orders", "/inventory", "/customers", "/fault-lab"}) {
            registry.addViewController(route).setViewName("forward:/index.html");
        }
    }
}
