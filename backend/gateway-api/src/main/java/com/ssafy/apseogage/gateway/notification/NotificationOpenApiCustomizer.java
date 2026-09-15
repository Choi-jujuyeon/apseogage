package com.ssafy.apseogage.gateway.notification;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Schema;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.stereotype.Component;

/** Swagger annotation allowableValues are strings; publish actual JSON booleans for literal-only fields. */
@Component
public class NotificationOpenApiCustomizer implements OpenApiCustomizer {
    @Override public void customise(OpenAPI api) {
        if(api.getComponents()==null||api.getComponents().getSchemas()==null)return;
        for(String name:List.of("NotificationPreferenceRequest","NotificationPreferences","NotificationPreferenceUpdate"))
            booleanEnum(api,name,"pushEnabled",false);
        for(String name:List.of("NotificationReadRequest","NotificationReadResult"))booleanEnum(api,name,"read",true);
    }
    @SuppressWarnings("unchecked")
    private static void booleanEnum(OpenAPI api,String name,String property,boolean value) {
        var schema=api.getComponents().getSchemas().get(name);
        if(schema!=null&&schema.getProperties()!=null&&schema.getProperties().get(property)!=null)
            ((Schema<Boolean>)schema.getProperties().get(property)).setEnum(List.of(value));
    }
}
