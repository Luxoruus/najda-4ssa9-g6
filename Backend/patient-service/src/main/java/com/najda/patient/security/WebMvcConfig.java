package com.najda.patient.security;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Branche le contrôle « une famille ne voit que son patient » sur /api/patients/** */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final PatientAccessInterceptor patientAccessInterceptor;

    public WebMvcConfig(PatientAccessInterceptor patientAccessInterceptor) {
        this.patientAccessInterceptor = patientAccessInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(patientAccessInterceptor).addPathPatterns("/api/patients/**");
    }
}
