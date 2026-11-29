package com.maggu.maggu.global.config;

import com.maggu.maggu.global.auth.CurrentUser;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.parameters.Parameter;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class SwaggerCurrentUserHideCustomizer implements OperationCustomizer {

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        Set<String> hiddenNames = hiddenParameterNames(handlerMethod);
        if (hiddenNames.isEmpty() || operation.getParameters() == null) {
            return operation;
        }
        List<Parameter> visible = operation.getParameters().stream()
                .filter(parameter -> parameter.getName() == null || !hiddenNames.contains(parameter.getName()))
                .toList();
        operation.setParameters(visible);
        return operation;
    }

    private Set<String> hiddenParameterNames(HandlerMethod handlerMethod) {
        Set<String> names = new HashSet<>();
        for (MethodParameter parameter : handlerMethod.getMethodParameters()) {
            if (!parameter.hasParameterAnnotation(CurrentUser.class)) {
                continue;
            }
            if (parameter.getParameterName() != null) {
                names.add(parameter.getParameterName());
            }
            names.add("user");
        }
        return names;
    }
}
