package com.melih.biletio.observability;

import java.security.Principal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@AutoConfiguration
public class ObservabilityAutoConfiguration {

    @Bean
    LogContext logContext() {
        return new LogContext();
    }

    @Bean
    CorrelationHttpInterceptor correlationHttpInterceptor(LogContext logContext) {
        return new CorrelationHttpInterceptor(logContext);
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = {"jakarta.servlet.Filter", "org.springframework.web.servlet.DispatcherServlet"})
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    static class ServletConfiguration implements WebMvcConfigurer {

        private final LogContext logContext;

        ServletConfiguration(LogContext logContext) {
            this.logContext = logContext;
        }

        @Bean
        FilterRegistrationBean<CorrelationFilter> correlationFilter() {
            FilterRegistrationBean<CorrelationFilter> registration =
                    new FilterRegistrationBean<>(new CorrelationFilter(logContext));
            registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
            return registration;
        }

        @Override
        public void addInterceptors(InterceptorRegistry registry) {
            registry.addInterceptor(new HandlerInterceptor() {
                @Override
                public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                    Principal principal = request.getUserPrincipal();
                    if (principal != null) {
                        logContext.user(principal.getName());
                    }
                    return true;
                }
            });
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.kafka.listener.RecordInterceptor")
    static class KafkaConfiguration {

        @Bean
        CorrelationKafka correlationRecordInterceptor(LogContext logContext) {
            return new CorrelationKafka(logContext);
        }
    }
}
