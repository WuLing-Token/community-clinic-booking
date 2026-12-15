package com.clinic.appointment.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("社区门诊预约挂号系统 API")
                        .version("1.0")
                        .description("科室与周模板排班、分时段预约、挂号费模拟支付、候诊叫号与服务端提醒"))
                .components(new Components().addSecuritySchemes("bearer-jwt",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer-jwt"));
    }

    @Bean
    public GroupedOpenApi authGroup() {
        return group("认证", "/api/auth/**");
    }

    @Bean
    public GroupedOpenApi catalogGroup() {
        return group("号源目录", "/api/catalog/**");
    }

    @Bean
    public GroupedOpenApi patientGroup() {
        return group("患者端", "/api/patient/**");
    }

    @Bean
    public GroupedOpenApi doctorGroup() {
        return group("医生工作站", "/api/doctor/**");
    }

    @Bean
    public GroupedOpenApi adminGroup() {
        return group("管理端", "/api/admin/**");
    }

    private GroupedOpenApi group(String name, String paths) {
        return GroupedOpenApi.builder().group(name).pathsToMatch(paths).build();
    }
}
