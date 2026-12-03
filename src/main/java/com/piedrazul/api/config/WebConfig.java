package com.piedrazul.api.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.http.HttpHeaders;

import com.piedrazul.api.citas.security.AuthenticatedUserArgumentResolver;
import com.piedrazul.api.citas.security.CitasAuthorizationInterceptor;
import com.piedrazul.api.scheduling.security.SchedulingAuthorizationInterceptor;
import com.piedrazul.api.citas.security.MedicoAuthorizationInterceptor;
import com.piedrazul.api.citas.security.ReporteAuthorizationInterceptor;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AuthenticatedUserArgumentResolver authenticatedUserArgumentResolver;
    private final SchedulingAuthorizationInterceptor schedulingAuthorizationInterceptor;
    private final CitasAuthorizationInterceptor citasAuthorizationInterceptor; // NUEVO
    private final MedicoAuthorizationInterceptor medicoAuthorizationInterceptor;
    private final ReporteAuthorizationInterceptor reporteAuthorizationInterceptor;
    private final String frontendOrigin;

    public WebConfig(AuthenticatedUserArgumentResolver authenticatedUserArgumentResolver,
            SchedulingAuthorizationInterceptor schedulingAuthorizationInterceptor,
            CitasAuthorizationInterceptor citasAuthorizationInterceptor,
            MedicoAuthorizationInterceptor medicoAuthorizationInterceptor,
            ReporteAuthorizationInterceptor reporteAuthorizationInterceptor,
            @Value("${app.cors.allowed-origin:http://localhost:4200}") String frontendOrigin) {
        this.authenticatedUserArgumentResolver = authenticatedUserArgumentResolver;
        this.schedulingAuthorizationInterceptor = schedulingAuthorizationInterceptor;
        this.citasAuthorizationInterceptor = citasAuthorizationInterceptor;
        this.medicoAuthorizationInterceptor = medicoAuthorizationInterceptor;
        this.reporteAuthorizationInterceptor = reporteAuthorizationInterceptor;
        this.frontendOrigin = frontendOrigin;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins(frontendOrigin)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders(HttpHeaders.CONTENT_DISPOSITION);
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(authenticatedUserArgumentResolver);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(schedulingAuthorizationInterceptor)
                .addPathPatterns("/api/admin/doctors", "/api/admin/doctors/**",
                        "/api/admin/schedule-config", "/api/admin/schedule-config/**",
                        "/api/admin/politica-cancelacion", "/api/admin/politica-cancelacion/**",
                        "/api/auth/register-therapist");

        registry.addInterceptor(citasAuthorizationInterceptor)
                .addPathPatterns("/api/citas",
                        "/api/citas/agendar",
                        "/api/citas/mis-citas",
                        "/api/citas/disponibles",
                        "/api/citas/exportar",
                        "/api/citas/exportar-agendador",
                        "/api/citas/*/cancelar",
                        "/api/citas/paciente/**",
                        "/api/citas/pacientes/sugerencias");

        registry.addInterceptor(medicoAuthorizationInterceptor)
                .addPathPatterns("/api/medico/**");

        registry.addInterceptor(reporteAuthorizationInterceptor)
                .addPathPatterns("/api/reportes/**");
    }
}
